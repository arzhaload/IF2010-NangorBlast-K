package enemy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import block.Block;
import bomb.Bomb;
import core.Direction;
import core.Entity;
import core.Position;
import core.Tile;
import damageable.Damageable;
import engine.GameWorld;
import engine.Tickable;
import map.LavaTile;
import player.Player;
import util.Entities;

/**
 * Representasi Normal Enemy pada peta permainan (F05.1 & F05.2).
 *
 * Setiap Normal Enemy punya jalur patrol yang ditentukan di awal permainan
 * (lorong lurus di sekitar titik spawn) dan berjalan bolak-balik di jalur itu.
 * Chase Enemy meninggalkan jalurnya untuk mengejar Player saat Player masuk
 * jarak deteksi 3 tile, lalu kembali ke jalur patrol saat Player keluar dari
 * jarak deteksi.
 */
public class NormalEnemy extends Entity implements Damageable, Tickable {
    /** Jenis Normal Enemy (F05.2): salah satu dari patrol atau chase. */
    public enum Behavior {
        PATROL,
        CHASE
    }

    /** Kondisi enemy saat ini. Patrol Enemy selalu PATROL. */
    public enum State {
        PATROL,
        CHASE
    }

    public static final double DEFAULT_SPEED = 1.7; // tile per detik
    public static final int DETECTION_DISTANCE = 3;
    public static final int PATROL_RADIUS = 4;
    public static final int CONTACT_DAMAGE = 1;

    private int health = 1;
    private int scoreValue = 100;
    private double speed = DEFAULT_SPEED;
    private final Behavior behavior;
    private State state = State.PATROL;
    private double moveTimer;

    private List<Position> patrolPath = new ArrayList<>();
    private int pathStep = 1;

    public NormalEnemy(Position position) {
        this(position, Behavior.PATROL);
    }

    public NormalEnemy(Position position, Behavior behavior) {
        super(position);
        this.behavior = behavior;
        this.moveTimer = 1.0 / speed;
        this.patrolPath.add(position);
    }

    @Override
    public char getSymbol() {
        return 'E';
    }

    @Override
    public void takeDamage(int amount) {
        // Score +100 diberikan GameEngine saat enemy yang kalah dibersihkan dari daftar.
        this.health -= amount;
    }

    @Override
    public boolean isAlive() {
        return health > 0;
    }

    public Behavior getBehavior() {
        return behavior;
    }

    public State getState() {
        return state;
    }

    public double getSpeed() {
        return speed;
    }

    public int getScoreValue() {
        return scoreValue;
    }

    public List<Position> getPatrolPath() {
        return patrolPath;
    }

    // ------------------------------------------------------------------
    // Jalur patrol
    // ------------------------------------------------------------------

    /**
     * Tentukan jalur patrol: lorong lurus (mendatar atau menurun, mana yang
     * lebih panjang) sepanjang maksimal PATROL_RADIUS tile ke tiap sisi dari
     * titik spawn. Dipanggil GameEngine setelah map dan Block siap.
     */
    public void initPatrolPath(GameWorld world) {
        List<Position> horizontal = corridor(world, Direction.LEFT, Direction.RIGHT);
        List<Position> vertical = corridor(world, Direction.UP, Direction.DOWN);
        patrolPath = horizontal.size() >= vertical.size() ? horizontal : vertical;
        pathStep = 1;
    }

    private List<Position> corridor(GameWorld world, Direction first, Direction second) {
        List<Position> path = new ArrayList<>();
        Position p = position;
        for (int i = 0; i < PATROL_RADIUS; i++) {
            p = p.move(first, 1);
            if (!isOpenTile(world, p)) {
                break;
            }
            path.add(0, p);
        }
        path.add(position);
        p = position;
        for (int i = 0; i < PATROL_RADIUS; i++) {
            p = p.move(second, 1);
            if (!isOpenTile(world, p)) {
                break;
            }
            path.add(p);
        }
        return path;
    }

    // ------------------------------------------------------------------
    // Game loop
    // ------------------------------------------------------------------

    /**
     * Perbarui kondisi, bergerak satu tile tiap 1/speed detik, lalu melukai
     * Player jika berada di tile yang sama.
     */
    @Override
    public void update(double dt, GameWorld world) {
        if (!isAlive() || !isActive()) {
            return;
        }
        Player player = world.getPlayer();
        boolean playerAlive = player != null && player.isAlive();

        Route toPlayer = null;
        if (behavior == Behavior.CHASE && playerAlive) {
            toPlayer = findRoute(world, p -> p.equals(player.getPosition()), player.getPosition());
        }
        if (toPlayer != null && toPlayer.length <= DETECTION_DISTANCE) {
            state = State.CHASE;
        } else {
            state = State.PATROL;
        }

        moveTimer -= dt;
        if (moveTimer <= 0) {
            moveTimer = 1.0 / speed;
            if (state == State.CHASE) {
                chase(world, player.getPosition());
            } else {
                patrol(world);
            }
        }

        if (playerAlive && player.getPosition().equals(position)) {
            player.takeDamage(CONTACT_DAMAGE);
        }
    }

