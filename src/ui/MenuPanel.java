package ui;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

import bomb.BombType;

/** Menu utama (Start Game, Map Maker, How to Play, Exit) dan layar cara bermain (F09.1). */
public class MenuPanel extends CanvasPanel implements Screen {
    private static final String[] BG_TILES = {
            "02_destructible_block", "02_destructible_block", "02_destructible_block", "02_destructible_block",
            "01_indestructible_block", "03_walkable_space", "03_walkable_space", "08_lava_tile", "10_dormant"
    };
    private static final int T = 96;

    private final GameFrame frame;
    private final ButtonList menu = new ButtonList();
    private final ButtonList back = new ButtonList();
    private final Embers embers = new Embers(LW, LH, 55);
    private final String[][] tilePattern = new String[(LH / T) + 2][(LW / T) + 2];
    private boolean howTo = false;
    private double time;
    private long last = System.nanoTime();

    public MenuPanel(GameFrame frame) {
        this.frame = frame;
        Random r = new Random(42);
        for (String[] row : tilePattern) {
            for (int i = 0; i < row.length; i++) row[i] = BG_TILES[r.nextInt(BG_TILES.length)];
        }
        menu.add("START GAME", () -> frame.startGame());
        menu.add("MAP MAKER", () -> frame.showMapMaker());
        menu.add("HOW TO PLAY", () -> howTo = true);
        menu.add("EXIT", () -> frame.exit());
        back.add("KEMBALI", () -> howTo = false);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                ButtonList l = howTo ? back : menu;
                setCursor(Cursor.getPredefinedCursor(l.mouseMoved(toLogical(e)) ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                (howTo ? back : menu).mouseClicked(toLogical(e));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        new javax.swing.Timer(16, e -> {
            if (!isShowing()) {
                last = System.nanoTime();
                return;
            }
            long now = System.nanoTime();
            double dt = Math.min((now - last) / 1e9, 0.1);
            last = now;
            time += dt;
            embers.update(dt);
            menu.update(dt);
            back.update(dt);
            repaint();
        }).start();
    }

    public void reset() {
        howTo = false;
        menu.select(0);
    }

    @Override
    public void key(int code, boolean pressed, boolean repeat) {
        if (!pressed) return;
        if (howTo) {
            if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE
                    || code == KeyEvent.VK_BACK_SPACE) {
                Sound.play(Sound.Fx.CLICK);
                howTo = false;
            }
            return;
        }
        switch (code) {
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                menu.move(-1);
                break;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                menu.move(1);
                break;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE:
                menu.activateSelected();
                break;
            case KeyEvent.VK_1:
            case KeyEvent.VK_NUMPAD1:
                menu.activate(0);
                break;
            case KeyEvent.VK_2:
            case KeyEvent.VK_NUMPAD2:
                menu.activate(1);
                break;
            case KeyEvent.VK_3:
            case KeyEvent.VK_NUMPAD3:
                menu.activate(2);
                break;
            case KeyEvent.VK_4:
            case KeyEvent.VK_NUMPAD4:
                menu.activate(3);
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // Gambar
    // ------------------------------------------------------------------

    @Override
    protected void paintCanvas(Graphics2D g) {
        drawBackground(g);
        embers.paint(g);
        if (howTo) {
            drawHowTo(g);
        } else {
            drawMain(g);
        }
    }

    private void drawBackground(Graphics2D g) {
        for (int r = 0; r < tilePattern.length; r++) {
            for (int c = 0; c < tilePattern[r].length; c++) {
                Art.sprite(g, tilePattern[r][c], c * T, r * T, T, T);
            }
        }
        g.setColor(new Color(20, 6, 8, 135));
        g.fillRect(0, 0, LW, LH);
        g.setPaint(new RadialGradientPaint(new Point(LW / 2, LH / 2), LW * 0.62f,
                new float[]{0.45f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 190)}));
        g.fillRect(0, 0, LW, LH);
    }

    private void drawMain(Graphics2D g) {
        // Judul
        Art.titleText(g, "NANGOR", Art.title(92), LW / 2.0, 168, Color.WHITE, new Color(0xFFE9B8), new Color(0x2B0E08), 14f);
        Art.titleText(g, "BLAST", Art.title(176), LW / 2.0, 322, new Color(0xFFC62E), new Color(0xE8460F), new Color(0x2B0E08), 18f);
        // Bom hiasan
        double wob = Math.sin(time * 2.2) * 5;
        Art.bomb(g, 928, 150 + wob, 38, BombType.NORMAL, time);

        Art.text(g, "RED MOUNTAIN  -  KALAHKAN BOSS HADES", Art.body(27), LW / 2.0, 384, Color.WHITE,
                new Color(0x2B0E08), 7f, Art.CENTER);

        // Karakter
        drawCharacter(g, "player/idle", 205, 800, 270, 330, time, false);
        drawCharacter(g, "06_boss", 1078, 805, 330, 330, time + 1.3, true);

        menu.paint(g, LW / 2.0, 440, 410, 66, 22, 33);

        footer(g);
    }

    private void drawCharacter(Graphics2D g, String sprite, double cx, double bottom, double bw, double bh,
                               double t, boolean boss) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new Ellipse2D.Double(cx - bw * 0.42, bottom - 20, bw * 0.84, 38));
        double breathe = 1 + Math.sin(t * 2.4) * 0.018;
        Art.spriteFit(g, sprite, cx, bottom, bw, bh, false, 1f, 1 / breathe * (boss ? 1 : 1), breathe);
    }

