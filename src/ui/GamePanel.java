package ui;

import block.Block;
import bomb.Bomb;
import bomb.BombType;
import core.Direction;
import core.GameState;
import core.Position;
import core.Tile;
import enemy.Boss;
import enemy.NormalEnemy;
import engine.GameEngine;
import event.GameEvent;
import explosion.Explosion;
import map.ExitTile;
import map.GameMap;
import map.LavaTile;
import player.Player;
import powerup.PowerUp;

import javax.swing.JOptionPane;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Layar permainan: HUD, papan 14x10, efek, serta overlay SIAP?, pause, menang
 * dan kalah (F09.2 sampai F09.5). Membaca state dari GameEngine di dalam
 * synchronized(engine) dan mengirim input lewat GameInput.
 */
public class GamePanel extends CanvasPanel implements Screen {
    static final int CELL = 66;
    static final int BX = (LW - 14 * CELL) / 2;
    static final int BY = 124;

    private static final double COUNTDOWN_READY = 1.0;
    private static final double COUNTDOWN_TOTAL = 1.7;
    private static final String[] WALK = {"player/walk_1", "player/walk_2", "player/walk_3", "player/walk_2"};
    private static final String[] SLIME = {"monster/walk_1", "monster/walk_2", "monster/walk_3", "monster/walk_2"};
    private static final Pattern POS = Pattern.compile("\\((\\d+),(\\d+)\\)");

    private enum Phase {COUNTDOWN, PLAYING, ENDED}

    /** Posisi gambar yang dihaluskan menuju posisi tile sebenarnya. */
    private static class Vis {
        double x, y, walk;
        boolean moving, inited;
    }

    private static class Popup {
        String text;
        double x, y, t;
        Color color;
    }

    private final GameFrame frame;
    private GameSession session;
    private Phase phase = Phase.COUNTDOWN;
    private double phaseTime, time;
    private boolean readyCue, goCue;
    private long last = System.nanoTime();

    private final Embers embers = new Embers(LW, LH, 38);
    private final Embers sparks = new Embers(LW, LH, 0);
    private final ButtonList pauseMenu = new ButtonList();
    private final ButtonList endMenu = new ButtonList();
    private final Random rnd = new Random();

    private final Map<Object, Vis> vis = new IdentityHashMap<>();
    private final Map<Object, Double> ages = new IdentityHashMap<>();
    private Set<Block> prevBlocks = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Popup> popups = new ArrayList<>();

    private final Map<LavaTile, LavaTile.State> prevLava = new IdentityHashMap<>();
    private Boss.AttackState prevBossState = Boss.AttackState.COOLDOWN;
    private int prevLives = -1, prevCap, prevRange, prevBossHp = -1;
    private double prevSpeed;
    private boolean prevRemote;
    private double shake, hurtT, bossFlash, lockFlash, bannerT;

    // Ringkasan akhir permainan
    private boolean endWon;
    private int endScore, endLives, endTimer, endDefeated, endTotal;
    private boolean endBossDead, endTimeOut;

