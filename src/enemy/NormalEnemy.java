package enemy;

import core.Entity;
import core.Position;
import damageable.Damageable;

/**
 * Representasi Normal Enemy pada peta permainan (F05.1 & F05.2).
 */
public class NormalEnemy extends Entity implements Damageable {
    private int health = 1;
    private int scoreValue = 100;
    // TODO [Milestone 2 - F05.1 & F05.2]:
    // - Tambahkan atribut `private double speed;` sesuai tabel F05.1.
    // - Tambahkan tipe perilaku (PATROL atau CHASE) serta state saat ini (PATROL /
    // CHASE).
    // - Pertimbangkan implementasi `Tickable` agar pergerakan di-update pada Enemy
    // Loop (F09.3).

    public NormalEnemy(Position position) {
        super(position);
    }

    @Override
    public char getSymbol() {
        return 'E';
    }

    @Override
    public void takeDamage(int amount) {
        // TODO [Milestone 2 - F05.2 & F08.1]:
        // Jika terkena Explosion, health berkurang. Jika !isAlive(), set active = false
        // dan berikan tambahan skor +100 (scoreValue) kepada Player/GameWorld.
        this.health -= amount;
    }

    @Override
    public boolean isAlive() {
        return health > 0;
    }

    public void patrol() {
        // TODO [Milestone 2 - F05.2 Poin 1, 3, 5]:
        // Bergerak mengikuti jalur patrol yang telah ditentukan (tidak boleh menembus
        // Block, Bomb aktif, atau Gate CLOSED).
    }

    public void chase(Position p) {
        // TODO [Milestone 2 - F05.2 Poin 2, 4, 5]:
        // Khusus Chase Enemy: jika jarak ke posisi Player `p` <= 3 tile, berpindah ke
        // kondisi CHASE
        // dan bergerak mendekati Player. Jika jarak > 3 tile, kembali ke kondisi PATROL
        // menuju jalur patrol.
    }
}
