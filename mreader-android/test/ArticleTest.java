import com.mdibrahim.mreader.ArticleCore;
import java.nio.file.*;
import java.util.*;

public class ArticleTest {
    public static void main(String[] a) throws Exception {
        for (String f : a) {
            String html = new String(Files.readAllBytes(Paths.get(f)), "UTF-8");
            String title = ArticleCore.extractTitle(html);
            List<String> blocks = ArticleCore.extractBlocks(html);
            String text = ArticleCore.toPlainText(blocks);
            List<String> sent = ArticleCore.sentences(text);
            System.out.println("=== " + f);
            System.out.println("title: " + title);
            System.out.println("blocks: " + blocks.size() + "  chars: " + text.length() + "  sentences: " + sent.size());
            for (int i = 0; i < Math.min(3, blocks.size()); i++) {
                String b = blocks.get(i);
                System.out.println("  [" + i + "] " + (b.length() > 220 ? b.substring(0, 220) + "..." : b));
            }
            if (!blocks.isEmpty()) {
                String last = blocks.get(blocks.size() - 1);
                System.out.println("  [last] " + (last.length() > 160 ? last.substring(0, 160) + "..." : last));
            }
            System.out.println("  longest block: " + longest(blocks) + " chars");
            System.out.println("  url normalize: " + ArticleCore.normalizeUrl("example.com/a/b") + " | " + ArticleCore.hostOf("https://www.bbc.com/news/x"));
            System.out.println();
        }
    }
    static int longest(List<String> b) { int m = 0; for (String s : b) m = Math.max(m, s.length()); return m; }
}
