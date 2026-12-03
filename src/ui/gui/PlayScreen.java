package ui.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import core.GameState;

/**
 * Layar permainan bonus GUI dengan tampilan 3/4 (2.5D): block punya sisi atas dan
 * sisi depan sehingga terlihat bervolume, karakter punya bayangan, dan semua
 * gerakan dianimasikan halus di antara snapshot.
 *
 * Layar ini tidak pernah mengubah dunia permainan. Ia hanya membaca WorldSnapshot,
 * membandingkannya dengan snapshot sebelumnya untuk mendeteksi kejadian (bom
 * dipasang, block hancur, musuh kalah, ...), lalu menampilkan efek dan suara.
 * Perintah ke game dikirim lewat SwingInput, sama seperti tombol keyboard.
 */
public class PlayScreen implements Screen {
    // Ukuran papan (piksel logis)
    private static final int TW = 56;  // lebar tile
    private static final int TD = 44;  // kedalaman tile (sisi atas yang terlihat)
    private static final int WH = 18;  // tinggi sisi depan block
    private static final int HUD_H = 84;
    private static final int BOARD_Y = HUD_H + WH + 14;
    private static final int BAR_Y = 572;

    // Kamera miring: papan digambar rata ke boardLayer, lalu ditekuk per potongan horizontal.
    // Baris belakang lebih sempit & lebih pendek (PERSP_BACK, VY_BACK), baris depan sedikit lebih lebar.
    // TILT = 0.0 -> tampilan rata seperti semula (default). 0.3 = sedikit miring, 1.0 = diorama penuh.
    private static final double TILT = 0.0;
    private static final double PERSP_BACK = 1 - 0.22 * TILT;
    private static final double PERSP_FRONT = 1 + 0.04 * TILT;
    private static final double VY_BACK = 1 - 0.38 * TILT;
    private static final double VY_FRONT = 1 - 0.07 * TILT;
    private static final int STRIP = 3;
    private static final int STAGE_DEPTH = 26; // tebal "tebing" depan panggung
    private static final String[] ENEMY_SPRITES = { "slime" };

    private static final double NORMAL_FUSE = 3.0;
    private static final double PUMPED_FUSE = 4.5;
    private static final double BLAST_TIME = 0.5;

    private final GameCanvas canvas;
    private final Fx fx = new Fx();
    private final Fx ambient = new Fx();
    private final Random random = new Random();
    private final MenuList pauseMenu = new MenuList(new String[] { "LANJUTKAN", "ULANGI", "MENU UTAMA" }, 270, 50, 14);
    private final MenuList resultMenu = new MenuList(new String[] { "MAIN LAGI", "MENU UTAMA" }, 270, 52, 14);

    /** Karakter yang bergerak: posisi tampilan (pecahan tile) mengejar posisi asli. */
    private static final class Actor {
        double x, y, fromX, fromY, toX, toY, t, dur = 0.2;
        boolean flip;
        double hitFlash;
        double squash;
        private static int nextLook;
        /** Variasi gambar musuh (oranye / penguin / pink), tetap selama musuh itu hidup. */
        final int look = nextLook++ % 3;

        Actor(double x, double y) {
            this.x = x;
            this.y = y;
            fromX = toX = x;
            fromY = toY = y;
        }

        void target(int tx, int ty, double speed) {
            target(tx, ty, speed, 1.0);
        }

        /** factor < 1: animasi lebih cepat dari jeda gerak, jadi tampilan tidak tertinggal dari input. */
        void target(int tx, int ty, double speed, double factor) {
            if (tx == toX && ty == toY) {
                return;
            }
            if (Math.abs(tx - x) + Math.abs(ty - y) > 1.6) { // pindah jauh (respawn): langsung pindah
                x = fromX = toX = tx;
                y = fromY = toY = ty;
                t = dur;
                return;
            }
            if (tx != toX) {
                flip = tx < toX;
            }
            fromX = x;
            fromY = y;
            toX = tx;
            toY = ty;
            t = 0;
            dur = Math.max(0.06, Math.min(0.7, (speed > 0 ? 1.0 / speed : 0.2) * factor));
        }

        void update(double dt) {
            t += dt;
            double k = Math.min(1, t / dur);
            x = fromX + (toX - fromX) * k;
            y = fromY + (toY - fromY) * k;
            hitFlash = Math.max(0, hitFlash - dt * 4);
            squash = Math.max(0, squash - dt * 5);
        }

        boolean moving() {
            return t < dur;
        }
    }

    private WorldSnapshot snap;
    private WorldSnapshot prev;
    private Actor player;
    private final List<Actor> enemies = new ArrayList<>();
    private Actor boss;
    private final Map<Integer, Double> bombBirth = new HashMap<>(); // kunci = id bomb (bukan posisi, karena bomb bisa ditendang)
    private final Set<Integer> slidingBombs = new HashSet<>();
    private final Map<Integer, double[]> bombDraw = new HashMap<>(); // posisi tampilan bomb (tile, pecahan) untuk animasi luncur
    private static final double BOMB_SLIDE_SPEED = 1 / bomb.Bomb.SLIDE_INTERVAL; // tile per detik
    private final Map<String, Double> blastBirth = new HashMap<>();
    private final Map<String, Double> powerBirth = new HashMap<>();

    private double time;      // waktu tampilan (selalu berjalan)
    private double playTime;  // hanya berjalan saat PLAYING, untuk sumbu bom
    private double shake;
    private double hurt;
    private double intro;
    private double displayScore;
    private double bossBarTrail;
    private String toast;
    private double toastTime;
    private int lastBossPhase = 1;
    private boolean wasExitOpen;
    private boolean wasBossWarning;

    private BufferedImage floorCache; // lantai + lava + bayangan block, dibuat ulang hanya bila block berubah
    private int floorKey;
    private WorldSnapshot result; // tidak null setelah game selesai
    private double resultTime;
    private BufferedImage background;
    private BufferedImage boardLayer;
    private int[] warpSrc;       // batas atas potongan di boardLayer
    private int[] warpDst;       // batas atas potongan di layar
    private int warpKey = -1;
    private int boardTopScreen;  // posisi layar tepi atas papan (untuk dekorasi)
    private int boardBottomScreen;

    public PlayScreen(GameCanvas canvas) {
        this.canvas = canvas;
    }

    /** Dipanggil saat permainan baru dimulai (Start Game atau Main Lagi). */
    public void newGame() {
        result = null;
        snap = null;
        prev = null;
        player = null;
        boss = null;
        enemies.clear();
        bombBirth.clear();
        blastBirth.clear();
        powerBirth.clear();
        fx.clear();
        intro = 1.6;
        hurt = 0;
        shake = 0;
        toast = null;
        displayScore = 0;
        bossBarTrail = 1;
        lastBossPhase = 1;
        wasExitOpen = false;
        wasBossWarning = false;
        pauseMenu.select(0);
        Sound.music(Sound.Music.GAME);
    }

    public void showResult(WorldSnapshot finalState) {
        if (result != null) {
            return;
        }
        result = finalState;
        resultTime = 0;
        resultMenu.select(0);
        canvas.input().releaseAll();
        Sound.music(Sound.Music.NONE);
        boolean win = finalState.state == GameState.WIN;
        Sound.play(win ? Sound.Sfx.WIN : Sound.Sfx.LOSE);
        if (win) {
            for (int i = 0; i < 6; i++) {
                fx.burst(GameCanvas.WIDTH / 2.0 + (i - 2.5) * 120, 140, 30, confettiColor(i), 420, 9, 2.2, 380,
                        Fx.CHUNK);
            }
        }
    }

    @Override
    public void onEnter() {
        if (result == null) {
            Sound.music(Sound.Music.GAME);
        }
    }

    // ------------------------------------------------------------------
    // Update: ambil snapshot baru dan deteksi kejadian
    // ------------------------------------------------------------------

    @Override
    public void update(double dt) {
        time += dt;
        WorldSnapshot latest = canvas.latestSnapshot();
        if (latest != null && latest != snap && (snap == null || latest.createdAt >= snap.createdAt)) {
            prev = snap;
            snap = latest;
            onSnapshot();
        }
        if (snap != null && snap.state == GameState.PLAYING && result == null) {
            playTime += dt;
        }
        if (player != null) {
            player.update(dt);
        }
        for (Actor a : enemies) {
            a.update(dt);
        }
        easeBombs(dt);
        if (boss != null) {
            boss.update(dt);
        }
        fx.update(dt);
        ambient.update(dt);
        shake = Math.max(0, shake - dt * 30);
        hurt = Math.max(0, hurt - dt * 1.8);
        intro = Math.max(0, intro - dt);
        toastTime = Math.max(0, toastTime - dt);
        pauseMenu.update(dt);
        resultMenu.update(dt);
        if (result != null) {
            resultTime += dt;
        }
        if (snap != null) {
            displayScore += (snap.score - displayScore) * Math.min(1, dt * 8);
            double bossFrac = snap.bossMaxHealth == 0 ? 0 : (double) snap.bossHealth / snap.bossMaxHealth;
            bossBarTrail = bossBarTrail > bossFrac ? Math.max(bossFrac, bossBarTrail - dt * 0.6) : bossFrac;
            spawnAmbient(dt);
        }
    }

