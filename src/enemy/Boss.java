package enemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import block.Block;
import core.Direction;
import core.Entity;
import core.Position;
import damageable.Damageable;
import engine.GameWorld;
import engine.Tickable;
import player.Player;
import util.Entities;

/**
 * Representasi Boss Enemy untuk Map Type C: Red Mountain - Hades (F05.3.1 &
 * F05.3.4).
 *
 * Hades diam di tempatnya dan menyerang berulang: pilih pola, tampilkan Warning
 * 1 detik (arah dan target dikunci), serang sesuai durasi pola, lalu cooldown 5
 * detik. Setelah Heavy Punch atau Spin Attack, Hades rentan pada 4 detik
 * pertama cooldown.
 */
public class Boss extends Entity implements Damageable, Tickable {
    /** Tahap serangan Hades. */
    public enum AttackState {
        COOLDOWN,
        WARNING,
        ATTACKING
    }

    public static final int MAX_HEALTH = 8;
    public static final double WARNING_DURATION = 1.0;
    public static final double COOLDOWN_DURATION = 5.0;
    public static final double VULNERABLE_WINDOW = 4.0;
    public static final double FIRST_ATTACK_DELAY = 3.0;
    public static final int ATTACK_DAMAGE = 1;
    /**
     * Area pertarungan Hades: kotak 9 x 9 berpusat di Hades (radius 4 tile).
     * Hades hanya memulai serangan baru bila Player berada di dalam area ini
     * (F05.3.1: serangan dipilih "sesuai kondisi dan jangkauannya").
     */
    public static final int ARENA_RADIUS = 4;

    private int health = MAX_HEALTH;
    private final int maxHealth = MAX_HEALTH;
    private int currentPhase = 1;
    private boolean isVulnerable = false;

    private Direction direction = Direction.LEFT;
    private AttackPattern attackPattern;
    private AttackPattern lastPattern;
    private double attackCooldown = FIRST_ATTACK_DELAY;
    private double cooldownElapsed = 0;
    private boolean vulnerableAfterCooldown = false;

    private AttackState attackState = AttackState.COOLDOWN;
    private double stateTimer = 0;
    private List<Position> targetTiles = new ArrayList<>();
    private boolean hitApplied = false;

    private final Random random;

    public Boss(Position position) {
        this(position, new Random());
    }

    public Boss(Position position, Random random) {
        super(position);
        this.random = random;
    }

    @Override
    public char getSymbol() {
        // Simbol Boss pada map adalah 'B' sesuai Legenda F07.2. Simbol 'H' dipakai LavaTile.
        return 'B';
    }

    // ------------------------------------------------------------------
    // Damage dan fase
    // ------------------------------------------------------------------

    /** Damage hanya diterima saat rentan (F05.3.1). */
    @Override
    public void takeDamage(int amount) {
        if (!isVulnerable || amount <= 0 || !isAlive()) {
            return;
        }
        this.health = Math.max(0, this.health - amount);
        checkPhase();
        if (!isAlive()) {
            isVulnerable = false;
            attackState = AttackState.COOLDOWN;
            targetTiles.clear();
        }
    }

    @Override
    public boolean isAlive() {
        return health > 0;
    }

