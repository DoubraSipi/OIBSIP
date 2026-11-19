import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;

/**
 * Extracts the Iyexa mark and wordmark from branding/Iyexa.jpg and writes
 * launcher, splash and in-app brand assets. The JPEG is only ever read.
 */
public class BrandGen {

    static final String SRC = "/home/doubra/Internship/OIBSIP/branding/Iyexa.jpg";
    // PREVIEW-ONLY: all output stays inside branding/. No app resources are touched.
    static final String ROOT = "/home/doubra/Internship/OIBSIP/branding/Iyexa_Brand_Preview";
    static final String RES = ROOT + "/assets";
    static final String PREVIEW = ROOT + "/previews";

    static final int MX0 = 437, MY0 = 214, MX1 = 760, MY1 = 494; // mark bbox inclusive
    static final int WX0 = 308, WY0 = 564, WX1 = 893, WY1 = 694; // wordmark bbox inclusive

    static final int NAVY = 0x002255;
    static final int ICE = 0xE8F7F7;
    static final int TEAL_BRIGHT = 0x2DD4CF;
    static final int LIGHT_BG = 0xF4F7F6;
    static final int DARK_BG = 0x0B1220;

    static int TEAL = 0x11939E; // refined from measured mean

    enum Variant { ORIGINAL, ONDARK, TEAL_ONLY, WHITE }

    static class Mark {
        int w, h;
        double[] alpha;
        int[] cls; // 1 navy, 2 teal
        double maxRadiusNorm;
        double coverage;
        BufferedImage[] variants = new BufferedImage[Variant.values().length];
    }

    public static void main(String[] args) throws Exception {
        BufferedImage src = ImageIO.read(new File(SRC));
        Mark mark = extractMark(src);
        System.out.printf(Locale.US, "mark: %dx%d, coverage %.1f%%, maxRadiusNorm %.3f%n",
                mark.w, mark.h, mark.coverage * 100, mark.maxRadiusNorm);
        System.out.printf("mean teal: #%06X%n", TEAL);

        BufferedImage wordNavy = extractWordmark(src, NAVY);
        BufferedImage wordIce = extractWordmark(src, ICE);
        System.out.printf(Locale.US, "wordmark: %dx%d (aspect %.3f)%n",
                wordNavy.getWidth(), wordNavy.getHeight(),
                (double) wordNavy.getWidth() / wordNavy.getHeight());

        System.out.println("contrast checks (WCAG):");
        System.out.printf(Locale.US, "  navy wordmark on light bg : %.2f:1%n",
                contrast(NAVY, LIGHT_BG));
        System.out.printf(Locale.US, "  ice wordmark on dark bg   : %.2f:1%n",
                contrast(ICE, DARK_BG));
        System.out.printf(Locale.US, "  source teal on navy       : %.2f:1%n",
                contrast(TEAL, NAVY));
        System.out.printf(Locale.US, "  bright teal on navy       : %.2f:1%n",
                contrast(TEAL_BRIGHT, NAVY));
        System.out.printf(Locale.US, "  ice on navy               : %.2f:1%n",
                contrast(ICE, NAVY));

        // Preview-only pass: generate all proposed assets and visual previews
        // inside branding/Iyexa_Brand_Preview. Never writes to app/src/main/res.
        writePreviews(mark, wordNavy, wordIce);
        writeAssets(mark, wordNavy, wordIce);
        writeExtraPreviews(mark, wordNavy, wordIce);
        writePreviewHtml();
        System.out.println("preview root: " + ROOT);
    }

    // ---------------------------------------------------------------- extraction

    static double keyAlpha(int r, int g, int b) {
        int mx = Math.max(r, Math.max(g, b));
        int mn = Math.min(r, Math.min(g, b));
        int chroma = mx - mn;
        int darkness = 255 - mx;
        double score = Math.max(chroma - 24.0, (darkness - 14.0) * 0.8);
        return clamp(score / 55.0, 0, 1);
    }

