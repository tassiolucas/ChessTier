import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * One-off build script (no image tool exists on the devboxes): downscale the Sarah poses and re-encode them as PNG.
 * Usage: java tools/portraits/OptimizePortraits.java <srcDir> <dstDir> [maxSide=640] [colorStep=1]
 * colorStep > 1 posterizes each channel (value rounded to a multiple of colorStep) so PNG deflate gets smaller.
 * Bust mode: java tools/portraits/OptimizePortraits.java bust <profile.png> <dst.png> [keep=0.64]
 * keeps the top `keep` fraction of the profile pose (shoulders up) and writes it as PNG (sarah_bust.png in the app).
 * Output names: sarah_<pose>.png with pose in idle, thinking, profile, full-body, primary (dash becomes underscore).
 */
public class OptimizePortraits {
    public static void main(String[] args) throws Exception {
        if (args[0].equals("bust")) {
            BufferedImage in = ImageIO.read(new File(args[1]));
            double keep = args.length > 3 ? Double.parseDouble(args[3]) : 0.64;
            BufferedImage out = in.getSubimage(0, 0, in.getWidth(), (int) Math.round(in.getHeight() * keep));
            ImageIO.write(out, "png", new File(args[2]));
            System.out.println(args[2] + " " + out.getWidth() + "x" + out.getHeight());
            return;
        }
        File src = new File(args[0]), dst = new File(args[1]);
        int maxSide = args.length > 2 ? Integer.parseInt(args[2]) : 640;
        int step = args.length > 3 ? Integer.parseInt(args[3]) : 1;
        dst.mkdirs();
        for (String pose : new String[] {"idle", "thinking", "profile", "full-body", "primary"}) {
            BufferedImage in = ImageIO.read(new File(src, pose + ".png"));
            double k = Math.min(1.0, (double) maxSide / Math.max(in.getWidth(), in.getHeight()));
            int w = (int) Math.round(in.getWidth() * k), h = (int) Math.round(in.getHeight() * k);
            BufferedImage cur = in;
            // halve repeatedly (area-ish quality) then finish with one bicubic pass
            while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= h) cur = scale(cur, cur.getWidth() / 2, cur.getHeight() / 2);
            BufferedImage out = scale(cur, w, h);
            if (step > 1) posterize(out, step);
            File f = new File(dst, "sarah_" + pose.replace('-', '_') + ".png");
            ImageIO.write(out, "png", f);
            System.out.println(f.getName() + " " + w + "x" + h + " " + f.length() / 1024 + " KB");
        }
    }

    static BufferedImage scale(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        var g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(in, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    static void posterize(BufferedImage img, int step) {
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int p = img.getRGB(x, y);
            int a = p >>> 24, r = q((p >> 16) & 255, step), g = q((p >> 8) & 255, step), b = q(p & 255, step);
            img.setRGB(x, y, a << 24 | r << 16 | g << 8 | b);
        }
    }

    static int q(int v, int step) { return Math.min(255, Math.round(v / (float) step) * step); }
}