    private void onSnapshot() {
        WorldSnapshot s = snap;
        boolean restarted = prev != null && (s.score < prev.score || s.timer > prev.timer + 1);
        if (prev == null || restarted) {
            resetActors(s);
            if (restarted) {
                fx.clear();
                intro = 1.2;
                showToast("ULANG DARI AWAL!");
            }
            return;
        }

        // Player
        player.target(s.playerX, s.playerY, s.playerSpeed, 0.55);
        if (s.lives < prev.lives) {
            hurt = 1;
            shake = Math.max(shake, 7);
            player.hitFlash = 1;
            Sound.play(Sound.Sfx.HURT);
            fx.text("-1", screenX(player.x), footY(player.y) - 60, Theme.c(255, 90, 80), 26);
        }

        matchEnemies(s);

        // Boss
        if (s.bossAlive) {
            if (boss == null) {
                boss = new Actor(s.bossX, s.bossY);
            }
            boss.target(s.bossX, s.bossY, 2.5);
            if (s.bossHealth < prev.bossHealth) {
                boss.hitFlash = 1;
                shake = Math.max(shake, 6);
                Sound.play(Sound.Sfx.BOSS_HIT);
                fx.text("-" + (prev.bossHealth - s.bossHealth), screenX(boss.x), footY(boss.y) - 96,
                        Theme.c(255, 230, 90), 30);
            }
            if (s.bossPhase > lastBossPhase) {
                showToast("HADES MARAH! FASE " + s.bossPhase);
                shake = Math.max(shake, 8);
            }
            lastBossPhase = s.bossPhase;
            if (s.bossWarning && !wasBossWarning) {
                Sound.play(Sound.Sfx.WARNING);
            }
            wasBossWarning = s.bossWarning;
        } else if (prev.bossAlive) {
            double bx = screenX(boss != null ? boss.x : s.bossX);
            double by = footY(boss != null ? boss.y : s.bossY) - 40;
            fx.burst(bx, by, 80, Theme.c(255, 140, 30), 520, 10, 1.2, 250, Fx.CHUNK);
            fx.burst(bx, by, 50, Theme.c(90, 70, 80), 300, 16, 1.4, 0, Fx.CIRCLE);
            fx.text("+500", bx, by - 50, Art.GOLD, 40);
            shake = 16;
            Sound.play(Sound.Sfx.BOSS_DOWN);
            showToast("HADES KALAH!");
            boss = null;
        }

        detectBombs(s);
        detectBlasts(s);
        detectBlocks(s);
        detectPowerUps(s);

        if (s.exitOpen() && !wasExitOpen) {
            Sound.play(Sound.Sfx.DOOR);
            showToast("PINTU KELUAR TERBUKA! Menuju X");
            fx.burst(screenX(s.exitX), footY(s.exitY) - 30, 40, Theme.c(120, 255, 190), 260, 8, 1.2, 0,
                    Fx.SPARK);
        }
        wasExitOpen = s.exitOpen();
    }

    private void resetActors(WorldSnapshot s) {
        player = new Actor(s.playerX, s.playerY);
        enemies.clear();
        for (WorldSnapshot.Thing e : s.enemies) {
            enemies.add(new Actor(e.x, e.y));
        }
        boss = s.bossAlive ? new Actor(s.bossX, s.bossY) : null;
        bombBirth.clear();
        blastBirth.clear();
        powerBirth.clear();
        wasExitOpen = s.exitOpen();
        lastBossPhase = s.bossPhase;
        displayScore = s.score;
        bossBarTrail = s.bossMaxHealth == 0 ? 0 : (double) s.bossHealth / s.bossMaxHealth;
    }

    /** Cocokkan musuh baru dengan musuh lama berdasarkan jarak (list bisa bergeser saat ada yang kalah). */
    private void matchEnemies(WorldSnapshot s) {
        List<Actor> old = new ArrayList<>(enemies);
        List<Actor> matched = new ArrayList<>();
        for (WorldSnapshot.Thing e : s.enemies) {
            Actor best = null;
            double bestD = 1.01;
            for (Actor a : old) {
                double d = Math.abs(a.toX - e.x) + Math.abs(a.toY - e.y);
                if (d <= bestD) {
                    bestD = d;
                    best = a;
                }
            }
            if (best == null) {
                best = new Actor(e.x, e.y);
            } else {
                old.remove(best);
            }
            best.target(e.x, e.y, e.speed);
            matched.add(best);
        }
        for (Actor gone : old) { // musuh yang hilang = kalah
            double x = screenX(gone.x);
            double y = footY(gone.y) - 22;
            fx.burst(x, y, 26, Theme.c(255, 160, 60), 260, 9, 0.7, 300, Fx.CIRCLE);
            fx.burst(x, y, 12, Color.WHITE, 200, 6, 0.4, 0, Fx.SPARK);
            fx.text("+100", x, y - 30, Art.GOLD, 26);
            Sound.play(Sound.Sfx.ENEMY_DOWN);
        }
        enemies.clear();
        enemies.addAll(matched);
    }

    /**
     * Engine memindahkan bomb satu tile sekaligus; di sini posisi tampilannya dikejar
     * dengan kecepatan tetap supaya bomb yang ditendang terlihat meluncur mulus (B02).
     */
    private void easeBombs(double dt) {
        if (snap == null) {
            return;
        }
        Set<Integer> alive = new HashSet<>();
        for (WorldSnapshot.Thing b : snap.bombs) {
            alive.add(b.id);
            double[] p = bombDraw.get(b.id);
            if (p == null || Math.abs(p[0] - b.x) + Math.abs(p[1] - b.y) > 2.5) {
                bombDraw.put(b.id, new double[] { b.x, b.y }); // bomb baru / lompatan jauh: langsung di tempat
                continue;
            }
            double step = BOMB_SLIDE_SPEED * dt;
            p[0] += Math.max(-step, Math.min(step, b.x - p[0]));
            p[1] += Math.max(-step, Math.min(step, b.y - p[1]));
        }
        bombDraw.keySet().retainAll(alive);
    }

    private void detectBombs(WorldSnapshot s) {
        Set<Integer> now = new HashSet<>();
        Set<Integer> sliding = new HashSet<>();
        for (WorldSnapshot.Thing b : s.bombs) {
            now.add(b.id);
            if (!bombBirth.containsKey(b.id)) {
                bombBirth.put(b.id, playTime);
                Sound.play(Sound.Sfx.PLACE);
                fx.burst(screenX(b.x), footY(b.y) - 4, 10, Theme.c(200, 190, 170), 90, 7, 0.4, 0, Fx.CIRCLE);
            }
            if (b.dx != 0 || b.dy != 0) {
                sliding.add(b.id);
                if (!slidingBombs.contains(b.id)) { // baru saja ditendang (B02)
                    Sound.play(Sound.Sfx.SELECT);
                    showToast("TENDANG!");
                    fx.burst(screenX(b.x - b.dx), footY(b.y - b.dy) - 4, 12, Theme.c(200, 190, 170), 140, 8, 0.45, 0, Fx.CIRCLE);
                }
                double[] p = bombDraw.get(b.id);
                if (p != null) { // debu di belakang bomb yang meluncur
                    fx.burst(screenX(p[0]), footY(p[1]) - 2, 2, Theme.c(200, 190, 170), 40, 5, 0.3, 0, Fx.CIRCLE);
                }
            }
        }
        bombBirth.keySet().retainAll(now);
        slidingBombs.clear();
        slidingBombs.addAll(sliding);
    }

    private void detectBlasts(WorldSnapshot s) {
        Set<String> now = new HashSet<>();
        boolean newBlast = false;
        for (WorldSnapshot.Blast b : s.blasts) {
            String key = b.cx + "," + b.cy;
            now.add(key);
            if (!blastBirth.containsKey(key)) {
                blastBirth.put(key, time);
                newBlast = true;
                for (int[] t : b.tiles) {
                    double x = screenX(t[0]);
                    double y = footY(t[1]) - 18;
                    fx.burst(x, y, 6, Theme.c(255, 200, 60), 260, 6, 0.5, 0, Fx.SPARK);
                    fx.burst(x, y, 3, Theme.c(110, 90, 90), 60, 18, 0.9, -40, Fx.CIRCLE);
                }
                shake = Math.max(shake, 5 + Math.min(8, b.tiles.size() * 0.5));
            }
        }
        blastBirth.keySet().retainAll(now);
        if (newBlast) {
            Sound.play(Sound.Sfx.EXPLODE);
        }
    }

    private void detectBlocks(WorldSnapshot s) {
        for (int r = 0; r < s.rows && r < prev.rows; r++) {
            for (int c = 0; c < s.cols && c < prev.cols; c++) {
                if (prev.blocks[r][c] != 0 && s.blocks[r][c] == 0) {
                    Color color = prev.blocks[r][c] == 'R' ? Theme.c(170, 165, 185) : Theme.c(95, 105, 140);
                    double x = screenX(c);
                    double y = footY(r) - 20;
                    fx.burst(x, y, 18, color, 300, 9, 0.9, 520, Fx.CHUNK);
                    fx.burst(x, y, 8, Theme.c(150, 130, 120), 80, 20, 0.8, -20, Fx.CIRCLE);
                }
            }
        }
    }

    private void detectPowerUps(WorldSnapshot s) {
        Set<String> now = new HashSet<>();
        for (WorldSnapshot.Thing p : s.powerUps) {
            String key = p.x + "," + p.y + p.symbol;
            now.add(key);
            if (!powerBirth.containsKey(key)) {
                powerBirth.put(key, time);
            }
        }
        for (WorldSnapshot.Thing p : prev.powerUps) {
            String key = p.x + "," + p.y + p.symbol;
            boolean gone = !now.contains(key);
            boolean taken = Math.abs(s.playerX - p.x) + Math.abs(s.playerY - p.y) <= 1;
            if (gone && taken) {
                double x = screenX(p.x);
                double y = footY(p.y) - 30;
                fx.burst(x, y, 24, Art.GOLD, 220, 7, 0.7, 0, Fx.SPARK);
                fx.text(powerUpLabel(p.symbol), x, y - 20, Theme.c(150, 255, 160), 24);
                Sound.play(Sound.Sfx.PICKUP);
                if (p.symbol == 'r') {
                    showToast("REMOTE BOMB TERBUKA! Tekan 3, ledakkan dengan Q");
                }
            }
        }
        powerBirth.keySet().retainAll(now);
    }

    private void spawnAmbient(double dt) {
        if (random.nextDouble() < dt * 6) { // bara api melayang dari bawah layar
            ambient.rise(random.nextDouble() * GameCanvas.WIDTH, GameCanvas.HEIGHT + 10, Theme.c(255, 120, 40),
                    3 + random.nextDouble() * 3, 4 + random.nextDouble() * 3);
        }
        for (int r = 0; r < snap.rows; r++) {
            for (int c = 0; c < snap.cols; c++) {
                if (snap.tiles[r][c] == '^' && random.nextDouble() < dt * 10) {
                    fx.rise(screenX(c), footY(r) - 10, Theme.c(255, 170, 60), 5, 0.9);
                }
            }
        }
        if (snap.exitOpen() && snap.exitX >= 0 && random.nextDouble() < dt * 8) {
            fx.rise(screenX(snap.exitX), footY(snap.exitY) - 8, Theme.c(140, 255, 200), 4, 1.0);
        }
    }

