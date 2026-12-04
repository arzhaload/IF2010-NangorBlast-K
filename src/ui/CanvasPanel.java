package ui;

import javax.swing.JPanel;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;

/**
 * Panel dengan kanvas logis berukuran tetap (LW x LH) yang otomatis diskalakan
 * ke ukuran jendela dengan rasio tetap (bar hitam di sisi bila rasio berbeda),
 * sama seperti tampilan referensi.
 */
public abstract class CanvasPanel extends JPanel {
    public static final int LW = 1280;
    public static final int LH = 920;

    private double scale = 1;
    private double offX, offY;

    protected CanvasPanel() {
        setBackground(Color.BLACK);
        setDoubleBuffered(true);
        setFocusable(false);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(1100, (int) Math.round(1100.0 * LH / LW));
    }

    /**
     * Batas skala gambar langsung. Di layar besar / HiDPI (skala > batas ini) kanvas
     * digambar ke buffer pada skala/k (k bilangan bulat) lalu diperbesar tepat k kali
     * dengan nearest-neighbor. Perbesaran bilangan bulat ini sangat murah, sedangkan
     * menggambar langsung di resolusi penuh membuat FPS anjlok.
     * Atur dengan -Dnb.maxScale=2.0 (lebih tajam, lebih berat) atau 1.0 (paling ringan).
     */
    static final double MAX_DIRECT_SCALE = Double.parseDouble(System.getProperty("nb.maxScale", "1.3"));
    private java.awt.image.BufferedImage buffer;

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D screen = (Graphics2D) g.create();
        int w = getWidth(), h = getHeight();
        screen.setColor(Color.BLACK);
        screen.fillRect(0, 0, w, h);

        scale = Math.min((double) w / LW, (double) h / LH);
        // Skala tampilan OS (mis. GNOME 200%): Swing sudah mengalikan semua gambar dengan ini
        java.awt.geom.AffineTransform base = screen.getTransform();
        double ds = Math.max(1e-6, base.getScaleX());
        double es = scale * ds; // skala piksel layar yang sebenarnya
        int k = es > MAX_DIRECT_SCALE ? (int) Math.ceil(es / MAX_DIRECT_SCALE - 1e-9) : 1;
        double rs = Math.max(0.25, (k > 1 ? es : scale) / k); // skala yang benar-benar dipakai untuk menggambar
        if (Math.abs(Art.scale - rs) > 1e-9) {
            Art.scale = rs;
            Art.clearCaches(); // ukuran sprite berubah: buang cache ukuran lama
        }

        Graphics2D g2;
        int bw = 0, bh = 0;
        if (k > 1) {
            bw = (int) Math.floor(LW * rs);
            bh = (int) Math.floor(LH * rs);
            offX = (w - bw * k / ds) / 2.0;
            offY = (h - bh * k / ds) / 2.0;
            if (buffer == null || buffer.getWidth() != bw || buffer.getHeight() != bh) {
                buffer = getGraphicsConfiguration() != null
                        ? getGraphicsConfiguration().createCompatibleImage(bw, bh)
                        : new java.awt.image.BufferedImage(bw, bh, java.awt.image.BufferedImage.TYPE_INT_RGB);
            }
            g2 = buffer.createGraphics();
            g2.scale((double) bw / LW, (double) bh / LH);
            scale = (double) bw * k / ds / LW; // dipakai toLogical() untuk koordinat mouse
        } else {
            offX = (w - LW * scale) / 2;
            offY = (h - LH * scale) / 2;
            g2 = (Graphics2D) screen.create();
            g2.translate(offX, offY);
            g2.scale(scale, scale);
        }
        g2.clipRect(0, 0, LW, LH);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        paintCanvas(g2);
        g2.dispose();
        if (k > 1) {
            screen.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            // Tempel di koordinat piksel layar (tanpa skala OS) supaya perbesarannya tepat k kali
            screen.setTransform(new java.awt.geom.AffineTransform(1, 0, 0, 1, base.getTranslateX(), base.getTranslateY()));
            screen.drawImage(buffer, (int) Math.round(offX * ds), (int) Math.round(offY * ds), bw * k, bh * k, null);
        }
        screen.dispose();
    }

    /** Gambar seluruh layar dalam koordinat logis 0..LW x 0..LH. */
    protected abstract void paintCanvas(Graphics2D g);

    /** Ubah posisi mouse di layar menjadi koordinat logis. */
    protected Point2D toLogical(MouseEvent e) {
        return new Point2D.Double((e.getX() - offX) / scale, (e.getY() - offY) / scale);
    }
}
