package bomb;

import core.Entity;
import core.Position;
import engine.GameWorld;
import engine.Tickable;
import explosion.Explosion;
import player.Player;

/**
 * Kelas abstrak dasar untuk seluruh jenis Bomb (F02 - Bomb).
 *
 * Bomb adalah `Tickable`: setiap tick game loop fuse-nya berkurang, dan saat
 * habis bomb berubah menjadi satu Explosion.
 */
public abstract class Bomb extends Entity implements Tickable {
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

    /**
     * Dipanggil game loop setiap tick. Bomb yang sudah meledak (active = false)
     * diabaikan sehingga tidak mungkin meledak dua kali (F02.3.8).
     */
    @Override
    public void update(double dt, GameWorld world) {
        if (!isActive()) {
            return;
        }
        fuseTime -= dt;
        if (isReadyToExplode()) {
            explode(world);
        }
    }

    /**
     * Memicu bomb meledak pada tick berikutnya. Dipakai untuk chain reaction saat
     * terkena Explosion bomb lain (F02.3.7) dan untuk perintah DETONATE pada
     * RemoteBomb (F02.2.3.3). Sengaja tidak meledak langsung di sini supaya rantai
     * ledakan berjalan per tick dan tidak menumpuk rekursi.
     */
    public void triggerNow() {
        if (isActive()) {
            fuseTime = 0;
        }
    }

    // Ubah bomb menjadi satu Explosion di tile yang sama
    private void explode(GameWorld world) {
        setActive(false);
        world.addExplosion(new Explosion(getPosition(), blastRange, owner, type, getBossDamage()));
        // Kembalikan satu kapasitas bomb ke pemiliknya (F01.2.5.3)
        if (owner != null) {
            owner.onBombFinished();
        }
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
