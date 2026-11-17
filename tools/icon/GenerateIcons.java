import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import javax.imageio.ImageIO;

/**
 * Generates every app icon from the original tower art (no image tool exists on the devboxes).
 * Usage: java tools/icon/GenerateIcons.java <chesstier-icon.png> <composeApp dir>
 * Writes under <composeApp>/src: androidMain/res (mipmaps, adaptive descriptors, background color),
 * androidMain/ic_launcher-playstore.png (512) and desktopMain/resources/app_icon.png (512).
 * The tower is cut out by flood-filling the cream background from the borders; the dark outline closes the shape.
 */
public class GenerateIcons {
    static final String[] DENSITIES = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
    static final int[] LEGACY = {48, 72, 96, 144, 192};
    static final int[] ADAPTIVE = {108, 162, 216, 324, 432};

    public static void main(String[] args) throws Exception {
        BufferedImage src = ImageIO.read(new File(args[0]));
        File main = new File(args[1], "src");
        int bg = src.getRGB(2, 2) | 0xFF000000;
        BufferedImage tower = cutTower(src);
        BufferedImage mono = monochrome(tower);

        File res = new File(main, "androidMain/res");
        for (int i = 0; i < DENSITIES.length; i++) {
            File dir = new File(res, "mipmap-" + DENSITIES[i]);
            dir.mkdirs();
            int a = ADAPTIVE[i];
            write(adaptive(tower, a), new File(dir, "ic_launcher_foreground.png"));
            write(adaptive(mono, a), new File(dir, "ic_launcher_monochrome.png"));
            int l = LEGACY[i];
            write(legacy(tower, bg, l, new RoundRectangle2D.Float(0, 0, l, l, l * 0.22f, l * 0.22f)), new File(dir, "ic_launcher.png"));
            write(legacy(tower, bg, l, new Ellipse2D.Float(0, 0, l, l)), new File(dir, "ic_launcher_round.png"));
        }
        write(legacy(tower, bg, 512, new RoundRectangle2D.Float(0, 0, 512, 512, 0, 0)), new File(main, "androidMain/ic_launcher-playstore.png"));
        write(legacy(tower, bg, 512, new RoundRectangle2D.Float(0, 0, 512, 512, 112, 112)), new File(main, "desktopMain/resources/app_icon.png"));

        String adaptiveXml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<adaptive-icon xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
            + "    <background android:drawable=\"@color/ic_launcher_background\" />\n"
            + "    <foreground android:drawable=\"@mipmap/ic_launcher_foreground\" />\n"
            + "    <monochrome android:drawable=\"@mipmap/ic_launcher_monochrome\" />\n"
            + "</adaptive-icon>\n";
        File any = new File(res, "mipmap-anydpi-v26");
        any.mkdirs();
        text(new File(any, "ic_launcher.xml"), adaptiveXml);
        text(new File(any, "ic_launcher_round.xml"), adaptiveXml);
        File values = new File(res, "values");
        values.mkdirs();
        text(new File(values, "ic_launcher_background.xml"), String.format(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <color name=\"ic_launcher_background\">#%06X</color>\n</resources>\n", bg & 0xFFFFFF));
        System.out.println("done, background #" + String.format("%06X", bg & 0xFFFFFF));
    }

    static int luma(int rgb) {
        return (int) (0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255));
    }

    /** Tower on transparent background, cropped to its bounding box. Background = lit pixels reachable from the border. */
    static BufferedImage cutTower(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        boolean[] bgMask = new boolean[w * h];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int x = 0; x < w; x++) { q.add(x); q.add((h - 1) * w + x); }
        for (int y = 0; y < h; y++) { q.add(y * w); q.add(y * w + w - 1); }
        while (!q.isEmpty()) {
            int p = q.poll();
            if (bgMask[p] || luma(src.getRGB(p % w, p / w)) < 110) continue;
            bgMask[p] = true;
            int x = p % w, y = p / w;
            if (x > 0) q.add(p - 1);
            if (x < w - 1) q.add(p + 1);
            if (y > 0) q.add(p - w);
            if (y < h - 1) q.add(p + w);
        }
        int x0 = w, y0 = h, x1 = 0, y1 = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (!bgMask[y * w + x]) {
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
        }
        BufferedImage out = new BufferedImage(x1 - x0 + 1, y1 - y0 + 1, BufferedImage.TYPE_INT_ARGB);
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) if (!bgMask[y * w + x]) out.setRGB(x - x0, y - y0, src.getRGB(x, y) | 0xFF000000);
        return out;
    }

    /** Alpha-only art for themed icons: dark outline opaque, lit interior faint. */
    static BufferedImage monochrome(BufferedImage tower) {
        BufferedImage out = new BufferedImage(tower.getWidth(), tower.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < out.getHeight(); y++) for (int x = 0; x < out.getWidth(); x++) {
            int argb = tower.getRGB(x, y);
            if ((argb >>> 24) == 0) continue;
            int alpha = Math.min(255, (255 - luma(argb)) * 2);
            out.setRGB(x, y, (alpha << 24));
        }
        return out;
    }

    /** Adaptive layer: tower diagonal fits in the 66dp safe circle of the 108dp layer (64dp used). */
    static BufferedImage adaptive(BufferedImage tower, int size) {
        double diag = Math.hypot(tower.getWidth(), tower.getHeight());
        double k = (64.0 / 108.0 * size) / diag;
        return canvas(tower, size, k, null, null);
    }

    /** Legacy icon: background color clipped to a shape, tower 80% of the height. */
    static BufferedImage legacy(BufferedImage tower, int bg, int size, Shape clip) {
        return canvas(tower, size, 0.8 * size / tower.getHeight(), new Color(bg), clip);
    }

    static BufferedImage canvas(BufferedImage tower, int size, double k, Color bg, Shape clip) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        if (clip != null) g.setClip(clip);
        if (bg != null) { g.setColor(bg); g.fillRect(0, 0, size, size); }
        int w = (int) Math.round(tower.getWidth() * k), h = (int) Math.round(tower.getHeight() * k);
        g.drawImage(halve(tower, w, h), (size - w) / 2, (size - h) / 2, null);
        g.dispose();
        return out;
    }

    static BufferedImage halve(BufferedImage in, int w, int h) {
        BufferedImage cur = in;
        while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= h) cur = scale(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        return scale(cur, w, h);
    }

    static BufferedImage scale(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    static void write(BufferedImage img, File f) throws Exception {
        f.getParentFile().mkdirs();
        ImageIO.write(img, "png", f);
    }

    static void text(File f, String s) throws Exception {
        java.nio.file.Files.writeString(f.toPath(), s);
    }
}
