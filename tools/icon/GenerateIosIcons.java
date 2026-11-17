import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/**
 * Generates the iOS AppIcon set from the original tower art (tools/icon/chesstier-icon-master.png), framed like the
 * Android legacy/Play Store icon: tower cut out of its cream background, centred at 80% of the height on the background color.
 * Usage: java tools/icon/GenerateIosIcons.java tools/icon/chesstier-icon-master.png <iosApp dir>
 * Writes <iosApp>/iosApp/Assets.xcassets/AppIcon.appiconset (PNGs without alpha, as Apple requires, plus Contents.json).
 */
public class GenerateIosIcons {
    // idiom, size in points, scale
    static final Object[][] ICONS = {
        {"iphone", "20", 2}, {"iphone", "20", 3}, {"iphone", "29", 2}, {"iphone", "29", 3},
        {"iphone", "40", 2}, {"iphone", "40", 3}, {"iphone", "60", 2}, {"iphone", "60", 3},
        {"ipad", "20", 1}, {"ipad", "20", 2}, {"ipad", "29", 1}, {"ipad", "29", 2},
        {"ipad", "40", 1}, {"ipad", "40", 2}, {"ipad", "76", 1}, {"ipad", "76", 2},
        {"ipad", "83.5", 2}, {"ios-marketing", "1024", 1},
    };

    public static void main(String[] args) throws Exception {
        BufferedImage master = ImageIO.read(new File(args[0]));
        BufferedImage src = fullBleed(master, 1024);
        File assets = new File(args[1], "iosApp/Assets.xcassets");
        File set = new File(assets, "AppIcon.appiconset");
        set.mkdirs();
        String info = "{\n  \"info\" : {\n    \"author\" : \"xcode\",\n    \"version\" : 1\n  }\n}\n";
        Files.writeString(new File(assets, "Contents.json").toPath(), info);

        StringBuilder json = new StringBuilder("{\n  \"images\" : [\n");
        for (int i = 0; i < ICONS.length; i++) {
            String idiom = (String) ICONS[i][0], pt = (String) ICONS[i][1];
            int scale = (Integer) ICONS[i][2];
            int px = (int) Math.round(Double.parseDouble(pt) * scale);
            String name = "icon-" + px + ".png";
            ImageIO.write(opaque(src, px), "png", new File(set, name));
            json.append("    {\n      \"filename\" : \"").append(name).append("\",\n")
                .append("      \"idiom\" : \"").append(idiom).append("\",\n")
                .append("      \"scale\" : \"").append(scale).append("x\",\n")
                .append("      \"size\" : \"").append(pt).append("x").append(pt).append("\"\n    }")
                .append(i < ICONS.length - 1 ? ",\n" : "\n");
        }
        json.append("  ],\n  \"info\" : {\n    \"author\" : \"xcode\",\n    \"version\" : 1\n  }\n}\n");
        Files.writeString(new File(set, "Contents.json").toPath(), json.toString());
        System.out.println("wrote " + ICONS.length + " entries to " + set);
    }

    static int luma(int rgb) {
        return (int) (0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255));
    }

    /** Square RGB canvas filled with the master's background color, tower (80% of the height) centred; same framing as Android. */
    static BufferedImage fullBleed(BufferedImage master, int size) {
        Color bg = new Color(master.getRGB(2, 2) | 0xFF000000);
        BufferedImage tower = cutTower(master);
        double k = 0.8 * size / tower.getHeight();
        int w = (int) Math.round(tower.getWidth() * k), h = (int) Math.round(tower.getHeight() * k);
        BufferedImage cur = tower;
        while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= h) cur = scaleArgb(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        cur = scaleArgb(cur, w, h);
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(bg);
        g.fillRect(0, 0, size, size);
        g.drawImage(cur, (size - w) / 2, (size - h) / 2, null);
        g.dispose();
        return out;
    }

    static BufferedImage scaleArgb(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** Tower on transparent background, cropped to its bounding box (flood fill of lit pixels from the border), as in GenerateIcons. */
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

    /** RGB (no alpha channel), square, scaled in halving steps for quality. */
    static BufferedImage opaque(BufferedImage in, int size) {
        BufferedImage cur = in;
        while (cur.getWidth() / 2 >= size) cur = scale(cur, cur.getWidth() / 2);
        return scale(cur, size);
    }

    static BufferedImage scale(BufferedImage in, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(in, 0, 0, size, size, null);
        g.dispose();
        return out;
    }
}