    private void showToast(String text) {
        toast = text;
        toastTime = 2.6;
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    @Override
    public void keyPressed(KeyEvent e) {
        if (result != null) {
            if (resultTime < 0.6) {
                return; // cegah tombol yang masih ditahan langsung melewati layar hasil
            }
            int chosen = resultMenu.keyPressed(e);
            if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                chosen = 1;
            }
            onResultChoice(chosen);
            return;
        }
        if (snap != null && snap.state == GameState.PAUSED) {
            int code = e.getKeyCode();
            if (code == KeyEvent.VK_ESCAPE || code == KeyEvent.VK_P) {
                canvas.press("p");
                return;
            }
            onPauseChoice(pauseMenu.keyPressed(e));
            return;
        }
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            pauseMenu.select(0);
            canvas.press("p");
            return;
        }
        if (e.getKeyCode() == KeyEvent.VK_P) {
            pauseMenu.select(0);
        }
        canvas.input().keyPressed(e);
    }

    @Override
    public void keyReleased(KeyEvent e) {
        canvas.input().keyReleased(e);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (result != null) {
            resultMenu.mouseMoved(x, y);
        } else if (snap != null && snap.state == GameState.PAUSED) {
            pauseMenu.mouseMoved(x, y);
        }
    }

    @Override
    public void mousePressed(double x, double y) {
        if (result != null) {
            if (resultTime >= 0.6) {
                onResultChoice(resultMenu.mousePressed(x, y));
            }
        } else if (snap != null && snap.state == GameState.PAUSED) {
            onPauseChoice(pauseMenu.mousePressed(x, y));
        }
    }

    private void onPauseChoice(int chosen) {
        switch (chosen) {
            case 0:
                canvas.press("p");
                break;
            case 1:
                canvas.press("r");
                break;
            case 2:
                canvas.input().releaseAll();
                canvas.press("x");
                break;
            default:
                break;
        }
    }

    private void onResultChoice(int chosen) {
        if (chosen == 0) {
            canvas.playAgain();
        } else if (chosen == 1) {
            canvas.press("x");
        }
    }

    // ------------------------------------------------------------------
    // Koordinat layar
    // ------------------------------------------------------------------

    private int boardX() {
        int cols = snap == null ? 14 : snap.cols;
        return (GameCanvas.WIDTH - cols * TW) / 2;
    }

    private double screenX(double tileX) {
        return boardX() + (tileX + 0.5) * TW;
    }

    /** Titik "kaki" di dalam tile: tempat karakter berdiri. */
    private double footY(double tileY) {
        return BOARD_Y + tileY * TD + TD * 0.8;
    }

    // ------------------------------------------------------------------
    // Gambar
    // ------------------------------------------------------------------

    private static final boolean PERF = Boolean.getBoolean("nb.perf");
    private long perfStart, perfSum;
    private int perfCount;

    private void perfFrame(long ns) {
        perfSum += ns;
        if (++perfCount == 120) {
            System.err.printf("[perf] render rata-rata %.2f ms%n", perfSum / 120 / 1e6);
            perfSum = 0;
            perfCount = 0;
        }
    }

    @Override
    public void render(Graphics2D g) {
        perfStart = System.nanoTime();
        drawBackground(g);
        ambient.renderParticles(g);
        if (snap == null) {
            Art.outlinedText(g, "MEMUAT...", Art.font(32), GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT / 2f, 0,
                    Art.CREAM, Art.OUTLINE, 5f);
            return;
        }
        WorldSnapshot s = result != null ? result : snap;

        if (TILT <= 0) { // tampilan rata (tanpa kamera miring)
            AffineTransform base = g.getTransform();
            if (shake > 0) {
                g.translate((random.nextDouble() - 0.5) * shake, (random.nextDouble() - 0.5) * shake);
            }
            if (s.cols != 14 || s.rows != 10) {
                drawBoardTray(g, s.cols, s.rows);
            }
            drawFloor(g, s);
            drawRows(g, s);
            drawHazards(g, s);
            drawBlasts(g, s);
            drawEruptions(g, s);
            fx.renderParticles(g);
            fx.renderTexts(g);
            g.setTransform(base);
        } else {
            renderTilted(g, s);
        }
        if (PERF) {
            perfFrame(System.nanoTime() - perfStart);
        }
        renderOverlays(g, s);
    }

    /** Kamera miring: papan digambar ke lapisan terpisah lalu ditekuk per potongan. */
    private void renderTilted(Graphics2D g, WorldSnapshot s) {
        // 1) gambar papan rata ke lapisan terpisah
        Graphics2D lg = beginBoardLayer(g);
        if (shake > 0) {
            lg.translate((random.nextDouble() - 0.5) * shake, (random.nextDouble() - 0.5) * shake);
        }
        drawStage(lg, s);
        drawFloor(lg, s);
        drawRows(lg, s);
        drawHazards(lg, s);
        drawBlasts(lg, s);
        drawEruptions(lg, s);
        fx.renderParticles(lg);
        fx.renderTexts(lg);
        lg.dispose();
        // 2) tekuk ke layar seperti dilihat dari kamera miring
        if (warpKey != s.rows * 1000 + s.cols) {
            buildWarp(s);
        }
        drawMarquee(g);
        warpBoard(g, s);
        drawDecor(g);
    }

    private void renderOverlays(Graphics2D g, WorldSnapshot s) {

        drawHud(g, s);
        drawBottomBar(g, s);
        if (hurt > 0) {
            drawVignette(g, Theme.c(220, 20, 20), hurt * 0.55);
        }
        drawToast(g);
        drawIntro(g);
        if (result != null) {
            drawResult(g, result);
        } else if (s.state == GameState.PAUSED) {
            drawPause(g);
        }
    }

    private Graphics2D beginBoardLayer(Graphics2D g) {
        if (boardLayer == null) {
            boardLayer = java.awt.GraphicsEnvironment.isHeadless()
                    ? new BufferedImage(GameCanvas.WIDTH, GameCanvas.HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE)
                    : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                            .getDefaultConfiguration()
                            .createCompatibleImage(GameCanvas.WIDTH, GameCanvas.HEIGHT, Transparency.TRANSLUCENT);
        }
        Graphics2D lg = boardLayer.createGraphics();
        lg.setComposite(AlphaComposite.Clear);
        lg.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
        lg.setComposite(AlphaComposite.SrcOver);
        lg.setRenderingHints(g.getRenderingHints());
        return lg;
    }

    /** Tepi bawah papan rata (termasuk tebing panggung). */
    private int flatBottom(WorldSnapshot s) {
        return BOARD_Y + s.rows * TD + STAGE_DEPTH + 12;
    }

    /**
     * Hitung tabel potongan sekali per ukuran peta. Dihitung dari bawah ke atas:
     * tepi bawah papan tetap di tempat, makin ke atas potongan makin sempit dan pendek.
     */
    private void buildWarp(WorldSnapshot s) {
        int bottom = flatBottom(s);
        int top = BOARD_Y - WH;
        int n = (bottom + STRIP - 1) / STRIP;
        warpSrc = new int[n + 1];
        warpDst = new int[n + 1];
        double dst = BAR_Y - 8; // tepi bawah papan pas di atas bar bawah
        for (int i = n; i >= 0; i--) {
            int src = Math.min(bottom, i * STRIP);
            warpSrc[i] = src;
            warpDst[i] = (int) Math.round(dst);
            if (i > 0) {
                double mid = src - STRIP / 2.0;
                double t = Math.max(0, Math.min(1, (mid - top) / (double) (bottom - top)));
                dst -= (src - Math.max(0, (i - 1) * STRIP)) * (VY_BACK + (VY_FRONT - VY_BACK) * t);
            }
        }
        boardTopScreen = toScreenY(top);
        boardBottomScreen = toScreenY(bottom);
        warpKey = s.rows * 1000 + s.cols;
    }

    private double scaleAt(int srcY, WorldSnapshot s) {
        int bottom = flatBottom(s);
        int top = BOARD_Y - WH;
        double t = Math.max(0, Math.min(1, (srcY - top) / (double) (bottom - top)));
        return PERSP_BACK + (PERSP_FRONT - PERSP_BACK) * t;
    }

    private int toScreenY(int srcY) {
        int i = Math.max(0, Math.min(warpSrc.length - 1, srcY / STRIP));
        return warpDst[i];
    }

    private void warpBoard(Graphics2D g, WorldSnapshot s) {
        if (warpKey != s.rows * 1000 + s.cols) {
            buildWarp(s);
        }
        Object oldInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int w = GameCanvas.WIDTH;
        double cx = w / 2.0;
        for (int i = 0; i + 1 < warpSrc.length; i++) {
            int s0 = warpSrc[i], s1 = warpSrc[i + 1];
            int d0 = warpDst[i], d1 = warpDst[i + 1];
            if (s1 <= s0 || d1 <= d0) {
                continue;
            }
            double k = scaleAt((s0 + s1) / 2, s);
            int x0 = (int) Math.round(cx - cx * k);
            int x1 = (int) Math.round(cx + (w - cx) * k);
            g.drawImage(boardLayer, x0, d0, x1, d1, 0, s0, w, s1, null);
        }
        if (oldInterp != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
        }
    }

    /** Alas papan + tebing depan panggung (digambar di lapisan papan, ikut ditekuk kamera). */
    private void drawStage(Graphics2D g, WorldSnapshot s) {
        drawBoardTray(g, s.cols, s.rows);
        int x = boardX() - 10;
        int w = s.cols * TW + 20;
        int y = BOARD_Y + s.rows * TD;
        BufferedImage face = Art.shaded("stone", TW, STAGE_DEPTH, 0.42f);
        for (int c = -1; c <= s.cols; c++) {
            drawImageOr(g, face, boardX() + c * TW, y, TW, STAGE_DEPTH, Theme.c(40, 30, 50));
        }
        g.setPaint(new GradientPaint(0, y, Theme.c(0, 0, 0, 120), 0, y + STAGE_DEPTH, Theme.c(0, 0, 0, 20)));
        g.fillRect(x, y, w, STAGE_DEPTH);
        g.setColor(Theme.c(255, 230, 200, 70));
        g.fillRect(x, y, w, 2);
    }

    /** Papan nama bom di belakang dinding belakang arena. */
    private void drawMarquee(Graphics2D g) {
        BufferedImage marquee = Art.get("deco_marquee");
        if (marquee != null) {
            int mw = 220, mh = mw * marquee.getHeight() / marquee.getWidth();
            double bob = Math.sin(time * 2) * 2;
            int mx = GameCanvas.WIDTH / 2 - mw / 2;
            int my = (int) (Math.max(HUD_H + 8, boardTopScreen - mh + 26) + bob);
            float pulse = (float) (0.35 + 0.2 * Math.sin(time * 4));
            g.setPaint(new RadialGradientPaint(GameCanvas.WIDTH / 2f, my + mh / 2f, mw * 0.6f, new float[] { 0f, 1f },
                    new Color[] { Theme.c(255, 220, 120, (int) (pulse * 255)), Theme.c(255, 200, 80, 0) }));
            g.fillRect(mx - 60, my - 30, mw + 120, mh + 60);
            g.drawImage(Art.scaled("deco_marquee", mw, mh), mx, my, null);
        }
    }

    /** Dekorasi di sekitar arena (ruang layar, tidak ditekuk). */
    private void drawDecor(Graphics2D g) {
        BufferedImage flower = Art.scaled("deco_flower", 120, 120);
        if (flower != null) {
            int fy = boardBottomScreen - 118;
            int half = (int) (snap.cols * TW * PERSP_FRONT / 2);
            g.drawImage(flower, GameCanvas.WIDTH / 2 - half - 70, fy, null);
            AffineTransform t = g.getTransform();
            g.translate(GameCanvas.WIDTH / 2 + half + 70, fy);
            g.scale(-1, 1);
            g.drawImage(flower, 0, 0, null);
            g.setTransform(t);
        }
        BufferedImage star = Art.get("deco_star");
        if (star != null) {
            int sw = 120, sh = sw * star.getHeight() / star.getWidth();
            int halfTop = (int) (snap.cols * TW * PERSP_BACK / 2);
            BufferedImage img = Art.scaled("deco_star", sw, sh);
            g.drawImage(img, GameCanvas.WIDTH / 2 - halfTop - sw + 10, boardTopScreen + 6, null);
            g.drawImage(img, GameCanvas.WIDTH / 2 + halfTop - 10, boardTopScreen + 6, null);
        }
    }

    private void drawBackground(Graphics2D g) {
        if (background == null) {
            background = java.awt.GraphicsEnvironment.isHeadless()
                    ? new BufferedImage(GameCanvas.WIDTH, GameCanvas.HEIGHT, BufferedImage.TYPE_INT_RGB)
                    : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                            .getDefaultConfiguration().createCompatibleImage(GameCanvas.WIDTH, GameCanvas.HEIGHT);
            Graphics2D b = background.createGraphics();
            b.setPaint(new GradientPaint(0, 0, Theme.c(30, 10, 8), 0, GameCanvas.HEIGHT, Theme.c(70, 18, 8)));
            b.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
            BufferedImage rock = Art.scaled("rock", 64, 64);
            if (rock != null) {
                b.setComposite(AlphaComposite.SrcOver.derive(0.18f));
                for (int y = 0; y < GameCanvas.HEIGHT; y += 64) {
                    for (int x = 0; x < GameCanvas.WIDTH; x += 64) {
                        b.drawImage(rock, x, y, null);
                    }
                }
                b.setComposite(AlphaComposite.SrcOver);
            }
            b.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            drawMountains(b);
            if (TILT <= 0) {
                drawBoardTray(b, 14, 10); // ukuran peta Red Mountain
            }
            b.dispose();
        }
        g.drawImage(background, 0, 0, null);
        // cahaya lava berdenyut dari bawah
        float glow = (float) (0.25 + 0.08 * Math.sin(time * 1.5));
        g.setPaint(new GradientPaint(0, GameCanvas.HEIGHT - 220, Theme.c(255, 80, 0, 0), 0, GameCanvas.HEIGHT,
                Theme.c(255, 80, 0, (int) (glow * 255))));
        g.fillRect(0, GameCanvas.HEIGHT - 220, GameCanvas.WIDTH, 220);
    }

    /** Siluet gunung berapi berlapis di latar, dengan alur lava menyala. */
    private void drawMountains(Graphics2D b) {
        int w = GameCanvas.WIDTH, h = GameCanvas.HEIGHT;
        b.setPaint(new GradientPaint(0, 0, Theme.c(60, 12, 18), 0, h * 0.55f, Theme.c(190, 70, 30)));
        b.fillRect(0, 0, w, (int) (h * 0.6));
        int[][] layers = { { 300, 90, 80, 40 }, { 380, 120, 50, 28 }, { 470, 140, 30, 20 } };
        Color[] cols = { Theme.c(120, 40, 34), Theme.c(80, 24, 22), Theme.c(46, 14, 14) };
        Random rnd = new Random(7);
        for (int li = 0; li < layers.length; li++) {
            int base = layers[li][0], amp = layers[li][1];
            Path2D m = new Path2D.Double();
            m.moveTo(0, h);
            for (int x = 0; x <= w; x += 40) {
                double peak = Math.abs(Math.sin(x * 0.006 + li * 1.7)) * amp + rnd.nextInt(layers[li][3]);
                m.lineTo(x, base - peak);
            }
            m.lineTo(w, h);
            m.closePath();
            b.setColor(cols[li]);
            b.fill(m);
        }
        b.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 6; i++) { // alur lava di lereng
            int x = 60 + i * 160 + rnd.nextInt(40);
            Path2D lava = new Path2D.Double();
            lava.moveTo(x, 300 + rnd.nextInt(40));
            for (int k = 1; k < 6; k++) {
                lava.lineTo(x + rnd.nextInt(30) - 15, 300 + k * 50);
            }
            b.setColor(Theme.c(255, 120, 30, 150));
            b.draw(lava);
        }
        b.setStroke(new BasicStroke(1f));
        b.setPaint(new GradientPaint(0, h * 0.45f, Theme.c(0, 0, 0, 0), 0, h, Theme.c(10, 4, 4, 200)));
        b.fillRect(0, (int) (h * 0.45), w, h);
    }

    private void drawBoardTray(Graphics2D g, int cols, int rows) {
        int x = (GameCanvas.WIDTH - cols * TW) / 2 - 10;
        int y = BOARD_Y - WH - 10;
        int w = cols * TW + 20;
        int h = rows * TD + WH + 20 + (TILT > 0 ? STAGE_DEPTH : 0);
        g.setColor(Theme.c(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Double(x + 6, y + 10, w, h, 24, 24));
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 24, 24));
    }

    private void drawFloor(Graphics2D g, WorldSnapshot s) {
        int bx = boardX();
        int key = floorKey(s);
        if (floorCache == null || key != floorKey) {
            floorCache = buildFloor(s);
            floorKey = key;
        }
        g.drawImage(floorCache, bx, BOARD_Y, null);
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c < s.cols; c++) {
                char t = s.tiles[r][c];
                if (t != 'H' && t != '!' && t != '^') {
                    continue;
                }
                int x = bx + c * TW;
                int y = BOARD_Y + r * TD;
                double pulse = 0.10 + 0.08 * Math.sin(time * 3 + c * 0.7 + r * 1.3);
                g.setColor(Art.alpha(Theme.c(255, 230, 120), pulse));
                g.fillRect(x, y, TW, TD);
                if (t == '!') { // akan menyembur: kedip kuning
                    double blink = 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(time * 16));
                    g.setColor(Art.alpha(Theme.c(255, 240, 60), blink));
                    g.fillRect(x, y, TW, TD);
                    Art.outlinedText(g, "!", Art.font(22), x + TW / 2f,
                            y + TD / 2f + 8 - (float) Math.abs(Math.sin(time * 10)) * 4, 0, Theme.c(255, 240, 60),
                            Art.OUTLINE, 4f);
                } else if (t == '^') {
                    g.setColor(Theme.c(255, 255, 200, 140));
                    g.fillRect(x, y, TW, TD);
                }
            }
        }
        drawExit(g, s);
    }

    private static BufferedImage orElse(BufferedImage a, BufferedImage b) {
        return a != null ? a : b;
    }

    private int floorKey(WorldSnapshot s) {
        int h = s.rows * 31 + s.cols;
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c < s.cols; c++) {
                char t = s.tiles[r][c];
                boolean lava = t == 'H' || t == '!' || t == '^';
                h = h * 31 + (lava ? t : 0) * 7 + s.blocks[r][c]; // status lava ikut kunci cache
            }
        }
        return h;
    }

    private BufferedImage buildFloor(WorldSnapshot s) {
        BufferedImage img = new BufferedImage(s.cols * TW, s.rows * TD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D f = img.createGraphics();
        BufferedImage grate = Art.scaled("grate", TW, TD);
        BufferedImage lava = Art.scaled("lava", TW, TD);
        BufferedImage dormant = orElse(Art.scaled("lava_dormant", TW, TD), lava);
        BufferedImage warning = orElse(Art.scaled("lava_warning", TW, TD), lava);
        BufferedImage erupting = orElse(Art.scaled("lava_erupting", TW, TD), lava);
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c < s.cols; c++) {
                char t = s.tiles[r][c];
                boolean isLava = t == 'H' || t == '!' || t == '^';
                BufferedImage lavaImg = t == '!' ? warning : t == '^' ? erupting : dormant;
                drawImageOr(f, isLava ? lavaImg : grate, c * TW, r * TD, TW, TD,
                        isLava ? Theme.c(170, 50, 0) : Theme.c(55, 45, 50));
                if (!isLava && (r + c) % 2 == 1) { // pola papan catur halus: grid lebih mudah dibaca
                    f.setColor(Theme.c(0, 0, 0, 34));
                    f.fillRect(c * TW, r * TD, TW, TD);
                }
            }
        }
        // bayangan block ke arah kanan (cahaya dari kiri atas)
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c + 1 < s.cols; c++) {
                if (s.blocks[r][c] != 0 && s.blocks[r][c + 1] == 0) {
                    int x = (c + 1) * TW;
                    f.setPaint(new GradientPaint(x, 0, Theme.c(0, 0, 0, 110), x + 16, 0, Theme.c(0, 0, 0, 0)));
                    f.fillRect(x, r * TD, 16, TD);
                }
            }
        }
        f.dispose();
        return img;
    }

    private void drawExit(Graphics2D g, WorldSnapshot s) {
        if (s.exitX < 0) {
            return;
        }
        double cx = screenX(s.exitX);
        double fy = footY(s.exitY);
        boolean open = s.exitOpen();
        if (open) {
            double pulse = 0.5 + 0.5 * Math.sin(time * 4);
            g.setPaint(new RadialGradientPaint((float) cx, (float) (fy - 16), TW * 0.9f, new float[] { 0f, 1f },
                    new Color[] { Theme.c(120, 255, 190, (int) (120 + 80 * pulse)), Theme.c(0, 200, 120, 0) }));
            g.fill(new Ellipse2D.Double(cx - TW, fy - 16 - TW * 0.7, TW * 2, TW * 1.4));
        }
    }

    /**
     * Petak yang akan/sedang diserang Hades. Digambar di lapisan paling atas (di atas
     * block dan karakter) supaya bahaya selalu terlihat jelas.
     */
    private void drawHazards(Graphics2D g, WorldSnapshot s) {
        if (s.bossTargets.isEmpty()) {
            return;
        }
        Color color = patternColor(s.bossPattern);
        int bx = boardX();
        for (int[] t : s.bossTargets) {
            int x = bx + t[0] * TW;
            int y = BOARD_Y + t[1] * TD - (s.blocks[t[1]][t[0]] != 0 ? WH : 0);
            if (s.bossWarning) {
                double blink = 0.5 + 0.5 * Math.sin(time * 18);
                g.setColor(Art.alpha(Theme.c(255, 30, 20), 0.30 + 0.25 * blink));
                g.fillRect(x + 2, y + 2, TW - 4, TD - 4);
                g.setColor(Art.alpha(Theme.c(255, 230, 60), 0.75 + 0.25 * blink));
                g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        10f, new float[] { 8f, 6f }, (float) (time * 30)));
                g.drawRoundRect(x + 4, y + 4, TW - 8, TD - 8, 8, 8);
                g.setStroke(new BasicStroke(1f));
                Art.outlinedText(g, "!", Art.font(20), x + TW / 2f,
                        y + TD / 2f + 8 - (float) Math.abs(Math.sin(time * 9)) * 3, 0, Theme.c(255, 240, 80),
                        Art.OUTLINE, 4f);
            } else if (s.bossAttacking) {
                double wave = 0.5 + 0.5 * Math.sin(time * 25 + t[0] + t[1]);
                g.setColor(Art.alpha(color, 0.55 + 0.3 * wave));
                g.fillRect(x, y, TW, TD);
                g.setColor(Art.alpha(Color.WHITE, 0.35 * wave));
                g.fillRect(x + 8, y + 6, TW - 16, TD - 12);
                if (random.nextDouble() < 0.25) {
                    fx.burst(x + TW / 2.0, y + TD / 2.0, 1, color, 160, 6, 0.4, 0, Fx.SPARK);
                }
            }
        }
    }

    /** Gambar per baris dari belakang ke depan supaya block di depan menutupi yang di belakang. */
    private void drawRows(Graphics2D g, WorldSnapshot s) {
        int bx = boardX();
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c < s.cols; c++) {
                char b = s.blocks[r][c];
                if (b != 0) {
                    drawBlock(g, b, r, c, bx + c * TW, BOARD_Y + r * TD, s);
                }
            }
            if (s.exitY == r) {
                drawExitGate(g, s);
            }
            for (WorldSnapshot.Thing p : s.powerUps) {
                if (p.y == r) {
                    drawPowerUp(g, p);
                }
            }
            for (WorldSnapshot.Thing b : s.bombs) {
                if (b.y == r) {
                    drawBomb(g, b);
                }
            }
            for (Actor e : enemies) {
                if (rowOf(e) == r) {
                    drawEnemy(g, e);
                }
            }
            if (boss != null && rowOf(boss) == r) {
                drawBoss(g, s);
            }
            if (player != null && rowOf(player) == r) {
                drawPlayer(g, s);
            }
        }
    }

    private int rowOf(Actor a) {
        return (int) Math.floor(a.y + 0.5);
    }

    private void drawBlock(Graphics2D g, char b, int r, int c, int x, int y, WorldSnapshot s) {
        boolean border = r == 0 || c == 0 || r == s.rows - 1 || c == s.cols - 1;
        String name = b == 'D' ? "brick" : b == 'R' ? "reinforced" : border ? "stone" : "rock";
        BufferedImage top = Art.scaled(name, TW, TD);
        BufferedImage front = Art.shaded(name, TW, WH, 0.55f);
        Color fallback = b == 'D' ? Theme.c(90, 100, 140) : Theme.c(150, 70, 50);
        drawImageOr(g, front, x, y + TD - WH, TW, WH, fallback.darker());
        drawImageOr(g, top, x, y - WH, TW, TD, fallback);
        g.setColor(Theme.c(0, 0, 0, 90));
        g.fillRect(x, y + TD - WH, TW, 2); // garis tepi antara sisi atas dan depan
    }

    private void drawExitGate(Graphics2D g, WorldSnapshot s) {
        double cx = screenX(s.exitX);
        double fy = footY(s.exitY) + 4;
        boolean open = s.exitOpen();
        BufferedImage img = Art.scaled("exit", 52, 52);
        if (img != null) {
            Shape shadow = new Ellipse2D.Double(cx - 22, fy - 6, 44, 12);
            g.setColor(Theme.c(0, 0, 0, 90));
            g.fill(shadow);
            if (!open) {
                g.setComposite(AlphaComposite.SrcOver.derive(0.55f));
            }
            Art.sprite(g, img, cx, fy, 52, 52, false);
            g.setComposite(AlphaComposite.SrcOver);
        }
        if (!open) {
            drawLock(g, cx + 14, fy - 42);
        } else {
            double bob = Math.sin(time * 5) * 5;
            Path2D arrow = new Path2D.Double();
            double ay = fy - 66 + bob;
            arrow.moveTo(cx - 10, ay - 12);
            arrow.lineTo(cx + 10, ay - 12);
            arrow.lineTo(cx + 10, ay);
            arrow.lineTo(cx + 18, ay);
            arrow.lineTo(cx, ay + 16);
            arrow.lineTo(cx - 18, ay);
            arrow.lineTo(cx - 10, ay);
            arrow.closePath();
            g.setColor(Art.OUTLINE);
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(arrow);
            g.setStroke(new BasicStroke(1f));
            g.setColor(Theme.c(120, 255, 170));
            g.fill(arrow);
        }
    }

    private void drawLock(Graphics2D g, double x, double y) {
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(x - 9, y - 2, 18, 14, 4, 4));
        g.setStroke(new BasicStroke(5f));
        g.draw(new java.awt.geom.Arc2D.Double(x - 6, y - 11, 12, 16, 0, 180, java.awt.geom.Arc2D.OPEN));
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(Art.GOLD);
        g.draw(new java.awt.geom.Arc2D.Double(x - 6, y - 11, 12, 16, 0, 180, java.awt.geom.Arc2D.OPEN));
        g.setStroke(new BasicStroke(1f));
        g.fill(new RoundRectangle2D.Double(x - 7, y, 14, 10, 3, 3));
    }

    private void shadow(Graphics2D g, double cx, double fy, double w) {
        g.setColor(Theme.c(0, 0, 0, 100));
        g.fill(new Ellipse2D.Double(cx - w / 2, fy - w * 0.17, w, w * 0.34));
    }

    private void drawPowerUp(Graphics2D g, WorldSnapshot.Thing p) {
        Double born = powerBirth.get(p.x + "," + p.y + p.symbol);
        double age = born == null ? 1 : time - born;
        double pop = Art.easeOutBack(Math.min(1, age / 0.35));
        double cx = screenX(p.x);
        double fy = footY(p.y);
        double bob = Math.sin(time * 4 + p.x) * 3;
        double size = 38 * pop;
        shadow(g, cx, fy, 26 * pop);
        double glow = 0.5 + 0.5 * Math.sin(time * 5 + p.y);
        g.setPaint(new RadialGradientPaint((float) cx, (float) (fy - 22 + bob), 30f, new float[] { 0f, 1f },
                new Color[] { Theme.c(255, 230, 120, (int) (90 + 70 * glow)), Theme.c(255, 200, 40, 0) }));
        g.fill(new Ellipse2D.Double(cx - 30, fy - 52 + bob, 60, 60));
        BufferedImage img = Art.scaled(powerUpImage(p.symbol), 40, 40);
        if (img != null) {
            g.drawImage(img, (int) (cx - size / 2), (int) (fy - 6 - size + bob), (int) size, (int) size, null);
        }
    }

    private void drawBomb(Graphics2D g, WorldSnapshot.Thing b) {
        Double born = bombBirth.get(b.id);
        double age = born == null ? 0 : playTime - born;
        double fuse = b.symbol == 'O' ? PUMPED_FUSE : NORMAL_FUSE;
        boolean remote = b.symbol == '@';
        double left = remote ? 99 : fuse - age;
        double rate = remote ? 3 : 4 + Math.max(0, 3 - left) * 6; // makin cepat saat hampir meledak
        double pulse = Math.sin(age * rate * 2) * 0.07;
        double pop = Art.easeOutBack(Math.min(1, age / 0.2));
        double size = (b.symbol == 'O' ? 48 : 42) * pop * (1 + pulse);
        double[] p = bombDraw.get(b.id); // B02: posisi tampilan yang sedang mengejar posisi logis
        double cx = p != null ? screenX(p[0]) : screenX(b.x);
        double fy = (p != null ? footY(p[1]) : footY(b.y)) + 2;
        if (b.dx != 0 || b.dy != 0) {
            pulse += Math.sin(time * 40) * 0.05; // sedikit "goyang" saat meluncur
            size = (b.symbol == 'O' ? 48 : 42) * (1 + pulse);
        }
        shadow(g, cx, fy, 30);
        String name = b.symbol == 'O' ? "bomb_pumped" : remote ? "bomb_remote" : "bomb";
        BufferedImage img = Art.scaled(name, 48, 48);
        if (img != null) {
            g.drawImage(img, (int) (cx - size / 2), (int) (fy - size), (int) size, (int) size, null);
        } else {
            g.setColor(Color.BLACK);
            g.fill(new Ellipse2D.Double(cx - size / 2, fy - size, size, size));
        }
        if (!remote && left < 1.0 && Math.sin(time * 30) > 0) { // kedip merah sebelum meledak
            BufferedImage w = Art.white(name, 48, 48);
            if (w != null) {
                g.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                g.drawImage(w, (int) (cx - size / 2), (int) (fy - size), (int) size, (int) size, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
        }
        if (snap.state == GameState.PLAYING && random.nextDouble() < 0.3) { // percikan sumbu
            fx.burst(cx + size * 0.25, fy - size * 0.95, 1, Theme.c(255, 220, 80), 60, 4, 0.25, 0, Fx.SPARK);
        }
    }

    private void drawPlayer(Graphics2D g, WorldSnapshot s) {
        double cx = screenX(player.x);
        double fy = footY(player.y);
        boolean moving = player.moving();
        double bob = moving ? Math.abs(Math.sin(time * 16)) * 4 : Math.sin(time * 3) * 1.2;
        shadow(g, cx, fy, 34);
        if (s.invulnerable && Math.sin(time * 40) > 0) {
            return; // berkedip saat kebal
        }
        double sx = 1 + (moving ? 0.03 * Math.sin(time * 32) : 0);
        double sy = 1 - (moving ? 0.03 * Math.sin(time * 32) : 0);
        BufferedImage img = Art.scaled("deeper", 64, 64);
        if (img == null) {
            g.setColor(Theme.c(60, 140, 255));
            g.fill(new Ellipse2D.Double(cx - 20, fy - 44 - bob, 40, 40));
            return;
        }
        Art.sprite(g, img, cx, fy - bob, 60 * sx, 60 * sy, player.flip);
        if (player.hitFlash > 0) {
            g.setComposite(AlphaComposite.SrcOver.derive((float) player.hitFlash * 0.8f));
            Art.sprite(g, Art.white("deeper", 64, 64), cx, fy - bob, 60 * sx, 60 * sy, player.flip);
            g.setComposite(AlphaComposite.SrcOver);
        }
    }

    private void drawEnemy(Graphics2D g, Actor e) {
        double cx = screenX(e.x);
        double fy = footY(e.y);
        double hop = e.moving() ? Math.abs(Math.sin(time * 9 + e.toX)) * 6 : 0;
        double squash = 1 + 0.08 * Math.sin(time * 6 + e.toY * 2);
        shadow(g, cx, fy, 34 - hop);
        String look = ENEMY_SPRITES[e.look % ENEMY_SPRITES.length];
        BufferedImage img = Art.scaled(look, 56, 56);
        if (img == null) {
            img = Art.scaled("slime", 56, 56);
        }
        if (img == null) {
            g.setColor(Theme.c(50, 200, 50));
            g.fill(new Ellipse2D.Double(cx - 20, fy - 40 - hop, 40, 40));
            return;
        }
        Art.sprite(g, img, cx, fy - hop, 52 * squash, 52 / squash, e.flip);
    }

    private void drawBoss(Graphics2D g, WorldSnapshot s) {
        double cx = screenX(boss.x);
        double fy = footY(boss.y);
        double hover = Math.sin(time * 2.5) * 5;
        double size = 92;
        // aura
        Color aura = s.bossVulnerable ? Theme.c(80, 180, 255) : s.bossAttacking ? patternColor(s.bossPattern)
                : Theme.c(255, 70, 20);
        float pulse = (float) (0.5 + 0.5 * Math.sin(time * 6));
        g.setPaint(new RadialGradientPaint((float) cx, (float) (fy - size * 0.45 + hover), (float) size * 0.75f,
                new float[] { 0f, 1f }, new Color[] { Art.alpha(aura, 0.35 + 0.25 * pulse), Art.alpha(aura, 0) }));
        g.fill(new Ellipse2D.Double(cx - size * 0.75, fy - size * 1.2 + hover, size * 1.5, size * 1.5));
        shadow(g, cx, fy, 64);
        BufferedImage img = Art.scaled("hades", 96, 96);
        if (img == null) {
            g.setColor(Theme.c(80, 60, 80));
            g.fill(new Ellipse2D.Double(cx - 40, fy - 80 + hover, 80, 80));
        } else {
            double shakeX = s.bossWarning ? Math.sin(time * 60) * 2 : 0;
            Art.sprite(g, img, cx + shakeX, fy - 6 + hover, size, size, false);
            if (boss.hitFlash > 0) {
                g.setComposite(AlphaComposite.SrcOver.derive((float) boss.hitFlash));
                Art.sprite(g, Art.white("hades", 96, 96), cx, fy - 6 + hover, size, size, false);
                g.setComposite(AlphaComposite.SrcOver);
            }
        }
        if (s.bossVulnerable) {
            Art.outlinedText(g, "RENTAN!", Art.font(15), (float) cx, (float) (fy - size - 6 + hover), 0,
                    Theme.c(140, 210, 255), Art.OUTLINE, 4f);
        } else if (s.bossWarning) {
            Art.outlinedText(g, "!", Art.font(30), (float) cx, (float) (fy - size - 2 + hover), 0,
                    Theme.c(255, 230, 60), Art.OUTLINE, 5f);
        }
    }

    /**
     * Ledakan berbentuk salib: tiap lengan digambar sebagai kapsul api berlapis
     * (oranye, kuning, putih) yang membesar cepat lalu menyusut dan memudar.
     */
    private void drawBlasts(Graphics2D g, WorldSnapshot s) {
        for (WorldSnapshot.Blast b : s.blasts) {
            Double born = blastBirth.get(b.cx + "," + b.cy);
            double age = born == null ? 0 : time - born;
            double k = Math.min(1, age / BLAST_TIME);
            double grow = Art.easeOutBack(Math.min(1, age / 0.1));
            double fade = Math.max(0, 1 - k * k);
            if (fade <= 0) {
                continue;
            }
            int up = 0;
            int down = 0;
            int left = 0;
            int right = 0;
            for (int[] t : b.tiles) {
                if (t[0] == b.cx && t[1] < b.cy) {
                    up = Math.max(up, b.cy - t[1]);
                } else if (t[0] == b.cx && t[1] > b.cy) {
                    down = Math.max(down, t[1] - b.cy);
                } else if (t[1] == b.cy && t[0] < b.cx) {
                    left = Math.max(left, b.cx - t[0]);
                } else if (t[1] == b.cy && t[0] > b.cx) {
                    right = Math.max(right, t[0] - b.cx);
                }
            }
            double cx = screenX(b.cx);
            double cy = BOARD_Y + b.cy * TD + TD * 0.5 - 4;
            double flicker = 1 + 0.08 * Math.sin(time * 60 + b.cx);
            double[] widths = { 0.78, 0.52, 0.24 };
            Color[] colors = { Theme.c(255, 90, 10), Theme.c(255, 210, 60), Theme.c(255, 255, 235) };
            for (int layer = 0; layer < 3; layer++) {
                double w = TW * widths[layer] * grow * (1 - 0.35 * k) * flicker;
                double hgt = TD * widths[layer] * 1.15 * grow * (1 - 0.35 * k) * flicker;
                g.setColor(Art.alpha(colors[layer], fade * (layer == 0 ? 0.85 : 1)));
                // lengan horizontal dan vertikal (kapsul dengan ujung bulat)
                g.fill(new RoundRectangle2D.Double(cx - left * TW * grow - w / 2, cy - hgt / 2,
                        (left + right) * TW * grow + w, hgt, hgt, hgt));
                g.fill(new RoundRectangle2D.Double(cx - w / 2, cy - up * TD * grow - hgt / 2, w,
                        (up + down) * TD * grow + hgt, w, w));
            }
            BufferedImage core = Art.scaled("explosion", 80, 80);
            if (core != null) {
                double size = 80 * grow * (1 + 0.3 * k);
                g.setComposite(AlphaComposite.SrcOver.derive((float) fade));
                AffineTransform old = g.getTransform();
                g.rotate(age * 3, cx, cy);
                g.drawImage(core, (int) (cx - size / 2), (int) (cy - size / 2), (int) size, (int) size, null);
                g.setTransform(old);
                g.setComposite(AlphaComposite.SrcOver);
            }
        }
    }

    /** Semburan lava: cahaya di dasar dan beberapa lidah api yang berkedip. */
    private void drawEruptions(Graphics2D g, WorldSnapshot s) {
        for (int r = 0; r < s.rows; r++) {
            for (int c = 0; c < s.cols; c++) {
                if (s.tiles[r][c] != '^') {
                    continue;
                }
                double cx = screenX(c);
                double base = BOARD_Y + r * TD + TD * 0.8;
                g.setPaint(new RadialGradientPaint((float) cx, (float) base - 6, TW * 0.8f, new float[] { 0f, 1f },
                        new Color[] { Theme.c(255, 200, 80, 170), Theme.c(255, 80, 0, 0) }));
                g.fill(new Ellipse2D.Double(cx - TW * 0.8, base - TW * 0.8 - 6, TW * 1.6, TW * 1.6));
                Color[] colors = { Theme.c(230, 50, 10), Theme.c(255, 150, 20), Theme.c(255, 235, 120) };
                double[] scale = { 1.0, 0.7, 0.4 };
                for (int layer = 0; layer < 3; layer++) {
                    for (int tongue = -1; tongue <= 1; tongue++) {
                        double flick = 0.75 + 0.25 * Math.sin(time * (22 + layer * 7) + c * 3 + tongue * 2);
                        double h = TD * 1.7 * scale[layer] * flick * (tongue == 0 ? 1 : 0.65);
                        double w = TW * 0.2 * scale[layer] + 4;
                        double x = cx + tongue * TW * 0.16 * scale[layer];
                        Path2D flame = new Path2D.Double();
                        flame.moveTo(x - w, base);
                        flame.curveTo(x - w * 1.1, base - h * 0.45, x - w * 0.2, base - h * 0.75, x, base - h);
                        flame.curveTo(x + w * 0.2, base - h * 0.75, x + w * 1.1, base - h * 0.45, x + w, base);
                        flame.closePath();
                        g.setColor(colors[layer]);
                        g.fill(flame);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // HUD
    // ------------------------------------------------------------------

    private void drawHud(Graphics2D g, WorldSnapshot s) {
        Art.panel(g, 12, 10, GameCanvas.WIDTH - 24, 64, 22, 245);

        // Potret Deeper + nyawa
        drawPortrait(g, "deeper", 46, 42, 24);
        Art.outlinedText(g, "DEEPER", Art.font(13), 80, 30, -1, Art.GOLD, Art.OUTLINE, 3f);
        for (int i = 0; i < s.maxLives; i++) {
            boolean full = i < s.lives;
            double beat = full && s.lives == 1 ? 1 + 0.12 * Math.abs(Math.sin(time * 6)) : 1;
            drawHeart(g, 90 + i * 27, 50, 11 * beat, full);
        }

        // Statistik: kapasitas bom, jangkauan, kecepatan
        int sx = 238;
        statChip(g, sx, "bomb", s.activeBombs + "/" + s.bombCapacity);
        statChip(g, sx + 58, "fire", String.valueOf(s.blastRange));
        statChip(g, sx + 116, "skate", String.format("%.1f", s.playerSpeed * 0.25));

        // Timer di tengah
        boolean danger = s.timer <= 30;
        double tp = danger ? 1 + 0.06 * Math.abs(Math.sin(time * 6)) : 1;
        double tw = 132 * tp;
        double tx = GameCanvas.WIDTH / 2.0 - tw / 2;
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(tx, 16, tw, 52, 26, 26));
        g.setPaint(new GradientPaint(0, 18, danger ? Theme.c(200, 40, 30) : Theme.c(255, 214, 90), 0, 66,
                danger ? Theme.c(120, 10, 10) : Theme.c(210, 130, 20)));
        g.fill(new RoundRectangle2D.Double(tx + 4, 20, tw - 8, 44, 22, 22));
        drawClock(g, tx + 26, 42, 13);
        String clock = String.format("%d:%02d", Math.max(0, s.timer) / 60, Math.max(0, s.timer) % 60);
        Art.outlinedText(g, clock, Art.font((int) (28 * tp)), (float) (tx + tw / 2 + 14), 53, 0, Color.WHITE,
                Art.OUTLINE, 5f);

        // Slot bom 1/2/3
        int slotX = 580;
        String[] names = { "bomb", "bomb_pumped", "bomb_remote" };
        char[] symbols = { 'o', 'O', '@' };
        for (int i = 0; i < 3; i++) {
            double x = slotX + i * 50;
            boolean sel = s.selectedBomb == symbols[i];
            boolean locked = i == 2 && !s.remoteUnlocked;
            g.setColor(Art.OUTLINE);
            g.fill(new RoundRectangle2D.Double(x, 18, 44, 48, 12, 12));
            g.setColor(sel ? Art.GOLD : Theme.c(110, 70, 50));
            g.fill(new RoundRectangle2D.Double(x + 3, 21, 38, 42, 10, 10));
            g.setColor(sel ? Theme.c(255, 245, 200) : Theme.c(60, 30, 22));
            g.fill(new RoundRectangle2D.Double(x + 6, 24, 32, 36, 8, 8));
            BufferedImage img = Art.scaled(names[i], 30, 30);
            if (img != null) {
                if (locked) {
                    g.setComposite(AlphaComposite.SrcOver.derive(0.35f));
                }
                g.drawImage(img, (int) x + 7, 27, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (locked) {
                drawLock(g, x + 22, 40);
            }
            Art.outlinedText(g, String.valueOf(i + 1), Art.font(12), (float) x + 38, 64, 0,
                    sel ? Art.GOLD : Art.CREAM, Art.OUTLINE, 3f);
        }

        // Skor
        Art.outlinedText(g, "SKOR", Art.font(13), GameCanvas.WIDTH - 34, 32, 1, Art.GOLD, Art.OUTLINE, 3f);
        Art.outlinedText(g, String.format("%06d", (int) Math.round(displayScore)), Art.font(28),
                GameCanvas.WIDTH - 34, 62, 1, Color.WHITE, Art.OUTLINE, 5f);
    }

    private void statChip(Graphics2D g, int x, String icon, String value) {
        g.setColor(Theme.c(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(x, 26, 52, 34, 14, 14));
        BufferedImage img = Art.scaled(icon, 24, 24);
        if (img != null) {
            g.drawImage(img, x + 3, 31, null);
        }
        Art.outlinedText(g, value, Art.font(15), x + 39, 50, 0, Color.WHITE, Art.OUTLINE, 3f);
    }

    private void drawPortrait(Graphics2D g, String name, double cx, double cy, double r) {
        g.setColor(Art.OUTLINE);
        g.fill(new Ellipse2D.Double(cx - r - 3, cy - r - 3, r * 2 + 6, r * 2 + 6));
        g.setColor(Art.GOLD);
        g.fill(new Ellipse2D.Double(cx - r - 1, cy - r - 1, r * 2 + 2, r * 2 + 2));
        g.setColor(Theme.c(90, 40, 30));
        g.fill(new Ellipse2D.Double(cx - r + 2, cy - r + 2, r * 2 - 4, r * 2 - 4));
        BufferedImage img = Art.scaled(name, 96, 96);
        if (img != null) {
            Shape old = g.getClip();
            g.clip(new Ellipse2D.Double(cx - r + 2, cy - r + 2, r * 2 - 4, r * 2 - 4));
            // ambil bagian kepala (atas) dari gambar
            g.drawImage(img, (int) (cx - r * 1.3), (int) (cy - r * 1.05), (int) (cx + r * 1.3),
                    (int) (cy + r * 1.55), 0, 0, 96, 96, null);
            g.setClip(old);
        }
    }

    private void drawHeart(Graphics2D g, double cx, double cy, double r, boolean full) {
        Path2D h = new Path2D.Double();
        h.moveTo(cx, cy + r);
        h.curveTo(cx - r * 1.9, cy - r * 0.2, cx - r * 0.9, cy - r * 1.6, cx, cy - r * 0.5);
        h.curveTo(cx + r * 0.9, cy - r * 1.6, cx + r * 1.9, cy - r * 0.2, cx, cy + r);
        h.closePath();
        g.setColor(Art.OUTLINE);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(h);
        g.setStroke(new BasicStroke(1f));
        g.setPaint(full ? new GradientPaint(0, (float) (cy - r), Theme.c(255, 90, 100), 0, (float) (cy + r),
                Theme.c(190, 20, 40)) : Theme.c(70, 40, 40));
        g.fill(h);
        if (full) {
            g.setColor(Theme.c(255, 255, 255, 150));
            g.fill(new Ellipse2D.Double(cx - r * 0.75, cy - r * 0.75, r * 0.45, r * 0.35));
        }
    }

    private void drawClock(Graphics2D g, double cx, double cy, double r) {
        g.setColor(Art.OUTLINE);
        g.fill(new Ellipse2D.Double(cx - r - 2, cy - r - 2, r * 2 + 4, r * 2 + 4));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(Art.OUTLINE);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double a = time * 2;
        g.draw(new java.awt.geom.Line2D.Double(cx, cy, cx + Math.sin(a) * r * 0.75, cy - Math.cos(a) * r * 0.75));
        g.draw(new java.awt.geom.Line2D.Double(cx, cy, cx, cy - r * 0.5));
        g.setStroke(new BasicStroke(1f));
    }

    private void drawBottomBar(Graphics2D g, WorldSnapshot s) {
        Art.panel(g, 12, BAR_Y, GameCanvas.WIDTH - 24, 74, 22, 245);

        // Musuh tersisa
        Art.outlinedText(g, "MUSUH", Art.font(13), 34, BAR_Y + 26, -1, Art.GOLD, Art.OUTLINE, 3f);
        int total = Math.max(5, s.enemies.size());
        BufferedImage slime = Art.scaled("slime", 30, 30);
        for (int i = 0; i < total; i++) {
            double x = 32 + i * 36;
            boolean alive = i < s.enemies.size();
            if (slime != null) {
                g.setComposite(AlphaComposite.SrcOver.derive(alive ? 1f : 0.25f));
                g.drawImage(slime, (int) x, BAR_Y + 34, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (!alive) {
                g.setColor(Theme.c(255, 80, 60));
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new java.awt.geom.Line2D.Double(x + 6, BAR_Y + 40, x + 24, BAR_Y + 58));
                g.draw(new java.awt.geom.Line2D.Double(x + 24, BAR_Y + 40, x + 6, BAR_Y + 58));
                g.setStroke(new BasicStroke(1f));
            }
        }

        // Boss Hades
        double px = 250;
        drawPortrait(g, "hades", px + 26, BAR_Y + 37, 24);
        Art.outlinedText(g, "HADES", Art.font(16), (float) px + 60, BAR_Y + 28, -1, Theme.c(255, 150, 90),
                Art.OUTLINE, 4f);
        Art.outlinedText(g, s.bossAlive ? "FASE " + s.bossPhase : "KALAH", Art.font(12), (float) px + 128, BAR_Y + 28,
                -1, Art.CREAM, Art.OUTLINE, 3f);
        double barX = px + 60;
        double barW = 400;
        double barY = BAR_Y + 38;
        g.setColor(Art.OUTLINE);
        g.fill(new RoundRectangle2D.Double(barX - 3, barY - 3, barW + 6, 24, 12, 12));
        g.setColor(Theme.c(50, 20, 20));
        g.fill(new RoundRectangle2D.Double(barX, barY, barW, 18, 9, 9));
        double frac = s.bossMaxHealth == 0 ? 0 : (double) s.bossHealth / s.bossMaxHealth;
        g.setColor(Theme.c(255, 240, 220));
        g.fill(new RoundRectangle2D.Double(barX, barY, barW * bossBarTrail, 18, 9, 9));
        g.setPaint(new GradientPaint(0, (float) barY, Theme.c(255, 110, 60), 0, (float) barY + 18,
                Theme.c(180, 20, 20)));
        g.fill(new RoundRectangle2D.Double(barX, barY, barW * frac, 18, 9, 9));
        g.setColor(Art.OUTLINE);
        for (int i = 1; i < s.bossMaxHealth; i++) { // garis segmen per HP
            double x = barX + barW * i / s.bossMaxHealth;
            g.fill(new Rectangle2D.Double(x - 1, barY, 2, 18));
        }

        // Status serangan Boss
        String status;
        Color statusColor;
        if (!s.bossAlive) {
            status = "DIKALAHKAN";
            statusColor = Theme.c(150, 255, 170);
        } else if (s.bossVulnerable) {
            status = "RENTAN! SERANG!";
            statusColor = Theme.c(140, 210, 255);
        } else if (s.bossWarning) {
            status = "BERSIAP: " + patternName(s.bossPattern);
            statusColor = Theme.c(255, 230, 80);
        } else if (s.bossAttacking) {
            status = patternName(s.bossPattern) + "!";
            statusColor = Theme.c(255, 120, 90);
        } else {
            status = "MENGINTAI...";
            statusColor = Art.CREAM;
        }
        Art.outlinedText(g, status, Art.font(14), GameCanvas.WIDTH - 36, BAR_Y + 54, 1, statusColor, Art.OUTLINE, 3f);

        String hint = "WASD/Panah gerak  -  B/Spasi bom  -  1 2 3 pilih bom  -  Q ledakkan  -  Esc pause  -  M suara";
        Art.outlinedText(g, hint, Art.font(12), GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT - 8, 0,
                Theme.c(255, 230, 200, 200), Theme.c(0, 0, 0, 160), 2f);
    }

    private void drawVignette(Graphics2D g, Color color, double strength) {
        float cx = GameCanvas.WIDTH / 2f;
        float cy = GameCanvas.HEIGHT / 2f;
        g.setPaint(new RadialGradientPaint(cx, cy, GameCanvas.WIDTH * 0.65f, new float[] { 0.45f, 1f },
                new Color[] { Art.alpha(color, 0), Art.alpha(color, strength) }));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
    }

    private void drawToast(Graphics2D g) {
        if (toast == null || toastTime <= 0) {
            return;
        }
        double t = 2.6 - toastTime;
        double in = Art.easeOutBack(Math.min(1, t / 0.3));
        double a = Math.min(1, toastTime / 0.4);
        Font f = Art.font(20);
        float w = Art.textWidth(g, toast, f) + 50;
        double y = HUD_H + 4 - 50 * (1 - in);
        g.setComposite(AlphaComposite.SrcOver.derive((float) a));
        Art.panel(g, GameCanvas.WIDTH / 2.0 - w / 2, y, w, 44, 20, 240);
        Art.outlinedText(g, toast, f, GameCanvas.WIDTH / 2f, (float) y + 30, 0, Art.GOLD, Art.OUTLINE, 4f);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private void drawIntro(Graphics2D g) {
        if (intro <= 0 || result != null) {
            return;
        }
        boolean ready = intro > 0.7;
        String text = ready ? "SIAP?" : "MULAI!";
        double local = ready ? (1.6 - intro) / 0.9 : (0.7 - intro) / 0.7;
        double scale = ready ? Art.easeOutBack(Math.min(1, local * 2.5)) : 1 + local * 0.4;
        double a = ready ? 1 : 1 - local;
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, a))));
        Art.outlinedText(g, text, Art.font((int) (64 * scale)), GameCanvas.WIDTH / 2f, GameCanvas.HEIGHT / 2f + 20, 0,
                new GradientPaint(0, GameCanvas.HEIGHT / 2f - 40, Theme.c(255, 245, 140), 0,
                        GameCanvas.HEIGHT / 2f + 20, Theme.c(255, 120, 20)),
                Art.OUTLINE, 9f);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private void drawPause(Graphics2D g) {
        g.setColor(Theme.c(10, 4, 4, 170));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);
        double w = 380;
        double h = 330;
        double x = GameCanvas.WIDTH / 2.0 - w / 2;
        double y = GameCanvas.HEIGHT / 2.0 - h / 2;
        Art.panel(g, x, y, w, h, 30, 250);
        Art.outlinedText(g, "PAUSE", Art.font(48), GameCanvas.WIDTH / 2f, (float) y + 70, 0,
                new GradientPaint(0, (float) y + 30, Theme.c(255, 245, 140), 0, (float) y + 70,
                        Theme.c(255, 140, 30)),
                Art.OUTLINE, 8f);
        pauseMenu.layout(GameCanvas.WIDTH / 2.0, y + 105);
        pauseMenu.render(g, time);
        Art.outlinedText(g, "Esc / P untuk lanjut", Art.font(13), GameCanvas.WIDTH / 2f, (float) (y + h - 18), 0,
                Art.CREAM, Art.OUTLINE, 3f);
    }

    private void drawResult(Graphics2D g, WorldSnapshot s) {
        boolean win = s.state == GameState.WIN;
        double t = resultTime;
        g.setColor(Theme.c(10, 4, 4, (int) (Math.min(1, t / 0.4) * 185)));
        g.fillRect(0, 0, GameCanvas.WIDTH, GameCanvas.HEIGHT);

        double drop = Art.easeOutBack(Math.min(1, t / 0.6));
        float titleY = (float) (150 - 120 * (1 - drop));
        String title = win ? "KAMU MENANG!" : "GAME OVER";
        GradientPaint paint = win
                ? new GradientPaint(0, titleY - 60, Theme.c(255, 250, 160), 0, titleY, Theme.c(255, 160, 20))
                : new GradientPaint(0, titleY - 60, Theme.c(255, 150, 130), 0, titleY, Theme.c(180, 20, 20));
        Art.outlinedText(g, title, Art.font(70), GameCanvas.WIDTH / 2f, titleY, 0, paint, Art.OUTLINE, 10f);
        String sub = win ? "Hades tumbang dan Deeper lolos dari Red Mountain!"
                : s.timer <= 0 ? "Waktu habis..." : "Deeper kehabisan nyawa...";
        Art.outlinedText(g, sub, Art.font(18), GameCanvas.WIDTH / 2f, titleY + 36, 0, Art.CREAM, Art.OUTLINE, 4f);

        double panelIn = Art.easeOut(Math.min(1, Math.max(0, (t - 0.3) / 0.4)));
        double w = 440;
        double h = 210;
        double x = GameCanvas.WIDTH / 2.0 - w / 2;
        double y = 230 + 40 * (1 - panelIn);
        g.setComposite(AlphaComposite.SrcOver.derive((float) panelIn));
        Art.panel(g, x, y, w, h, 26, 250);
        double count = Math.min(1, Math.max(0, (t - 0.6) / 1.0));
        int shown = (int) Math.round(s.score * Art.easeOut(count));
        Art.outlinedText(g, "SKOR AKHIR", Art.font(16), GameCanvas.WIDTH / 2f, (float) y + 38, 0, Art.GOLD,
                Art.OUTLINE, 3f);
        Art.outlinedText(g, String.format("%06d", shown), Art.font(52), GameCanvas.WIDTH / 2f, (float) y + 96, 0,
                Color.WHITE, Art.OUTLINE, 7f);
        String line1 = "Sisa nyawa: " + Math.max(0, s.lives) + "     Sisa waktu: " + Math.max(0, s.timer) + " detik";
        Art.outlinedText(g, line1, Art.font(16), GameCanvas.WIDTH / 2f, (float) y + 136, 0, Art.CREAM, Art.OUTLINE,
                3f);
        String line2 = win ? "Termasuk bonus: 100 per nyawa + 10 per detik" : "Bonus hanya diberikan saat menang";
        Art.outlinedText(g, line2, Art.font(13), GameCanvas.WIDTH / 2f, (float) y + 166, 0,
                Theme.c(255, 220, 170, 220), Art.OUTLINE, 3f);
        String line3 = "Musuh tersisa: " + s.enemies.size() + "     Hades: " + (s.bossAlive ? "masih hidup" : "kalah");
        Art.outlinedText(g, line3, Art.font(13), GameCanvas.WIDTH / 2f, (float) y + 188, 0,
                Theme.c(255, 220, 170, 220), Art.OUTLINE, 3f);
        g.setComposite(AlphaComposite.SrcOver);

        if (t > 0.6) {
            resultMenu.layout(GameCanvas.WIDTH / 2.0, 470);
            resultMenu.render(g, time);
        }
        if (win && random.nextDouble() < 0.25) {
            fx.burst(random.nextDouble() * GameCanvas.WIDTH, -10, 3, confettiColor(random.nextInt(6)), 120, 8, 2.5,
                    260, Fx.CHUNK);
        }
        fx.renderParticles(g);
    }

    // ------------------------------------------------------------------

    private void drawImageOr(Graphics2D g, BufferedImage img, int x, int y, int w, int h, Color fallback) {
        if (img != null) {
            g.drawImage(img, x, y, w, h, null);
        } else {
            g.setColor(fallback);
            g.fillRect(x, y, w, h);
        }
    }

    private static String powerUpImage(char symbol) {
        switch (symbol) {
            case '+':
                return "pu_bomb";
            case 'f':
                return "fire";
            case 's':
                return "skate";
            case 'r':
                return "pu_remote";
            default:
                return "pu_heart";
        }
    }

    private static String powerUpLabel(char symbol) {
        switch (symbol) {
            case '+':
                return "+1 BOM";
            case 'f':
                return "API +1";
            case 's':
                return "LEBIH CEPAT";
            case 'r':
                return "REMOTE!";
            default:
                return "+1 NYAWA";
        }
    }

    private static Color patternColor(String pattern) {
        switch (pattern) {
            case "HEAVY_PUNCH":
                return Theme.c(255, 120, 30);
            case "SPIN_ATTACK":
                return Theme.c(190, 70, 255);
            case "BEAM_ATTACK":
                return Theme.c(60, 220, 255);
            case "GROUND_SLAM":
                return Theme.c(200, 150, 80);
            default:
                return Theme.c(255, 60, 60);
        }
    }

    private static String patternName(String pattern) {
        switch (pattern) {
            case "HEAVY_PUNCH":
                return "PUKULAN BERAT";
            case "SPIN_ATTACK":
                return "SERANGAN PUTAR";
            case "BEAM_ATTACK":
                return "SINAR API";
            case "GROUND_SLAM":
                return "HANTAMAN TANAH";
            default:
                return "SERANGAN";
        }
    }

    private static Color confettiColor(int i) {
        Color[] c = { Theme.c(255, 80, 80), Theme.c(255, 200, 40), Theme.c(80, 200, 255), Theme.c(120, 255, 140),
                Theme.c(255, 130, 220), Color.WHITE };
        return c[Math.floorMod(i, c.length)];
    }
}
