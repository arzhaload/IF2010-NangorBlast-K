package ui.gui;

import java.awt.Graphics2D;
import java.awt.event.KeyEvent;

/**
 * Satu layar di GUI: layar judul, cara bermain, atau permainan (State pattern).
 * GameCanvas hanya menyimpan layar yang sedang aktif dan meneruskan update,
 * gambar, serta input ke layar itu, jadi tiap layar mengurus dirinya sendiri.
 * Semua method dipanggil di thread Swing (EDT). Koordinat memakai ukuran logis
 * GameCanvas.WIDTH x GameCanvas.HEIGHT, lalu GameCanvas menskalakan ke jendela.
 */
public interface Screen {
    /** Dipanggil saat layar ini mulai ditampilkan. */
    default void onEnter() {
    }

    /** Maju dt detik: animasi, partikel, dan sebagainya. */
    void update(double dt);

    void render(Graphics2D g);

    default void keyPressed(KeyEvent e) {
    }

    default void keyReleased(KeyEvent e) {
    }

    default void mouseMoved(double x, double y) {
    }

    default void mousePressed(double x, double y) {
    }
}
