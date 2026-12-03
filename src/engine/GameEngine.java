package engine;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import block.Block;
import bomb.Bomb;
import core.GameState;
import core.Position;
import enemy.Boss;
import enemy.NormalEnemy;
import event.EventPublisher;
import event.GameEvent;
import event.ScoreKeeper;
import event.Subscriber;
import explosion.Explosion;
import map.GameMap;
import player.Player;
import powerup.PowerUp;
import util.Entities;
import action.PlayerAction;
import ui.Command;
import ui.InputSource;
import ui.Renderer;

/**
 * Implementasi utama pengelola state dan alur permainan (F00 - Inisialisasi
 * Permainan, F08 - Score, dan F09 - Game Flow).
 *
 * Tiga proses berjalan bersamaan (F09.3): thread input membaca keyboard,
 * thread game loop memperbarui dunia permainan, dan thread render menampilkan
 * peta. Semua akses ke state dijaga dengan synchronized pada GameEngine.
 */
public class GameEngine implements GameWorld {
    public static final int INITIAL_TIMER = 300;
    public static final String MAP_PATH = "config/red_mountain.txt";

    private static final long TICK_MS = 50;
    private static final long RENDER_MS = 250;
    private static final double MAX_DT = 0.1;

    private GameMap map;
    private Player player;
    private final List<NormalEnemy> normalEnemies = new ArrayList<>();
    private Boss boss;
    private final List<Bomb> bombs = new ArrayList<>();
    private final List<Explosion> explosions = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();
    private final List<PowerUp> powerUps = new ArrayList<>();
    private int score;
    private double timeLeft;
    private GameState gameState;

    // Sumber peta aktif agar restart() (F00.4) mengulang peta yang sama (default / kustom B03)
    private String customMapPath;
    private List<String> customMapLines;

    private final EventPublisher<GameEvent> events = new EventPublisher<>();

    private boolean bossRewarded;
    private boolean quitRequested;
    private double moveCommandCooldown;

    public GameEngine() {
        this.score = 0;
        this.timeLeft = INITIAL_TIMER;
        this.gameState = GameState.MENU;
        // Score dihitung dari event permainan (Observer pattern)
        events.subscribe(new ScoreKeeper(this));
    }

    /** Daftarkan pendengar event permainan, misalnya logger atau GUI. */
    public void addSubscriber(Subscriber<? super GameEvent> subscriber) {
        events.subscribe(subscriber);
    }

    // ------------------------------------------------------------------
    // Inisialisasi (F00.2) dan restart (F00.4)
    // ------------------------------------------------------------------

    /**
     * Muat map (default atau sumber kustom terakhir), buat semua entitas, lalu
     * masuk ke GameState.PLAYING.
     *
     * @throws map.InvalidMapException jika map tidak valid (F00.3)
     */
    public synchronized void startNewGame() {
        GameMap newMap = new GameMap();
        if (customMapLines != null) {
            newMap.loadFromLines(customMapLines);
        } else if (customMapPath != null) {
            newMap.loadMap(customMapPath);
        } else {
            newMap.loadMap(resolveMapPath());
        }
        initializeWorld(newMap);
    }

    /**
     * Mulai permainan dari file map tertentu (mis. hasil simpanan Bonus B03 Map Maker).
     *
     * @throws map.InvalidMapException jika file tidak terbaca atau map tidak valid
     */
    public synchronized void startNewGame(String mapPath) {
        GameMap newMap = new GameMap();
        newMap.loadMap(mapPath);
        this.customMapPath = mapPath;
        this.customMapLines = null;
        initializeWorld(newMap);
    }

    /**
     * Mulai permainan langsung dari daftar baris grid 14x10 (dipakai saat memainkan
     * map kustom langsung dari Bonus B03 Map Maker).
     *
     * @throws map.InvalidMapException jika map tidak valid (F00.3)
     */
    public synchronized void startNewGame(List<String> mapLines) {
        GameMap newMap = new GameMap();
        newMap.loadFromLines(mapLines);
        this.customMapLines = new ArrayList<>(mapLines);
        this.customMapPath = null;
        initializeWorld(newMap);
    }