    static int classify(int r, int g, int b) {
        boolean navyLike = b >= g + 12 && b >= r + 30 && (r + g + b) / 3.0 < 130;
        boolean tealLike = g >= r + 25 && b >= r + 25 && Math.abs(g - b) <= 45 && g >= 60;
        if (navyLike && !tealLike) return 1;
        if (tealLike && !navyLike) return 2;
        double dn = dist2(r, g, b, 0, 45, 80);
        double dt = dist2(r, g, b, 17, 150, 160);
        return dn <= dt ? 1 : 2;
    }

    static Mark extractMark(BufferedImage src) {
        int rw = MX1 - MX0 + 1, rh = MY1 - MY0 + 1;
        double[] a = new double[rw * rh];
        int[] c = new int[rw * rh];
        long tealR = 0, tealG = 0, tealB = 0, tealN = 0;
        for (int y = 0; y < rh; y++) {
            for (int x = 0; x < rw; x++) {
                int p = src.getRGB(MX0 + x, MY0 + y);
                int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                double al = keyAlpha(r, g, b);
                int cl = classify(r, g, b);
                a[y * rw + x] = al;
                c[y * rw + x] = cl;
                if (al > 0.95 && cl == 2) {
                    tealR += r; tealG += g; tealB += b; tealN++;
                }
            }
        }
        if (tealN > 0) {
            TEAL = ((int) (tealR / tealN) << 16) | ((int) (tealG / tealN) << 8) | (int) (tealB / tealN);
        }

        // trim to alpha content
        int minX = rw, minY = rh, maxX = -1, maxY = -1;
        for (int y = 0; y < rh; y++) {
            for (int x = 0; x < rw; x++) {
                if (a[y * rw + x] > 0.12) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        int pad = 2;
        minX = Math.max(0, minX - pad); minY = Math.max(0, minY - pad);
        maxX = Math.min(rw - 1, maxX + pad); maxY = Math.min(rh - 1, maxY + pad);

        Mark m = new Mark();
        m.w = maxX - minX + 1;
        m.h = maxY - minY + 1;
        m.alpha = new double[m.w * m.h];
        m.cls = new int[m.w * m.h];
        for (int y = 0; y < m.h; y++) {
            for (int x = 0; x < m.w; x++) {
                m.alpha[y * m.w + x] = a[(minY + y) * rw + (minX + x)];
                m.cls[y * m.w + x] = c[(minY + y) * rw + (minX + x)];
            }
        }
        majorityFilter(m);

        // coverage and max radius from visual centre
        int cx = m.w / 2, cy = m.h / 2;
        double maxR = 0;
        long opaque = 0;
        for (int y = 0; y < m.h; y++) {
            for (int x = 0; x < m.w; x++) {
                if (m.alpha[y * m.w + x] > 0.5) {
                    opaque++;
                    double dx = x - cx, dy = y - cy;
                    maxR = Math.max(maxR, Math.sqrt(dx * dx + dy * dy));
                }
            }
        }
        m.maxRadiusNorm = maxR / m.w;
        m.coverage = (double) opaque / (m.w * m.h);

        java.util.List<Double> radii = new java.util.ArrayList<>();
        for (int y = 0; y < m.h; y++) {
            for (int x = 0; x < m.w; x++) {
                if (m.alpha[y * m.w + x] > 0.5) {
                    double dx = x - cx, dy = y - cy;
                    radii.add(Math.sqrt(dx * dx + dy * dy) / m.w);
                }
            }
        }
        java.util.Collections.sort(radii);
        System.out.printf(Locale.US, "radius percentiles (norm): p50=%.3f p90=%.3f p95=%.3f p99=%.3f max=%.3f%n",
                radii.get(radii.size() / 2),
                radii.get((int) (radii.size() * 0.90)),
                radii.get((int) (radii.size() * 0.95)),
                radii.get((int) (radii.size() * 0.99)),
                radii.get(radii.size() - 1));

        for (Variant v : Variant.values()) {
            m.variants[v.ordinal()] = buildVariant(m, v);
        }
        return m;
    }

    static void majorityFilter(Mark m) {
        int[] out = m.cls.clone();
        for (int y = 1; y < m.h - 1; y++) {
            for (int x = 1; x < m.w - 1; x++) {
                int i = y * m.w + x;
                if (m.alpha[i] < 0.5) continue;
                int navy = 0, teal = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int j = (y + dy) * m.w + (x + dx);
                        if (m.alpha[j] < 0.3) continue;
                        if (m.cls[j] == 1) navy++; else teal++;
                    }
                }
                out[i] = navy > teal ? 1 : 2;
            }
        }
        m.cls = out;
    }

