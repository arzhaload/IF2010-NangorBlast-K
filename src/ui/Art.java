package ui;

import bomb.BombType;

import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Kumpulan fungsi gambar yang dipakai semua layar: sprite yang sadar skala
 * layar, teks bergaris tepi, panel HUD, dan ikon yang digambar lewat kode
 * (hati, bom, jam, gembok) karena tidak ada di folder assets.
 */
public final class Art {
    private Art() {
    }

    /** Skala layar saat ini (piksel layar per piksel logis), diisi oleh CanvasPanel. */
    static double scale = 1.0;

    public static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    // Palet
    public static final Color GOLD = new Color(0xFFC928);
    public static final Color GOLD_DARK = new Color(0xC98418);
    public static final Color BROWN_DARK = new Color(0x2E120C);
    public static final Color BROWN = new Color(0x4A2014);
    public static final Color BROWN_LIGHT = new Color(0x6B3320);
    public static final Color CREAM = new Color(0xFFF1D0);
    public static final Color RED = new Color(0xE23B2E);

    private static final String TITLE_FAMILY = pick("Impact", "Arial Black", "Segoe UI Black", "Verdana", "DejaVu Sans");
    private static final String BODY_FAMILY = pick("Trebuchet MS", "Segoe UI", "Verdana", "DejaVu Sans");

