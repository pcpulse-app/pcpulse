package android.net;
/** Stand-in: reports one Wi-Fi network with the resolvers the test sets on it. */
public class ConnectivityManager {
    public static final int TYPE_WIFI = 1;
    private static Network[] networks = new Network[0];
    private static LinkProperties props;
    public static void setNetwork(LinkProperties p) {
        props = p;
        networks = p == null ? new Network[0] : new Network[]{new Network(1)};
    }
    public Network[] getAllNetworks() { return networks; }
    public NetworkCapabilities getNetworkCapabilities(Network n) {
        return new NetworkCapabilities(NetworkCapabilities.TRANSPORT_WIFI);
    }
    public LinkProperties getLinkProperties(Network n) { return props; }
}
