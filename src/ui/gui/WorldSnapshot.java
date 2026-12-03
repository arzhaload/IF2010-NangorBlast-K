package ui.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import block.Block;
import bomb.Bomb;
import core.GameState;
import core.Position;
import core.Tile;
import enemy.Boss;
import enemy.NormalEnemy;
import engine.GameWorld;
import explosion.Explosion;
import map.GameMap;
import player.Player;
import powerup.PowerUp;

/**
 * Salinan keadaan dunia permainan pada satu saat (bonus GUI).
 *
 * Dibuat oleh thread lain sambil memegang kunci GameEngine, lalu dibaca oleh
 * thread Swing (EDT). Semua field final dan list tidak bisa diubah, jadi aman
 * dibaca dari thread mana pun tanpa kunci (immutable object).
 */
public final class WorldSnapshot {

    /** Satu entitas di peta: posisi tile dan simbolnya. */
    public static final class Thing {
        public final int x;
        public final int y;
        public final char symbol;
        public final double speed; // tile per detik, untuk animasi gerak (0 bila diam)
        public final int id;       // identitas entitas (bomb), stabil walau posisinya berpindah
        public final int dx, dy;   // arah luncur bomb (B02), 0 bila diam

        Thing(int x, int y, char symbol, double speed) {
            this(x, y, symbol, speed, 0, 0, 0);
        }

        Thing(int x, int y, char symbol, double speed, int id, int dx, int dy) {
            this.x = x;
            this.y = y;
            this.symbol = symbol;
            this.speed = speed;
            this.id = id;
            this.dx = dx;
            this.dy = dy;
        }
    }

    /** Satu ledakan: tile pusat dan semua tile yang terkena. */
    public static final class Blast {
        public final int cx;
        public final int cy;
        public final List<int[]> tiles;

        Blast(int cx, int cy, List<int[]> tiles) {
            this.cx = cx;
            this.cy = cy;
            this.tiles = tiles;
        }
    }

    public final long createdAt = System.nanoTime();
    public final int rows;
    public final int cols;
    public final char[][] tiles;  // simbol tile peta: '.', 'H', '!', '^', 'X'
    public final char[][] blocks; // simbol block: '#', 'D', 'R', atau 0 bila kosong
    public final int exitX;
    public final int exitY;

    public final int playerX;
    public final int playerY;
    public final double playerSpeed;
    public final int lives;
    public final int maxLives;
    public final boolean invulnerable;
    public final char selectedBomb;
    public final int activeBombs;
    public final int bombCapacity;
    public final int blastRange;
    public final boolean remoteUnlocked;

    public final List<Thing> enemies;
    public final List<Thing> bombs;
    public final List<Thing> powerUps;
    public final List<Blast> blasts;

    public final boolean bossAlive;
    public final int bossX;
    public final int bossY;
    public final int bossHealth;
    public final int bossMaxHealth;
    public final int bossPhase;
    public final boolean bossWarning;
    public final boolean bossAttacking;
    public final boolean bossVulnerable;
    public final String bossPattern;
    public final List<int[]> bossTargets;

    public final int score;
    public final int timer;
    public final GameState state;

    private WorldSnapshot(GameWorld world) {
        GameMap map = world.getMap();
        rows = map.getRows();
        cols = map.getCols();
        tiles = new char[rows][cols];
        blocks = new char[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Tile t = map.getTile(r, c);
                tiles[r][c] = t == null ? '.' : t.getSymbol();
            }
        }
        for (Block b : world.getBlocks()) {
            if (b.isActive() && inside(b.getPosition())) {
                blocks[b.getPosition().getY()][b.getPosition().getX()] = b.getSymbol();
            }
        }
        Position exit = map.getExitPosition();
        exitX = exit == null ? -1 : exit.getX();
        exitY = exit == null ? -1 : exit.getY();

