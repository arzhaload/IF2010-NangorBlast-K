package powerup;

import core.Entity;
import core.Position;

/**
 * Representasi item Power-Up pada peta permainan (F06 - Power-Up).
 */
public class PowerUp extends Entity {
    private final PowerUpType type;

    public PowerUp(Position position, PowerUpType type) {
        super(position);
        this.type = type;
    }

    public PowerUpType getType() {
        return type;
    }

    // TODO [Milestone 2 - F06.2 & F06.3 Aturan Power-Up]:
    // 1. Ketika Player memasuki tile dengan `position` yang sama dan `isActive() ==
    // true`:
    // - Berikan efek `type` ke Player (`BOMB_UP`, `FIRE_UP`, `SPEED_UP`,
    // `REMOTE_DETONATOR`, `HEART`).
    // - Nonaktifkan/hapus Power-Up dari map (`setActive(false)`).
    // 2. Power-Up TIDAK dapat diambil oleh Enemy (F06.3.3) dan TIDAK hancur terkena
    // Explosion (F03.2.3).

    @Override
    public char getSymbol() {
        return type.getSymbol();
    }
}
