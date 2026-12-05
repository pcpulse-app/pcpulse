import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

public class StickerTest {
    public static void main(String[] a) throws Exception {
        File in = new File(a[0]);
        BufferedImage src = ImageIO.read(in);
        int w = src.getWidth(), h = src.getHeight();
        int[] px = src.getRGB(0, 0, w, h, null, 0, w);

        int[] fit = StickerCore.square(px, w, h, 512, StickerCore.MODE_FIT, 12);
        write(fit, 512, a[1] + "/sticker_fit.png");

        int[] fill = StickerCore.square(px, w, h, 512, StickerCore.MODE_FILL, 12);
        write(fill, 512, a[1] + "/sticker_fill.png");

        int[] bordered = StickerCore.withBorder(fit, 512, 14, 0xffffff);
        write(bordered, 512, a[1] + "/sticker_border.png");

        int[] borderedFill = StickerCore.withBorder(fill, 512, 14, 0xffffff);
        write(borderedFill, 512, a[1] + "/sticker_border_fill.png");
        System.out.println("source " + w + "x" + h + " -> stickers written");
    }

    static void write(int[] px, int size, String path) throws Exception {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, size, size, px, 0, size);
        ImageIO.write(img, "png", new File(path));
    }
}
