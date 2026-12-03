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

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        int w = getWidth(), h = getHeight();
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, w, h);

        scale = Math.min((double) w / LW, (double) h / LH);
        offX = (w - LW * scale) / 2;
        offY = (h - LH * scale) / 2;
        // Dibulatkan ke kelipatan 0.125 supaya ukuran gambar di cache tidak membengkak
        Art.scale = Math.max(0.25, Math.round(scale * 8) / 8.0);

        g2.translate(offX, offY);
        g2.scale(scale, scale);
        g2.clipRect(0, 0, LW, LH);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        paintCanvas(g2);
        g2.dispose();
    }

    /** Gambar seluruh layar dalam koordinat logis 0..LW x 0..LH. */
    protected abstract void paintCanvas(Graphics2D g);

    /** Ubah posisi mouse di layar menjadi koordinat logis. */
    protected Point2D toLogical(MouseEvent e) {
        return new Point2D.Double((e.getX() - offX) / scale, (e.getY() - offY) / scale);
    }
}
