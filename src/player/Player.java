package player;

import block.Block;
import bomb.Bomb;
import bomb.BombType;
import bomb.NormalBomb;
import bomb.PumpedBomb;
import bomb.RemoteBomb;
import core.Direction;
import core.Entity;
import core.Position;
import core.Tile;
import damageable.Damageable;
import enemy.Boss;
import enemy.NormalEnemy;
import engine.GameWorld;
import engine.Tickable;
import map.GameMap;
import powerup.PowerUp;
import powerup.PowerUpType;

/**
 * Representasi karakter pemain (Deeper) yang dikendalikan pengguna (F01 -
 * Player).
 *
 * Player sekarang juga `Tickable` supaya timer invulnerable dan jeda gerak
 * ikut maju setiap tick Game Loop (F09.3).
 */
public class Player extends Entity implements Damageable, Tickable {
    public static final int MAX_LIVES = 5;
    public static final int MAX_BOMB_CAPACITY = 3;
    public static final int MAX_BLAST_RANGE = 5;
    public static final double INVULNERABLE_DURATION = 1.5;

    // Nilai awal Player, dipakai di constructor dan saat restart (F00.4)
    public static final int INITIAL_LIVES = 3;
    public static final int INITIAL_BOMB_CAPACITY = 1;
    public static final int INITIAL_BLAST_RANGE = 1;
    public static final double INITIAL_SPEED = 1.0;

    // Speed Up menambah 0.5 (= +50% dari speed awal) dan maksimum 2.0 (= +100%)
    public static final double SPEED_STEP = 0.5;
    public static final double MAX_SPEED = 2.0;

    // Waktu (detik) untuk berpindah satu tile pada speed 1.0. Makin besar speed,
    // makin kecil jedanya. Angka ini boleh disesuaikan kalau terasa terlalu
    // lambat atau cepat saat dimainkan.
    public static final double BASE_MOVE_INTERVAL = 0.25;

    private Direction direction;
    private int lives;
    private int bombCapacity;
    private int activeBombs;
    private int blastRange;
    private double speed;
    private boolean invulnerable;
    private boolean remoteUnlocked;
    private BombType selectedBombType;

    // Titik spawn awal, disimpan supaya respawn dan restart tahu harus kembali ke mana
    private final Position spawnPosition;
    // Sisa waktu invulnerable (detik)
    private double invulnerableTimer;
    // Sisa jeda sebelum Player boleh melangkah lagi (detik)
    private double moveCooldown;
    // true setelah respawn, supaya tick berikutnya mengecek apakah titik spawn terisi
    private boolean needsRespawnCheck;

    public Player(Position position) {
        super(position);
        this.spawnPosition = position;
        this.direction = Direction.DOWN;
        this.lives = INITIAL_LIVES;
        this.bombCapacity = INITIAL_BOMB_CAPACITY;
        this.activeBombs = 0;
        this.blastRange = INITIAL_BLAST_RANGE;
        this.speed = INITIAL_SPEED;
        this.invulnerable = false;
        this.remoteUnlocked = false;
        this.selectedBombType = BombType.NORMAL;
        this.invulnerableTimer = 0;
        this.moveCooldown = 0;
        this.needsRespawnCheck = false;
    }

    // ------------------------------------------------------------------
    // Game loop
    // ------------------------------------------------------------------

    /**
     * Dipanggil game loop setiap tick. Tugasnya hanya menggeser timer, bukan
     * menggerakkan Player (gerakan dipicu input lewat move()).
     */
    @Override
    public void update(double dt, GameWorld world) {
        if (!isActive()) {
            return;
        }

        // Setelah respawn, pastikan Player tidak muncul di tile yang terisi
        if (needsRespawnCheck) {
            resolveRespawnPosition(world);
            needsRespawnCheck = false;
        }

        // Hitung mundur invulnerable (F01.2.2.3 dan F01.2.4)
        if (invulnerable) {
            invulnerableTimer -= dt;
            if (invulnerableTimer <= 0) {
                invulnerableTimer = 0;
                invulnerable = false;
            }
        }

        // Hitung mundur jeda antar langkah
        if (moveCooldown > 0) {
            moveCooldown = Math.max(0, moveCooldown - dt);
        }
    }

    // ------------------------------------------------------------------
    // Damage dan respawn (F01.2.2 dan F01.2.4)
    // ------------------------------------------------------------------

    /**
     * Setiap aktivasi serangan, ledakan, atau erupsi lava hanya boleh mengurangi
     * SATU nyawa, jadi parameter `amount` tidak dipakai sebagai jumlah nyawa.
     * Damage berulang dari aktivasi yang sama tertahan oleh invulnerable 1,5
     * detik yang aktif setelah Player kehilangan nyawa.
     */
    @Override
    public void takeDamage(int amount) {
        if (amount <= 0 || !isAlive() || invulnerable) {
            return;
        }

        lives--;

        if (lives > 0) {
            respawn();
        } else {
            // Nyawa habis. GameEngine memeriksa isAlive() untuk menentukan LOSE.
            setActive(false);
        }
    }