        Player p = world.getPlayer();
        playerX = p.getPosition().getX();
        playerY = p.getPosition().getY();
        playerSpeed = p.getSpeed() / Player.BASE_MOVE_INTERVAL;
        lives = p.getLives();
        maxLives = Player.MAX_LIVES;
        invulnerable = p.isInvulnerable();
        selectedBomb = p.getSelectedBombType().getSymbol();
        activeBombs = p.getActiveBombs();
        bombCapacity = p.getBombCapacity();
        blastRange = p.getBlastRange();
        remoteUnlocked = p.isRemoteUnlocked();

        List<Thing> en = new ArrayList<>();
        for (NormalEnemy e : world.getNormalEnemies()) {
            if (e.isAlive()) {
                en.add(new Thing(e.getPosition().getX(), e.getPosition().getY(), 'E', e.getSpeed()));
            }
        }
        enemies = Collections.unmodifiableList(en);

        List<Thing> bo = new ArrayList<>();
        for (Bomb b : world.getBombs()) {
            if (b.isActive()) {
                int dx = b.isSliding() ? b.getSlideDirection().getDx() : 0;
                int dy = b.isSliding() ? b.getSlideDirection().getDy() : 0;
                bo.add(new Thing(b.getPosition().getX(), b.getPosition().getY(), b.getSymbol(), 0,
                        b.getId(), dx, dy));
            }
        }
        bombs = Collections.unmodifiableList(bo);

        List<Thing> pu = new ArrayList<>();
        for (PowerUp u : world.getPowerUps()) {
            if (u.isActive()) {
                pu.add(new Thing(u.getPosition().getX(), u.getPosition().getY(), u.getSymbol(), 0));
            }
        }
        powerUps = Collections.unmodifiableList(pu);

        List<Blast> bl = new ArrayList<>();
        for (Explosion ex : world.getExplosions()) {
            if (ex.isActive() && !ex.isFinished()) {
                List<int[]> cells = new ArrayList<>();
                for (Position pos : ex.getAffectedPositions()) {
                    cells.add(new int[] { pos.getX(), pos.getY() });
                }
                bl.add(new Blast(ex.getPosition().getX(), ex.getPosition().getY(),
                        Collections.unmodifiableList(cells)));
            }
        }
        blasts = Collections.unmodifiableList(bl);

        Boss boss = world.getBoss();
        bossAlive = boss != null && boss.isAlive();
        bossX = boss == null ? -1 : boss.getPosition().getX();
        bossY = boss == null ? -1 : boss.getPosition().getY();
        bossHealth = boss == null ? 0 : boss.getHealth();
        bossMaxHealth = boss == null ? Boss.MAX_HEALTH : boss.getMaxHealth();
        bossPhase = boss == null ? 1 : boss.getCurrentPhase();
        bossWarning = bossAlive && boss.isWarning();
        bossAttacking = bossAlive && boss.isAttacking();
        bossVulnerable = bossAlive && boss.isVulnerable();
        bossPattern = boss == null || boss.getAttackPattern() == null ? "" : boss.getAttackPattern().name();
        List<int[]> targets = new ArrayList<>();
        if (bossAlive) {
            for (Position pos : boss.getTargetTiles()) {
                targets.add(new int[] { pos.getX(), pos.getY() });
            }
        }
        bossTargets = Collections.unmodifiableList(targets);

        score = world.getScore();
        timer = world.getTimer();
        state = world.getGameState();
    }

    private boolean inside(Position p) {
        return p.getX() >= 0 && p.getY() >= 0 && p.getX() < cols && p.getY() < rows;
    }

    /**
     * Salin keadaan dunia. Pemanggil wajib memegang kunci GameEngine
     * (synchronized pada objek world) supaya list tidak berubah di tengah penyalinan.
     */
    public static WorldSnapshot of(GameWorld world) {
        return new WorldSnapshot(world);
    }

    public boolean exitOpen() {
        return enemies.isEmpty() && !bossAlive;
    }
}
