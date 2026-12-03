package ui.gui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Daftar tombol menu yang bisa dipakai dengan keyboard (panah/W/S + Enter/Spasi)
 * maupun mouse (arahkan + klik). Tombol digambar sendiri supaya tampilannya sama
 * di Windows, Linux, dan macOS, dan supaya bisa beranimasi saat dipilih.
 */
public class MenuList {
    private final String[] labels;
    private final double width;
    private final double height;
    private final double gap;
    private final Rectangle2D[] bounds;
    private final double[] glow; // 0..1, naik saat tombol dipilih (animasi halus)
    private int selected;
    private double pressFlash;

    public MenuList(String[] labels, double width, double height, double gap) {
        this.labels = labels;
        this.width = width;
        this.height = height;
        this.gap = gap;
        this.bounds = new Rectangle2D[labels.length];
        this.glow = new double[labels.length];
    }

    /** Atur posisi: tengah horizontal di cx, tombol pertama mulai di top. */
    public void layout(double cx, double top) {
        for (int i = 0; i < labels.length; i++) {
            bounds[i] = new Rectangle2D.Double(cx - width / 2, top + i * (height + gap), width, height);
        }
    }

    public void select(int index) {
        selected = Math.max(0, Math.min(labels.length - 1, index));
    }

    public int selected() {
        return selected;
    }

    public void update(double dt) {
        for (int i = 0; i < glow.length; i++) {
            double target = i == selected ? 1 : 0;
            glow[i] += (target - glow[i]) * Math.min(1, dt * 14);
        }
        pressFlash = Math.max(0, pressFlash - dt * 4);
    }

    /** @return indeks tombol yang dijalankan (Enter/Spasi), atau -1 */
    public int keyPressed(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                move(-1);
                return -1;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                move(1);
                return -1;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE:
                return activate(selected);
            default:
                return -1;
        }
    }

    private void move(int delta) {
        selected = (selected + delta + labels.length) % labels.length;
        Sound.play(Sound.Sfx.SELECT);
    }

    private int activate(int index) {
        pressFlash = 1;
        Sound.play(Sound.Sfx.CONFIRM);
        return index;
    }

    public void mouseMoved(double x, double y) {
        int hit = hit(x, y);
        if (hit >= 0 && hit != selected) {
            selected = hit;
            Sound.play(Sound.Sfx.SELECT);
        }
    }

    /** @return indeks tombol yang diklik, atau -1 */
    public int mousePressed(double x, double y) {
        int hit = hit(x, y);
        if (hit >= 0) {
            selected = hit;
            return activate(hit);
        }
        return -1;
    }

    private int hit(double x, double y) {
        for (int i = 0; i < bounds.length; i++) {
            if (bounds[i] != null && bounds[i].contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    public void render(Graphics2D g, double time) {
        for (int i = 0; i < labels.length; i++) {
            if (bounds[i] != null) {
                drawButton(g, i, time);
            }
        }
    }

    private void drawButton(Graphics2D g, int i, double time) {
        Rectangle2D b = bounds[i];
        double s = 1 + 0.06 * Art.easeOut(glow[i]);
        double w = b.getWidth() * s;
        double h = b.getHeight() * s;
        double x = b.getCenterX() - w / 2;
        double y = b.getCenterY() - h / 2;
        boolean sel = i == selected;

        if (sel) { // cahaya di belakang tombol terpilih
            g.setColor(Art.alpha(Theme.c(255, 170, 40), 0.25 * glow[i]));
            g.fill(new RoundRectangle2D.Double(x - 8, y - 8, w + 16, h + 16, 30, 30));
        }
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(x, y + 4, w, h, 22, 22)); // bayangan bawah
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 22, 22));
        g.setColor(sel ? Theme.c(255, 225, 90) : Art.GOLD);
        g.fill(new RoundRectangle2D.Double(x + 3, y + 3, w - 6, h - 6, 18, 18));

        Color top = Art.mix(Theme.c(190, 50, 25), Theme.c(255, 110, 50), glow[i]);
        Color bottom = Art.mix(Theme.c(120, 25, 12), Theme.c(180, 40, 18), glow[i]);
        if (sel && pressFlash > 0) {
            top = Art.mix(top, Color.WHITE, pressFlash * 0.6);
        }
        g.setPaint(new GradientPaint(0, (float) y, top, 0, (float) (y + h), bottom));
        g.fill(new RoundRectangle2D.Double(x + 8, y + 8, w - 16, h - 16, 12, 12));
        g.setColor(Theme.c(255, 255, 255, 50));
        g.fill(new RoundRectangle2D.Double(x + 12, y + 10, w - 24, (h - 20) * 0.4, 8, 8)); // kilap

        Art.outlinedText(g, labels[i], Art.font((int) (22 * s)), (float) b.getCenterX(),
                (float) (b.getCenterY() + 8 * s), 0, Color.WHITE, Art.OUTLINE, 5f);

        if (sel) { // panah kecil yang bergerak di kiri dan kanan
            double bob = Math.sin(time * 8) * 4;
            arrow(g, x - 22 + bob, b.getCenterY(), 1);
            arrow(g, x + w + 22 - bob, b.getCenterY(), -1);
        }
    }

    private void arrow(Graphics2D g, double x, double y, int dir) {
        Path2D p = new Path2D.Double();
        p.moveTo(x + 9 * dir, y);
        p.lineTo(x - 7 * dir, y - 10);
        p.lineTo(x - 7 * dir, y + 10);
        p.closePath();
        g.setColor(Art.OUTLINE);
        g.setStroke(new java.awt.BasicStroke(5f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        g.draw(p);
        g.setStroke(new java.awt.BasicStroke(1f));
        g.setColor(Art.GOLD);
        g.fill(p);
    }
}