    // Kembalikan Player ke titik spawn dan aktifkan invulnerable 1,5 detik
    private void respawn() {
        setPosition(spawnPosition);
        invulnerable = true;
        invulnerableTimer = INVULNERABLE_DURATION;
        moveCooldown = 0;
        needsRespawnCheck = true;
    }

    /**
     * Jika titik spawn sedang terisi (block, bomb, atau enemy), pindahkan Player ke
     * tile kosong terdekat. Dicari berlapis dari jarak 1, 2, 3, dan seterusnya
     * sehingga yang ketemu pertama adalah yang terdekat.
     */
    private void resolveRespawnPosition(GameWorld world) {
        if (canOccupy(world, position)) {
            return;
        }
        GameMap map = world.getMap();
        if (map == null) {
            return;
        }
        int maxDistance = map.getRows() + map.getCols();
        for (int d = 1; d <= maxDistance; d++) {
            for (int dx = -d; dx <= d; dx++) {
                int remaining = d - Math.abs(dx);
                // Dua kandidat di jarak Manhattan d (atas dan bawah)
                int[] dys = (remaining == 0) ? new int[] { 0 } : new int[] { -remaining, remaining };
                for (int dy : dys) {
                    Position candidate = new Position(spawnPosition.getX() + dx, spawnPosition.getY() + dy);
                    if (canOccupy(world, candidate)) {
                        setPosition(candidate);
                        return;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Pergerakan (F01.2.1)
    // ------------------------------------------------------------------

    /**
     * Coba melangkah satu tile ke arah `dir`.
     *
     * @return true jika Player benar-benar berpindah tile
     */
    public boolean move(Direction dir, GameWorld world) {
        if (!isAlive() || dir == null) {
            return false;
        }

        // Arah selalu berubah walaupun langkahnya gagal (hadap ke tembok)
        this.direction = dir;

        // Belum waktunya melangkah lagi (mengatur kecepatan Player)
        if (moveCooldown > 0) {
            return false;
        }

        Position target = getPosition().move(dir, 1);
        if (!canOccupy(world, target)) {
            // B02 - Bomb Kick: melangkah ke tile berisi bomb berarti menendangnya
            if (tryKick(world, target, dir)) {
                moveCooldown = BASE_MOVE_INTERVAL / speed;
            }
            return false;
        }

        setPosition(target);
        // Makin tinggi speed, makin pendek jeda sebelum langkah berikutnya
        moveCooldown = BASE_MOVE_INTERVAL / speed;

        // Memasuki tile Power-Up berarti langsung mengambilnya (F06.3.1)
        collectPowerUps(world);
        return true;
    }

    /** Tendang bomb diam di tile `target` ke arah `dir` (B02). */
    private boolean tryKick(GameWorld world, Position target, Direction dir) {
        for (Bomb bomb : world.getBombs()) {
            if (bomb.isActive() && !bomb.isSliding() && bomb.getPosition().equals(target)) {
                return bomb.kick(dir, world);
            }
        }
        return false;
    }

    /**
     * Cek apakah satu tile boleh ditempati: di dalam map, walkable, dan tidak ada
     * Block aktif, Bomb aktif, Enemy, atau Boss di situ. Karena Bomb aktif selalu
     * menghalangi, Player bisa meninggalkan tile tempat ia baru memasang bomb, tapi
     * tidak bisa masuk kembali ke tile itu (F01.2.5.2).
     */
    private boolean canOccupy(GameWorld world, Position pos) {
        GameMap map = world.getMap();
        if (map == null) {
            return false;
        }

        // getTile menerima (baris, kolom) = (y, x) dan mengembalikan null kalau di luar map
        Tile tile = map.getTile(pos.getY(), pos.getX());
        if (tile == null || !tile.isWalkable()) {
            return false;
        }

        for (Block block : world.getBlocks()) {
            if (!block.isWalkable() && block.getPosition().equals(pos)) {
                return false;
            }
        }
        for (Bomb bomb : world.getBombs()) {
            if (bomb.isActive() && bomb.getPosition().equals(pos)) {
                return false;
            }
        }
        for (NormalEnemy enemy : world.getNormalEnemies()) {
            if (enemy.isActive() && enemy.getPosition().equals(pos)) {
                return false;
            }
        }
        Boss boss = world.getBoss();
        if (boss != null && boss.isActive() && boss.getPosition().equals(pos)) {
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Bomb (F01.2.5 dan F02)
    // ------------------------------------------------------------------

    /**
     * Pasang bomb di tile saat ini sesuai jenis yang dipilih.
     *
     * @return true jika bomb berhasil dipasang
     */
    public boolean placeBomb(GameWorld world) {
        if (!isAlive()) {
            return false;
        }
        // Kapasitas bomb aktif sudah penuh
        if (activeBombs >= bombCapacity) {
            return false;
        }
        // Satu tile hanya boleh punya satu bomb aktif
        for (Bomb existing : world.getBombs()) {
            if (existing.isActive() && existing.getPosition().equals(getPosition())) {
                return false;
            }
        }

        Bomb bomb = createSelectedBomb();
        activeBombs++;
        world.addBomb(bomb);
        return true;
    }

    // Membuat objek bomb sesuai jenis yang dipilih (Factory sederhana)
    private Bomb createSelectedBomb() {
        switch (selectedBombType) {
            case PUMPED:
                return new PumpedBomb(getPosition(), this, blastRange);
            case REMOTE:
                // Remote hanya boleh kalau sudah punya Remote Detonator
                if (remoteUnlocked) {
                    return new RemoteBomb(getPosition(), this, blastRange);
                }
                return new NormalBomb(getPosition(), this, blastRange);
            case NORMAL:
            default:
                return new NormalBomb(getPosition(), this, blastRange);
        }
    }

    /**
     * Meledakkan semua RemoteBomb milik Player ini yang masih aktif (perintah
     * DETONATE, F02.2.3.3).
     *
     * @return true jika ada bomb yang diledakkan
     */
    public boolean detonateRemoteBombs(GameWorld world) {
        boolean any = false;
        for (Bomb bomb : world.getBombs()) {
            if (bomb.isActive() && bomb.getOwner() == this && bomb.getType() == BombType.REMOTE) {
                bomb.triggerNow();
                any = true;
            }
        }
        return any;
    }

    // Dipanggil Bomb saat meledak supaya kapasitas bomb aktif Player kembali (F01.2.5.3)
    public void onBombFinished() {
        if (activeBombs > 0) {
            activeBombs--;
        }
    }

    // Pilih jenis bomb. REMOTE ditolak selama Remote Detonator belum diambil.
    public boolean selectBombType(BombType type) {
        if (type == null) {
            return false;
        }
        if (type == BombType.REMOTE && !remoteUnlocked) {
            return false;
        }
        this.selectedBombType = type;
        return true;
    }

    // ------------------------------------------------------------------
    // Power-Up (F06)
    // ------------------------------------------------------------------

    // Ambil semua Power-Up aktif yang ada di tile Player saat ini
    private void collectPowerUps(GameWorld world) {
        for (PowerUp powerUp : world.getPowerUps()) {
            if (powerUp.isActive() && powerUp.getPosition().equals(getPosition())) {
                powerUp.applyTo(this);
            }
        }
    }

    /**
     * Terapkan efek Power-Up. Semua efek dibatasi nilai maksimum, dan efeknya tidak
     * hilang saat Player kehilangan nyawa (hanya reset saat Restart).
     */
    public void applyPowerUp(PowerUpType type) {
        switch (type) {
            case BOMB_UP:
                bombCapacity = Math.min(bombCapacity + 1, MAX_BOMB_CAPACITY);
                break;
            case FIRE_UP:
                blastRange = Math.min(blastRange + 1, MAX_BLAST_RANGE);
                break;
            case SPEED_UP:
                speed = Math.min(speed + SPEED_STEP, MAX_SPEED);
                break;
            case REMOTE_DETONATOR:
                remoteUnlocked = true;
                break;
            case HEART:
                lives = Math.min(lives + 1, MAX_LIVES);
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------
    // Restart (F00.4)
    // ------------------------------------------------------------------

    // Kembalikan Player ke kondisi awal permainan
    public void resetForRestart() {
        setPosition(spawnPosition);
        setActive(true);
        this.direction = Direction.DOWN;
        this.lives = INITIAL_LIVES;
        this.bombCapacity = INITIAL_BOMB_CAPACITY;
        this.activeBombs = 0;
        this.blastRange = INITIAL_BLAST_RANGE;
        this.speed = INITIAL_SPEED;
        this.invulnerable = false;
        this.invulnerableTimer = 0;
        this.moveCooldown = 0;
        this.needsRespawnCheck = false;
        this.remoteUnlocked = false;
        this.selectedBombType = BombType.NORMAL;
    }

    // ------------------------------------------------------------------
    // Getter
    // ------------------------------------------------------------------

    @Override
    public boolean isAlive() {
        return lives > 0;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getLives() {
        return lives;
    }

    public int getBombCapacity() {
        return bombCapacity;
    }

    public int getActiveBombs() {
        return activeBombs;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public double getSpeed() {
        return speed;
    }

    public boolean isInvulnerable() {
        return invulnerable;
    }

    public boolean isRemoteUnlocked() {
        return remoteUnlocked;
    }

    public BombType getSelectedBombType() {
        return selectedBombType;
    }

    public Position getSpawnPosition() {
        return spawnPosition;
    }

    @Override
    public char getSymbol() {
        return 'P';
    }
}