    private static String pick(String... candidates) {
        Set<String> have = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String c : candidates) {
            if (have.contains(c)) return c;
        }
        return Font.SANS_SERIF;
    }

    public static Font title(float size) {
        return new Font(TITLE_FAMILY, Font.BOLD, 12).deriveFont(size);
    }

    public static Font body(float size) {
        return new Font(BODY_FAMILY, Font.BOLD, 12).deriveFont(size);
    }

    public static Font bodyPlain(float size) {
        return new Font(BODY_FAMILY, Font.PLAIN, 12).deriveFont(size);
    }

    // ------------------------------------------------------------------
    // Sprite
    // ------------------------------------------------------------------

    private static int px(double v) {
        return Math.max(1, (int) Math.round(v * scale));
    }

    /** Gambar sprite ditarik ke kotak (x, y, w, h) dalam koordinat logis. */
    public static boolean sprite(Graphics2D g, String name, double x, double y, double w, double h) {
        return sprite(g, name, x, y, w, h, false, 1f);
    }

    public static boolean sprite(Graphics2D g, String name, double x, double y, double w, double h,
                                 boolean flip, float alpha) {
        AffineTransform at = g.getTransform();
        int type = at.getType() & ~(AffineTransform.TYPE_TRANSLATION | AffineTransform.TYPE_UNIFORM_SCALE
                | AffineTransform.TYPE_GENERAL_SCALE);
        if (type == 0 && at.getScaleX() > 0 && at.getScaleY() > 0) {
            // Ukuran di layar dihitung dulu, lalu diminta gambar cache dengan ukuran persis itu,
            // sehingga ditempel 1:1 tanpa resampling setiap frame
            int x0 = (int) Math.round(at.getScaleX() * x + at.getTranslateX());
            int y0 = (int) Math.round(at.getScaleY() * y + at.getTranslateY());
            int x1 = (int) Math.round(at.getScaleX() * (x + w) + at.getTranslateX());
            int y1 = (int) Math.round(at.getScaleY() * (y + h) + at.getTranslateY());
            int dw = Math.max(1, x1 - x0), dh = Math.max(1, y1 - y0);
            java.awt.image.BufferedImage img = flip
                    ? Sprites.stretchFlipped(name, dw, dh)
                    : Sprites.stretch(name, dw, dh);
            if (img == null) return false;
            Composite old = g.getComposite();
            if (alpha < 1f) g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, alpha)));
            g.setTransform(new AffineTransform());
            g.drawImage(img, x0, y0, null);
            g.setTransform(at);
            g.setComposite(old);
            return true;
        }
        java.awt.image.BufferedImage img = flip
                ? Sprites.stretchFlipped(name, px(w), px(h))
                : Sprites.stretch(name, px(w), px(h));
        if (img == null) return false;
        Composite old = g.getComposite();
        if (alpha < 1f) g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, alpha)));
        g.drawImage(img, (int) Math.round(x), (int) Math.round(y), (int) Math.round(w), (int) Math.round(h), null);
        g.setComposite(old);
        return true;
    }

    /**
     * Gambar img ke kotak logis (x, y, w, h). Bila transformasi hanya geser + skala,
     * gambar ditempel 1:1 di koordinat layar (tanpa resampling per frame), jauh lebih
     * cepat daripada membiarkan Java2D menskalakan ulang setiap kali.
     */
    static void blit(Graphics2D g, java.awt.image.BufferedImage img, double x, double y, double w, double h) {
        AffineTransform at = g.getTransform();
        int type = at.getType() & ~(AffineTransform.TYPE_TRANSLATION | AffineTransform.TYPE_UNIFORM_SCALE
                | AffineTransform.TYPE_GENERAL_SCALE);
        if (type == 0 && at.getScaleX() > 0 && at.getScaleY() > 0) {
            int x0 = (int) Math.round(at.getScaleX() * x + at.getTranslateX());
            int y0 = (int) Math.round(at.getScaleY() * y + at.getTranslateY());
            int x1 = (int) Math.round(at.getScaleX() * (x + w) + at.getTranslateX());
            int y1 = (int) Math.round(at.getScaleY() * (y + h) + at.getTranslateY());
            g.setTransform(new AffineTransform());
            if (img.getWidth() == x1 - x0 && img.getHeight() == y1 - y0) {
                g.drawImage(img, x0, y0, null);
            } else {
                g.drawImage(img, x0, y0, x1 - x0, y1 - y0, null);
            }
            g.setTransform(at);
        } else {
            g.drawImage(img, (int) Math.round(x), (int) Math.round(y), (int) Math.round(w), (int) Math.round(h), null);
        }
    }

    /** Buang cache yang bergantung pada skala layar. */
    static void clearCaches() {
        Sprites.clearScaled();
        backdrop = null;
        clearTextCache();
    }

    private static java.awt.image.BufferedImage backdrop;
    private static int backdropW, backdropH;

    /**
     * Gambar sprite tanpa mengubah rasio di dalam kotak boxW x boxH, rata tengah
     * horizontal di cx dan rata bawah di bottom. sx/sy adalah skala animasi
     * tambahan (dari titik tumpu bawah-tengah), tidak membuat cache baru.
     */
    public static boolean spriteFit(Graphics2D g, String name, double cx, double bottom,
                                    double boxW, double boxH, boolean flip, float alpha,
                                    double sx, double sy) {
        if (!Sprites.has(name)) return false;
        double a = Sprites.aspect(name);
        double w = boxW, h = boxW / a;
        if (h > boxH) {
            h = boxH;
            w = boxH * a;
        }
        java.awt.image.BufferedImage img = flip
                ? Sprites.stretchFlipped(name, px(w), px(h))
                : Sprites.stretch(name, px(w), px(h));
        if (img == null) return false;
        Composite old = g.getComposite();
        AffineTransform at = g.getTransform();
        if (alpha < 1f) g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, alpha)));
        g.translate(cx, bottom);
        g.scale(sx, sy);
        g.drawImage(img, (int) Math.round(-w / 2), (int) Math.round(-h), (int) Math.round(w), (int) Math.round(h), null);
        g.setTransform(at);
        g.setComposite(old);
        return true;
    }

    /** Seperti spriteFit tetapi dicerahkan (efek kena pukul). amount 0..255. */
    public static boolean spriteFitFlash(Graphics2D g, String name, double cx, double bottom,
                                         double boxW, double boxH, double amount, double sx, double sy) {
        if (!Sprites.has(name)) return false;
        double a = Sprites.aspect(name);
        double w = boxW, h = boxW / a;
        if (h > boxH) {
            h = boxH;
            w = boxH * a;
        }
        java.awt.image.BufferedImage img = Sprites.stretch(name, px(w), px(h));
        if (img == null) return false;
        float o = (float) amount;
        img = new java.awt.image.RescaleOp(new float[]{1, 1, 1, 1}, new float[]{o, o, o, 0}, null).filter(img, null);
        AffineTransform at = g.getTransform();
        g.translate(cx, bottom);
        g.scale(sx, sy);
        g.drawImage(img, (int) Math.round(-w / 2), (int) Math.round(-h), (int) Math.round(w), (int) Math.round(h), null);
        g.setTransform(at);
        return true;
    }

    public static boolean spriteFit(Graphics2D g, String name, double cx, double bottom, double boxW, double boxH) {
        return spriteFit(g, name, cx, bottom, boxW, boxH, false, 1f, 1, 1);
    }

    /** Ukuran logis hasil fit (untuk menghitung posisi hiasan di atas kepala). */
    public static Dimension fitSize(String name, double boxW, double boxH) {
        double a = Sprites.aspect(name);
        double w = boxW, h = boxW / a;
        if (h > boxH) {
            h = boxH;
            w = boxH * a;
        }
        return new Dimension((int) Math.round(w), (int) Math.round(h));
    }

    // ------------------------------------------------------------------
    // Teks
    // ------------------------------------------------------------------

    public static int textWidth(Graphics2D g, String s, Font f) {
        return g.getFontMetrics(f).stringWidth(s);
    }

    /** Teks dengan garis tepi. y adalah garis dasar. */
    public static void text(Graphics2D g, String s, Font f, double x, double y, Color fill, Color outline,
                            float outlineW, int align) {
        String key = "T|" + s + "|" + f + "|" + fill.getRGB() + "|" + (outline == null ? 0 : outline.getRGB())
                + "|" + outlineW + "|" + align;
        if (drawCachedText(g, key, s, f, x, y, align, outlineW,
                gg -> textRaw(gg, s, f, 0, 0, fill, outline, outlineW, align))) {
            return;
        }
        textRaw(g, s, f, x, y, fill, outline, outlineW, align);
    }

    // ------------------------------------------------------------------
    // Cache teks bergaris tepi: garis tepi huruf (outline) mahal digambar setiap frame,
    // jadi hasilnya disimpan sebagai gambar per skala layar dan ditempel ulang.
    // ------------------------------------------------------------------

    private static final java.util.Map<String, Object[]> textCache =
            new java.util.LinkedHashMap<String, Object[]>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, Object[]> e) {
                    return size() > 600;
                }
            };

    private static boolean drawCachedText(Graphics2D g, String key, String s, Font f, double x, double y,
                                          int align, float outlineW,
                                          java.util.function.Consumer<Graphics2D> painter) {
        AffineTransform at = g.getTransform();
        int type = at.getType() & ~(AffineTransform.TYPE_TRANSLATION | AffineTransform.TYPE_UNIFORM_SCALE
                | AffineTransform.TYPE_GENERAL_SCALE);
        if (type != 0 || at.getScaleX() <= 0 || at.getScaleY() <= 0) {
            return false;
        }
        double sx = at.getScaleX(), sy = at.getScaleY();
        String k = key + "|" + Math.round(sx * 1000) + "x" + Math.round(sy * 1000);
        Object[] e = textCache.get(k);
        if (e == null) {
            Shape shape = textShape(g, s, f, 0, 0, align);
            Rectangle2D b = shape.getBounds2D();
            double pad = outlineW * 1.6 + 3;
            double bx = b.getMinX() - pad, by = b.getMinY() - pad;
            int iw = Math.max(1, (int) Math.ceil((b.getWidth() + 2 * pad) * sx));
            int ih = Math.max(1, (int) Math.ceil((b.getHeight() + 2 * pad) * sy));
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(iw, ih,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = img.createGraphics();
            ig.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ig.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            ig.scale(sx, sy);
            ig.translate(-bx, -by);
            painter.accept(ig);
            ig.dispose();
            e = new Object[]{img, bx, by};
            textCache.put(k, e);
        }
        java.awt.image.BufferedImage img = (java.awt.image.BufferedImage) e[0];
        int x0 = (int) Math.round(sx * (x + (double) e[1]) + at.getTranslateX());
        int y0 = (int) Math.round(sy * (y + (double) e[2]) + at.getTranslateY());
        g.setTransform(new AffineTransform());
        g.drawImage(img, x0, y0, null);
        g.setTransform(at);
        return true;
    }

    static void clearTextCache() {
        textCache.clear();
    }

    private static void textRaw(Graphics2D g, String s, Font f, double x, double y, Color fill, Color outline,
                                float outlineW, int align) {
        Shape shape = textShape(g, s, f, x, y, align);
        if (outline != null && outlineW > 0) {
            Stroke old = g.getStroke();
            g.setColor(outline);
            g.setStroke(new BasicStroke(outlineW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(shape);
            g.setStroke(old);
        }
        g.setPaint(fill);
        g.fill(shape);
    }

    /** Teks polos tanpa garis tepi (lebih ringan, untuk paragraf). */
    public static void plain(Graphics2D g, String s, Font f, double x, double y, Color c, int align) {
        g.setFont(f);
        int w = g.getFontMetrics().stringWidth(s);
        double px = align == CENTER ? x - w / 2.0 : align == RIGHT ? x - w : x;
        g.setColor(c);
        g.drawString(s, (float) px, (float) y);
    }

    private static Shape textShape(Graphics2D g, String s, Font f, double x, double y, int align) {
        TextLayout tl = new TextLayout(s.isEmpty() ? " " : s, f, g.getFontRenderContext());
        double w = tl.getAdvance();
        double px = align == CENTER ? x - w / 2 : align == RIGHT ? x - w : x;
        return tl.getOutline(AffineTransform.getTranslateInstance(px, y));
    }

    /** Teks besar berisi gradien vertikal dengan garis tepi tebal dan bayangan (untuk judul). */
    public static void titleText(Graphics2D g, String s, Font f, double cx, double baseline,
                                 Color top, Color bottom, Color outline, float outlineW) {
        String key = "H|" + s + "|" + f + "|" + top.getRGB() + "|" + bottom.getRGB() + "|" + outline.getRGB()
                + "|" + outlineW;
        if (drawCachedText(g, key, s, f, cx, baseline, CENTER, outlineW * 1.6f,
                gg -> titleTextRaw(gg, s, f, 0, 0, top, bottom, outline, outlineW))) {
            return;
        }
        titleTextRaw(g, s, f, cx, baseline, top, bottom, outline, outlineW);
    }

    private static void titleTextRaw(Graphics2D g, String s, Font f, double cx, double baseline,
                                     Color top, Color bottom, Color outline, float outlineW) {
        Shape shape = textShape(g, s, f, cx, baseline, CENTER);
        Rectangle2D b = shape.getBounds2D();
        AffineTransform at = g.getTransform();
        g.translate(0, outlineW * 0.9);
        g.setColor(new Color(0, 0, 0, 120));
        g.setStroke(new BasicStroke(outlineW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
        g.setTransform(at);
        g.setColor(outline);
        g.draw(shape);
        g.setPaint(new GradientPaint(0, (float) b.getMinY(), top, 0, (float) b.getMaxY(), bottom));
        g.fill(shape);
        // kilau tipis di bagian atas huruf
        Shape oldClip = g.getClip();
        g.clip(shape);
        g.setColor(new Color(255, 255, 255, 70));
        g.fill(new Rectangle2D.Double(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight() * 0.3));
        g.setClip(oldClip);
        g.setStroke(new BasicStroke(1f));
    }

    // ------------------------------------------------------------------
    // Panel dan tombol
    // ------------------------------------------------------------------

    /** Panel coklat berbingkai emas seperti bar HUD. */
    public static void panel(Graphics2D g, double x, double y, double w, double h, double arc) {
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, arc, arc);
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 5, w, h, arc, arc));
        g.setPaint(new GradientPaint(0, (float) y, BROWN_LIGHT, 0, (float) (y + h), BROWN_DARK));
        g.fill(r);
        g.setColor(new Color(255, 255, 255, 28));
        g.fill(new RoundRectangle2D.Double(x + 3, y + 3, w - 6, h * 0.42, arc - 4, arc - 4));
        g.setStroke(new BasicStroke(3.5f));
        g.setColor(GOLD_DARK);
        g.draw(r);
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(GOLD);
        g.draw(new RoundRectangle2D.Double(x + 1.5, y + 1.5, w - 3, h - 3, arc - 2, arc - 2));
        g.setStroke(new BasicStroke(1f));
    }

    /** Kotak kecil gelap untuk statistik. */
    public static void chip(Graphics2D g, double x, double y, double w, double h) {
        g.setColor(new Color(20, 8, 6, 150));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, h * 0.5, h * 0.5));
    }

    /** Tombol menu bergaya mengkilap. */
    public static void glossButton(Graphics2D g, double x, double y, double w, double h, boolean selected,
                                   Color top, Color bottom) {
        double arc = h * 0.34;
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, arc, arc);
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new RoundRectangle2D.Double(x, y + 8, w, h, arc, arc));
        g.setColor(selected ? GOLD : new Color(0x7A2A12));
        g.fill(new RoundRectangle2D.Double(x - 6, y - 6, w + 12, h + 12, arc + 8, arc + 8));
        g.setPaint(new GradientPaint(0, (float) y, top, 0, (float) (y + h), bottom));
        g.fill(r);
        g.setColor(new Color(255, 255, 255, 60));
        g.fill(new RoundRectangle2D.Double(x + 6, y + 5, w - 12, h * 0.36, arc * 0.7, arc * 0.7));
        g.setStroke(new BasicStroke(4f));
        g.setColor(GOLD);
        g.draw(new RoundRectangle2D.Double(x + 2, y + 2, w - 4, h - 4, arc, arc));
        g.setStroke(new BasicStroke(1f));
    }

    // ------------------------------------------------------------------
    // Ikon yang digambar lewat kode
    // ------------------------------------------------------------------

    public static Shape star(double cx, double cy, double outer, double inner, int points, double rot) {
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < points * 2; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double a = rot + Math.PI * i / points - Math.PI / 2;
            double px = cx + Math.cos(a) * r, py = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.closePath();
        return p;
    }

    public static void heart(Graphics2D g, double cx, double cy, double w, boolean filled) {
        double h = w * 0.92, x = cx - w / 2, y = cy - h / 2;
        Area a = new Area(new Ellipse2D.Double(x, y, w * 0.56, h * 0.56));
        a.add(new Area(new Ellipse2D.Double(x + w * 0.44, y, w * 0.56, h * 0.56)));
        Path2D.Double tri = new Path2D.Double();
        tri.moveTo(x + w * 0.03, y + h * 0.36);
        tri.lineTo(x + w * 0.97, y + h * 0.36);
        tri.lineTo(cx, y + h);
        tri.closePath();
        a.add(new Area(tri));
        if (filled) {
            g.setPaint(new GradientPaint(0, (float) y, new Color(0xFF6A7C), 0, (float) (y + h), new Color(0xD8142F)));
            g.fill(a);
            g.setColor(new Color(255, 255, 255, 190));
            g.fill(new Ellipse2D.Double(x + w * 0.14, y + h * 0.13, w * 0.2, h * 0.14));
            g.setColor(new Color(0x6E0A18));
        } else {
            g.setColor(new Color(0x3B2A2A));
            g.fill(a);
            g.setColor(new Color(0x1E1212));
        }
        g.setStroke(new BasicStroke(2f));
        g.draw(a);
        g.setStroke(new BasicStroke(1f));
    }

    public static void clock(Graphics2D g, double cx, double cy, double r) {
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(BROWN_DARK);
        g.setStroke(new BasicStroke((float) (r * 0.2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        g.draw(new Line2D.Double(cx, cy, cx, cy - r * 0.6));
        g.draw(new Line2D.Double(cx, cy, cx + r * 0.45, cy + r * 0.1));
        g.setStroke(new BasicStroke(1f));
    }

    public static void lock(Graphics2D g, double cx, double cy, double s) {
        g.setColor(new Color(0xFFC928));
        g.setStroke(new BasicStroke((float) (s * 0.14), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - s * 0.28, cy - s * 0.52, s * 0.56, s * 0.7, 0, 180, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
        RoundRectangle2D body = new RoundRectangle2D.Double(cx - s * 0.42, cy - s * 0.12, s * 0.84, s * 0.62, s * 0.14, s * 0.14);
        g.setPaint(new GradientPaint(0, (float) (cy - s * 0.12), new Color(0xFFD94A), 0, (float) (cy + s * 0.5), new Color(0xE0961A)));
        g.fill(body);
        g.setColor(new Color(0x7A4A0A));
        g.fill(new Ellipse2D.Double(cx - s * 0.08, cy + s * 0.08, s * 0.16, s * 0.16));
        g.fill(new Rectangle2D.Double(cx - s * 0.04, cy + s * 0.15, s * 0.08, s * 0.2));
    }

    /** Bom bergaya kartun. t = waktu (detik) untuk kedip percikan sumbu. */
    public static void bomb(Graphics2D g, double cx, double cy, double r, BombType type, double t) {
        // Pakai aset gambar bom (assets/bomb*.png) bila ada; bila tidak, digambar dengan bentuk
        String sprite = type == BombType.PUMPED ? "bomb_pumped" : type == BombType.REMOTE ? "bomb_remote" : "bomb";
        if (type == BombType.REMOTE && ((int) (t * 3)) % 2 == 1 && Sprites.has("bomb_remote_on")) {
            sprite = "bomb_remote_on";                             // lampu Remote menyala: kedip 3x per detik
        }
        if (Sprites.has(sprite)) {
            double want = r * 2.75;                                // ukuran gambar (lebar = tinggi)
            double box = Math.max(8, Math.round(want / 6) * 6.0);  // dibulatkan supaya cache ukuran tidak membengkak
            double k = want / box;                                 // sisa skala (animasi denyut) lewat transform
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(cx - r * 0.85, cy + r * 0.72, r * 1.7, r * 0.42));
            if (spriteFit(g, sprite, cx, cy + r * 1.08, box, box, false, 1f, k, k)) {
                return;
            }
        }
        Color hi, mid, lo;
        switch (type) {
            case PUMPED:
                hi = new Color(0xFF8A6A);
                mid = new Color(0xD9262B);
                lo = new Color(0x5C0A12);
                break;
            case REMOTE:
                hi = new Color(0x9AA8C0);
                mid = new Color(0x3C4660);
                lo = new Color(0x14192A);
                break;
            default:
                hi = new Color(0x7C8CFF);
                mid = new Color(0x2B3A9A);
                lo = new Color(0x0C1038);
                break;
        }
        // bayangan
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - r * 0.9, cy + r * 0.72, r * 1.8, r * 0.5));
        if (type == BombType.PUMPED) {
            g.setColor(lo);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                AffineTransform at = g.getTransform();
                g.translate(cx, cy);
                g.rotate(a);
                g.fill(new Polygon(new int[]{(int) (-r * 0.22), (int) (r * 0.22), 0},
                        new int[]{(int) (-r * 0.85), (int) (-r * 0.85), (int) (-r * 1.3)}, 3));
                g.setTransform(at);
            }
        }
        Ellipse2D body = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.35, cy - r * 0.4), (float) (r * 1.5),
                new float[]{0f, 0.45f, 1f}, new Color[]{hi, mid, lo}));
        g.fill(body);
        g.setColor(new Color(0x0A0A1E));
        g.setStroke(new BasicStroke((float) Math.max(2, r * 0.1)));
        g.draw(body);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 190));
        g.fill(new Ellipse2D.Double(cx - r * 0.6, cy - r * 0.65, r * 0.38, r * 0.26));
        // tutup sumbu
        g.setColor(new Color(0x30344C));
        g.fill(new RoundRectangle2D.Double(cx - r * 0.2, cy - r * 1.12, r * 0.4, r * 0.3, 4, 4));

        if (type == BombType.REMOTE) {
            boolean on = ((int) (t * 4)) % 2 == 0;
            g.setColor(new Color(0x5C6580));
            g.setStroke(new BasicStroke((float) (r * 0.1)));
            g.draw(new Line2D.Double(cx, cy - r * 1.1, cx + r * 0.2, cy - r * 1.6));
            g.setStroke(new BasicStroke(1f));
            g.setColor(on ? new Color(0x4DE1FF) : new Color(0x1B6C86));
            g.fill(new Ellipse2D.Double(cx + r * 0.1, cy - r * 1.78, r * 0.3, r * 0.3));
            g.setColor(on ? new Color(0xFF3B3B) : new Color(0x6A1414));
            g.fill(new Ellipse2D.Double(cx - r * 0.2, cy - r * 0.1, r * 0.4, r * 0.4));
        } else {
            // sumbu + percikan
            g.setColor(new Color(0x8A5A2B));
            g.setStroke(new BasicStroke((float) (r * 0.12), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Double fuse = new Path2D.Double();
            fuse.moveTo(cx, cy - r * 1.1);
            fuse.curveTo(cx + r * 0.1, cy - r * 1.5, cx + r * 0.5, cy - r * 1.4, cx + r * 0.55, cy - r * 1.75);
            g.draw(fuse);
            g.setStroke(new BasicStroke(1f));
            double fl = 0.8 + 0.25 * Math.sin(t * 25);
            double sx = cx + r * 0.55, sy = cy - r * 1.78;
            g.setColor(new Color(0xFF7A1A));
            g.fill(star(sx, sy, r * 0.42 * fl, r * 0.16, 8, t * 3));
            g.setColor(new Color(0xFFE45C));
            g.fill(star(sx, sy, r * 0.26 * fl, r * 0.1, 8, -t * 4));
        }
    }

    // ------------------------------------------------------------------
    // Latar
    // ------------------------------------------------------------------

    /** Langit gunung berapi untuk layar permainan. */
    public static void volcanoBackdrop(Graphics2D g, int w, int h, double t) {
        // Bagian diam (gradasi + gunung) digambar sekali ke gambar cache, lalu ditempel tiap frame
        AffineTransform at = g.getTransform();
        int dw = Math.max(1, (int) Math.round(at.getScaleX() * w));
        int dh = Math.max(1, (int) Math.round(at.getScaleY() * h));
        if (backdrop == null || backdropW != w || backdropH != h
                || backdrop.getWidth() != dw || backdrop.getHeight() != dh) {
            backdrop = new java.awt.image.BufferedImage(dw, dh, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D bg = backdrop.createGraphics();
            bg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            bg.scale((double) backdrop.getWidth() / w, (double) backdrop.getHeight() / h);
            volcanoBackdropStatic(bg, w, h);
            bg.dispose();
            backdropW = w;
            backdropH = h;
        }
        blit(g, backdrop, 0, 0, w, h);
        volcanoCracks(g, w, h, t);
    }

    private static void volcanoBackdropStatic(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x1C0A12), 0, h, new Color(0x4A1608)));
        g.fillRect(0, 0, w, h);
        // cahaya cakrawala
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.62), (float) (w * 0.62),
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(255, 120, 40, 120), new Color(190, 50, 20, 60), new Color(120, 20, 10, 0)}));
        g.fillRect(0, 0, w, h);
        // gunung jauh
        Path2D.Double m1 = new Path2D.Double();
        m1.moveTo(0, h * 0.72);
        m1.lineTo(w * 0.10, h * 0.45);
        m1.lineTo(w * 0.22, h * 0.62);
        m1.lineTo(w * 0.34, h * 0.38);
        m1.lineTo(w * 0.47, h * 0.60);
        m1.lineTo(w * 0.62, h * 0.42);
        m1.lineTo(w * 0.78, h * 0.64);
        m1.lineTo(w * 0.90, h * 0.40);
        m1.lineTo(w, h * 0.60);
        m1.lineTo(w, h);
        m1.lineTo(0, h);
        m1.closePath();
        g.setColor(new Color(0x2A0E14));
        g.fill(m1);
        Path2D.Double m2 = new Path2D.Double();
        m2.moveTo(0, h * 0.85);
        m2.lineTo(w * 0.15, h * 0.66);
        m2.lineTo(w * 0.30, h * 0.80);
        m2.lineTo(w * 0.52, h * 0.62);
        m2.lineTo(w * 0.70, h * 0.82);
        m2.lineTo(w * 0.86, h * 0.68);
        m2.lineTo(w, h * 0.82);
        m2.lineTo(w, h);
        m2.lineTo(0, h);
        m2.closePath();
        g.setColor(new Color(0x1B0A10));
        g.fill(m2);
    }

    private static void volcanoCracks(Graphics2D g, int w, int h, double t) {
        // retakan lava di sisi
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float glow = (float) (0.6 + 0.4 * Math.sin(t * 1.5));
        g.setColor(new Color(1f, 0.45f, 0.1f, 0.35f * glow));
        Path2D.Double crack = new Path2D.Double();
        crack.moveTo(w * 0.055, h * 0.50);
        crack.lineTo(w * 0.075, h * 0.57);
        crack.lineTo(w * 0.06, h * 0.63);
        crack.lineTo(w * 0.085, h * 0.72);
        g.draw(crack);
        Path2D.Double crack2 = new Path2D.Double();
        crack2.moveTo(w * 0.945, h * 0.50);
        crack2.lineTo(w * 0.92, h * 0.58);
        crack2.lineTo(w * 0.94, h * 0.65);
        crack2.lineTo(w * 0.915, h * 0.74);
        g.draw(crack2);
        g.setStroke(new BasicStroke(1f));
    }
}
