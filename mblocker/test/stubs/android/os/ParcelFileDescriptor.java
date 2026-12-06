package android.os;
import java.io.FileDescriptor;
public class ParcelFileDescriptor {
    private final FileDescriptor fd;
    private Object ref;
    public ParcelFileDescriptor(FileDescriptor fd) { this.fd = fd; }
    public FileDescriptor getFileDescriptor() { return fd; }
    public void keep(Object o) { ref = o; }
    public void close() {}
}
