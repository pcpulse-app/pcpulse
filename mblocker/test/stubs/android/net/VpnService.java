package android.net;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.RandomAccessFile;
public class VpnService extends android.app.Service {
    public static Intent prepare(Context c) { return null; }
    public boolean protect(java.net.DatagramSocket s) { return true; }
    public void onRevoke() {}
    public class Builder {
        public Builder setSession(String s) { return this; }
        public Builder addAddress(String a, int p) { return this; }
        public Builder addDnsServer(String a) { return this; }
        public Builder addRoute(String a, int p) { return this; }
        public Builder setMtu(int m) { return this; }
        public Builder setBlocking(boolean b) { return this; }
        public Builder addDisallowedApplication(String pkg) throws Exception { return this; }
        public ParcelFileDescriptor establish() {
            try {
                File f = new File(System.getProperty("mblocker.tun", "/tmp/mblocker-tun.bin"));
                RandomAccessFile raf = new RandomAccessFile(f, "rw");
                ParcelFileDescriptor p = new ParcelFileDescriptor(raf.getFD());
                p.keep(raf);
                return p;
            } catch (Exception e) {
                return null;
            }
        }
    }
}
