package bomb;

import core.Entity;
import core.Position;
import player.Player;

/**
 * Kelas abstrak dasar untuk seluruh jenis Bomb (F02 - Bomb).
 */
public abstract class Bomb extends Entity {
    private final BombType type;
    private final Player owner;
    private double fuseTime;
    private final int blastRange;

    public Bomb(Position position, BombType type, Player owner, double fuseTime, int blastRange) {
        super(position);
        this.type = type;
        this.owner = owner;
        this.fuseTime = fuseTime;
        this.blastRange = blastRange;
    }

    public void update(double dt) {
        fuseTime -= dt;
        // TODO [Milestone 2 - F02.3 & F09.3 Bomb & Map Loop]:
        // - Pertimbangkan implementasi `Tickable` (`update(double dt, GameWorld
        // world)`).
        // - Jika `isReadyToExplode()` dan `isActive()`:
        // 1. Buat objek `Explosion` tunggal pada `position` dengan `blastRange`
        // (F02.3.8).
        // 2. Set `setActive(false)` pada bomb ini agar tidak meledak lebih dari sekali.
        // 3. Kembalikan 1 kapasitas bomb aktif kepada `owner` (F01.2.5.3).
        // - Tambahkan method `triggerNow()` untuk memicu ledakan langsung saat terkena
        // Explosion bomb lain (F02.3.7)
        // atau saat perintah DETONATE dipanggil pada RemoteBomb (F02.2.3.3).
    }

    public boolean isReadyToExplode() {
        return fuseTime <= 0;
    }

    public abstract int getBossDamage();

    public abstract boolean canDestroyReinforcedBlock();

    public BombType getType() {
        return type;
    }

    public Player getOwner() {
        return owner;
    }

    public int getBlastRange() {
        return blastRange;
    }

    @Override
    public char getSymbol() {
        return type.getSymbol();
    }
}
