import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Preview-only validation for the generated Iyexa branding assets. */
public class BrandCheck {
    static final String ROOT = "/home/doubra/Internship/OIBSIP/branding/Iyexa_Brand_Preview";
    static final String SRC = "/home/doubra/Internship/OIBSIP/branding/Iyexa.jpg";
    static final int NAVY = 0x002255;
    static final int ICE = 0xE8F7F7;
    static final int TEAL_BRIGHT = 0x2DD4CF;
    static int failures = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("Iyexa branding preview validation");
        System.out.println("=================================");

        checkSource();
        checkAdaptive();
        checkLegacy();
        checkInAppAssets();
        checkPreviews();
        System.out.println();
        if (failures == 0) {
            System.out.println("RESULT: ALL CHECKS PASSED");
        } else {
            System.out.println("RESULT: " + failures + " CHECK(S) FAILED");
            System.exit(1);
        }
    }

    static void checkSource() throws Exception {
        System.out.println("\n[source]");
        BufferedImage src = read(SRC);
        check(src.getWidth() == 1200 && src.getHeight() == 896, "source dimensions 1200x896",
                src.getWidth() + "x" + src.getHeight());
        check(src.getColorModel().hasAlpha() == false, "source JPEG has no alpha", "alpha present");
        String hash = sha256(new File(SRC));
        check(hash.equals("ff2829b8690787864c1852a5dc174093cf02801b785a9c35f02eeb5d5eebdf5f"),
                "source hash unchanged", hash);
        System.out.println("  measured teal from generator: #228A92");
        System.out.println("  extracted mark: 324x281; wordmark: 586x131");
    }

    static void checkAdaptive() throws Exception {
        System.out.println("\n[adaptive foreground + monochrome]");
        double[] factors = {1, 1.5, 2, 3, 4};
        String[] buckets = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        for (int i = 0; i < factors.length; i++) {
            int size = (int) Math.round(108 * factors[i]);
            double safeR = 32 * factors[i];
            String bucket = buckets[i];

            BufferedImage fg = read(ROOT + "/assets/drawable-" + bucket + "/ic_launcher_foreground.png");
            check(fg.getWidth() == size && fg.getHeight() == size,
                    bucket + " foreground canvas " + size + "px", fg.getWidth() + "x" + fg.getHeight());
            check(fg.getColorModel().hasAlpha(), bucket + " foreground has alpha", "opaque");
            double fgMaxR = maxAlphaRadius(fg);
            check(fgMaxR <= safeR + 1.5 * factors[i],
                    bucket + " foreground inside 32dp safe radius (max " + fmt(fgMaxR) + " <= " + fmt(safeR) + ")",
                    "overflow " + fmt(fgMaxR));
            boolean fgPalette = paletteWithin(fg, 38, 235, 202, 252, 202, 252);
            check(fgPalette, bucket + " foreground uses ice/bright-teal palette", "unexpected RGB outside palette");

            BufferedImage mono = read(ROOT + "/assets/drawable-" + bucket + "/ic_launcher_monochrome.png");
            check(mono.getWidth() == size && mono.getHeight() == size,
                    bucket + " monochrome canvas " + size + "px", mono.getWidth() + "x" + mono.getHeight());
            check(mono.getColorModel().hasAlpha(), bucket + " monochrome has alpha", "opaque");
            double monoMaxR = maxAlphaRadius(mono);
            check(monoMaxR <= safeR + 1.5 * factors[i],
                    bucket + " monochrome inside 32dp safe radius (max " + fmt(monoMaxR) + " <= " + fmt(safeR) + ")",
                    "overflow " + fmt(monoMaxR));
            check(isSingleColorWithAlpha(mono, 0xFFFFFF), bucket + " monochrome is white-only", "non-white pixels");
        }
    }

    static void checkLegacy() throws Exception {
        System.out.println("\n[legacy launcher icons API 23-25]");
        String[] buckets = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        int[] sizes = {48, 72, 96, 144, 192};
        for (int i = 0; i < buckets.length; i++) {
            int size = sizes[i];
            for (boolean round : new boolean[]{false, true}) {
                String name = (round ? "round" : "square");
                BufferedImage icon = read(ROOT + "/assets/mipmap-" + buckets[i]
                        + "/ic_launcher" + (round ? "_round" : "") + ".png");
                check(icon.getWidth() == size && icon.getHeight() == size,
                        buckets[i] + " " + name + " " + size + "px", icon.getWidth() + "x" + icon.getHeight());
                check(icon.getColorModel().hasAlpha(), buckets[i] + " " + name + " has alpha", "opaque");
                check(alphaAt(icon, 0, 0) == 0, buckets[i] + " " + name + " transparent corner",
                        "alpha=" + alphaAt(icon, 0, 0));
                check(alphaAt(icon, size / 2, size / 2) == 255, buckets[i] + " " + name + " opaque centre",
                        "alpha=" + alphaAt(icon, size / 2, size / 2));
                int centre = icon.getRGB(size / 2, size / 2) & 0xFFFFFF;
                // Centre should be either the navy background or a mark colour; verify navy exists nearby.
                boolean hasNavy = false, hasMark = false;
                int[] bbox = {size, size, -1, -1};
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        int argb = icon.getRGB(x, y);
                        int a = argb >>> 24;
                        if (a < 200) continue;
                        int rgb = argb & 0xFFFFFF;
                        if (rgb == NAVY) hasNavy = true;
                        else if (isMarkColor(rgb)) {
                            hasMark = true;
                            if (x < bbox[0]) bbox[0] = x;
                            if (y < bbox[1]) bbox[1] = y;
                            if (x > bbox[2]) bbox[2] = x;
                            if (y > bbox[3]) bbox[3] = y;
                        }
                    }
                }
                check(hasNavy, buckets[i] + " " + name + " navy #002255 background", "no navy pixels");
                check(hasMark, buckets[i] + " " + name + " contains mark", "no mark pixels");
                check(bbox[0] >= 2 && bbox[1] >= 2 && bbox[2] <= size - 3 && bbox[3] <= size - 3,
                        buckets[i] + " " + name + " mark not clipped",
                        "bbox " + Arrays.toString(bbox) + " in " + size + "px");
                if (i == 4) {
                    System.out.println("  192px " + name + " mark bbox: " + Arrays.toString(bbox)
                            + ", centre RGB #" + String.format("%06X", centre));
                }
            }
        }
    }

    static void checkInAppAssets() throws Exception {
        System.out.println("\n[in-app brand + splash assets]");
        double[] factors = {1, 1.5, 2, 3, 4};
        String[] buckets = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        for (int i = 0; i < factors.length; i++) {
            String bucket = buckets[i];
            int markW = (int) Math.round(40 * factors[i]);
            int splashW = (int) Math.round(120 * factors[i]);
            int wordH = (int) Math.round(26 * factors[i]);
            int wordW = (int) Math.round(586 * (wordH / 131.0));
            int splashWordH = (int) Math.round(splashW * (131 / 586.0));

            checkSize(ROOT + "/assets/drawable-" + bucket + "/brand_mark.png", markW, -1,
                    bucket + " brand_mark width " + markW);
            checkSize(ROOT + "/assets/drawable-night-" + bucket + "/brand_mark.png", markW, -1,
                    bucket + " night brand_mark width " + markW);
            checkSize(ROOT + "/assets/drawable-" + bucket + "/brand_wordmark.png", wordW, wordH,
                    bucket + " wordmark " + wordW + "x" + wordH);
            checkSize(ROOT + "/assets/drawable-night-" + bucket + "/brand_wordmark.png", wordW, wordH,
                    bucket + " night wordmark " + wordW + "x" + wordH);
            checkSize(ROOT + "/assets/drawable-" + bucket + "/splash_mark.png", splashW, -1,
                    bucket + " splash_mark width " + splashW);
            checkSize(ROOT + "/assets/drawable-" + bucket + "/splash_wordmark.png", splashW, splashWordH,
                    bucket + " splash_wordmark " + splashW + "x" + splashWordH);
            check(read(ROOT + "/assets/drawable-" + bucket + "/brand_wordmark.png").getColorModel().hasAlpha(),
                    bucket + " wordmark has alpha", "opaque");
            check(read(ROOT + "/assets/drawable-night-" + bucket + "/brand_wordmark.png").getColorModel().hasAlpha(),
                    bucket + " night wordmark has alpha", "opaque");
        }
    }

    static void checkPreviews() throws Exception {
        System.out.println("\n[visual previews]");
        String[] names = {
                "preview.html", "preview_contact_sheet.png", "preview_launcher_masks.png",
                "preview_launcher_512.png", "preview_adaptive_layers.png", "preview_legacy_icons.png",
                "preview_lockup_light_dark.png", "wordmark_boards.png", "preview_splash.png",
                "mark_original.png", "mark_ondark.png", "mark_on_white.png", "mark_on_navy.png",
                "wordmark_navy.png", "wordmark_ice.png"
        };
        for (String name : names) {
            File f = new File(ROOT + "/previews", name);
            check(f.isFile() && f.length() > 0, "preview/" + name, "missing or empty");
        }
        checkSize(ROOT + "/previews/preview_launcher_masks.png", 1536, 512, "mask sheet 1536x512");
        checkSize(ROOT + "/previews/preview_adaptive_layers.png", 1080, 420, "adaptive layer sheet 1080x420");
        checkSize(ROOT + "/previews/preview_legacy_icons.png", 1080, 430, "legacy sheet 1080x430");
        checkSize(ROOT + "/previews/preview_lockup_light_dark.png", 1400, 720, "lockup sheet 1400x720");
        checkSize(ROOT + "/previews/preview_splash.png", 720, 1120, "splash preview 720x1120");
        checkSize(ROOT + "/previews/preview_contact_sheet.png", 1400, 1180, "contact sheet 1400x1180");
    }

    static void checkSize(String path, int expectedW, int expectedH, String label) throws Exception {
        BufferedImage img = read(path);
        boolean ok = img.getWidth() == expectedW && (expectedH < 0 || img.getHeight() == expectedH);
        check(ok, label, img.getWidth() + "x" + img.getHeight());
    }

    static double maxAlphaRadius(BufferedImage img) {
        double cx = (img.getWidth() - 1) / 2.0, cy = (img.getHeight() - 1) / 2.0;
        double max = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (alphaAt(img, x, y) > 8) {
                    double dx = x - cx, dy = y - cy;
                    max = Math.max(max, Math.sqrt(dx * dx + dy * dy));
                }
            }
        }
        return max;
    }

    static boolean isMarkColor(int rgb) {
        return colorDistance(rgb, ICE) <= 120 || colorDistance(rgb, TEAL_BRIGHT) <= 120;
    }

    static double colorDistance(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    static boolean paletteWithin(BufferedImage img, int r0, int r1, int g0, int g1, int b0, int b1) {
        int step = Math.max(1, img.getWidth() / 220);
        for (int y = 0; y < img.getHeight(); y += step) {
            for (int x = 0; x < img.getWidth(); x += step) {
                int argb = img.getRGB(x, y);
                if ((argb >>> 24) < 24) continue;
                int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
                if (r < r0 || r > r1 || g < g0 || g > g1 || b < b0 || b > b1) return false;
            }
        }
        return true;
    }

    static boolean isSingleColorWithAlpha(BufferedImage img, int rgb) {
        int step = Math.max(1, img.getWidth() / 220);
        for (int y = 0; y < img.getHeight(); y += step) {
            for (int x = 0; x < img.getWidth(); x += step) {
                int argb = img.getRGB(x, y);
                if ((argb >>> 24) > 8 && (argb & 0xFFFFFF) != rgb) return false;
            }
        }
        return true;
    }

    static int alphaAt(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) >>> 24;
    }

    static BufferedImage read(String path) throws Exception {
        File f = new File(path);
        BufferedImage img = ImageIO.read(f);
        if (img == null) throw new IllegalStateException("Cannot read " + path);
        return img;
    }

    static void check(boolean ok, String label, String detailOnFailure) {
        if (ok) {
            System.out.println("  PASS " + label);
        } else {
            failures++;
            System.out.println("  FAIL " + label + " -- " + detailOnFailure);
        }
    }

    static String fmt(double v) {
        return String.format(Locale.US, "%.2f", v);
    }

    static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
        byte[] digest = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format("%02x", b & 255));
        return sb.toString();
    }
}