    private void footer(Graphics2D g) {
        Art.text(g, "Panah/W S pilih   -   Enter/klik untuk memilih   -   1-4 jalan pintas   -   M suara   -   F11 layar penuh",
                Art.body(17), LW / 2.0, 868, Art.CREAM, new Color(0x2B0E08), 4f, Art.CENTER);
        Art.text(g, "Kelompok K  -  IF2010 Pemrograman Berorientasi Objek 2026",
                Art.body(15), LW / 2.0, 894, new Color(0xE6B98A), new Color(0x2B0E08), 4f, Art.CENTER);
    }

    // ------------------------------------------------------------------
    // Cara bermain
    // ------------------------------------------------------------------

    private void drawHowTo(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fillRect(0, 0, LW, LH);
        Art.panel(g, 110, 50, 1060, 820, 40);

        Art.titleText(g, "CARA BERMAIN", Art.title(54), LW / 2.0, 126, new Color(0xFFD84A), new Color(0xF08A1C), new Color(0x2B0E08), 10f);

        // Kolom kiri: kontrol
        header(g, "KONTROL", 160, 188);
        int y = 232;
        row(g, y, "Gerak (ke bom = tendang)", "W", "A", "S", "D");
        row(g, y += 48, "Pasang bom", "B", "Spasi");
        row(g, y += 48, "Pilih bom", "1", "2", "3");
        row(g, y += 48, "Ledakkan Remote", "Q");
        row(g, y += 48, "Pause / lanjut", "Esc", "P");
        row(g, y += 48, "Ulang (saat pause)", "R");
        row(g, y += 48, "Suara / layar penuh", "M", "F11");

        // Power-up
        header(g, "POWER-UP", 160, 604);
        String[] icons = {"13_power_up_bomb_up", "14_power_up_fire_up", "15_power_up_speed_up",
                "16_power_up_remote_detonator", "17_power_up_heart"};
        String[] names = {"Bomb Up", "Fire Up", "Speed Up", "Remote", "Heart"};
        String[] info = {"+1 bom", "+1 api", "+ cepat", "Q ledak", "+1 nyawa"};
        for (int i = 0; i < icons.length; i++) {
            double x = 160 + i * 98;
            Art.sprite(g, icons[i], x, 624, 66, 66);
            Art.plain(g, names[i], Art.body(15), x + 33, 710, Art.CREAM, Art.CENTER);
            Art.plain(g, info[i], Art.bodyPlain(14), x + 33, 729, new Color(0xE6B98A), Art.CENTER);
        }

        // Kolom kanan: aturan
        int rx = 690;
        header(g, "MISI", rx, 188);
        lines(g, rx, 224, "Kalahkan 5 musuh dan Boss Hades, lalu",
                "masuk ke pintu keluar sebelum waktu", "5:00 habis. Nyawa habis = kalah.");

        header(g, "JENIS BOM", rx, 336);
        lines(g, rx, 372, "Normal: ledakan standar, 3 detik.",
                "Pumped: jangkauan +2, 2x damage ke Boss,", "bisa memecahkan blok baja.",
                "Remote: meledak saat Q ditekan (perlu", "Remote Detonator).");

        header(g, "HADES & LAVA", rx, 536);
        lines(g, rx, 572, "Hades menyerang bila kamu masuk area", "9x9 (garis putus). Lemah setelah Heavy",
                "Punch / Spin. Jauhi kotak merah dan lava", "yang berkedip, ia akan meletus!");

        header(g, "MUSUH", rx, 700);
        lines(g, rx, 732, "Slime patroli atau mengejar bila kamu", "dekat. Sentuhan mengurangi 1 nyawa.");

        back.paint(g, LW / 2.0, 770, 300, 64, 0, 30);
    }

    private void header(Graphics2D g, String s, double x, double y) {
        Art.text(g, s, Art.title(28), x, y, Art.GOLD, new Color(0x2B0E08), 6f, Art.LEFT);
        g.setColor(new Color(255, 201, 40, 90));
        g.fillRect((int) x, (int) y + 10, 440, 3);
    }

    private void lines(Graphics2D g, double x, double y, String... ls) {
        for (int i = 0; i < ls.length; i++) {
            Art.plain(g, ls[i], Art.bodyPlain(20), x, y + i * 27, Art.CREAM, Art.LEFT);
        }
    }

    private void row(Graphics2D g, int y, String desc, String... keys) {
        double x = 160;
        for (String k : keys) {
            double w = Math.max(44, Art.textWidth(g, k, Art.body(20)) + 24);
            RoundRectangle2D r = new RoundRectangle2D.Double(x, y - 28, w, 38, 10, 10);
            g.setColor(new Color(0, 0, 0, 110));
            g.fill(new RoundRectangle2D.Double(x, y - 24, w, 38, 10, 10));
            g.setPaint(new GradientPaint(0, y - 28, new Color(0xFFF1D0), 0, y + 10, new Color(0xD9B67E)));
            g.fill(r);
            g.setColor(new Color(0x7A4A0A));
            g.setStroke(new BasicStroke(2f));
            g.draw(r);
            g.setStroke(new BasicStroke(1f));
            Art.plain(g, k, Art.body(20), x + w / 2, y - 2, new Color(0x3A1A0A), Art.CENTER);
            x += w + 8;
        }
        Art.plain(g, desc, Art.bodyPlain(20), 385, y - 1, Art.CREAM, Art.LEFT);
    }
}
