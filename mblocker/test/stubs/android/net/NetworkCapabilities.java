package android.net;
public class NetworkCapabilities {
    public static final int TRANSPORT_CELLULAR = 0;
    public static final int TRANSPORT_WIFI = 1;
    public static final int TRANSPORT_ETHERNET = 3;
    private final int transport;
    public NetworkCapabilities(int transport) { this.transport = transport; }
    public boolean hasTransport(int t) { return t == transport; }
}
