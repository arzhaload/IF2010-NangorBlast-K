package ui;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Daftar tombol vertikal yang bisa dipilih dengan keyboard (W/S, panah, Enter)
 * maupun mouse. Dipakai menu utama, menu pause, dan layar akhir permainan.
 */
public class ButtonList {
    public static class Item {
        final String label;
        final Runnable action;
        final Color top, bottom;
        Rectangle2D.Double bounds = new Rectangle2D.Double();

        Item(String label, Runnable action, Color top, Color bottom) {
            this.label = label;
            this.action = action;
            this.top = top;
            this.bottom = bottom;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private int selected = 0;
    private int hover = -1;
    private double pulse;

    public static final Color RED_TOP = new Color(0xF0623A), RED_BOTTOM = new Color(0xB2300F);
    public static final Color DARK_TOP = new Color(0xB8341A), DARK_BOTTOM = new Color(0x74180A);
    public static final Color GREEN_TOP = new Color(0x58C45A), GREEN_BOTTOM = new Color(0x1F7A2E);

    public void clear() {
        items.clear();
        selected = 0;
        hover = -1;
    }

    public void add(String label, Runnable action) {
        add(label, action, items.isEmpty() ? RED_TOP : DARK_TOP, items.isEmpty() ? RED_BOTTOM : DARK_BOTTOM);
    }

    public void add(String label, Runnable action, Color top, Color bottom) {
        items.add(new Item(label, action, top, bottom));
    }

    public int size() {
        return items.size();
    }

    public void select(int i) {
        if (!items.isEmpty()) selected = Math.floorMod(i, items.size());
    }

    public int selectedIndex() {
        return selected;
    }

    public void move(int delta) {
        select(selected + delta);
        Sound.play(Sound.Fx.TICK);
    }

    public void activateSelected() {
        if (items.isEmpty()) return;
        Sound.play(Sound.Fx.CLICK);
        items.get(selected).action.run();
    }

    /** Pilih tombol ke-n (0-based) dan langsung jalankan. */
    public void activate(int index) {
        if (index >= 0 && index < items.size()) {
            selected = index;
            activateSelected();
        }
    }

    public void update(double dt) {
        pulse += dt;
    }

    /** Sorot tombol di bawah mouse. Mengembalikan true bila ada tombol di sana. */
    public boolean mouseMoved(Point2D p) {
        int h = indexAt(p);
        if (h >= 0 && h != hover) {
            selected = h;
            Sound.play(Sound.Fx.TICK);
        }
        hover = h;
        return h >= 0;
    }

    public boolean mouseClicked(Point2D p) {
        int h = indexAt(p);
        if (h < 0) return false;
        selected = h;
        activateSelected();
        return true;
    }

    private int indexAt(Point2D p) {
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (it.bounds.contains(p)) return i;
        }
        return -1;
    }

    /** Gambar tombol rata tengah di cx mulai dari y, masing-masing lebar w tinggi h. */
    public void paint(Graphics2D g, double cx, double y, double w, double h, double gap, float fontSize) {
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            boolean sel = i == selected;
            double bw = sel ? w + 24 : w;
            double bh = sel ? h + 6 : h;
            double bx = cx - bw / 2;
            double by = y + i * (h + gap) - (sel ? 3 : 0);
            it.bounds.setRect(cx - w / 2 - 12, y + i * (h + gap) - 6, w + 24, h + 12);
            Art.glossButton(g, bx, by, bw, bh, sel, it.top, it.bottom);
            Art.text(g, it.label, Art.title(fontSize + (sel ? 3 : 0)), cx, by + bh / 2 + fontSize * 0.36,
                    Color.WHITE, new Color(0x3A0E06), 7f, Art.CENTER);
            if (sel) {
                double wob = Math.sin(pulse * 6) * 4;
                g.setColor(Art.GOLD);
                double ay = by + bh / 2;
                g.fill(new Polygon(new int[]{(int) (bx - 34 + wob), (int) (bx - 34 + wob), (int) (bx - 12 + wob)},
                        new int[]{(int) (ay - 14), (int) (ay + 14), (int) ay}, 3));
                g.fill(new Polygon(new int[]{(int) (bx + bw + 34 - wob), (int) (bx + bw + 34 - wob), (int) (bx + bw + 12 - wob)},
                        new int[]{(int) (ay - 14), (int) (ay + 14), (int) ay}, 3));
            }
        }
    }
}
