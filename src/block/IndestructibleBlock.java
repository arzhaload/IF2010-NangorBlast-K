package block;

import bomb.BombType;
import core.Position;

/**
 * Block yang tidak dapat dihancurkan oleh jenis Bomb apa pun (F04.2.1).
 */
public class IndestructibleBlock extends Block {
    public IndestructibleBlock(Position p) {
        super(p);
    }

    @Override
    public boolean canBeDestroyedBy(BombType t) {
        return false;
    }

    // TODO [Milestone 2 - F04.2.1 Indestructible Block]:
    // 1. Menghalangi pergerakan Player dan Enemy secara permanen.
    // 2. Menghentikan penyebaran Explosion; tile IndestructibleBlock TIDAK menjadi
    // bagian dari area Explosion (F03.2.7).
    // 3. Tidak dapat ditempati Bomb.
    // 4. Override `destroy()` menjadi kosong `{}` (no-op) bila diperlukan agar
    // tidak pernah tidak sengaja ter-set `active = false`.

    @Override
    public char getSymbol() {
        return '#';
    }
}
