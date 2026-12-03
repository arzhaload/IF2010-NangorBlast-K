package ui.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Gambar dan alat bantu menggambar untuk bonus GUI.
 *
 * Gambar dari folder assets/ dimuat sekali, lalu versi yang sudah diperkecil
 * disimpan (cache) supaya tiap frame tidak perlu mengubah ukuran gambar lagi.
 * Bila sebuah file tidak ada, get() mengembalikan null dan pemanggil memakai
 * gambar pengganti sederhana, jadi game tetap bisa dimainkan.
 */
public final class Art {
    public static final Color OUTLINE = Theme.c(42, 18, 12);
    public static final Color GOLD = Theme.c(255, 200, 40);
    public static final Color CREAM = Theme.c(255, 240, 215);

    private static final java.awt.font.FontRenderContext FRC = new java.awt.font.FontRenderContext(null, true, true);
    private static final Map<String, BufferedImage> ORIGINAL = new HashMap<>();
    // Bentuk huruf yang sudah dihitung (TextLayout mahal bila dibuat ulang setiap frame)
    private static final Map<String, Object[]> TEXT_CACHE = new java.util.LinkedHashMap<String, Object[]>(256, 0.75f,
            true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object[]> eldest) {
            return size() > 800;
        }
    };
    private static final Map<String, BufferedImage> SCALED = new HashMap<>();

    private Art() {
    }

    /** Gambar asli dari assets/&lt;name&gt;.png, atau null bila tidak ada. */
    public static synchronized BufferedImage get(String name) {
        if (!ORIGINAL.containsKey(name)) {
            ORIGINAL.put(name, load(name));
        }
        return ORIGINAL.get(name);
    }

    /** Gambar yang sudah diubah ukurannya (disimpan supaya tidak dihitung ulang). */
    public static synchronized BufferedImage scaled(String name, int w, int h) {
        String key = name + "@" + w + "x" + h;
        BufferedImage cached = SCALED.get(key);
        if (cached == null && !SCALED.containsKey(key)) {
            BufferedImage src = get(name);
            cached = src == null ? null : resize(src, w, h);
            SCALED.put(key, cached);
        }
        return cached;
    }

    /** Versi lebih gelap, dipakai untuk sisi depan block supaya terlihat bervolume. */
    public static synchronized BufferedImage shaded(String name, int w, int h, float brightness) {
        String key = name + "@" + w + "x" + h + "#" + brightness;
        if (!SCALED.containsKey(key)) {
            BufferedImage base = scaled(name, w, h);
            BufferedImage out = null;
            if (base != null) {
                out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int argb = base.getRGB(x, y);
                        int a = (argb >>> 24) & 0xff;
                        int r = (int) (((argb >> 16) & 0xff) * brightness);
                        int g = (int) (((argb >> 8) & 0xff) * brightness);
                        int b = (int) ((argb & 0xff) * brightness);
                        out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                    }
                }
            }
            SCALED.put(key, out);
        }
        return SCALED.get(key);
    }

    /** Siluet putih sebuah gambar, untuk efek berkedip putih saat terkena serangan. */
    public static synchronized BufferedImage white(String name, int w, int h) {
        String key = name + "@" + w + "x" + h + "#white";
        if (!SCALED.containsKey(key)) {
            BufferedImage base = scaled(name, w, h);
            BufferedImage out = null;
            if (base != null) {
                out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = out.createGraphics();
                g.drawImage(base, 0, 0, null);
                g.setComposite(AlphaComposite.SrcAtop);
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, w, h);
                g.dispose();
            }
            SCALED.put(key, out);
        }
        return SCALED.get(key);
    }

    private static BufferedImage resize(BufferedImage src, int w, int h) {
        // perkecil bertahap (maks. setengah per langkah) supaya gambar HD tetap halus, tidak bergerigi
        while (src.getWidth() / 2 >= w && src.getHeight() / 2 >= h) {
            BufferedImage half = new BufferedImage(src.getWidth() / 2, src.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D hg = half.createGraphics();
            hg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            hg.drawImage(src, 0, 0, half.getWidth(), half.getHeight(), null);
            hg.dispose();
            src = half;
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    // Cari assets/ dari folder tempat program dijalankan (root repo, atau satu tingkat di atasnya)
    private static BufferedImage load(String name) {
        for (String dir : new String[] { "assets/", "../assets/" }) {
            File file = new File(dir + name + ".png");
            if (file.isFile()) {
                try {
                    return ImageIO.read(file);
                } catch (IOException e) {
                    // file rusak: coba lokasi berikutnya
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Alat bantu menggambar
    // ------------------------------------------------------------------

    public static Font font(int size) {
        return new Font(Font.SANS_SERIF, Font.BOLD, size);
    }

    /**
     * Tulisan bergaya game: garis tepi tebal, isi warna/gradasi, dan bayangan.
     * align: -1 rata kiri, 0 tengah, 1 rata kanan terhadap x.
     */
    public static void outlinedText(Graphics2D g, String text, Font font, float x, float y, int align,
            Paint fill, Color outline, float stroke) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (fill instanceof Color) { // warna polos: pakai gambar yang sudah jadi (jauh lebih cepat)
            Color c = (Color) fill;
            float alpha = Math.min(c.getAlpha(), outline.getAlpha()) / 255f;
            if (alpha <= 0) {
                return;
            }
            Object[] cached = textImage(g, text, font, opaque(c), opaque(outline), stroke);
            float width = (Float) cached[1];
            float left = align < 0 ? x : align == 0 ? x - width / 2 : x - width;
            java.awt.Composite old = g.getComposite();
            if (alpha < 1) {
                g.setComposite(AlphaComposite.SrcOver.derive(alpha * compositeAlpha(old)));
            }
            g.drawImage((BufferedImage) cached[0], Math.round(left + (Float) cached[2]),
                    Math.round(y + (Float) cached[3]), null);
            g.setComposite(old);
            return;
        }
        Object[] glyphs = glyphs(g, text, font);
        float width = (Float) glyphs[1];
        float left = align < 0 ? x : align == 0 ? x - width / 2 : x - width;
        Shape shape = AffineTransform.getTranslateInstance(left, y).createTransformedShape((Shape) glyphs[0]);
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.c(0, 0, 0, 110));
        g.fill(AffineTransform.getTranslateInstance(stroke * 0.5, stroke * 0.7).createTransformedShape(shape));
        if (stroke > 0) {
            g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(outline);
            g.draw(shape);
            g.setStroke(new BasicStroke(1f));
        }
        g.setPaint(fill);
        g.fill(shape);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    public static float textWidth(Graphics2D g, String text, Font font) {
        return text.isEmpty() ? 0 : (Float) glyphs(g, text, font)[1];
    }

    private static float compositeAlpha(java.awt.Composite c) {
        return c instanceof AlphaComposite ? ((AlphaComposite) c).getAlpha() : 1f;
    }

    private static Color opaque(Color c) {
        return c.getAlpha() == 255 ? c : new Color(c.getRed(), c.getGreen(), c.getBlue());
    }

    private static final Map<String, Object[]> TEXT_IMAGES = new java.util.LinkedHashMap<String, Object[]>(256, 0.75f,
            true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object[]> eldest) {
            return size() > 600;
        }
    };

    // Gambar tulisan bergaris tepi sekali ke BufferedImage, lalu dipakai ulang tiap frame
    private static synchronized Object[] textImage(Graphics2D g, String text, Font font, Color fill, Color outline,
            float stroke) {
        String key = font.getSize() + "|" + font.getStyle() + "|" + fill.getRGB() + "|" + outline.getRGB() + "|"
                + stroke + "|" + text;
        Object[] cached = TEXT_IMAGES.get(key);
        if (cached == null) {
            Object[] glyph = glyphs(g, text, font);
            Shape shape = (Shape) glyph[0];
            Rectangle2D b = shape.getBounds2D();
            float pad = stroke + 4;
            int w = (int) Math.ceil(b.getWidth() + pad * 2 + stroke);
            int h = (int) Math.ceil(b.getHeight() + pad * 2 + stroke);
            BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = img.createGraphics();
            ig.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ig.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float ox = (float) (-b.getX() + pad);
            float oy = (float) (-b.getY() + pad);
            Shape at = AffineTransform.getTranslateInstance(ox, oy).createTransformedShape(shape);
            ig.setColor(Theme.c(0, 0, 0, 110));
            ig.fill(AffineTransform.getTranslateInstance(stroke * 0.5, stroke * 0.7).createTransformedShape(at));
            if (stroke > 0) {
                ig.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                ig.setColor(outline);
                ig.draw(at);
            }
            ig.setColor(fill);
            ig.fill(at);
            ig.dispose();
            cached = new Object[] { img, glyph[1], -ox, -oy };
            TEXT_IMAGES.put(key, cached);
        }
        return cached;
    }

    private static synchronized Object[] glyphs(Graphics2D g, String text, Font font) {
        String key = font.getSize() + "|" + font.getStyle() + "|" + text;
        Object[] cached = TEXT_CACHE.get(key);
        if (cached == null) {
            // FontRenderContext tetap (tanpa skala) supaya jarak huruf selalu sama
            TextLayout layout = new TextLayout(text, font, FRC);
            cached = new Object[] { layout.getOutline(null), layout.getAdvance() };
            TEXT_CACHE.put(key, cached);
        }
        return cached;
    }

    /** Panel kayu-batu gelap dengan bingkai emas, dipakai HUD dan menu. */
    private static final Map<String, BufferedImage> PANELS = new HashMap<>();

    public static void panel(Graphics2D g, double x, double y, double w, double h, double radius, int alpha) {
        String key = (int) w + "x" + (int) h + "r" + (int) radius + "a" + alpha;
        BufferedImage img;
        synchronized (Art.class) {
            img = PANELS.get(key);
            if (img == null) {
                img = new BufferedImage((int) Math.ceil(w), (int) Math.ceil(h), BufferedImage.TYPE_INT_ARGB);
                Graphics2D pg = img.createGraphics();
                pg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                drawPanel(pg, 0, 0, w, h, radius, alpha);
                pg.dispose();
                PANELS.put(key, img);
            }
        }
        g.drawImage(img, (int) Math.round(x), (int) Math.round(y), null);
    }

    private static void drawPanel(Graphics2D g, double x, double y, double w, double h, double radius, int alpha) {
        RoundRectangle2D outer = new RoundRectangle2D.Double(x, y, w, h, radius, radius);
        RoundRectangle2D inner = new RoundRectangle2D.Double(x + 4, y + 4, w - 8, h - 8, radius - 4, radius - 4);
        g.setColor(new Color(OUTLINE.getRed(), OUTLINE.getGreen(), OUTLINE.getBlue(), alpha));
        g.fill(outer);
        g.setColor(Theme.c(180, 120, 40, alpha));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 2, w - 4, h - 4, radius - 2, radius - 2));
        g.setPaint(new java.awt.GradientPaint((float) x, (float) y, Theme.c(70, 32, 22, alpha),
                (float) x, (float) (y + h), Theme.c(40, 16, 12, alpha)));
        g.fill(inner);
        g.setColor(Theme.c(255, 255, 255, alpha / 10));
        g.fill(new Rectangle2D.Double(x + 8, y + 6, w - 16, 2));
    }

    /** Gambar sprite dengan titik acuan di tengah bawah (kaki), bisa dibalik horizontal. */
    public static void sprite(Graphics2D g, BufferedImage img, double footX, double footY, double w, double h,
            boolean flip) {
        if (img == null) {
            return;
        }
        int x = (int) Math.round(footX - w / 2);
        int y = (int) Math.round(footY - h);
        if (flip) {
            g.drawImage(img, x + (int) w, y, -(int) w, (int) h, null);
        } else {
            g.drawImage(img, x, y, (int) w, (int) h, null);
        }
    }

    public static Color alpha(Color c, double a) {
        int al = (int) Math.max(0, Math.min(255, a * 255));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), al);
    }

    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** Easing: cepat di awal, melambat di akhir. */
    public static double easeOut(double t) {
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Easing dengan sedikit "membal" melewati target, untuk muncul yang hidup. */
    public static double easeOutBack(double t) {
        t = Math.max(0, Math.min(1, t));
        double c1 = 1.70158;
        double c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }
}