    /** Fase 2 dimulai saat health mencapai setengah dari health maksimum. */
    public void checkPhase() {
        if (health <= maxHealth / 2) {
            currentPhase = 2;
        }
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public int getCurrentPhase() {
        return currentPhase;
    }

    public boolean isVulnerable() {
        return isVulnerable;
    }

    public Direction getDirection() {
        return direction;
    }

    public AttackPattern getAttackPattern() {
        return attackPattern;
    }

    public AttackState getAttackState() {
        return attackState;
    }

    public double getAttackCooldown() {
        return attackCooldown;
    }

    /** Tile yang sedang diberi Warning atau sedang terkena serangan. */
    public List<Position> getTargetTiles() {
        return targetTiles;
    }

    public boolean isWarning() {
        return attackState == AttackState.WARNING;
    }

    public boolean isAttacking() {
        return attackState == AttackState.ATTACKING;
    }

    // ------------------------------------------------------------------
    // Game loop
    // ------------------------------------------------------------------

    @Override
    public void update(double dt, GameWorld world) {
        if (!isAlive() || !isActive()) {
            return;
        }
        switch (attackState) {
            case COOLDOWN:
                attackCooldown -= dt;
                cooldownElapsed += dt;
                isVulnerable = vulnerableAfterCooldown && cooldownElapsed < VULNERABLE_WINDOW;
                // Cooldown boleh habis, tetapi serangan baru menunggu Player masuk area 9 x 9
                if (attackCooldown <= 0 && isInArena(world.getPlayer())) {
                    startWarning(world);
                }
                break;
            case WARNING:
                stateTimer -= dt;
                if (stateTimer <= 0) {
                    attackState = AttackState.ATTACKING;
                    stateTimer = attackPattern.getDuration();
                    hitApplied = false;
                }
                break;
            case ATTACKING:
                applyAttackDamage(world);
                stateTimer -= dt;
                if (stateTimer <= 0) {
                    finishAttack();
                }
                break;
            default:
                break;
        }

        // Kontak langsung dengan Boss juga mengurangi 1 nyawa (F05.3.1 poin 7)
        Player player = world.getPlayer();
        if (player != null && player.isAlive() && player.getPosition().equals(position)) {
            player.takeDamage(ATTACK_DAMAGE);
        }
    }

    // Tahap 1 sampai 5: pilih pola, hadap Player, kunci target, mulai Warning
    private void startWarning(GameWorld world) {
        Player player = world.getPlayer();
        if (player != null) {
            faceToward(player.getPosition());
        }
        attackPattern = chooseAttack(world, player);
        targetTiles = computeTargets(world, attackPattern, player);
        attackState = AttackState.WARNING;
        stateTimer = WARNING_DURATION;
        isVulnerable = false;
    }

    // Tahap 6: Player di area serangan aktif kehilangan 1 nyawa, sekali per serangan
    private void applyAttackDamage(GameWorld world) {
        if (hitApplied) {
            return;
        }
        Player player = world.getPlayer();
        if (player != null && player.isAlive() && targetTiles.contains(player.getPosition())) {
            int before = player.getLives();
            player.takeDamage(ATTACK_DAMAGE);
            if (player.getLives() < before || !player.isAlive()) {
                hitApplied = true;
            }
        }
    }

    // Tahap 7: cooldown 5 detik, rentan 4 detik pertama bila serangan Heavy Punch atau Spin Attack
    private void finishAttack() {
        attackState = AttackState.COOLDOWN;
        attackCooldown = COOLDOWN_DURATION;
        cooldownElapsed = 0;
        lastPattern = attackPattern;
        vulnerableAfterCooldown = attackPattern.makesVulnerable();
        isVulnerable = vulnerableAfterCooldown;
        targetTiles = new ArrayList<>();
    }

    /** True bila Player hidup dan berada di area pertarungan 9 x 9 di sekitar Hades. */
    public boolean isInArena(Player player) {
        if (player == null || !player.isAlive()) {
            return false;
        }
        int dx = Math.abs(player.getPosition().getX() - position.getX());
        int dy = Math.abs(player.getPosition().getY() - position.getY());
        return Math.max(dx, dy) <= ARENA_RADIUS;
    }

    /** Percepat Boss: serangan berikutnya dimulai pada update() berikutnya. */
    public void performAttack() {
        attackCooldown = 0;
    }

    // ------------------------------------------------------------------
    // Pemilihan serangan (F05.3.1 poin 1 sampai 3)
    // ------------------------------------------------------------------

    private void faceToward(Position target) {
        int dx = target.getX() - position.getX();
        int dy = target.getY() - position.getY();
        if (dx == 0 && dy == 0) {
            return;
        }
        if (Math.abs(dx) >= Math.abs(dy)) {
            direction = dx > 0 ? Direction.RIGHT : Direction.LEFT;
        } else {
            direction = dy > 0 ? Direction.DOWN : Direction.UP;
        }
    }

    // Pilih acak dari pola yang bisa mengenai Player, tidak sama dua kali berturut-turut jika ada pola lain
    private AttackPattern chooseAttack(GameWorld world, Player player) {
        List<AttackPattern> usable = new ArrayList<>();
        for (AttackPattern pattern : AttackPattern.values()) {
            if (isUsable(pattern, player)) {
                usable.add(pattern);
            }
        }
        if (usable.size() > 1) {
            usable.remove(lastPattern);
        }
        return usable.get(random.nextInt(usable.size()));
    }

    // Jangkauan tiap pola. Beam Attack selalu bisa dipakai karena sasarannya adalah posisi Player.
    private boolean isUsable(AttackPattern pattern, Player player) {
        if (pattern == AttackPattern.BEAM_ATTACK || player == null) {
            return true;
        }
        int dx = player.getPosition().getX() - position.getX();
        int dy = player.getPosition().getY() - position.getY();
        int along = dx * direction.getDx() + dy * direction.getDy();
        int lateral = Math.abs(dx * direction.getDy() + dy * direction.getDx());
        int chebyshev = Math.max(Math.abs(dx), Math.abs(dy));

        switch (pattern) {
            case HEAVY_PUNCH:
                return (lateral == 0 && along >= 1 && along <= 3)
                        || (currentPhase == 2 && along == 3 && lateral == 1);
            case SPIN_ATTACK:
                return chebyshev >= 1 && chebyshev <= (currentPhase == 2 ? 2 : 1);
            case GROUND_SLAM:
                return along >= 1 && along <= (currentPhase == 2 ? 4 : 3) && lateral <= 1;
            default:
                return true;
        }
    }

    // ------------------------------------------------------------------
    // Area serangan (dikunci saat Warning dimulai)
    // ------------------------------------------------------------------

    private List<Position> computeTargets(GameWorld world, AttackPattern pattern, Player player) {
        switch (pattern) {
            case HEAVY_PUNCH:
                return heavyPunchTiles(world);
            case SPIN_ATTACK:
                return spinTiles(world);
            case BEAM_ATTACK:
                return beamTiles(world, player);
            default:
                return groundSlamTiles(world);
        }
    }

    // Garis lurus 3 tile di depan, berhenti di Block. Fase 2: tambah 2 tile samping di ujung (pola T)
    private List<Position> heavyPunchTiles(GameWorld world) {
        List<Position> tiles = new ArrayList<>();
        boolean complete = true;
        Position p = position;
        for (int i = 1; i <= 3; i++) {
            p = p.move(direction, 1);
            if (!inBounds(world, p) || hasBlock(world, p)) {
                complete = false;
                break;
            }
            tiles.add(p);
        }
        if (complete && currentPhase == 2) {
            addIfOpen(world, tiles, p.move(perpendicular(), 1));
            addIfOpen(world, tiles, p.move(perpendicular(), -1));
        }
        return tiles;
    }

    // 8 tile di sekeliling (radius 1). Fase 2: radius 2 (24 tile)
    private List<Position> spinTiles(GameWorld world) {
        int radius = currentPhase == 2 ? 2 : 1;
        List<Position> tiles = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                addIfOpen(world, tiles, new Position(position.getX() + dx, position.getY() + dy));
            }
        }
        return tiles;
    }

    // Satu baris atau kolom melewati posisi Player, berhenti di Block. Fase 2: dua sinar pada garis berdekatan
    private List<Position> beamTiles(GameWorld world, Player player) {
        Position target = player != null ? player.getPosition() : position;
        boolean horizontal = random.nextBoolean();
        List<Position> tiles = new ArrayList<>();
        addBeamLine(world, tiles, target, horizontal);
        if (currentPhase == 2) {
            int offset = random.nextBoolean() ? 1 : -1;
            Position neighbour = horizontal
                    ? new Position(target.getX(), target.getY() + offset)
                    : new Position(target.getX() + offset, target.getY());
            if (!inBounds(world, neighbour) || hasBlock(world, neighbour)) {
                neighbour = horizontal
                        ? new Position(target.getX(), target.getY() - offset)
                        : new Position(target.getX() - offset, target.getY());
            }
            addBeamLine(world, tiles, neighbour, horizontal);
        }
        return tiles;
    }

    // Dari tile asal, sinar melebar ke dua sisi sampai ketemu Block atau batas map
    private void addBeamLine(GameWorld world, List<Position> tiles, Position origin, boolean horizontal) {
        if (!inBounds(world, origin) || hasBlock(world, origin)) {
            return;
        }
        addUnique(tiles, origin);
        Direction a = horizontal ? Direction.LEFT : Direction.UP;
        Direction b = horizontal ? Direction.RIGHT : Direction.DOWN;
        for (Direction d : new Direction[] { a, b }) {
            Position p = origin.move(d, 1);
            while (inBounds(world, p) && !hasBlock(world, p)) {
                addUnique(tiles, p);
                p = p.move(d, 1);
            }
        }
    }

    // Gelombang kejut 3 x 3 di depan Hades. Fase 2: 3 x 4
    private List<Position> groundSlamTiles(GameWorld world) {
        int length = currentPhase == 2 ? 4 : 3;
        List<Position> tiles = new ArrayList<>();
        for (int k = 1; k <= length; k++) {
            Position center = position.move(direction, k);
            for (int side = -1; side <= 1; side++) {
                addIfOpen(world, tiles, center.move(perpendicular(), side));
            }
        }
        return tiles;
    }

    // ------------------------------------------------------------------
    // Bantuan
    // ------------------------------------------------------------------

    private Direction perpendicular() {
        return (direction == Direction.LEFT || direction == Direction.RIGHT) ? Direction.UP : Direction.LEFT;
    }

    private boolean inBounds(GameWorld world, Position p) {
        return world.getMap().getTile(p.getY(), p.getX()) != null;
    }

    // Serangan Boss tidak merusak Block, dan Block tidak ikut menjadi area serangan
    private boolean hasBlock(GameWorld world, Position p) {
        return Entities.existsActiveAt(world.getBlocks(), p);
    }

    private void addIfOpen(GameWorld world, List<Position> tiles, Position p) {
        if (inBounds(world, p) && !hasBlock(world, p)) {
            addUnique(tiles, p);
        }
    }

    private void addUnique(List<Position> tiles, Position p) {
        if (!tiles.contains(p)) {
            tiles.add(p);
        }
    }
}
