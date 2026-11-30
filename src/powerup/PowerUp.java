package powerup;

import core.Entity;
import core.Position;
import player.Player;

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

    /**
     * Berikan efek Power-Up ke Player lalu hilangkan dari map. Hanya Player yang
     * memanggil ini (lihat Player.move), sehingga Enemy tidak bisa mengambil
     * Power-Up (F06.3.3). Power-Up juga tidak hancur terkena Explosion (F03.2.3).
     *
     * @return true jika Power-Up berhasil diambil
     */
    public boolean applyTo(Player player) {
        if (!isActive()) {
            return false;
        }
        player.applyPowerUp(type);
        setActive(false);
        return true;
    }

    @Override
    public char getSymbol() {
        return type.getSymbol();
    }
}
