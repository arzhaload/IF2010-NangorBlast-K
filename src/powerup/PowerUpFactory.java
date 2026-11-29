package powerup;

import core.Position;
import java.util.Random;

/**
 * Pabrik pembuat Power-Up (Factory). Logika peluang drop dikumpulkan di sini
 * supaya GameMap/Block cukup memanggil satu method tanpa tahu detailnya.
 */
public final class PowerUpFactory {
    // Peluang Power-Up muncul dari Destructible Block yang hancur (F06.3)
    public static final double DROP_CHANCE = 0.30;

    private PowerUpFactory() {
    }

    // Buat Power-Up dengan jenis tertentu
    public static PowerUp create(PowerUpType type, Position position) {
        return new PowerUp(position, type);
    }

    /**
     * Lempar dadu drop. Dengan peluang 30% mengembalikan Power-Up berjenis acak,
     * selain itu mengembalikan null (tidak ada drop). Jenis dipilih seragam dari
     * lima jenis yang ada.
     */
    public static PowerUp rollDrop(Position position, Random random) {
        if (random.nextDouble() >= DROP_CHANCE) {
            return null;
        }
        PowerUpType[] types = PowerUpType.values();
        return new PowerUp(position, types[random.nextInt(types.length)]);
    }

    // Jaminan minimal satu Remote Detonator per map (F06.3.9)
    public static PowerUp createGuaranteedRemote(Position position) {
        return new PowerUp(position, PowerUpType.REMOTE_DETONATOR);
    }
}
