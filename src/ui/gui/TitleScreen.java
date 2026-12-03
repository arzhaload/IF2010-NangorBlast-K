package ui.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Layar judul. Tombol menu tidak memanggil GameEngine: memilih START GAME
 * mengirim "1" ke SwingInput, sama seperti menekan tombol 1 di keyboard, jadi
 * alur menu dan validasinya tetap ditangani Main (F09.1) tanpa perubahan.
 */
public class TitleScreen implements Screen {
    private static final String[] TILE_PATTERN = { "rock", "rock", "grate", "rock", "lava", "rock", "brick", "rock" };

    private final GameCanvas canvas;
    private final MenuList menu = new MenuList(new String[] { "START GAME", "MAP MAKER", "HOW TO PLAY", "EXIT" },
            300, 50, 12);
    private final Fx embers = new Fx();
    private final Random random = new Random();
    private String message;
    private double messageTime;
    private double enterTime;
    private double time;
    private BufferedImage overlay; // gradasi gelap + vignette, dibuat sekali
    private BufferedImage glowImage;

    public TitleScreen(GameCanvas canvas) {
        this.canvas = canvas;
        menu.layout(GameCanvas.WIDTH / 2.0, 308);
    }

    public void setMessage(String text) {
        message = text;
        messageTime = text == null ? 0 : 3.5;
    }

    @Override
    public void onEnter() {
        enterTime = 0;
        Sound.music(Sound.Music.TITLE);
    }

    @Override
    public void update(double dt) {
        time += dt;
        enterTime += dt;
        messageTime = Math.max(0, messageTime - dt);
        menu.update(dt);
        embers.update(dt);
        if (random.nextDouble() < dt * 14) {
            embers.rise(random.nextDouble() * GameCanvas.WIDTH, GameCanvas.HEIGHT + 10,
                    random.nextBoolean() ? Theme.c(255, 140, 40) : Theme.c(255, 210, 90),
                    2 + random.nextDouble() * 4, 5 + random.nextDouble() * 4);
        }
        if (random.nextDouble() < dt * 20) { // percikan sumbu bom di logo
            embers.burst(fuseX(), fuseY(), 1, Theme.c(255, 220, 90), 90, 4, 0.35, 0, Fx.SPARK);
        }
    }

    private double fuseX() {
        return GameCanvas.WIDTH / 2.0 + 236;
    }

