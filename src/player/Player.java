package player;

import bomb.BombType;
import core.Direction;
import core.Entity;
import core.Position;
import damageable.Damageable;

/**
 * Representasi karakter pemain (Deeper) yang dikendalikan pengguna (F01 -
 * Player).
 */
public class Player extends Entity implements Damageable {
    public static final int MAX_LIVES = 5;
    public static final int MAX_BOMB_CAPACITY = 3;
    public static final int MAX_BLAST_RANGE = 5;
    public static final double INVULNERABLE_DURATION = 1.5;

    private Direction direction;
    private int lives;
    private int bombCapacity;
    private int activeBombs;
    private int blastRange;
    private double speed;
    private boolean invulnerable;
    private boolean remoteUnlocked;
    private BombType selectedBombType;

    public Player(Position position) {
        super(position);
        this.direction = Direction.DOWN;
        this.lives = 3;
        this.bombCapacity = 1;
        this.activeBombs = 0;
        this.blastRange = 1;
        this.speed = 1.0;
        this.invulnerable = false;
        this.remoteUnlocked = false;
        this.selectedBombType = BombType.NORMAL;
    }

    @Override
    public void takeDamage(int amount) {
        // TODO [Milestone 2 - F01.2.2 Nyawa & F01.2.4 Respawn]:
        // 1. Jika `invulnerable == true`, abaikan damage (F01.2.2.3).
        // 2. Kurangi `lives` sebanyak 1 (maksimal 1 nyawa hilang per aktivasi
        // serangan/ledakan/erupsi lava).
        // 3. Jika masih hidup (`lives > 0`), lakukan respawn (F01.2.4):
        // - Kembalikan posisi ke titik spawn awal (atau tile walkable kosong terdekat
        // jika titik spawn terisi).
        // - Aktifkan `invulnerable = true` selama 1.5 detik (INVULNERABLE_DURATION).
        // 4. Jika `lives <= 0`, set active = false dan ubah GameState menjadi LOSE
        // (F01.2.2.5).
    }

    // TODO [Milestone 2 - F01.2.1 Pergerakan]:
    // Tambahkan method pergerakan `move(Direction dir, GameWorld world)`:
    // - Update `this.direction = dir`.
    // - Cek apakah tile tujuan di dalam batas map, walkable, dan tidak ditempati
    // Block, Enemy, atau Bomb aktif.
    // - Perhatikan aturan F01.2.5.2: Player dapat meninggalkan tile tempat baru
    // saja memasang bomb,
    // tetapi tidak dapat masuk kembali ke tile yang masih ditempati bomb aktif.

    // TODO [Milestone 2 - F01.2.5 & F02.3 Interaksi Bomb]:
    // Tambahkan method `placeBomb(GameWorld world)` dan
    // `detonateRemoteBombs(GameWorld world)`:
    // - Pastikan `activeBombs < bombCapacity` dan tile saat ini belum ada bomb
    // aktif.
    // - Buat instance `NormalBomb`, `PumpedBomb`, atau `RemoteBomb` (jika
    // `remoteUnlocked == true`) sesuai `selectedBombType`.
    // - Tambahkan `activeBombs++`, dan kurangi `activeBombs--` saat bomb selesai
    // meledak (F01.2.5.3).

    // TODO [Milestone 2 - F06.2 & F06.3 Pengambilan Power-Up]:
    // Tambahkan method `applyPowerUp(PowerUpType type)`:
    // - BOMB_UP : bombCapacity = Math.min(bombCapacity + 1, MAX_BOMB_CAPACITY)
    // (maks 3)
    // - FIRE_UP : blastRange = Math.min(blastRange + 1, MAX_BLAST_RANGE) (maks 5)
    // - SPEED_UP : tingkatkan speed +50% dari speed awal hingga maksimum +100%
    // (maks 2.0)
    // - REMOTE_DETONATOR : remoteUnlocked = true
    // - HEART : lives = Math.min(lives + 1, MAX_LIVES) (maks 5)
    // (Efek Power-Up tidak hilang saat kehilangan nyawa, hanya reset saat Restart).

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

    // Dipanggil kalau pemain menekan tombol untuk pilih bom yang lain
    public void selectBombType(BombType type) {
        // TODO [Milestone 2 - F01.2.5.5 & F02.2.3]:
        // Cegah pemilihan BombType.REMOTE apabila `remoteUnlocked` masih false.
        this.selectedBombType = type;
    }

    @Override
    public char getSymbol() {
        return 'P';
    }
}