    static BufferedImage buildVariant(Mark m, Variant v) {
        BufferedImage img = new BufferedImage(m.w, m.h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < m.h; y++) {
            for (int x = 0; x < m.w; x++) {
                int i = y * m.w + x;
                double al = m.alpha[i];
                if (al < 0.02) continue;
                int color;
                switch (v) {
                    case ONDARK: color = m.cls[i] == 1 ? ICE : TEAL_BRIGHT; break;
                    case TEAL_ONLY: color = TEAL_BRIGHT; break;
                    case WHITE: color = 0xFFFFFF; break;
                    default: color = m.cls[i] == 1 ? NAVY : TEAL; break;
                }
                int aa = (int) Math.round(al * 255);
                img.setRGB(x, y, (aa << 24) | color);
            }
        }
        return img;
    }

    static BufferedImage extractWordmark(BufferedImage src, int color) {
        int rw = WX1 - WX0 + 1, rh = WY1 - WY0 + 1;
        double[] a = new double[rw * rh];
        int minX = rw, minY = rh, maxX = -1, maxY = -1;
        for (int y = 0; y < rh; y++) {
            for (int x = 0; x < rw; x++) {
                int p = src.getRGB(WX0 + x, WY0 + y);
                int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                double al = keyAlpha(r, g, b);
                a[y * rw + x] = al;
                if (al > 0.15) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }
        int pad = 2;
        minX = Math.max(0, minX - pad); minY = Math.max(0, minY - pad);
        maxX = Math.min(rw - 1, maxX + pad); maxY = Math.min(rh - 1, maxY + pad);
        BufferedImage img = new BufferedImage(maxX - minX + 1, maxY - minY + 1, BufferedImage.TYPE_INT_ARGB);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                int aa = (int) Math.round(a[y * rw + x] * 255);
                if (aa > 0) img.setRGB(x - minX, y - minY, (aa << 24) | color);
            }
        }
        return img;
    }

    // ---------------------------------------------------------------- rendering

    static BufferedImage renderMark(Mark m, Variant v, int canvas, double maxRadiusPx) {
        return renderMark(m, v, canvas, maxRadiusPx, canvas / 2.0, canvas / 2.0);
    }

    static BufferedImage renderMark(Mark m, Variant v, int canvas, double maxRadiusPx, double cx, double cy) {
        BufferedImage out = new BufferedImage(canvas, canvas, BufferedImage.TYPE_INT_ARGB);
        double scale = maxRadiusPx / (m.maxRadiusNorm * m.w);
        int tw = Math.max(1, (int) Math.round(m.w * scale));
        int th = Math.max(1, (int) Math.round(m.h * scale));
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(m.variants[v.ordinal()], (int) Math.round(cx - tw / 2.0),
                (int) Math.round(cy - th / 2.0), tw, th, null);
        g.dispose();
        normalizeVariantColors(out, v);
        return out;
    }

    static BufferedImage renderMarkRect(Mark m, Variant v, int w) {
        int h = Math.max(1, (int) Math.round(w * (m.h / (double) m.w)));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(m.variants[v.ordinal()], 0, 0, w, h, null);
        g.dispose();
        normalizeVariantColors(out, v);
        return out;
    }

    /** Avoid bicubic RGB overshoot around transparent edges. */
    static void normalizeVariantColors(BufferedImage img, Variant v) {
        int c1, c2;
        switch (v) {
            case ONDARK: c1 = ICE; c2 = TEAL_BRIGHT; break;
            case TEAL_ONLY: c1 = TEAL_BRIGHT; c2 = TEAL_BRIGHT; break;
            case WHITE: c1 = 0xFFFFFF; c2 = 0xFFFFFF; break;
            default: c1 = NAVY; c2 = TEAL; break;
        }
        int r0 = Math.min((c1 >> 16) & 255, (c2 >> 16) & 255);
        int r1 = Math.max((c1 >> 16) & 255, (c2 >> 16) & 255);
        int g0 = Math.min((c1 >> 8) & 255, (c2 >> 8) & 255);
        int g1 = Math.max((c1 >> 8) & 255, (c2 >> 8) & 255);
        int b0 = Math.min(c1 & 255, c2 & 255);
        int b1 = Math.max(c1 & 255, c2 & 255);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                if (a == 0) continue;
                int r = (int) clamp((argb >> 16) & 255, r0, r1);
                int g = (int) clamp((argb >> 8) & 255, g0, g1);
                int b = (int) clamp(argb & 255, b0, b1);
                img.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
    }

    static void normalizeSingleColor(BufferedImage img, int color) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int a = img.getRGB(x, y) >>> 24;
                if (a != 0) img.setRGB(x, y, (a << 24) | color);
            }
        }
    }

    static BufferedImage resize(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    static BufferedImage legacyIcon(Mark m, int size, boolean round) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(new Color(NAVY));
        if (round) {
            g.fillOval(0, 0, size, size);
        } else {
            double r = size * 0.22;
            g.fill(new RoundRectangle2D.Double(0, 0, size, size, r, r));
        }
        g.dispose();
        BufferedImage mark = renderMark(m, Variant.ONDARK, size, size * 0.335);
        Graphics2D g2 = out.createGraphics();
        g2.drawImage(mark, 0, 0, null);
        g2.dispose();
        return out;
    }

    // ---------------------------------------------------------------- previews

    static void writePreviews(Mark mark, BufferedImage wordNavy, BufferedImage wordIce) throws Exception {
        File dir = new File(PREVIEW);
        dir.mkdirs();

        // Three mask previews at 512 px (adaptive visible area = 72/108 of canvas).
        int s = 512;
        BufferedImage preview = new BufferedImage(s * 3, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = preview.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xE9EEF2));
        g.fillRect(0, 0, s * 3, s);
        double inset = s * (18.0 / 108.0);
        double maskSize = s * (72.0 / 108.0);
        Shape[] masks = {
                new Ellipse2D.Double(inset, inset, maskSize, maskSize),
                new RoundRectangle2D.Double(inset, inset, maskSize, maskSize, maskSize * 0.32, maskSize * 0.32),
                new RoundRectangle2D.Double(inset, inset, maskSize, maskSize, maskSize * 0.18, maskSize * 0.18)
        };
        for (int i = 0; i < 3; i++) {
            Graphics2D pg = (Graphics2D) g.create();
            pg.translate(i * s, 0);
            pg.setColor(new Color(NAVY));
            pg.fill(masks[i]);
            pg.setClip(masks[i]);
            pg.drawImage(renderMark(mark, Variant.ONDARK, s, s * (32.0 / 108.0), s / 2.0, s / 2.0), 0, 0, null);
            pg.dispose();
        }
        g.dispose();
        save(preview, new File(dir, "preview_launcher_masks.png"));

        // Single adaptive icon at 512 representing the 108 dp canvas.
        BufferedImage single = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = single.createGraphics();
        sg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        sg.setColor(new Color(0xE9EEF2));
        sg.fillRect(0, 0, 512, 512);
        sg.setColor(new Color(NAVY));
        sg.fill(new RoundRectangle2D.Double(inset, inset, maskSize, maskSize, maskSize * 0.25, maskSize * 0.25));
        sg.setClip(new RoundRectangle2D.Double(inset, inset, maskSize, maskSize, maskSize * 0.25, maskSize * 0.25));
        sg.drawImage(renderMark(mark, Variant.ONDARK, 512, 512 * (32.0 / 108.0)), 0, 0, null);
        sg.dispose();
        save(single, new File(dir, "preview_launcher_512.png"));

        // Wordmark / lockup preview on light and dark boards.
        int w = 1400, h = 720;
        BufferedImage wm = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D wg = wm.createGraphics();
        wg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        wg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        wg.setColor(new Color(LIGHT_BG));
        wg.fillRect(0, 0, w, h / 2);
        wg.setColor(new Color(DARK_BG));
        wg.fillRect(0, h / 2, w, h / 2);

        // light lockup
        int markSize = 300;
        BufferedImage lightMark = renderMark(mark, Variant.ORIGINAL, markSize, markSize * 0.48);
        int wh = 130;
        int ww = (int) Math.round(wordNavy.getWidth() * (wh / (double) wordNavy.getHeight()));
        int totalW = markSize + 40 + ww;
        int x0 = (w - totalW) / 2;
        wg.drawImage(lightMark, x0, h / 4 - markSize / 2, null);
        wg.drawImage(resize(wordNavy, ww, wh), x0 + markSize + 40, h / 4 - wh / 2, null);

        // dark lockup
        BufferedImage darkMark = renderMark(mark, Variant.ONDARK, markSize, markSize * 0.48);
        int wh2 = 130;
        int ww2 = (int) Math.round(wordIce.getWidth() * (wh2 / (double) wordIce.getHeight()));
        int totalW2 = markSize + 40 + ww2;
        int x2 = (w - totalW2) / 2;
        wg.drawImage(darkMark, x2, 3 * h / 4 - markSize / 2, null);
        wg.drawImage(resize(wordIce, ww2, wh2), x2 + markSize + 40, 3 * h / 4 - wh2 / 2, null);
        wg.dispose();
        save(wm, new File(dir, "preview_lockup_light_dark.png"));

        // Save raw transparent assets for inspection.
        save(mark.variants[Variant.ORIGINAL.ordinal()], new File(dir, "mark_original.png"));
        save(mark.variants[Variant.ONDARK.ordinal()], new File(dir, "mark_ondark.png"));
        save(wordNavy, new File(dir, "wordmark_navy.png"));
        save(wordIce, new File(dir, "wordmark_ice.png"));

        // Opaque wordmark boards for reliable inspection.
        BufferedImage wb = new BufferedImage(1400, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D wbg = wb.createGraphics();
        wbg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        wbg.setColor(new Color(LIGHT_BG));
        wbg.fillRect(0, 0, 1400, 210);
        wbg.setColor(new Color(DARK_BG));
        wbg.fillRect(0, 210, 1400, 210);
        int bh = 120;
        int bw = (int) Math.round(wordNavy.getWidth() * (bh / (double) wordNavy.getHeight()));
        wbg.drawImage(resize(wordNavy, bw, bh), (1400 - bw) / 2, 105 - bh / 2, null);
        wbg.drawImage(resize(wordIce, bw, bh), (1400 - bw) / 2, 315 - bh / 2, null);
        wbg.dispose();
        save(wb, new File(dir, "wordmark_boards.png"));

        // Opaque boards for reliable inspection.
        for (int k = 0; k < 2; k++) {
            BufferedImage board = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
            Graphics2D bg = board.createGraphics();
            bg.setColor(new Color(k == 0 ? 0xFFFFFF : NAVY));
            bg.fillRect(0, 0, 512, 512);
            bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            bg.drawImage(renderMark(mark, k == 0 ? Variant.ORIGINAL : Variant.ONDARK, 512, 512 * 0.45), 0, 0, null);
            bg.dispose();
            save(board, new File(dir, k == 0 ? "mark_on_white.png" : "mark_on_navy.png"));
        }

        // Class map for structure review.
        System.out.println("class map (N=navy, T=teal, .=transparent):");
        int cols = 64;
        for (int y = 0; y < mark.h; y += Math.max(1, mark.h / 30)) {
            StringBuilder sb = new StringBuilder();
            for (int x = 0; x < mark.w; x += Math.max(1, mark.w / cols)) {
                int i = y * mark.w + x;
                if (mark.alpha[i] < 0.35) sb.append('.');
                else sb.append(mark.cls[i] == 1 ? 'N' : 'T');
            }
            System.out.println(sb);
        }
        System.out.println("previews written to " + dir.getAbsolutePath());
    }

    // ---------------------------------------------------------------- assets

    static void writeAssets(Mark mark, BufferedImage wordNavy, BufferedImage wordIce) throws Exception {
        double[] factors = {1, 1.5, 2, 3, 4}; // mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi
        String[] buckets = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};

        // Adaptive foreground + monochrome: 108 dp canvas, content within the safe circle.
        for (int i = 0; i < factors.length; i++) {
            int size = (int) Math.round(108 * factors[i]);
            double safeRadius = 32.0 * factors[i];
            BufferedImage fg = renderMark(mark, Variant.ONDARK, size, safeRadius);
            save(fg, new File(RES, "drawable-" + buckets[i] + "/ic_launcher_foreground.png"));
            BufferedImage mono = renderMark(mark, Variant.WHITE, size, safeRadius);
            save(mono, new File(RES, "drawable-" + buckets[i] + "/ic_launcher_monochrome.png"));
        }

        // Legacy launcher icons (API 23-25).
        int[] legacySizes = {48, 72, 96, 144, 192};
        for (int i = 0; i < legacySizes.length; i++) {
            save(legacyIcon(mark, legacySizes[i], false),
                    new File(RES, "mipmap-" + buckets[i] + "/ic_launcher.png"));
            save(legacyIcon(mark, legacySizes[i], true),
                    new File(RES, "mipmap-" + buckets[i] + "/ic_launcher_round.png"));
        }

        // In-app mark: 40 dp wide, natural aspect.
        for (int i = 0; i < factors.length; i++) {
            int w = (int) Math.round(40 * factors[i]);
            save(renderMarkRect(mark, Variant.ORIGINAL, w),
                    new File(RES, "drawable-" + buckets[i] + "/brand_mark.png"));
            save(renderMarkRect(mark, Variant.ONDARK, w),
                    new File(RES, "drawable-night-" + buckets[i] + "/brand_mark.png"));
        }

        // Wordmark: 26 dp high.
        for (int i = 0; i < factors.length; i++) {
            int h = (int) Math.round(26 * factors[i]);
            int w = (int) Math.round(wordNavy.getWidth() * (h / (double) wordNavy.getHeight()));
            BufferedImage lightWord = resize(wordNavy, w, h);
            normalizeSingleColor(lightWord, NAVY);
            save(lightWord, new File(RES, "drawable-" + buckets[i] + "/brand_wordmark.png"));
            BufferedImage darkWord = resize(wordIce, w, h);
            normalizeSingleColor(darkWord, ICE);
            save(darkWord, new File(RES, "drawable-night-" + buckets[i] + "/brand_wordmark.png"));
        }

        // Splash mark: 120 dp wide, natural aspect.
        for (int i = 0; i < factors.length; i++) {
            int w = (int) Math.round(120 * factors[i]);
            save(renderMarkRect(mark, Variant.ONDARK, w),
                    new File(RES, "drawable-" + buckets[i] + "/splash_mark.png"));
            int wh = (int) Math.round(w * (wordIce.getHeight() / (double) wordIce.getWidth()));
            BufferedImage splashWord = resize(wordIce, w, wh);
            normalizeSingleColor(splashWord, ICE);
            save(splashWord,
                    new File(RES, "drawable-" + buckets[i] + "/splash_wordmark.png"));
        }

        System.out.println("assets written to " + RES);
    }

    // ---------------------------------------------------------------- helpers

    static void save(BufferedImage img, File f) throws IOException {
        File parent = f.getParentFile();
        if (parent != null) parent.mkdirs();
        ImageIO.write(img, "png", f);
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static double dist2(int r1, int g1, int b1, int r2, int g2, int b2) {
        int dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
        return dr * dr + dg * dg + db * db;
    }

    static double contrast(int fg, int bg) {
        double l1 = relLum(fg), l2 = relLum(bg);
        double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    static double relLum(int c) {
        return 0.2126 * lin((c >> 16) & 255) + 0.7152 * lin((c >> 8) & 255) + 0.0722 * lin(c & 255);
    }

    static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    // ---------------------------------------------------------- extra previews

    static void writeExtraPreviews(Mark m, BufferedImage wordNavy,
            BufferedImage wordIce) throws Exception {
        File dir = new File(PREVIEW);
        dir.mkdirs();
        Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, 22);
        Font smallFont = new Font(Font.SANS_SERIF, Font.PLAIN, 16);

        // --- Legacy square / round contact sheet -----------------------------
        BufferedImage legacy = new BufferedImage(1080, 430, BufferedImage.TYPE_INT_RGB);
        Graphics2D lg = legacy.createGraphics();
        lg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        lg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        lg.setColor(new Color(0xE9EEF2));
        lg.fillRect(0, 0, legacy.getWidth(), legacy.getHeight());
        lg.setFont(titleFont);
        lg.setColor(new Color(NAVY));
        lg.drawString("Legacy launcher icons (API 23-25) - navy #002255 background", 30, 40);
        BufferedImage sq192 = ImageIO.read(new File(RES + "/mipmap-xxxhdpi/ic_launcher.png"));
        BufferedImage rd192 = ImageIO.read(new File(RES + "/mipmap-xxxhdpi/ic_launcher_round.png"));
        BufferedImage sq96 = ImageIO.read(new File(RES + "/mipmap-xhdpi/ic_launcher.png"));
        BufferedImage rd96 = ImageIO.read(new File(RES + "/mipmap-xhdpi/ic_launcher_round.png"));
        lg.drawImage(sq192, 60, 70, null);
        lg.drawImage(rd192, 330, 70, null);
        lg.drawImage(sq96, 660, 100, null);
        lg.drawImage(rd96, 810, 100, null);
        lg.setFont(smallFont);
        lg.drawString("square 192px (xxxhdpi)", 60, 285);
        lg.drawString("round 192px (xxxhdpi)", 330, 285);
        lg.drawString("square 96px", 660, 215);
        lg.drawString("round 96px", 810, 215);
        lg.dispose();
        save(legacy, new File(dir, "preview_legacy_icons.png"));

        // --- Adaptive foreground + monochrome layers ------------------------
        BufferedImage layers = new BufferedImage(1080, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D ag = layers.createGraphics();
        ag.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        ag.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        ag.setColor(new Color(0xE9EEF2));
        ag.fillRect(0, 0, layers.getWidth(), layers.getHeight());
        ag.setFont(titleFont);
        ag.setColor(new Color(NAVY));
        ag.drawString("Adaptive icon layers (108dp canvas, 72dp safe zone)", 30, 40);
        int[] xs = {40, 380, 720};
        BufferedImage fg = ImageIO.read(new File(RES + "/drawable-xxxhdpi/ic_launcher_foreground.png"));
        BufferedImage mono = ImageIO.read(new File(RES + "/drawable-xxxhdpi/ic_launcher_monochrome.png"));
        BufferedImage masked = ImageIO.read(new File(dir, "preview_launcher_512.png"));
        for (int i = 0; i < 3; i++) {
            ag.setColor(new Color(NAVY));
            ag.fillRoundRect(xs[i], 70, 300, 300, 60, 60);
            if (i == 0) ag.drawImage(fg, xs[i], 70, 300, 300, null);
            if (i == 1) ag.drawImage(mono, xs[i], 70, 300, 300, null);
            if (i == 2) ag.drawImage(masked, xs[i], 70, 300, 300, null);
        }
        ag.setFont(smallFont);
        ag.drawString("Foreground (ice + bright teal)", 40, 400);
        ag.drawString("Monochrome (white)", 380, 400);
        ag.drawString("Masked launcher result", 720, 400);
        ag.dispose();
        save(layers, new File(dir, "preview_adaptive_layers.png"));

        // --- Splash concept --------------------------------------------------
        int sw = 720, sh = 1120;
        BufferedImage splash = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_RGB);
        Graphics2D sg = splash.createGraphics();
        sg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        sg.setColor(new Color(NAVY));
        sg.fillRect(0, 0, sw, sh);
        int markSize = 300;
        sg.drawImage(renderMark(m, Variant.ONDARK, markSize, markSize * 0.48),
                (sw - markSize) / 2, 330, null);
        int wh = 78;
        int ww = (int) Math.round(wordIce.getWidth() * (wh / (double) wordIce.getHeight()));
        sg.drawImage(resize(wordIce, ww, wh), (sw - ww) / 2, 660, null);
        sg.setColor(new Color(ICE));
        sg.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 26));
        String tagline = "Convert. Calculate. Connect.";
        FontMetrics fm = sg.getFontMetrics();
        sg.drawString(tagline, (sw - fm.stringWidth(tagline)) / 2, 790);
        sg.setColor(new Color(TEAL_BRIGHT));
        sg.fillRect((sw - 120) / 2, 840, 120, 6);
        sg.dispose();
        save(splash, new File(dir, "preview_splash.png"));

        // --- Overview contact sheet -----------------------------------------
        BufferedImage sheet = new BufferedImage(1400, 1180, BufferedImage.TYPE_INT_RGB);
        Graphics2D cg = sheet.createGraphics();
        cg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        cg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        cg.setColor(Color.WHITE);
        cg.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        cg.setFont(titleFont);
        cg.setColor(new Color(NAVY));
        cg.drawString("Iyexa - proposed branding preview (not yet integrated)", 30, 44);
        cg.drawImage(ImageIO.read(new File(dir, "preview_launcher_masks.png")),
                40, 70, 640, 214, null);
        cg.drawImage(ImageIO.read(new File(dir, "preview_lockup_light_dark.png")),
                710, 70, 650, 334, null);
        cg.drawImage(legacy, 40, 320, 640, 255, null);
        cg.drawImage(layers, 710, 430, 650, 253, null);
        cg.drawImage(splash, 150, 600, 400, 555, null);
        cg.drawImage(ImageIO.read(new File(dir, "wordmark_boards.png")),
                590, 620, 770, 231, null);
        cg.setFont(smallFont);
        cg.drawString("Launcher masks", 40, 305);
        cg.drawString("Light / dark lockup", 710, 420);
        cg.drawString("Splash concept", 150, 1170);
        cg.drawString("Wordmark on light / dark", 590, 875);
        cg.dispose();
        save(sheet, new File(dir, "preview_contact_sheet.png"));
    }

    static void writePreviewHtml() throws Exception {
        StringBuilder html = new StringBuilder();
        html.append("<!doctype html><html><head><meta charset=\"utf-8\">")
                .append("<title>Iyexa branding preview</title>")
                .append("<style>body{font-family:system-ui,sans-serif;margin:24px;background:#fff;color:#002255}")
                .append("h2{margin-top:36px;border-bottom:2px solid #2DD4CF;padding-bottom:6px}")
                .append("img{max-width:100%;border:1px solid #ccd; margin:10px 0}</style></head><body>")
                .append("<h1>Iyexa - proposed branding preview</h1>")
                .append("<p>Preview only. Original mark from <code>branding/Iyexa.jpg</code>; ")
                .append("no app resources or manifest have been changed.</p>")
                .append("<h2>Overview</h2><img src=\"preview_contact_sheet.png\">")
                .append("<h2>Launcher masks (circle, squircle, rounded square)</h2><img src=\"preview_launcher_masks.png\">")
                .append("<h2>Adaptive layers + masked result</h2><img src=\"preview_adaptive_layers.png\">")
                .append("<h2>Legacy icons (API 23-25)</h2><img src=\"preview_legacy_icons.png\">")
                .append("<h2>Light / dark lockup</h2><img src=\"preview_lockup_light_dark.png\">")
                .append("<h2>Wordmark boards</h2><img src=\"wordmark_boards.png\">")
                .append("<h2>Splash concept</h2><img src=\"preview_splash.png\">")
                .append("<h2>Transparent source assets</h2>")
                .append("<img src=\"mark_original.png\"><img src=\"mark_ondark.png\">")
                .append("<img src=\"wordmark_navy.png\"><img src=\"wordmark_ice.png\">")
                .append("</body></html>");
        try (java.io.PrintWriter out = new java.io.PrintWriter(
                new File(PREVIEW, "preview.html"), "UTF-8")) {
            out.print(html);
        }
    }
}