    /**
     * Berjalan bolak-balik di jalur patrol. Jika sedang berada di luar jalur
     * (misalnya habis mengejar), kembali dulu ke jalur terdekat. Jika langkah
     * berikutnya terhalang Bomb atau enemy lain, balik arah.
     */
    public void patrol(GameWorld world) {
        int index = patrolPath.indexOf(position);
        if (index < 0) {
            Route back = findRoute(world, patrolPath::contains, null);
            if (back != null) {
                setPosition(position.move(back.firstStep, 1));
            }
            return;
        }
        if (patrolPath.size() < 2) {
            return;
        }
        int next = index + pathStep;
        if (next < 0 || next >= patrolPath.size()) {
            pathStep = -pathStep;
            next = index + pathStep;
        }
        Position target = patrolPath.get(next);
        if (isFree(world, target)) {
            setPosition(target);
        } else {
            pathStep = -pathStep;
        }
    }

    /**
     * Melangkah satu tile mendekati Player lewat jalur terpendek. Jika tidak ada
     * jalur, berpatroli seperti biasa.
     */
    public void chase(GameWorld world, Position target) {
        Route route = findRoute(world, p -> p.equals(target), target);
        if (route == null) {
            patrol(world);
            return;
        }
        setPosition(position.move(route.firstStep, 1));
    }

    // ------------------------------------------------------------------
    // Pencarian jalur dan pengecekan tile
    // ------------------------------------------------------------------

    /** Hasil pencarian jalur: arah langkah pertama dan banyak langkah sampai tujuan. */
    private static class Route {
        final Direction firstStep;
        final int length;

        Route(Direction firstStep, int length) {
            this.firstStep = firstStep;
            this.length = length;
        }
    }

    /**
     * Cari jalur terpendek (BFS) ke tile pertama yang memenuhi isGoal. Jarak ke
     * Player dihitung dari panjang jalur ini, jadi Player yang terpisah tembok
     * tidak dianggap dekat. Tile Player boleh dimasuki walau sedang berdiri di Lava.
     *
     * @return null jika tidak ada jalur atau enemy sudah berada di tujuan
     */
    private Route findRoute(GameWorld world, Predicate<Position> isGoal, Position playerTile) {
        if (isGoal.test(position)) {
            return null;
        }
        Map<Position, Direction> firstStep = new HashMap<>();
        Map<Position, Integer> steps = new HashMap<>();
        Deque<Position> queue = new ArrayDeque<>();
        steps.put(position, 0);
        queue.add(position);

        while (!queue.isEmpty()) {
            Position current = queue.poll();
            for (Direction d : Direction.values()) {
                Position next = current.move(d, 1);
                if (steps.containsKey(next)) {
                    continue;
                }
                boolean passable = (playerTile != null && next.equals(playerTile))
                        ? isWalkableTile(world, next) && !hasObstacle(world, next)
                        : isFree(world, next);
                if (!passable) {
                    continue;
                }
                steps.put(next, steps.get(current) + 1);
                firstStep.put(next, current.equals(position) ? d : firstStep.get(current));
                if (isGoal.test(next)) {
                    return new Route(firstStep.get(next), steps.get(next));
                }
                queue.add(next);
            }
        }
        return null;
    }

    private boolean isWalkableTile(GameWorld world, Position p) {
        Tile tile = world.getMap().getTile(p.getY(), p.getX());
        return tile != null && tile.isWalkable();
    }

    /** Tile tanpa Lava dan tanpa Block aktif (dipakai untuk menyusun jalur patrol). */
    private boolean isOpenTile(GameWorld world, Position p) {
        Tile tile = world.getMap().getTile(p.getY(), p.getX());
        if (tile == null || !tile.isWalkable() || tile instanceof LavaTile) {
            return false;
        }
        return !Entities.existsActiveAt(world.getBlocks(), p);
    }

    /** Tile boleh dimasuki sekarang: terbuka dan tidak ada Bomb, enemy lain, atau Boss. */
    private boolean isFree(GameWorld world, Position p) {
        return isOpenTile(world, p) && !hasObstacle(world, p);
    }

    private boolean hasObstacle(GameWorld world, Position p) {
        if (Entities.existsActiveAt(world.getBlocks(), p) || Entities.existsActiveAt(world.getBombs(), p)) {
            return true;
        }
        if (Entities.existsAt(world.getNormalEnemies(), p, other -> other != this && other.isAlive())) {
            return true;
        }
        Boss boss = world.getBoss();
        return boss != null && boss.isAlive() && boss.getPosition().equals(p);
    }
}
