package android.net;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
public class LinkProperties {
    private final List<InetAddress> dns = new ArrayList<InetAddress>();
    public LinkProperties dns(String ip) {
        try { dns.add(InetAddress.getByName(ip)); } catch (Exception ignored) {}
        return this;
    }
    public List<InetAddress> getDnsServers() { return dns; }
}
