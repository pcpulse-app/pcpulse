package com.mdibrahim.mblocker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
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
    /** Public resolvers used when the network's own resolvers cannot be read. */
    static final String[] PUBLIC_UPSTREAM = {"1.1.1.1", "8.8.8.8", "9.9.9.9", "208.67.222.222"};

    private ParcelFileDescriptor tun;
    private Thread worker;
    private TunnelPump pump;
    private UpstreamResolver resolver;
    private BlockList list;
    private List<String> upstreams = new ArrayList<String>();
    private long upstreamsAt;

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
            resolver = new UpstreamResolver(upstreams(), new UpstreamResolver.Protector() {
                public void protect(DatagramSocket socket) {
                    BlockerService.this.protect(socket);
                }
            });
            pump = new TunnelPump(in, out, list, resolver, this);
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
        if (resolver != null) resolver.close();
        resolver = null;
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

    /**
     * The resolvers to forward allowed names to: first the ones this network actually hands out
     * (so a carrier that blocks public DNS still works), then public ones as a fallback.
     */
    List<String> upstreams() {
        if (!upstreams.isEmpty() && System.currentTimeMillis() - upstreamsAt < 60000) return upstreams;
        upstreamsAt = System.currentTimeMillis();
        List<String> found = new ArrayList<String>();
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network[] networks = cm == null ? null : cm.getAllNetworks();
            if (networks != null) {
                for (int i = 0; i < networks.length; i++) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(networks[i]);
                    if (caps == null) continue;
                    boolean real = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                            || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                            || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
                    if (!real) continue;                       // never our own tunnel
                    LinkProperties lp = cm.getLinkProperties(networks[i]);
                    if (lp == null) continue;
                    List<InetAddress> servers = lp.getDnsServers();
                    if (servers == null) continue;
                    for (int k = 0; k < servers.size(); k++) {
                        InetAddress a = servers.get(k);
                        if (a == null || a.isLoopbackAddress()) continue;
                        String ip = a.getHostAddress();
                        if (ip != null && !found.contains(ip)) found.add(ip);
                    }
                }
            }
        } catch (Throwable ignored) {
            // no permission or no network yet: the public resolvers carry us
        }
        for (int i = 0; i < PUBLIC_UPSTREAM.length; i++) {
            if (!found.contains(PUBLIC_UPSTREAM[i])) found.add(PUBLIC_UPSTREAM[i]);
        }
        upstreams = found;
        if (resolver != null) resolver.setUpstreams(found);
        return found;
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