    private void initializeWorld(GameMap newMap) {
        this.map = newMap;
        this.player = new Player(map.getPlayerSpawn());

        normalEnemies.clear();
        // Jenis enemy bergantian: Patrol, Chase, Patrol, Chase, Patrol
        int index = 0;
        for (Position spawn : map.getEnemySpawns()) {
            NormalEnemy.Behavior type = (index % 2 == 0) ? NormalEnemy.Behavior.PATROL : NormalEnemy.Behavior.CHASE;
            normalEnemies.add(new NormalEnemy(spawn, type));
            index++;
        }
        this.boss = new Boss(map.getBossSpawn());

        blocks.clear();
        blocks.addAll(map.getBlocks());
        for (NormalEnemy e : normalEnemies) {
            e.initPatrolPath(this);
        }
        bombs.clear();
        explosions.clear();
        powerUps.clear();
        powerUps.addAll(map.getInitialPowerUps());

        this.score = 0;
        this.timeLeft = INITIAL_TIMER;
        this.bossRewarded = false;
        this.quitRequested = false;
        this.moveCommandCooldown = 0;
        this.gameState = GameState.PLAYING;
        events.publish(new GameEvent(GameEvent.Type.GAME_STARTED));
    }

    private String resolveMapPath() {
        java.io.File direct = new java.io.File(MAP_PATH);
        if (direct.exists()) {
            return MAP_PATH;
        }
        java.io.File parent = new java.io.File("..", MAP_PATH);
        if (parent.exists()) {
            return parent.getPath();
        }
        return MAP_PATH;
    }

    public synchronized void restart() {
        startNewGame();
    }

    public synchronized void pause() {
        if (gameState == GameState.PLAYING) {
            gameState = GameState.PAUSED;
            events.publish(new GameEvent(GameEvent.Type.GAME_PAUSED));
        }
    }

    public synchronized void resume() {
        if (gameState == GameState.PAUSED) {
            gameState = GameState.PLAYING;
            events.publish(new GameEvent(GameEvent.Type.GAME_RESUMED));
        }
    }

    // ------------------------------------------------------------------
    // Akses state (GameWorld)
    // ------------------------------------------------------------------

