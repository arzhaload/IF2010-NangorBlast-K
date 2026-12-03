package ui.gui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Layar "How to Play" dengan ikon asli dari game, supaya pemain langsung
 * mengenali benda di peta. Tombol apa pun (atau klik KEMBALI) mengirim satu
 * tombol ke SwingInput, karena Main menunggu satu input lalu kembali ke menu.
 */
public class HowToScreen implements Screen {
    private final GameCanvas canvas;
    private final MenuList back = new MenuList(new String[] { "KEMBALI" }, 240, 50, 0);
    private double time;
    private double enterTime;

    public HowToScreen(GameCanvas canvas) {
        this.canvas = canvas;
        back.layout(GameCanvas.WIDTH / 2.0, 596);
    }

    @Override
    public void onEnter() {
        enterTime = 0;
    }

    @Override
    public void update(double dt) {
        time += dt;
        enterTime += dt;
        back.update(dt);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (enterTime < 0.3) {
            return; // tombol yang dipakai untuk membuka layar ini jangan langsung menutupnya
        }
        Sound.play(Sound.Sfx.CONFIRM);
        canvas.press("x");
    }

    @Override
    public void mouseMoved(double x, double y) {
        back.mouseMoved(x, y);
    }

    @Override
    public void mousePressed(double x, double y) {
        if (back.mousePressed(x, y) >= 0) {
            canvas.press("x");
        }
    }

    @Override
    public void render(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, Theme.c(30, 10, 8), 0, GameCanvas.HEIGHT, Theme.c(70, 18, 8)));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);

        Art.outlinedText(g, "HOW TO PLAY", Art.font(46), GameCanvas.WIDTH / 2f, 62, 0,
                new GradientPaint(0, 20, Theme.c(255, 245, 140), 0, 62, Theme.c(255, 120, 20)), Art.OUTLINE, 8f);

        // Kolom kiri: tujuan dan kontrol
        Art.panel(g, 24, 86, 440, 490, 24, 245);
        header(g, "TUJUAN", 44, 120);
        icon(g, "slime", 44, 134, 34);
        text(g, "Kalahkan 5 musuh", 86, 158);
        icon(g, "hades", 250, 130, 40);
        text(g, "dan Boss Hades", 296, 158);
        icon(g, "exit", 44, 176, 34);
        text(g, "lalu masuk pintu keluar sebelum 5 menit habis.", 86, 200);

        header(g, "KONTROL", 44, 250);
        int y = 268;
        controlRow(g, y, new String[] { "W", "A", "S", "D" }, "atau panah: jalan (ke bom = tendang)");
        controlRow(g, y + 44, new String[] { "B", "SPASI" }, "pasang bom");
        controlRow(g, y + 88, new String[] { "1", "2", "3" }, "pilih bom Normal / Pumped / Remote");
        controlRow(g, y + 132, new String[] { "Q" }, "ledakkan Remote Bomb");
        controlRow(g, y + 176, new String[] { "ESC", "P" }, "pause    R ulang    X ke menu");
        controlRow(g, y + 220, new String[] { "M" }, "suara nyala / mati    F11 layar penuh");

        // Kolom kanan: benda di peta
        Art.panel(g, 484, 86, 452, 490, 24, 245);
        header(g, "BENDA DI PETA", 504, 120);
        y = 132;
        legend(g, "rock", "Batu keras, tidak bisa hancur", y);
        legend(g, "brick", "Block biasa, hancur kena ledakan", y + 42);
        legend(g, "reinforced", "Block baja, hanya hancur oleh Pumped Bomb", y + 84);
        legend(g, "lava", "Lava! Kedip kuning = akan menyembur", y + 126);
        legend(g, "bomb", "Normal Bomb: meledak 3 detik", y + 168);
        legend(g, "bomb_pumped", "Pumped: lebih jauh & 2x damage ke Hades", y + 210);
        legend(g, "bomb_remote", "Remote: meledak saat kamu tekan Q", y + 252);

        header(g, "POWER-UP", 504, y + 318);
        String[] pu = { "pu_bomb", "fire", "skate", "pu_remote", "pu_heart" };
        String[] label = { "+1 Bom", "Api +1", "Cepat", "Remote", "Nyawa" };
        for (int i = 0; i < pu.length; i++) {
            double x = 512 + i * 84;
            double bob = Math.sin(time * 3 + i) * 3;
            icon(g, pu[i], (int) x + 12, (int) (y + 330 + bob), 44);
            Art.outlinedText(g, label[i], Art.font(13), (float) x + 34, y + 396, 0, Art.CREAM, Art.OUTLINE, 3f);
        }

        back.render(g, time);
        Art.outlinedText(g, "Tekan tombol apa saja untuk kembali", Art.font(12), GameCanvas.WIDTH / 2f,
                GameCanvas.HEIGHT - 10, 0, Theme.c(255, 230, 200, 200), Theme.c(0, 0, 0, 150), 2f);
    }

    private void header(Graphics2D g, String text, int x, int y) {
        Art.outlinedText(g, text, Art.font(20), x, y, -1, Art.GOLD, Art.OUTLINE, 4f);
    }

    private void text(Graphics2D g, String text, int x, int y) {
        Art.outlinedText(g, text, Art.font(15), x, y, -1, Art.CREAM, Art.OUTLINE, 3f);
    }

    private void icon(Graphics2D g, String name, int x, int y, int size) {
        BufferedImage img = Art.scaled(name, size, size);
        if (img != null) {
            g.drawImage(img, x, y, null);
        }
    }

    private void legend(Graphics2D g, String name, String text, int y) {
        icon(g, name, 504, y, 36);
        text(g, text, 552, y + 25);
    }

    private void controlRow(Graphics2D g, int y, String[] keys, String text) {
        double x = 44;
        for (String k : keys) {
            double w = Math.max(34, Art.textWidth(g, k, Art.font(14)) + 18);
            g.setColor(Art.OUTLINE);
            g.fill(new RoundRectangle2D.Double(x, y + 4, w, 32, 8, 8));
            g.setColor(Theme.c(235, 225, 210));
            g.fill(new RoundRectangle2D.Double(x + 2, y, w - 4, 30, 7, 7));
            g.setColor(Theme.c(255, 255, 255));
            g.fill(new RoundRectangle2D.Double(x + 5, y + 3, w - 10, 12, 5, 5));
            Art.outlinedText(g, k, Art.font(14), (float) (x + w / 2), y + 21, 0, Art.OUTLINE, Art.OUTLINE, 0f);
            x += w + 6;
        }
        text(g, text, (int) x + 8, y + 22);
    }
}