    public GamePanel(GameFrame frame) {
        this.frame = frame;
        pauseMenu.add("LANJUTKAN", this::resume);
        pauseMenu.add("ULANGI", () -> frame.restartGame());
        pauseMenu.add("MENU UTAMA", () -> frame.showMenu());
        endMenu.add("MAIN LAGI", () -> frame.restartGame());
        endMenu.add("MENU UTAMA", () -> frame.showMenu());

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                ButtonList l = activeOverlay();
                setCursor(Cursor.getPredefinedCursor(l != null && l.mouseMoved(toLogical(e))
                        ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                ButtonList l = activeOverlay();
                if (l != null) l.mouseClicked(toLogical(e));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);

        new javax.swing.Timer(15, e -> {
            long now = System.nanoTime();
            double dt = Math.min((now - last) / 1e9, 0.1);
            last = now;
            if (!isShowing()) return;
            update(dt);
            repaint();
        }).start();
    }

    // ------------------------------------------------------------------
    // Siklus permainan
    // ------------------------------------------------------------------

    /** Siapkan permainan baru dan mulai hitung mundur SIAP?. */
    public boolean begin() {
        return begin(null);
    }

    /** @param mapLines grid dari Map Maker (B03), atau null untuk map bawaan */
    public boolean begin(java.util.List<String> mapLines) {
        shutdown();
        try {
            session = new GameSession(mapLines);
        } catch (RuntimeException ex) {
            session = null;
            JOptionPane.showMessageDialog(frame, "Gagal memulai game: " + ex.getMessage(),
                    "Nangor Blast", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        vis.clear();
        ages.clear();
        prevBlocks = Collections.newSetFromMap(new IdentityHashMap<>());
        popups.clear();
        prevLives = prevBossHp = -1;
        prevLava.clear();
        prevBossState = Boss.AttackState.COOLDOWN;
        shake = hurtT = bossFlash = lockFlash = bannerT = 0;
        phase = Phase.COUNTDOWN;
        phaseTime = 0;
        readyCue = goCue = false;
        pauseMenu.select(0);
        endMenu.select(0);
        last = System.nanoTime();
        return true;
    }

    public void shutdown() {
        if (session != null) {
            session.stop();
            session = null;
        }
    }

    private void resume() {
        if (session != null && isPaused()) session.input().press(Command.PAUSE);
    }

    private boolean isPaused() {
        return session != null && phase == Phase.PLAYING && session.engine().getGameState() == GameState.PAUSED;
    }

    private ButtonList activeOverlay() {
        if (session == null) return null;
        if (phase == Phase.ENDED) return endMenu;
        return isPaused() ? pauseMenu : null;
    }

    @Override
    public void focusLost() {
        if (session == null) return;
        session.input().clear();
        if (phase == Phase.PLAYING && session.engine().getGameState() == GameState.PLAYING) {
            session.input().press(Command.PAUSE);
        }
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    private static Command dirOf(int code) {
        switch (code) {
            case KeyEvent.VK_W:
            case KeyEvent.VK_UP:
                return Command.UP;
            case KeyEvent.VK_S:
            case KeyEvent.VK_DOWN:
                return Command.DOWN;
            case KeyEvent.VK_A:
            case KeyEvent.VK_LEFT:
                return Command.LEFT;
            case KeyEvent.VK_D:
            case KeyEvent.VK_RIGHT:
                return Command.RIGHT;
            default:
                return null;
        }
    }

    @Override
    public void key(int code, boolean pressed, boolean repeat) {
        if (session == null) return;
        GameInput in = session.input();
        Command dir = dirOf(code);
        if (!pressed) {
            if (dir != null) in.release(dir);
            return;
        }
        if (phase == Phase.COUNTDOWN) {
            if (code == KeyEvent.VK_ESCAPE) frame.showMenu();
            else if (!repeat) phaseTime = Math.max(phaseTime, COUNTDOWN_TOTAL);
            return;
        }
        ButtonList overlay = activeOverlay();
        if (overlay != null) {
            overlayKey(overlay, code, repeat);
            return;
        }
        if (dir != null) {
            in.press(dir);
            return;
        }
        if (repeat) return;
        switch (code) {
            case KeyEvent.VK_B:
            case KeyEvent.VK_SPACE:
                in.press(Command.PLACE_BOMB);
                break;
            case KeyEvent.VK_1:
            case KeyEvent.VK_NUMPAD1:
                in.press(Command.SELECT_NORMAL);
                break;
            case KeyEvent.VK_2:
            case KeyEvent.VK_NUMPAD2:
                in.press(Command.SELECT_PUMPED);
                break;
            case KeyEvent.VK_3:
            case KeyEvent.VK_NUMPAD3:
                if (!remoteUnlocked()) {
                    lockFlash = 0.5;
                    Sound.play(Sound.Fx.ERROR);
                }
                in.press(Command.SELECT_REMOTE);
                break;
            case KeyEvent.VK_Q:
                in.press(Command.DETONATE);
                break;
            case KeyEvent.VK_ESCAPE:
            case KeyEvent.VK_P:
                in.press(Command.PAUSE);
                break;
            default:
                break;
        }
    }

    private boolean remoteUnlocked() {
        GameEngine e = session.engine();
        synchronized (e) {
            return e.getPlayer().isRemoteUnlocked();
        }
    }

    private void overlayKey(ButtonList overlay, int code, boolean repeat) {
        switch (code) {
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                overlay.move(-1);
                break;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                overlay.move(1);
                break;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE:
                if (!repeat) overlay.activateSelected();
                break;
            case KeyEvent.VK_R:
                if (!repeat) frame.restartGame();
                break;
            case KeyEvent.VK_ESCAPE:
            case KeyEvent.VK_P:
                if (repeat) break;
                if (phase == Phase.ENDED) frame.showMenu();
                else resume();
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // Update (di thread Swing)
    // ------------------------------------------------------------------

    private void update(double dt) {
        time += dt;
        embers.update(dt);
        sparks.update(dt);
        pauseMenu.update(dt);
        endMenu.update(dt);
        shake = Math.max(0, shake - dt * 22);
        hurtT = Math.max(0, hurtT - dt);
        bossFlash = Math.max(0, bossFlash - dt);
        lockFlash = Math.max(0, lockFlash - dt);
        for (Iterator<Popup> it = popups.iterator(); it.hasNext(); ) {
            Popup p = it.next();
            p.t += dt;
            p.y -= 46 * dt;
            if (p.t > 1.2) it.remove();
        }
        if (session == null) return;

        GameEngine e = session.engine();
        drainEvents(e);

        if (phase == Phase.COUNTDOWN) {
            phaseTime += dt;
            if (!readyCue) {
                readyCue = true;
                Sound.play(Sound.Fx.READY);
            }
            if (!goCue && phaseTime >= COUNTDOWN_READY) {
                goCue = true;
                Sound.play(Sound.Fx.GO);
            }
            if (phaseTime >= COUNTDOWN_TOTAL) {
                phase = Phase.PLAYING;
                session.run();
            }
        }

        synchronized (e) {
            syncWorld(e, dt);
            if (phase == Phase.PLAYING && e.getGameState().isGameOver()) {
                captureEnd(e);
                phase = Phase.ENDED;
                endMenu.select(0);
            }
        }
    }

    private void captureEnd(GameEngine e) {
        endWon = e.getGameState() == GameState.WIN;
        endScore = e.getScore();
        endLives = e.getPlayer().getLives();
        endTimer = e.getTimer();
        endTimeOut = endTimer <= 0;
        endTotal = e.getMap().getEnemySpawns().size();
        endDefeated = endTotal - e.getNormalEnemies().size();
        endBossDead = e.getBoss() != null && !e.getBoss().isAlive();
    }

    private void drainEvents(GameEngine e) {
        GameEvent ev;
        while ((ev = session.events().poll()) != null) {
            double[] at = parse(ev.getDetail());
            switch (ev.getType()) {
                case BOMB_PLACED:
                    Sound.play(Sound.Fx.BOMB_PLACE);
                    break;
                case EXPLOSION:
                    Sound.play(Sound.Fx.EXPLODE);
                    shake = Math.max(shake, 7);
                    if (at != null) sparks.burst(tileX(at[0]), tileY(at[1]), 16, new Color(0xFFA630), 260);
                    break;
                case ENEMY_DEFEATED:
                    Sound.play(Sound.Fx.ENEMY_DEFEAT);
                    if (at != null) {
                        popup("+100", tileX(at[0]), tileY(at[1]) - 20, Art.GOLD);
                        sparks.burst(tileX(at[0]), tileY(at[1]), 22, new Color(0xFF9A2E), 220);
                    }
                    break;
                case BOSS_DEFEATED:
                    Sound.play(Sound.Fx.ENEMY_DEFEAT);
                    shake = 16;
                    synchronized (e) {
                        Boss b = e.getBoss();
                        if (b != null) {
                            popup("+500", tileX(b.getPosition().getX()), tileY(b.getPosition().getY()) - 40, Art.GOLD);
                            sparks.burst(tileX(b.getPosition().getX()), tileY(b.getPosition().getY()), 70,
                                    new Color(0xFFC62E), 380);
                        }
                    }
                    break;
                case GAME_WON:
                    Sound.play(Sound.Fx.WIN);
                    break;
                case GAME_LOST:
                    Sound.play(Sound.Fx.LOSE);
                    break;
                case GAME_PAUSED:
                case GAME_RESUMED:
                    Sound.play(Sound.Fx.TICK);
                    break;
                default:
                    break;
            }
        }
    }

    private static double[] parse(String detail) {
        Matcher m = POS.matcher(detail == null ? "" : detail);
        if (!m.find()) return null;
        return new double[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
    }

    private void popup(String text, double x, double y, Color c) {
        Popup p = new Popup();
        p.text = text;
        p.x = x;
        p.y = y;
        p.color = c;
        popups.add(p);
    }

    private static double tileX(double col) {
        return BX + (col + 0.5) * CELL;
    }

    private static double tileY(double row) {
        return BY + (row + 0.5) * CELL;
    }

    /** Dipanggil di dalam synchronized(engine). */
    private void syncWorld(GameEngine e, double dt) {
        Player p = e.getPlayer();
        Boss boss = e.getBoss();
        Set<Object> present = Collections.newSetFromMap(new IdentityHashMap<>());

        follow(vis(p), p.getPosition(), dt, 24);
        present.add(p);
        for (NormalEnemy n : e.getNormalEnemies()) {
            follow(vis(n), n.getPosition(), dt, 12);
            present.add(n);
        }
        if (boss != null) {
            follow(vis(boss), boss.getPosition(), dt, 10);
            present.add(boss);
        }
        syncBombs(e, dt, present);
        vis.keySet().retainAll(present);

        // Perubahan status Player
        if (prevLives >= 0) {
            if (p.getLives() < prevLives) {
                Sound.play(Sound.Fx.HURT);
                hurtT = 0.6;
                shake = Math.max(shake, 10);
                Vis v = vis(p);
                sparks.burst(tileX(v.x), tileY(v.y), 18, new Color(0xFF4A4A), 200);
            } else if (p.getLives() > prevLives) {
                pickup("+1 NYAWA", p);
            }
            if (p.getBombCapacity() > prevCap) pickup("BOM +1", p);
            if (p.getBlastRange() > prevRange) pickup("API +1", p);
            if (p.getSpeed() > prevSpeed + 1e-9) pickup("CEPAT!", p);
            if (p.isRemoteUnlocked() && !prevRemote) pickup("REMOTE!", p);
        }
        prevLives = p.getLives();
        prevCap = p.getBombCapacity();
        prevRange = p.getBlastRange();
        prevSpeed = p.getSpeed();
        prevRemote = p.isRemoteUnlocked();

        if (boss != null) {
            if (prevBossHp >= 0 && boss.getHealth() < prevBossHp) {
                Sound.play(Sound.Fx.BOSS_HIT);
                bossFlash = 0.35;
                shake = Math.max(shake, 8);
                Vis v = vis(boss);
                sparks.burst(tileX(v.x), tileY(v.y), 26, new Color(0xFFE45C), 260);
            }
            prevBossHp = boss.getHealth();
        }

        // Isyarat suara: lava mau meletus / meletus, dan Boss mulai bersiap menyerang
        boolean warn = false, erupt = false;
        for (LavaTile lt : e.getMap().getLavaTiles()) {
            LavaTile.State was = prevLava.put(lt, lt.getState());
            if (was == null || was == lt.getState()) continue;
            if (lt.getState() == LavaTile.State.WARNING) warn = true;
            if (lt.getState() == LavaTile.State.ERUPTING) erupt = true;
        }
        if (warn) Sound.play(Sound.Fx.LAVA_WARN);
        if (erupt) Sound.play(Sound.Fx.LAVA_ERUPT);
        if (boss != null) {
            if (boss.getAttackState() == Boss.AttackState.WARNING && prevBossState != Boss.AttackState.WARNING) {
                Sound.play(Sound.Fx.BOSS_WARN);
            }
            prevBossState = boss.getAttackState();
        }

        // Block yang hilang = hancur: semburkan serpihan
        Set<Block> cur = Collections.newSetFromMap(new IdentityHashMap<>());
        cur.addAll(e.getBlocks());
        for (Block b : prevBlocks) {
            if (!cur.contains(b)) {
                sparks.burst(tileX(b.getPosition().getX()), tileY(b.getPosition().getY()), 14,
                        new Color(0xC8522A), 190);
            }
        }
        prevBlocks = cur;

        // Umur objek untuk animasi (bom berdenyut, ledakan memudar, power-up muncul)
        Set<Object> alive = Collections.newSetFromMap(new IdentityHashMap<>());
        alive.addAll(e.getBombs());
        alive.addAll(e.getExplosions());
        alive.addAll(e.getPowerUps());
        for (Object o : alive) ages.merge(o, dt, Double::sum);
        ages.keySet().retainAll(alive);

        // Pintu keluar terbuka: tampilkan petunjuk
        boolean cleared = e.getNormalEnemies().isEmpty() && (boss == null || !boss.isAlive());
        bannerT = cleared && e.getGameState() == GameState.PLAYING ? bannerT + dt : 0;
    }

    private void pickup(String label, Player p) {
        Sound.play(Sound.Fx.POWERUP);
        Vis v = vis(p);
        popup(label, tileX(v.x), tileY(v.y) - 50, new Color(0x7DFF8A));
        sparks.burst(tileX(v.x), tileY(v.y), 16, new Color(0xFFE45C), 170);
    }

    /** Bomb yang sedang meluncur pada frame sebelumnya (B02 Bomb Kick). */
    private final Set<Bomb> slidingBombs = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * B02 - Bomb Kick: engine memindahkan bomb satu tile sekaligus, jadi posisi
     * tampilannya dikejar dengan kecepatan tetap (1 tile per SLIDE_INTERVAL) supaya
     * terlihat meluncur mulus. Saat sebuah bomb baru mulai meluncur, beri efek tendang.
     */
    private void syncBombs(GameEngine e, double dt, Set<Object> present) {
        Set<Bomb> nowSliding = Collections.newSetFromMap(new IdentityHashMap<>());
        double step = dt / Bomb.SLIDE_INTERVAL;
        for (Bomb b : e.getBombs()) {
            if (!b.isActive()) continue;
            present.add(b);
            Vis v = vis(b);
            double tx = b.getPosition().getX(), ty = b.getPosition().getY();
            if (!v.inited || Math.abs(tx - v.x) + Math.abs(ty - v.y) > 2.5) {
                v.x = tx;
                v.y = ty;
                v.inited = true;
            } else {
                v.x += Math.max(-step, Math.min(step, tx - v.x));
                v.y += Math.max(-step, Math.min(step, ty - v.y));
            }
            if (b.isSliding()) {
                nowSliding.add(b);
                if (!slidingBombs.contains(b)) {
                    Sound.play(Sound.Fx.CLICK);
                    popup("TENDANG!", tileX(v.x), tileY(v.y) - 26, Art.GOLD);
                    sparks.burst(tileX(v.x), tileY(v.y) + 10, 12, new Color(0xE6D2B0), 150);
                } else if (rnd.nextDouble() < 0.4) {
                    sparks.burst(tileX(v.x), tileY(v.y) + 14, 1, new Color(0xD8C4A0), 50);
                }
            }
        }
        slidingBombs.clear();
        slidingBombs.addAll(nowSliding);
    }

    private Vis vis(Object key) {
        return vis.computeIfAbsent(key, k -> new Vis());
    }

    private void follow(Vis v, Position pos, double dt, double rate) {
        double tx = pos.getX(), ty = pos.getY();
        if (!v.inited || Math.hypot(tx - v.x, ty - v.y) > 2.5) {
            v.x = tx;
            v.y = ty;
            v.inited = true;
            v.moving = false;
            return;
        }
        double k = 1 - Math.exp(-rate * dt);
        v.x += (tx - v.x) * k;
        v.y += (ty - v.y) * k;
        v.moving = Math.hypot(tx - v.x, ty - v.y) > 0.06;
        if (v.moving) v.walk += dt;
    }

    private double age(Object o) {
        return ages.getOrDefault(o, 0.0);
    }

    // ------------------------------------------------------------------
    // Gambar
    // ------------------------------------------------------------------

    @Override
    protected void paintCanvas(Graphics2D g) {
        Art.volcanoBackdrop(g, LW, LH, time);
        embers.paint(g);
        if (session == null) return;

        GameEngine e = session.engine();
        Graphics2D w = (Graphics2D) g.create();
        if (shake > 0.2) w.translate((rnd.nextDouble() - 0.5) * shake, (rnd.nextDouble() - 0.5) * shake);
        synchronized (e) {
            drawBoard(w, e);
            sparks.paint(w);
            drawPopups(w);
            drawHud(w, e);
            drawBottomBar(w, e);
        }
        w.dispose();

        Art.text(g, "WASD/Panah gerak   -   B/Spasi bom   -   1 2 3 pilih bom   -   Q ledakkan   -   Esc pause   -   M suara",
                Art.body(16), LW / 2.0, 910, new Color(0xF0C99A), new Color(0x2B0E08), 4f, Art.CENTER);

        if (hurtT > 0) {
            float a = (float) Math.min(0.35, hurtT * 0.6);
            g.setPaint(new RadialGradientPaint(new Point(LW / 2, LH / 2), LW * 0.7f, new float[]{0.55f, 1f},
                    new Color[]{new Color(1f, 0f, 0f, 0f), new Color(1f, 0.1f, 0.05f, a)}));
            g.fillRect(0, 0, LW, LH);
        }

        if (phase == Phase.COUNTDOWN) {
            drawCountdown(g);
        } else if (phase == Phase.ENDED) {
            drawEnd(g);
        } else if (isPaused()) {
            drawPause(g);
        }
    }

    // ---------------- Papan ----------------

    // Lapisan diam papan (bingkai, lantai, Indestructible Block) digambar sekali ke gambar
    // cache dan ditempel tiap frame. Dibuat ulang bila map atau skala layar berubah.
    private java.awt.image.BufferedImage boardLayer;
    private GameMap boardLayerMap;
    private static final int LAYER_PAD = 16;

    private void drawStaticBoard(Graphics2D g, GameEngine e) {
        GameMap map = e.getMap();
        int rows = map.getRows(), cols = map.getCols();
        double bw = cols * CELL, bh = rows * CELL;
        RoundRectangle2D frameRect = new RoundRectangle2D.Double(BX - 14, BY - 14, bw + 28, bh + 28, 30, 30);
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Double(BX - 14, BY - 6, bw + 28, bh + 28, 30, 30));
        g.setPaint(new GradientPaint(0, BY - 14, new Color(0x5A2A1C), 0, (float) (BY + bh + 14), new Color(0x2E120C)));
        g.fill(frameRect);
        g.setColor(Art.GOLD_DARK);
        g.setStroke(new BasicStroke(3f));
        g.draw(frameRect);
        g.setStroke(new BasicStroke(1f));
        Graphics2D b = (Graphics2D) g.create();
        b.translate(BX, BY);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!Art.sprite(b, "03_walkable_space", c * CELL, r * CELL, CELL, CELL)) {
                    b.setColor(new Color(225, 215, 195));
                    b.fillRect(c * CELL, r * CELL, CELL, CELL);
                }
            }
        }
        List<Block> walls = new ArrayList<>();
        for (Block bl : e.getBlocks()) if (bl.isActive() && bl.getSymbol() == '#') walls.add(bl);
        walls.sort(Comparator.comparingInt(bl -> bl.getPosition().getY()));
        for (Block bl : walls) drawBlock(b, map, bl);
        b.dispose();
    }

    private void drawBoard(Graphics2D g, GameEngine e) {
        GameMap map = e.getMap();
        int rows = map.getRows(), cols = map.getCols();
        double bw = cols * CELL, bh = rows * CELL;

        // Bingkai + lantai + Indestructible Block dari cache
        double lx = BX - 14 - LAYER_PAD, ly = BY - 14 - LAYER_PAD;
        double lw = bw + 28 + 2 * LAYER_PAD, lh = bh + 36 + 2 * LAYER_PAD;
        AffineTransform at = g.getTransform();
        int dw = (int) Math.round(at.getScaleX() * lw), dh = (int) Math.round(at.getScaleY() * lh);
        boolean simple = (at.getType() & ~(AffineTransform.TYPE_TRANSLATION | AffineTransform.TYPE_UNIFORM_SCALE
                | AffineTransform.TYPE_GENERAL_SCALE)) == 0;
        if (simple && dw > 0 && dh > 0) {
            if (boardLayer == null || boardLayerMap != map || boardLayer.getWidth() != dw || boardLayer.getHeight() != dh) {
                boardLayer = new java.awt.image.BufferedImage(dw, dh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D lg = boardLayer.createGraphics();
                lg.setRenderingHints(g.getRenderingHints());
                lg.scale(at.getScaleX(), at.getScaleY());
                lg.translate(-lx, -ly);
                drawStaticBoard(lg, e);
                lg.dispose();
                boardLayerMap = map;
            }
            int x0 = (int) Math.round(at.getScaleX() * lx + at.getTranslateX());
            int y0 = (int) Math.round(at.getScaleY() * ly + at.getTranslateY());
            g.setTransform(new AffineTransform());
            g.drawImage(boardLayer, x0, y0, null);
            g.setTransform(at);
        } else {
            drawStaticBoard(g, e);
        }

        Graphics2D b = (Graphics2D) g.create();
        b.translate(BX, BY);

        // Lava dan pintu keluar (berubah tiap saat)
        Position exit = map.getExitPosition();
        boolean cleared = e.getNormalEnemies().isEmpty() && (e.getBoss() == null || !e.getBoss().isAlive());
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Tile t = map.getTile(r, c);
                if (t instanceof LavaTile) drawLava(b, (LavaTile) t, c * CELL, r * CELL);
            }
        }
        if (exit != null) drawExit(b, exit, cleared);

        drawBossTargets(b, e.getBoss());

        // Block yang bisa hancur (urut dari atas supaya bayangan menumpuk benar)
        List<Block> blocks = new ArrayList<>(e.getBlocks());
        blocks.sort(Comparator.comparingInt(bl -> bl.getPosition().getY()));
        for (Block bl : blocks) {
            if (bl.isActive() && !bl.isWalkable() && bl.getSymbol() != '#') drawBlock(b, map, bl);
        }

        for (PowerUp pu : e.getPowerUps()) {
            if (pu.isActive()) drawPowerUp(b, pu);
        }
        if (e.getBoss() != null && e.getBoss().isAlive()) drawBossArena(b, e.getBoss());
        for (Bomb bo : e.getBombs()) {
            if (bo.isActive()) drawBomb(b, bo);
        }

        // Entitas bergerak, diurutkan dari atas ke bawah
        List<double[]> order = new ArrayList<>();
        List<Runnable> drawers = new ArrayList<>();
        Player p = e.getPlayer();
        for (NormalEnemy n : e.getNormalEnemies()) {
            Vis v = vis(n);
            order.add(new double[]{v.y, drawers.size()});
            drawers.add(() -> drawEnemy(b, n, v));
        }
        if (e.getBoss() != null && e.getBoss().isAlive()) {
            Vis v = vis(e.getBoss());
            order.add(new double[]{v.y, drawers.size()});
            drawers.add(() -> drawBoss(b, e.getBoss(), v));
        }
        Vis pv = vis(p);
        order.add(new double[]{pv.y + 0.01, drawers.size()});
        drawers.add(() -> drawPlayer(b, e, p, pv));
        order.sort(Comparator.comparingDouble(a -> a[0]));
        for (double[] o : order) drawers.get((int) o[1]).run();

        for (Explosion ex : e.getExplosions()) drawExplosion(b, ex);

        // Petunjuk pintu keluar
        if (bannerT > 0) {
            double pulse = 0.75 + 0.25 * Math.sin(time * 5);
            RoundRectangle2D plate = new RoundRectangle2D.Double(bw / 2 - 270, bh - CELL + 12, 540, 42, 20, 20);
            b.setColor(new Color(20, 8, 6, (int) (200 * pulse)));
            b.fill(plate);
            b.setColor(Art.GOLD);
            b.setStroke(new BasicStroke(2f));
            b.draw(plate);
            b.setStroke(new BasicStroke(1f));
            Art.text(b, "SEMUA MUSUH KALAH!  MASUK KE PINTU KELUAR", Art.body(20), bw / 2, bh - CELL + 40,
                    Art.CREAM, new Color(0x2B0E08), 4f, Art.CENTER);
        }
        b.dispose();
    }

    private void drawLava(Graphics2D g, LavaTile t, int x, int y) {
        switch (t.getState()) {
            case WARNING: {
                Art.sprite(g, "08_lava_tile", x, y, CELL, CELL);
                float a = (float) (0.45 + 0.45 * Math.sin(time * 16));
                Art.sprite(g, "11_warning", x, y, CELL, CELL, false, Math.max(0.1f, a));
                g.setColor(new Color(255, 60, 20, (int) (90 * Math.max(0, a))));
                g.fillRect(x, y, CELL, CELL);
                break;
            }
            case ERUPTING: {
                Art.sprite(g, "08_lava_tile", x, y, CELL, CELL);
                Art.sprite(g, "12_erupting", x, y, CELL, CELL);
                g.setPaint(new RadialGradientPaint(new Point(x + CELL / 2, y + CELL / 2), CELL * 0.9f,
                        new float[]{0f, 1f}, new Color[]{new Color(255, 200, 60, 150), new Color(255, 120, 20, 0)}));
                g.fillRect(x - CELL / 3, y - CELL / 3, CELL * 5 / 3, CELL * 5 / 3);
                break;
            }
            default: {
                if (!Art.sprite(g, "08_lava_tile", x, y, CELL, CELL)) {
                    g.setColor(new Color(200, 60, 40));
                    g.fillRect(x, y, CELL, CELL);
                }
                // kilau lava pelan
                float a = (float) (0.05 + 0.05 * Math.sin(time * 2 + x * 0.07 + y * 0.05));
                g.setColor(new Color(1f, 0.85f, 0.3f, Math.max(0, a)));
                g.fillRect(x, y, CELL, CELL);
            }
        }
    }

    private void drawExit(Graphics2D g, Position exit, boolean open) {
        double cx = (exit.getX() + 0.5) * CELL, bottom = (exit.getY() + 1) * CELL;
        if (open) {
            double pulse = 0.5 + 0.5 * Math.sin(time * 5);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, bottom - CELL * 0.5), (float) (CELL * 1.2),
                    new float[]{0f, 1f}, new Color[]{new Color(255, 230, 90, (int) (150 + 70 * pulse)), new Color(255, 200, 40, 0)}));
            g.fill(new Rectangle2D.Double(cx - CELL * 1.3, bottom - CELL * 1.8, CELL * 2.6, CELL * 2.6));
        }
        if (!Art.spriteFit(g, "07_exit", cx, bottom + 2, CELL * 1.15, CELL * 1.45, false, open ? 1f : 0.55f, 1, 1)) {
            g.setColor(new Color(60, 170, 90));
            g.fillRect((int) (cx - CELL / 2), (int) (bottom - CELL), CELL, CELL);
        }
        if (!open) {
            Art.lock(g, cx, bottom - CELL * 0.45, 24);
        }
    }

    /**
     * Garis putus-putus area pertarungan 9 x 9 Hades: Hades hanya mulai menyerang
     * bila Player masuk area ini. Lebih terang ketika Player sedang di dalamnya.
     */
    private void drawBossArena(Graphics2D g, Boss boss) {
        int r = Boss.ARENA_RADIUS;
        int bx = boss.getPosition().getX(), by = boss.getPosition().getY();
        int x0 = Math.max(0, bx - r), y0 = Math.max(0, by - r);
        int x1 = Math.min(GameMap.DEFAULT_COLS - 1, bx + r), y1 = Math.min(GameMap.DEFAULT_ROWS - 1, by + r);
        boolean inside = session != null && boss.isInArena(session.engine().getPlayer());
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f,
                new float[] {14f, 10f}, (float) (time * 30 % 24)));
        g.setColor(inside ? new Color(255, 70, 40, 230) : new Color(255, 200, 120, 150));
        g.drawRoundRect(x0 * CELL + 3, y0 * CELL + 3, (x1 - x0 + 1) * CELL - 6, (y1 - y0 + 1) * CELL - 6, 18, 18);
        g.setStroke(old);
    }

    private void drawBossTargets(Graphics2D g, Boss boss) {
        if (boss == null || !boss.isAlive()) return;
        List<Position> targets = new ArrayList<>(boss.getTargetTiles());
        if (boss.isWarning()) {
            double a = 0.5 + 0.4 * Math.sin(time * 18);
            for (Position t : targets) {
                int x = t.getX() * CELL, y = t.getY() * CELL;
                Art.sprite(g, "11_warning", x, y, CELL, CELL, false, (float) (0.35 + 0.4 * a));
                g.setColor(new Color(255, 40, 30, (int) (70 + 80 * a)));
                g.fillRect(x, y, CELL, CELL);
                g.setColor(new Color(255, 230, 90, 230));
                g.setStroke(new BasicStroke(3f));
                g.drawRect(x + 2, y + 2, CELL - 4, CELL - 4);
                g.setStroke(new BasicStroke(1f));
                Art.text(g, "!", Art.title(34), x + CELL / 2.0, y + CELL / 2.0 + 13, new Color(0xFFE45C),
                        new Color(0x5A0A0A), 6f, Art.CENTER);
            }
        } else if (boss.isAttacking()) {
            for (Position t : targets) {
                int x = t.getX() * CELL, y = t.getY() * CELL;
                Art.sprite(g, "12_erupting", x, y, CELL, CELL);
                g.setPaint(new RadialGradientPaint(new Point(x + CELL / 2, y + CELL / 2), CELL * 0.9f,
                        new float[]{0f, 1f}, new Color[]{new Color(255, 240, 160, 180), new Color(255, 100, 20, 0)}));
                g.fillRect(x - CELL / 3, y - CELL / 3, CELL * 5 / 3, CELL * 5 / 3);
            }
        }
    }

    private boolean isRing(GameMap map, int r, int c) {
        return r == 0 || c == 0 || r == map.getRows() - 1 || c == map.getCols() - 1;
    }

    private void drawBlock(Graphics2D g, GameMap map, Block bl) {
        int c = bl.getPosition().getX(), r = bl.getPosition().getY();
        int x = c * CELL, y = r * CELL;
        char s = bl.getSymbol();
        String sprite = (!isRing(map, r, c) && s == 'D') ? "stone" : "05_stone_wall";
        if (!isRing(map, r, c)) {
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new RoundRectangle2D.Double(x + 3, y + 6, CELL - 4, CELL - 4, 16, 16));
        }
        if (!Art.sprite(g, sprite, x, y, CELL, CELL)) {
            g.setColor(s == 'D' ? new Color(0x868686) : new Color(60, 60, 70));
            g.fillRect(x, y, CELL, CELL);
        }
        if (s == 'R') { // Reinforced Block: blok baja dengan paku emas
            g.setColor(new Color(90, 150, 255, 80));
            g.fill(new RoundRectangle2D.Double(x + 3, y + 3, CELL - 6, CELL - 6, 14, 14));
            g.setColor(Art.GOLD);
            for (int i = 0; i < 4; i++) {
                g.fill(new Ellipse2D.Double(x + (i % 2 == 0 ? 8 : CELL - 15), y + (i < 2 ? 8 : CELL - 15), 7, 7));
            }
        }
    }

    private void drawPowerUp(Graphics2D g, PowerUp pu) {
        String name;
        switch (pu.getType()) {
            case BOMB_UP:
                name = "13_power_up_bomb_up";
                break;
            case FIRE_UP:
                name = "14_power_up_fire_up";
                break;
            case SPEED_UP:
                name = "15_power_up_speed_up";
                break;
            case REMOTE_DETONATOR:
                name = "16_power_up_remote_detonator";
                break;
            default:
                name = "17_power_up_heart";
                break;
        }
        double a = age(pu);
        double pop = a < 0.3 ? 0.4 + 0.75 * Math.sin(Math.min(1, a / 0.3) * Math.PI / 2 * 1.2) : 1;
        double bob = Math.sin(time * 4 + pu.getPosition().getX()) * 3;
        double cx = (pu.getPosition().getX() + 0.5) * CELL, cy = (pu.getPosition().getY() + 0.5) * CELL;
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Ellipse2D.Double(cx - 18, cy + 18, 36, 10));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), CELL * 0.55f, new float[]{0f, 1f},
                new Color[]{new Color(255, 240, 150, 110), new Color(255, 220, 80, 0)}));
        g.fill(new Ellipse2D.Double(cx - CELL * 0.6, cy - CELL * 0.6, CELL * 1.2, CELL * 1.2));
        Art.spriteFit(g, name, cx, cy + CELL * 0.36 + bob, CELL * 0.72, CELL * 0.72, false, 1f, pop, pop);
    }

    private void drawBomb(Graphics2D g, Bomb b) {
        double a = age(b);
        Vis v = vis.get(b); // posisi tampilan (meluncur halus bila ditendang, B02)
        double bx = v != null && v.inited ? v.x : b.getPosition().getX();
        double by = v != null && v.inited ? v.y : b.getPosition().getY();
        double cx = (bx + 0.5) * CELL, cy = (by + 0.5) * CELL + 6;
        double pulse = 1 + 0.07 * Math.sin(a * (b.getType() == BombType.REMOTE ? 5 : 8 + a * 3))
                + (b.isSliding() ? 0.05 * Math.sin(time * 40) : 0);
        double in = a < 0.18 ? 0.4 + 0.6 * (a / 0.18) : 1;
        double r = CELL * (b.getType() == BombType.PUMPED ? 0.34 : 0.3) * pulse * in;
        Art.bomb(g, cx, cy, r, b.getType(), time);
    }

    private void drawEnemy(Graphics2D g, NormalEnemy n, Vis v) {
        double cx = (v.x + 0.5) * CELL, bottom = (v.y + 1) * CELL - 5;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new Ellipse2D.Double(cx - 24, bottom - 8, 48, 14));
        String sprite = v.moving ? SLIME[(int) (v.walk * 9) % SLIME.length] : "monster/idle";
        double sq = 1 + 0.045 * Math.sin(time * 7 + n.getPosition().getX() * 1.7);
        boolean chase = n.getState() == NormalEnemy.State.CHASE;
        if (!Art.spriteFit(g, sprite, cx, bottom, CELL * 0.92, CELL * 0.86, false, 1f, 2 - sq, sq)) {
            g.setColor(new Color(0xF08A1C));
            g.fill(new Ellipse2D.Double(cx - 22, bottom - 40, 44, 40));
        }
        if (chase) {
            double by = bottom - CELL * 0.9 + Math.sin(time * 12) * 2;
            g.setColor(new Color(0xE23B2E));
            g.fill(new Ellipse2D.Double(cx - 11, by - 22, 22, 22));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(cx - 11, by - 22, 22, 22));
            g.setStroke(new BasicStroke(1f));
            Art.text(g, "!", Art.title(17), cx, by - 6, Color.WHITE, null, 0, Art.CENTER);
        }
    }

    private void drawBoss(Graphics2D g, Boss boss, Vis v) {
        double cx = (v.x + 0.5) * CELL, bottom = (v.y + 1) * CELL - 2;
        double size = CELL * 1.95;
        double ox = 0, sx = 1, sy = 1;
        switch (boss.getAttackState()) {
            case WARNING:
                ox = Math.sin(time * 60) * 2.5;
                sx = sy = 1.04;
                g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, bottom - size * 0.4), (float) (size * 0.8),
                        new float[]{0f, 1f}, new Color[]{new Color(255, 40, 20, 140), new Color(255, 40, 20, 0)}));
                g.fill(new Ellipse2D.Double(cx - size * 0.9, bottom - size * 1.2, size * 1.8, size * 1.6));
                break;
            case ATTACKING:
                sx = 1.12;
                sy = 0.94;
                break;
            default:
                sy = 1 + 0.02 * Math.sin(time * 3);
                break;
        }
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new Ellipse2D.Double(cx - size * 0.38, bottom - 10, size * 0.76, 22));
        boolean drawn;
        if (bossFlash > 0 && ((int) (time * 30)) % 2 == 0) {
            drawn = Art.spriteFitFlash(g, "06_boss", cx + ox, bottom, size, size, 150, sx, sy);
        } else {
            drawn = Art.spriteFit(g, "06_boss", cx + ox, bottom, size, size, false, 1f, sx, sy);
        }
        if (!drawn) {
            g.setColor(new Color(40, 20, 40));
            g.fill(new Ellipse2D.Double(cx - 30, bottom - 70, 60, 70));
        }
        if (boss.isVulnerable()) {
            double top = bottom - Art.fitSize("06_boss", size, size).height * sy - 6;
            for (int i = 0; i < 3; i++) {
                double ang = time * 4 + i * Math.PI * 2 / 3;
                g.setColor(new Color(0xFFE45C));
                g.fill(Art.star(cx + Math.cos(ang) * 38, top + Math.sin(ang) * 9, 11, 5, 5, ang));
            }
            if (((int) (time * 4)) % 2 == 0) {
                Art.text(g, "LEMAH!", Art.title(22), cx, top - 16, new Color(0xFFE45C), new Color(0x4A0A0A), 6f, Art.CENTER);
            }
        }
    }

    private void drawPlayer(Graphics2D g, GameEngine e, Player p, Vis v) {
        double cx = (v.x + 0.5) * CELL, bottom = (v.y + 1) * CELL - 5;
        String sprite;
        double sx = 1, sy = 1, lift = 0;
        double boxW = CELL * 0.98, boxH = CELL * 1.2;
        GameState st = e.getGameState();
        if (!p.isAlive()) {
            sprite = "player/knockout";
            boxH = CELL * 0.95;
            boxW = CELL * 1.1;
        } else if (st == GameState.WIN) {
            sprite = "player/jump";
            lift = Math.abs(Math.sin(time * 7)) * 14;
        } else if (hurtT > 0) {
            sprite = "player/hurt";
        } else if (v.moving) {
            sprite = WALK[(int) (v.walk * 10) % WALK.length];
            sy = 1 + 0.025 * Math.sin(v.walk * 20);
        } else {
            sprite = "player/idle";
            sy = 1 + 0.02 * Math.sin(time * 4.5);
        }
        g.setColor(new Color(0, 0, 0, 100));
        g.fill(new Ellipse2D.Double(cx - 22, bottom - 8 + 0, 44, 14));
        float alpha = 1f;
        if (p.isInvulnerable() && p.isAlive()) alpha = ((int) (time * 12)) % 2 == 0 ? 0.35f : 0.95f;
        boolean flip = p.getDirection() == Direction.LEFT;
        if (!Art.spriteFit(g, sprite, cx, bottom - lift, boxW, boxH, flip, alpha, 2 - sy, sy)) {
            g.setColor(new Color(40, 110, 210));
            g.fill(new Ellipse2D.Double(cx - 20, bottom - 52, 40, 52));
        }
    }

    private void drawExplosion(Graphics2D g, Explosion ex) {
        double k = Math.min(1, age(ex) / Explosion.DURATION);
        float alpha = (float) Math.max(0, 1 - k * k * k);
        double scale = 0.95 + 0.3 * Math.sin(Math.min(1, k * 1.6) * Math.PI / 2);
        List<Position> cells = ex.getAffectedPositions();
        for (Position p : cells) {
            double cx = (p.getX() + 0.5) * CELL, cy = (p.getY() + 0.5) * CELL;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (CELL * 0.7),
                    new float[]{0f, 1f}, new Color[]{new Color(255, 210, 90, (int) (170 * alpha)), new Color(255, 100, 20, 0)}));
            g.fill(new Ellipse2D.Double(cx - CELL * 0.8, cy - CELL * 0.8, CELL * 1.6, CELL * 1.6));
            if (!Art.spriteFit(g, "09_explosion", cx, cy + CELL * 0.5 * scale, CELL * 1.05, CELL * 1.05, false, alpha, scale, scale)) {
                g.setColor(new Color(255, 150, 30, (int) (200 * alpha)));
                g.fillRect(p.getX() * CELL + 4, p.getY() * CELL + 4, CELL - 8, CELL - 8);
            }
        }
    }

    private void drawPopups(Graphics2D g) {
        for (Popup p : popups) {
            float a = (float) Math.max(0, Math.min(1, (1.2 - p.t) / 0.5));
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive(a));
            Art.text(g, p.text, Art.title(26), p.x, p.y, p.color, new Color(0x2B0E08), 7f, Art.CENTER);
            g.setComposite(old);
        }
    }

    // ---------------- HUD ----------------

    private void drawHud(Graphics2D g, GameEngine e) {
        Player p = e.getPlayer();
        Art.panel(g, 40, 14, 1200, 88, 34);

        // Potret
        double pcx = 94, pcy = 58;
        g.setColor(new Color(0x2A0F0A));
        g.fill(new Ellipse2D.Double(pcx - 37, pcy - 37, 74, 74));
        g.setPaint(new GradientPaint(0, (float) (pcy - 33), new Color(0xFFD94A), 0, (float) (pcy + 33), new Color(0xF0A01C)));
        g.fill(new Ellipse2D.Double(pcx - 33, pcy - 33, 66, 66));
        String face = e.getGameState() == GameState.WIN ? "player/face_happy"
                : hurtT > 0 ? "player/face_surprised" : p.getLives() <= 1 ? "player/face_angry" : "player/face_idle";
        Shape oldClip = g.getClip();
        g.clip(new Ellipse2D.Double(pcx - 33, pcy - 33, 66, 66));
        Art.spriteFit(g, face, pcx, pcy + 28, 64, 64);
        g.setClip(oldClip);
        g.setColor(Art.GOLD);
        g.setStroke(new BasicStroke(4f));
        g.draw(new Ellipse2D.Double(pcx - 35, pcy - 35, 70, 70));
        g.setStroke(new BasicStroke(1f));

        // Nama dan nyawa
        Art.text(g, "DEEPER", Art.body(18), 146, 42, Art.GOLD, new Color(0x2B0E08), 4f, Art.LEFT);
        for (int i = 0; i < Player.MAX_LIVES; i++) {
            double beat = i < p.getLives() && p.getLives() == 1 ? 1 + 0.12 * Math.sin(time * 9) : 1;
            Art.heart(g, 162 + i * 36, 72, 30 * beat, i < p.getLives());
        }

        // Statistik: bom aktif / kapasitas, jangkauan, kecepatan
        statChip(g, 352, 40, 104, () -> Art.bomb(g, 372, 62, 11, BombType.NORMAL, 0), p.getActiveBombs() + "/" + p.getBombCapacity());
        statChip(g, 466, 40, 84, () -> Art.sprite(g, "14_power_up_fire_up", 472, 41, 34, 34), String.valueOf(p.getBlastRange()));
        statChip(g, 560, 40, 102, () -> Art.sprite(g, "15_power_up_speed_up", 566, 41, 34, 34), String.format(Locale.US, "%.1f", p.getSpeed()));

        // Timer
        double tx = 672, ty = 24;
        int t = e.getTimer();
        boolean low = t <= 30 && e.getGameState() == GameState.PLAYING;
        Color top = low && ((int) (time * 3)) % 2 == 0 ? new Color(0xFF6A5A) : new Color(0xFFC84A);
        Color bot = low && ((int) (time * 3)) % 2 == 0 ? new Color(0xD9261C) : new Color(0xF08A1C);
        Art.glossButton(g, tx, ty, 184, 66, true, top, bot);
        Art.clock(g, tx + 38, ty + 33, 19);
        Art.text(g, String.format("%d:%02d", t / 60, t % 60), Art.title(38), tx + 126, ty + 46, Color.WHITE,
                new Color(0x7A3A0A), 6f, Art.CENTER);

        // Slot bom
        String[] keys = {"1", "2", "3"};
        BombType[] types = {BombType.NORMAL, BombType.PUMPED, BombType.REMOTE};
        for (int i = 0; i < 3; i++) {
            double sx = 874 + i * 66, sy = 28;
            boolean sel = p.getSelectedBombType() == types[i];
            boolean locked = types[i] == BombType.REMOTE && !p.isRemoteUnlocked();
            RoundRectangle2D slot = new RoundRectangle2D.Double(sx, sy, 58, 58, 13, 13);
            g.setColor(sel ? new Color(0xFFF1B0) : new Color(0x2A0F0A));
            g.fill(slot);
            g.setPaint(new GradientPaint(0, (float) sy, locked ? new Color(0x4A3A30) : new Color(sel ? 0xFFE7A0 : 0x5A2A1C),
                    0, (float) (sy + 58), locked ? new Color(0x2E2420) : new Color(sel ? 0xE0A83A : 0x34150E)));
            g.fill(new RoundRectangle2D.Double(sx + 3, sy + 3, 52, 52, 10, 10));
            g.setColor(sel ? Art.GOLD : (lockFlash > 0 && locked ? new Color(0xFF4A3A) : Art.GOLD_DARK));
            g.setStroke(new BasicStroke(sel ? 4f : 2.5f));
            g.draw(slot);
            g.setStroke(new BasicStroke(1f));
            if (locked) {
                Art.lock(g, sx + 29, sy + 29, 32 + (lockFlash > 0 ? Math.sin(time * 40) * 3 : 0));
            } else if (types[i] == BombType.REMOTE) {
                Art.sprite(g, "16_power_up_remote_detonator", sx + 6, sy + 6, 46, 46);
            } else {
                Art.bomb(g, sx + 29, sy + 34, types[i] == BombType.PUMPED ? 14 : 13, types[i], sel ? time : 0);
            }
            Art.text(g, keys[i], Art.title(16), sx + 52, sy + 53, Art.CREAM, new Color(0x2B0E08), 4f, Art.RIGHT);
        }

        // Skor
        Art.text(g, "SKOR", Art.body(17), 1214, 42, Art.GOLD, new Color(0x2B0E08), 4f, Art.RIGHT);
        Art.text(g, String.format("%06d", e.getScore()), Art.title(34), 1214, 86, Color.WHITE,
                new Color(0x2B0E08), 7f, Art.RIGHT);
    }

    private void statChip(Graphics2D g, double x, double y, double w, Runnable icon, String value) {
        Art.chip(g, x, y, w, 40);
        icon.run();
        Art.text(g, value, Art.title(22), x + w - 12, y + 29, Color.WHITE, new Color(0x2B0E08), 5f, Art.RIGHT);
    }

    private void drawBottomBar(Graphics2D g, GameEngine e) {
        Art.panel(g, 40, 814, 1200, 74, 30);
        Boss boss = e.getBoss();
        int total = Math.max(1, e.getMap().getEnemySpawns().size());
        int alive = e.getNormalEnemies().size();

        Art.text(g, "MUSUH", Art.body(17), 66, 842, Art.GOLD, new Color(0x2B0E08), 4f, Art.LEFT);
        for (int i = 0; i < total; i++) {
            double x = 66 + i * 50;
            if (i < alive) {
                Art.spriteFit(g, "monster/idle", x + 20, 880, 40, 32);
            } else {
                Art.spriteFit(g, "monster/dizzy_face", x + 20, 880, 40, 32, false, 0.28f, 1, 1);
            }
        }

        if (boss == null) return;
        // Potret Hades
        double cx = 372, cy = 851;
        g.setColor(new Color(0x2A0F0A));
        g.fill(new Ellipse2D.Double(cx - 34, cy - 34, 68, 68));
        Shape oldClip = g.getClip();
        g.clip(new Ellipse2D.Double(cx - 30, cy - 30, 60, 60));
        g.setPaint(new GradientPaint(0, (float) (cy - 30), new Color(0x6A2A5A), 0, (float) (cy + 30), new Color(0x2A0A22)));
        g.fill(new Ellipse2D.Double(cx - 30, cy - 30, 60, 60));
        Art.spriteFit(g, "06_boss", cx, cy + 30, 62, 62);
        g.setClip(oldClip);
        g.setColor(boss.isVulnerable() && ((int) (time * 6)) % 2 == 0 ? new Color(0xFFF08A) : Art.GOLD);
        g.setStroke(new BasicStroke(4f));
        g.draw(new Ellipse2D.Double(cx - 33, cy - 33, 66, 66));
        g.setStroke(new BasicStroke(1f));

        Art.text(g, "HADES", Art.title(26), 424, 846, Art.GOLD, new Color(0x2B0E08), 5f, Art.LEFT);
        Art.text(g, "FASE " + boss.getCurrentPhase(), Art.body(16), 424 + Art.textWidth(g, "HADES", Art.title(26)) + 16, 846, Art.CREAM, new Color(0x2B0E08), 4f, Art.LEFT);

        // Bar darah 8 segmen
        int max = boss.getMaxHealth();
        double bx = 424, by = 858, bw = 560, bh = 20, gap = 3;
        double seg = (bw - gap * (max - 1)) / max;
        g.setColor(new Color(20, 6, 4, 190));
        g.fill(new RoundRectangle2D.Double(bx - 4, by - 4, bw + 8, bh + 8, 14, 14));
        for (int i = 0; i < max; i++) {
            double sx = bx + i * (seg + gap);
            boolean full = i < boss.getHealth();
            g.setPaint(full ? new GradientPaint(0, (float) by, new Color(0xFF5A4A), 0, (float) (by + bh), new Color(0xB01C14))
                    : new GradientPaint(0, (float) by, new Color(0x3A2020), 0, (float) (by + bh), new Color(0x241212)));
            g.fill(new RoundRectangle2D.Double(sx, by, seg, bh, 6, 6));
            if (full) {
                g.setColor(new Color(255, 255, 255, 70));
                g.fill(new RoundRectangle2D.Double(sx + 2, by + 2, seg - 4, bh * 0.35, 4, 4));
            }
        }

        // Status
        String text;
        Color col = Color.WHITE;
        if (!boss.isAlive()) {
            text = "HADES KALAH!";
            col = new Color(0x7DFF8A);
        } else if (boss.isVulnerable()) {
            text = "LEMAH! SERANG!";
            col = ((int) (time * 5)) % 2 == 0 ? new Color(0xFFE45C) : Color.WHITE;
        } else if (boss.isWarning()) {
            text = "BERSIAP: " + patternName(boss);
            col = new Color(0xFF7A5A);
        } else if (boss.isAttacking()) {
            text = "MENYERANG!";
            col = new Color(0xFF4A3A);
        } else {
            text = "MENGINTAI...";
        }
        Art.text(g, text, Art.title(24), 1214, 862, col, new Color(0x2B0E08), 6f, Art.RIGHT);
    }

    private String patternName(Boss b) {
        if (b.getAttackPattern() == null) return "";
        switch (b.getAttackPattern()) {
            case HEAVY_PUNCH:
                return "TINJU BERAT";
            case SPIN_ATTACK:
                return "PUTARAN";
            case BEAM_ATTACK:
                return "SINAR";
            default:
                return "HANTAMAN";
        }
    }

    // ---------------- Overlay ----------------

    private void drawCountdown(Graphics2D g) {
        g.setColor(new Color(10, 2, 4, 70));
        g.fillRect(0, 0, LW, LH);
        boolean ready = phaseTime < COUNTDOWN_READY;
        String s = ready ? "SIAP?" : "MULAI!";
        double local = ready ? phaseTime : phaseTime - COUNTDOWN_READY;
        double pop = 1 + 0.12 * Math.max(0, 1 - local * 5);
        double cx = LW / 2.0, cy = BY + 5 * CELL + 46;
        AffineTransform at = g.getTransform();
        g.translate(cx, cy);
        g.scale(pop, pop);
        Art.titleText(g, s, Art.title(132), 0, 0,
                ready ? new Color(0xFFC62E) : new Color(0xA8FF6A),
                ready ? new Color(0xE8460F) : new Color(0x2AA02E), new Color(0x2B0E08), 18f);
        g.setTransform(at);
    }

    private void dim(Graphics2D g, int alpha) {
        g.setColor(new Color(10, 2, 4, alpha));
        g.fillRect(0, 0, LW, LH);
    }

    private void drawPause(Graphics2D g) {
        dim(g, 165);
        Art.panel(g, 400, 230, 480, 430, 40);
        Art.titleText(g, "PAUSE", Art.title(78), LW / 2.0, 340, new Color(0xFFD84A), new Color(0xF08A1C), new Color(0x2B0E08), 12f);
        pauseMenu.paint(g, LW / 2.0, 392, 330, 66, 22, 28);
        Art.plain(g, "Esc / P lanjut   -   R ulangi", Art.body(15), LW / 2.0, 640, new Color(0xE6B98A), Art.CENTER);
    }

    private void drawEnd(Graphics2D g) {
        dim(g, 175);
        Art.panel(g, 360, 140, 560, 640, 44);
        if (endWon) {
            Art.titleText(g, "MENANG!", Art.title(84), LW / 2.0, 252, new Color(0xFFE45C), new Color(0xF0A01C), new Color(0x2B0E08), 12f);
            Art.plain(g, "Boss Hades tumbang dan kamu berhasil keluar!", Art.body(19), LW / 2.0, 292, Art.CREAM, Art.CENTER);
        } else {
            Art.titleText(g, "KALAH", Art.title(84), LW / 2.0, 252, new Color(0xFF8A7A), new Color(0xD9261C), new Color(0x2B0E08), 12f);
            Art.plain(g, endTimeOut ? "Waktu habis..." : "Nyawa habis...", Art.body(19), LW / 2.0, 292, Art.CREAM, Art.CENTER);
        }
        double y = 350;
        y = statRow(g, y, "Musuh dikalahkan", endDefeated + " / " + endTotal);
        y = statRow(g, y, "Boss Hades", endBossDead ? "Kalah" : "Masih hidup");
        if (endWon) {
            y = statRow(g, y, "Bonus nyawa (x100)", "+" + endLives * 100);
            y = statRow(g, y, "Bonus waktu (x10)", "+" + endTimer * 10);
        }
        g.setColor(new Color(255, 201, 40, 110));
        g.fillRect(410, (int) y - 20, 460, 3);
        Art.text(g, "SKOR", Art.body(22), 420, y + 40, Art.GOLD, new Color(0x2B0E08), 5f, Art.LEFT);
        Art.text(g, String.format("%06d", endScore), Art.title(50), 860, y + 46, Color.WHITE, new Color(0x2B0E08), 8f, Art.RIGHT);
        endMenu.paint(g, LW / 2.0, 640, 330, 64, 24, 28);
    }

    private double statRow(Graphics2D g, double y, String label, String value) {
        Art.plain(g, label, Art.bodyPlain(21), 420, y, Art.CREAM, Art.LEFT);
        Art.plain(g, value, Art.body(21), 860, y, Color.WHITE, Art.RIGHT);
        return y + 42;
    }
}