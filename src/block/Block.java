package block;

import bomb.BombType;
import core.Entity;
import core.Position;

/**
 * Kelas abstrak dasar untuk seluruh jenis Block pada peta permainan (F04 -
 * Block).
 * Mewarisi `position` dan `active` dari `Entity` sesuai F04.1.
 */
public abstract class Block extends Entity {
    public Block(Position position) {
        super(position);
    }

    public boolean isWalkable() {
        return !active;
    }

    public boolean blocksExplosion() {
        return active;
    }

    public abstract boolean canBeDestroyedBy(BombType type);

    public void destroy() {
        // TODO [Milestone 2 - F04.2 & F03.2]:
        // - Pastikan hanya block yang `canBeDestroyedBy(bombType) == true` yang dapat
        // dihancurkan oleh Explosion.
        // - Setelah `this.active = false`, tile pada posisi block ini dapat dilalui
        // (`isWalkable() == true`)
        // dan tidak lagi menghentikan ledakan berikutnya (`blocksExplosion() ==
        // false`).
        this.active = false;
    }
}
