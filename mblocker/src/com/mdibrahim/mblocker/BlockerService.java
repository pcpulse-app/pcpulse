package com.mdibrahim.mblocker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The filter itself. A local VPN that only carries DNS: the system sends its lookups to our
 * private address, we answer blocked names with NXDOMAIN and pass the rest to a real resolver.
 * No root, nothing leaves the device except the DNS queries that were not blocked.
 */
public class BlockerService extends VpnService implements TunnelPump.Stats {

    public static final String ACTION_START = "com.mdibrahim.mblocker.action.START";
    public static final String ACTION_STOP = "com.mdibrahim.mblocker.action.STOP";
    public static final String CHANNEL_ID = "mblocker";
    public static final int NOTIFICATION_ID = 4101;

    public static final AtomicLong blockedCount = new AtomicLong(0);
    public static volatile boolean running = false;

    static final String TUN_ADDRESS = "10.111.222.2";
    static final String TUN_DNS = "10.111.222.1";
    static final String[] UPSTREAM = {"1.1.1.1", "8.8.8.8"};

    private ParcelFileDescriptor tun;
    private Thread worker;
    private TunnelPump pump;
    private DatagramSocket upstream;
    private BlockList list;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stop();
            return START_NOT_STICKY;
        }
        if (!running) start();
        return START_STICKY;
    }

    /** Brings the tunnel up. Returns true when it is running. */
    public boolean start() {
        if (running) return true;
        try {
            list = MainActivity.loadList(this);
            Builder b = new Builder();
            b.setSession("M Blocker");
            b.addAddress(TUN_ADDRESS, 32);
            b.addDnsServer(TUN_DNS);
            b.addRoute(TUN_DNS, 32);
            b.setMtu(1500);
            b.setBlocking(true);
            try {
                b.addDisallowedApplication(getPackageName());
            } catch (Exception ignored) {
            }
            tun = b.establish();
            if (tun == null) {
                stop();
                return false;
            }
            createChannel();
            startForeground(NOTIFICATION_ID, buildNotification());
            InputStream in = new FileInputStream(tun.getFileDescriptor());
            OutputStream out = new FileOutputStream(tun.getFileDescriptor());
            pump = new TunnelPump(in, out, list, resolver(), this);
            worker = new Thread(pump, "mblocker-tunnel");
            worker.setDaemon(true);
            running = true;
            worker.start();
            return true;
        } catch (Exception e) {
            stop();
            return false;
        }
    }

    /** Shuts the tunnel down and clears the notification. Safe to call twice. */
    public void stop() {
        running = false;
        if (pump != null) pump.stop();
        if (worker != null) worker.interrupt();
        pump = null;
        worker = null;
        try {
            if (tun != null) tun.close();
        } catch (Exception ignored) {
        }
        tun = null;
        try {
            if (upstream != null) upstream.close();
        } catch (Exception ignored) {
        }
        upstream = null;
        try {
            stopForeground(true);
        } catch (Exception ignored) {
        }
        stopSelf();
    }

    public BlockList list() {
        return list;
    }

    public TunnelPump pump() {
        return pump;
    }

    @Override
    public void onRevoke() {
        stop();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        stop();
        super.onDestroy();
    }

    @Override
    public void onBlocked() {
        blockedCount.incrementAndGet();
    }

    @Override
    public void onAllowed() {
    }

    private TunnelPump.Resolver resolver() {
        return new TunnelPump.Resolver() {
            public byte[] resolve(byte[] query) throws IOException {
                DatagramSocket s = socket();
                DatagramPacket req = new DatagramPacket(query, query.length, InetAddress.getByName(UPSTREAM[0]), 53);
                s.send(req);
                byte[] buf = new byte[4096];
                DatagramPacket res = new DatagramPacket(buf, buf.length);
                s.setSoTimeout(4000);
                s.receive(res);
                byte[] answer = new byte[res.getLength()];
                System.arraycopy(res.getData(), res.getOffset(), answer, 0, res.getLength());
                return answer;
            }
        };
    }

    private DatagramSocket socket() throws IOException {
        if (upstream == null || upstream.isClosed()) {
            upstream = new DatagramSocket();
            upstream.setSoTimeout(4000);
            protect(upstream);
        }
        return upstream;
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Blocking", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shown while M Blocker is filtering.");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Exception ignored) {
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Intent stopIntent = new Intent(this, BlockerService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL_ID);
        b.setContentTitle("M Blocker is on");
        b.setContentText("Blocking ad and tracker domains");
        b.setSmallIcon(R.drawable.ic_stat);
        b.setOngoing(true);
        b.setOnlyAlertOnce(true);
        b.setContentIntent(openPi);
        b.setPriority(Notification.PRIORITY_LOW);
        b.addAction(new Notification.Action.Builder(R.drawable.ic_stat, "Turn off", stopPi).build());
        return b.build();
    }
}
