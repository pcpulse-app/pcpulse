import com.mdibrahim.mdesign.DesignCore;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import javax.imageio.ImageIO;

public class TestPsd {
    public static void main(String[] a) throws Exception {
        for (String f : a) {
            byte[] d = Files.readAllBytes(Paths.get(f));
            long t0 = System.currentTimeMillis();
            DesignCore.Psd p = DesignCore.decodePsd(d);
            long ms = System.currentTimeMillis() - t0;
            System.out.println("=== " + f + "  (" + d.length + " bytes)");
            System.out.println("  header: " + p.width + "x" + p.height + " ch=" + p.channels +
                " depth=" + p.depth + " mode=" + DesignCore.modeName(p.colorMode) +
                " comp=" + DesignCore.compressionName(p.compression));
            System.out.println("  ok=" + p.ok + " fromThumb=" + p.fromThumbnail + " err=" + p.error + "  " + ms + " ms");
            System.out.println("  describe: " + DesignCore.describe(p));
            if (p.argb != null) {
                BufferedImage bi = new BufferedImage(p.width, p.height, BufferedImage.TYPE_INT_ARGB);
                bi.setRGB(0, 0, p.width, p.height, p.argb, 0, p.width);
                String out = "/tmp/psd/decoded_" + new File(f).getName().replace('.', '_') + ".png";
                ImageIO.write(bi, "png", new File(out));
                System.out.println("  wrote " + out);
            }
            System.out.println();
        }
    }
}