    @Override
    public GameMap getMap() {
        return map;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public List<NormalEnemy> getNormalEnemies() {
        return normalEnemies;
    }

    @Override
    public Boss getBoss() {
        return boss;
    }

    @Override
    public List<Bomb> getBombs() {
        return bombs;
    }

    @Override
    public List<Explosion> getExplosions() {
        return explosions;
    }

    @Override
    public List<Block> getBlocks() {
        return blocks;
    }

    @Override
    public List<PowerUp> getPowerUps() {
        return powerUps;
    }

    @Override
    public synchronized void addBomb(Bomb bomb) {
        if (Entities.existsActiveAt(bombs, bomb.getPosition())) {
            return;
        }
        bombs.add(bomb);
        events.publish(new GameEvent(GameEvent.Type.BOMB_PLACED, "di " + describe(bomb.getPosition())));
    }

    @Override
    public synchronized void addExplosion(Explosion explosion) {
        explosions.add(explosion);
        events.publish(new GameEvent(GameEvent.Type.EXPLOSION, "di " + describe(explosion.getPosition())));
    }

    @Override
    public synchronized GameState getGameState() {
        return gameState;
    }

    @Override
    public synchronized int getScore() {
        return score;
    }

    @Override
    public synchronized void addScore(int points) {
        this.score += points;
    }

    @Override
    public synchronized int getTimer() {
        return (int) Math.ceil(Math.max(timeLeft, 0));
    }

    private static String describe(Position p) {
        return "(" + p.getX() + "," + p.getY() + ")";
    }

    public synchronized boolean isQuitRequested() {
        return quitRequested;
    }

    // ------------------------------------------------------------------
    // Satu langkah permainan
    // ------------------------------------------------------------------

    /**
     * Maju sebesar dt detik. Tidak melakukan apa-apa kalau tidak sedang PLAYING,
     * jadi saat PAUSED timer, fuse bomb, dan lava ikut berhenti (F09.5).
     */
    public synchronized void tick(double dt) {
        if (gameState != GameState.PLAYING) {
            return;
        }
        timeLeft -= dt;
        moveCommandCooldown -= dt;

        player.update(dt, this);
        for (NormalEnemy e : new ArrayList<>(normalEnemies)) {
            if (e.isAlive()) {
                e.update(dt, this);
            }
        }
        if (boss != null && boss.isAlive()) {
            boss.update(dt, this);
        }
        map.update(dt, this);
        for (Bomb b : new ArrayList<>(bombs)) {
            if (b.isActive()) {
                b.update(dt, this);
            }
        }
        for (Explosion e : new ArrayList<>(explosions)) {
            e.update(dt, this);
        }

        cleanUp();
        checkGameOver();
    }

    /** Buang entitas yang sudah selesai dan beri score untuk musuh yang kalah. */
    private void cleanUp() {
        bombs.removeIf(b -> !b.isActive());
        explosions.removeIf(e -> e.isFinished() || !e.isActive());
        blocks.removeIf(b -> !b.isActive());
        powerUps.removeIf(pu -> !pu.isActive());

        Iterator<NormalEnemy> it = normalEnemies.iterator();
        while (it.hasNext()) {
            NormalEnemy e = it.next();
            if (!e.isAlive()) {
                e.setActive(false);
                it.remove();
                events.publish(new GameEvent(GameEvent.Type.ENEMY_DEFEATED, "di " + describe(e.getPosition())));
            }
        }
        if (boss != null && !boss.isAlive() && !bossRewarded) {
            bossRewarded = true;
            boss.setActive(false);
            events.publish(new GameEvent(GameEvent.Type.BOSS_DEFEATED));
        }
    }

    /** Kondisi WIN dan LOSE (F09.4). */
    private void checkGameOver() {
        if (!player.isAlive() || timeLeft <= 0) {
            gameState = GameState.LOSE;
            events.publish(new GameEvent(GameEvent.Type.GAME_LOST, player.isAlive() ? "waktu habis" : "nyawa habis"));
            return;
        }
        boolean allDefeated = normalEnemies.isEmpty() && (boss == null || !boss.isAlive());
        boolean atExit = player.getPosition().equals(map.getExitPosition());
        if (allDefeated && atExit) {
            gameState = GameState.WIN;
            events.publish(new GameEvent(GameEvent.Type.GAME_WON));
        }
    }

    // ------------------------------------------------------------------
    // Perintah pemain
    // ------------------------------------------------------------------

    public synchronized void applyCommand(Command cmd) {
        switch (cmd) {
            case QUIT:
                quitRequested = true;
                return;
            case RESTART:
                startNewGame();
                return;
            case PAUSE:
                if (gameState == GameState.PLAYING) {
                    pause();
                } else if (gameState == GameState.PAUSED) {
                    resume();
                }
                return;
            default:
                break;
        }
        if (gameState != GameState.PLAYING) {
            return;
        }
        PlayerAction action = cmd.toAction();
        if (action != null) {
            action.execute(player, this);
        }
    }

    /**
     * Ambil perintah dari input. Perintah gerak diberi jeda sesuai kecepatan
     * Player supaya "ddd" tidak habis ditolak oleh cooldown gerak.
     */
    private synchronized void processInput(InputSource input) {
        Command cmd;
        while ((cmd = input.poll()) != null) {
            if (cmd.isMovement() && gameState == GameState.PLAYING) {
                if (moveCommandCooldown > 0) {
                    input.pushBack(cmd);
                    return;
                }
                boolean moved = playerMoves(cmd);
                if (moved) {
                    moveCommandCooldown = 1.05 * Player.BASE_MOVE_INTERVAL / player.getSpeed();
                    return;
                }
            } else {
                applyCommand(cmd);
                if (gameState.isGameOver() || quitRequested) {
                    return;
                }
            }
        }
    }

    private boolean playerMoves(Command cmd) {
        return cmd.toAction().execute(player, this);
    }

    // ------------------------------------------------------------------
    // Game loop dan render (F09.3)
    // ------------------------------------------------------------------

    private synchronized void renderFrame(Renderer renderer) {
        if (gameState == GameState.PLAYING || gameState == GameState.PAUSED) {
            renderer.render(this);
        }
    }

    /**
     * Jalankan permainan sampai menang, kalah, atau pemain keluar. Dipanggil
     * setelah startNewGame().
     */
    public void start(InputSource input, Renderer renderer) {
        ScheduledExecutorService renderThread = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "render");
            t.setDaemon(true);
            return t;
        });
        renderThread.scheduleAtFixedRate(() -> renderFrame(renderer), 0, RENDER_MS, TimeUnit.MILLISECONDS);

        long last = System.nanoTime();
        try {
            while (!isQuitRequested() && !getGameState().isGameOver()) {
                long now = System.nanoTime();
                double dt = Math.min((now - last) / 1e9, MAX_DT);
                last = now;

                processInput(input);
                tick(dt);
                Thread.sleep(TICK_MS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            renderThread.shutdownNow();
            try {
                renderThread.awaitTermination(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        synchronized (this) {
            if (gameState.isGameOver()) {
                renderer.renderGameOver(this);
            }
        }
    }
}
