package block;

import bomb.BombType;
import powerup.PowerUp;
import core.Position;

/**
 * Block yang dapat dihancurkan oleh Explosion dari seluruh jenis Bomb
 * (F04.2.2).
 */
public class DestructibleBlock extends Block {
    private PowerUp hiddenPowerUp;

    public DestructibleBlock(Position p) {
        super(p);
    }

    public void setPowerUp(PowerUp pu) {
        this.hiddenPowerUp = pu;
    }

    public PowerUp getPowerUp() {
        return hiddenPowerUp;
    }

    // TODO [Milestone 2 - F04.2.2 & F06.3 Destructible Block & Power-Up Drop]:
    // 1. Saat inisialisasi map (F00.2 & F06.3.7-9):
    // - Setiap DestructibleBlock memiliki probabilitas 30% untuk menyimpan
    // `hiddenPowerUp` dengan jenis acak.
    // - Jamin minimal 1 DestructibleBlock pada map menyimpan
    // `PowerUpType.REMOTE_DETONATOR` (F06.3.9).
    // 2. Saat terkena Explosion (F03.2.8-9):
    // - Explosion berhenti pada tile DestructibleBlock ini dan tidak menyebar ke
    // tile setelahnya.
    // - Panggil `destroy()` sehingga `active = false` dan tile menjadi walkable
    // setelah ledakan selesai.
    // - Jika `hiddenPowerUp != null`, munculkan `hiddenPowerUp` ke daftar
    // `powerUps` aktif di `GameWorld` pada `position`.

    @Override
    public boolean canBeDestroyedBy(BombType t) {
        return true;
    }

    @Override
    public char getSymbol() {
        return 'D';
    }
}