    private double fuseY() {
        return 92 + Math.sin(time * 2) * 4;
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        int chosen = menu.keyPressed(e);
        if (chosen >= 0) {
            canvas.press(String.valueOf(chosen + 1));
            return;
        }
        if (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN || code == KeyEvent.VK_W || code == KeyEvent.VK_S) {
            return;
        }
        if (code == KeyEvent.VK_ESCAPE) {
            menu.select(3);
            Sound.play(Sound.Sfx.SELECT);
            return;
        }
        char c = e.getKeyChar();
        if (c >= '1' && c <= '4') { // jalan pintas keyboard; tombol lain diabaikan (di GUI tidak perlu pesan "tidak valid")
            menu.select(c - '1');
            Sound.play(Sound.Sfx.CONFIRM);
            canvas.press(String.valueOf(c));
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        menu.mouseMoved(x, y);
    }

    @Override
    public void mousePressed(double x, double y) {
        int chosen = menu.mousePressed(x, y);
        if (chosen >= 0) {
            canvas.press(String.valueOf(chosen + 1));
        }
    }

    @Override
    public void render(Graphics2D g) {
        drawBackground(g);
        embers.renderParticles(g);
        drawCharacters(g);
        drawLogo(g);

        double menuIn = Art.easeOut(Math.min(1, Math.max(0, (enterTime - 0.25) / 0.4)));
        g.setComposite(AlphaComposite.SrcOver.derive((float) menuIn));
        AffineTransform old = g.getTransform();
        g.translate(0, 30 * (1 - menuIn));
        menu.render(g, time);
        g.setTransform(old);
        g.setComposite(AlphaComposite.SrcOver);

        if (messageTime > 0 && message != null) {
            double a = Math.min(1, messageTime / 0.4);
            double shakeX = messageTime > 3.2 ? Math.sin(time * 70) * 5 : 0;
            g.setComposite(AlphaComposite.SrcOver.derive((float) a));
            float w = Art.textWidth(g, message, Art.font(16)) + 40;
            Art.panel(g, GameCanvas.WIDTH / 2.0 - w / 2 + shakeX, 562, w, 40, 18, 240);
            Art.outlinedText(g, message, Art.font(16), (float) (GameCanvas.WIDTH / 2.0 + shakeX), 588, 0,
                    Theme.c(255, 150, 120), Art.OUTLINE, 3f);
            g.setComposite(AlphaComposite.SrcOver);
        }

        Art.outlinedText(g, "Panah/W S pilih   -   Enter/klik untuk memilih   -   1 2 3 4 jalan pintas   -   M suara   -   F11 layar penuh",
                Art.font(13), GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT - 34, 0, Theme.c(255, 235, 210, 220),
                Theme.c(0, 0, 0, 170), 3f);
        Art.outlinedText(g, "Kelompok K  -  IF2010 Pemrograman Berorientasi Objek 2026", Art.font(11),
                GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT - 14, 0, Theme.c(255, 220, 190, 150),
                Theme.c(0, 0, 0, 140), 2f);
    }

    private void drawBackground(Graphics2D g) {
        int size = 64;
        double scrollX = time * 12; // latar bergeser pelan dan mulus (tanpa lompatan)
        double scrollY = time * 6;
        int baseC = (int) Math.floor(scrollX / size);
        int baseR = (int) Math.floor(scrollY / size);
        double fracX = scrollX - baseC * size;
        double fracY = scrollY - baseR * size;
        for (int r = -1; r * size < GameCanvas.HEIGHT + size; r++) {
            for (int c = -1; c * size < GameCanvas.WIDTH + size; c++) {
                int worldR = r - baseR;
                int worldC = c - baseC;
                String name = TILE_PATTERN[Math.floorMod(worldR * 3 + worldC * 5, TILE_PATTERN.length)];
                BufferedImage img = Art.scaled(name, size, size);
                int x = (int) (c * size + fracX);
                int y = (int) (r * size + fracY);
                if (img != null) {
                    g.drawImage(img, x, y, null);
                } else {
                    g.setColor(Theme.c(90, 30, 20));
                    g.fillRect(x, y, size, size);
                }
            }
        }
        if (overlay == null) {
            overlay = new BufferedImage(GameCanvas.WIDTH, GameCanvas.HEIGHT, BufferedImage.TYPE_INT_ARGB);
            Graphics2D o = overlay.createGraphics();
            o.setPaint(new GradientPaint(0, 0, Theme.c(15, 3, 2, 225), 0, GameCanvas.HEIGHT, Theme.c(50, 8, 2, 200)));
            o.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
            o.setPaint(new RadialGradientPaint(GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT / 2f, GameCanvas.WIDTH * 0.7f,
                    new float[] { 0.55f, 1f }, new Color[] { Theme.c(0, 0, 0, 0), Theme.c(0, 0, 0, 200) }));
            o.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
            o.dispose();
            glowImage = new BufferedImage(GameCanvas.WIDTH, 300, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gl = glowImage.createGraphics();
            gl.setPaint(new RadialGradientPaint(GameCanvas.WIDTH / 2f, 380f, 520f, new float[] { 0f, 1f },
                    new Color[] { Theme.c(255, 90, 0, 255), Theme.c(255, 60, 0, 0) }));
            gl.fillRect(0, 0, GameCanvas.WIDTH, 300);
            gl.dispose();
        }
        g.drawImage(overlay, 0, 0, null);
        float glow = (float) (0.35 + 0.1 * Math.sin(time * 1.3));
        g.setComposite(AlphaComposite.SrcOver.derive(glow));
        g.drawImage(glowImage, 0, GameCanvas.HEIGHT - 300, null);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private void drawLogo(Graphics2D g) {
        double pop = Art.easeOutBack(Math.min(1, enterTime / 0.6));
        double bob = Math.sin(time * 2) * 4;
        AffineTransform old = g.getTransform();
        g.translate(GameCanvas.WIDTH / 2.0, 150 + bob);
        g.scale(pop, pop);

        BufferedImage bomb = Art.scaled("bomb", 96, 96);
        if (bomb != null) {
            AffineTransform t = g.getTransform();
            g.rotate(Math.sin(time * 2.4) * 0.12, 210, -40);
            g.drawImage(bomb, 170, -105, 84, 84, null);
            g.setTransform(t);
        }
        Art.outlinedText(g, "NANGOR", Art.font(58), 0, -48, 0,
                new GradientPaint(0, -100, Theme.c(255, 250, 225), 0, -48, Theme.c(255, 205, 120)), Art.OUTLINE,
                10f);
        Art.outlinedText(g, "BLAST", Art.font(104), 0, 40, 0,
                new GradientPaint(0, -40, Theme.c(255, 240, 110), 0, 40, Theme.c(255, 90, 10)), Art.OUTLINE, 14f);
        Art.outlinedText(g, "RED MOUNTAIN  -  KALAHKAN BOSS HADES", Art.font(17), 0, 78, 0, Art.CREAM, Art.OUTLINE, 4f);
        g.setTransform(old);
    }

    private void drawCharacters(Graphics2D g) {
        double slide = Art.easeOut(Math.min(1, enterTime / 0.7));
        BufferedImage deeper = Art.scaled("deeper", 220, 220);
        BufferedImage hades = Art.scaled("hades", 260, 260);
        double dx = 150 - 260 * (1 - slide);
        double dy = 600 + Math.abs(Math.sin(time * 3)) * -6;
        g.setColor(Theme.c(0, 0, 0, 110));
        g.fill(new Ellipse2D.Double(dx - 70, dy - 14, 140, 28));
        if (deeper != null) {
            Art.sprite(g, deeper, dx, dy, 210, 210, false);
        }
        double hx = GameCanvas.WIDTH - 150 + 260 * (1 - slide);
        double hy = 590 + Math.sin(time * 2.2) * 8;
        float pulse = (float) (0.5 + 0.5 * Math.sin(time * 3));
        g.setPaint(new RadialGradientPaint((float) hx, (float) (hy - 120), 170f, new float[] { 0f, 1f },
                new Color[] { Theme.c(255, 80, 20, (int) (90 + 70 * pulse)), Theme.c(255, 40, 0, 0) }));
        g.fill(new Ellipse2D.Double(hx - 170, hy - 290, 340, 340));
        g.setColor(Theme.c(0, 0, 0, 110));
        g.fill(new Ellipse2D.Double(hx - 90, hy - 4, 180, 30));
        if (hades != null) {
            Art.sprite(g, hades, hx, hy, 250, 250, false);
        }
    }
}
