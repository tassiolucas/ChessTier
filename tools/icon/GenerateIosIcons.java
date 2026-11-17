import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/**
 * Generates the iOS AppIcon set from the square full-bleed app art (the 512px Play Store icon is the largest in the repo).
 * Usage: java tools/icon/GenerateIosIcons.java <square-art.png> <iosApp dir>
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
        BufferedImage src = ImageIO.read(new File(args[0]));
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
