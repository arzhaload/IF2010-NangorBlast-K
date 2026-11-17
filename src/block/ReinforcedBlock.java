package block;

import bomb.BombType;
import core.Position;

/**
 * Block diperkuat yang hanya dapat dihancurkan menggunakan Pumped Bomb
 * (F04.2.3).
 */
public class ReinforcedBlock extends Block {
    public ReinforcedBlock(Position p) {
        super(p);
    }

    @Override
    public boolean canBeDestroyedBy(BombType t) {
        return t == BombType.PUMPED;
    }

    // TODO [Milestone 2 - F04.2.3 & F03.2.10-11 Reinforced Block]:
    // 1. Menghentikan penyebaran Explosion dari seluruh jenis Bomb (Normal, Remote,
    // maupun Pumped).
    // 2. Hanya hancur (`destroy()`) jika Explosion berasal dari `BombType.PUMPED`;
    // Explosion tetap berhenti
    // pada tile ReinforcedBlock tersebut dan tidak menyebar ke tile setelahnya.
    // 3. Setelah hancur (`active = false`), tile dapat dilalui oleh Player dan
    // Enemy.

    @Override
    public char getSymbol() {
        return 'R';
    }
}
