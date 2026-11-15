package enemy;

import core.Entity;
import core.Position;

public class NormalEnemy extends Entity {
    // Atribut dasar sesuai F05.1 dan F05.2
    private int health = 1;
    private int scoreValue = 100;
    
    // Status untuk perilaku Chase Enemy
    private String currentState = "PATROL"; // bisa diubah jadi Enum (PATROL, CHASE)

    public NormalEnemy(Position position) {
        super(position); // Memanggil constructor Entity
    }

    // Kerangka method untuk bergerak sesuai jalur
    public void patrol() {
        // TODO: Implementasi logika berjalan di jalur tetap
    }

    // Kerangka method untuk mengejar Player
    public void chase(Position playerPos) {
        // TODO: Cek jarak dengan player (<= 3 tile). Jika ya, kejar. Jika tidak, kembali patrol.
    }

    // Wajib di-override karena Entity memiliki abstract method getSymbol()
    @Override
    public char getSymbol() {
        return 'E'; // E untuk Normal Enemy di peta
    }
}