package enemy;

import core.Entity;
import core.Position;

public class Boss extends Entity {
    // Atribut dasar Boss sesuai F05.3
    protected int maxHealth = 8;
    protected int currentHealth = 8;
    protected int currentPhase = 1; 
    protected boolean isVulnerable = false;
    protected int scoreValue = 500;
    protected double attackCooldown = 5.0; // Cooldown wajib 5 detik

    public Boss(Position position) {
        super(position);
    }

    // Pengecekan pergantian fase
    public void checkPhase() {
        // TODO: Jika currentHealth <= (maxHealth / 2), currentPhase = 2
    }

    // Pemilihan dan eksekusi pola serangan
    public void performAttack() {
        // TODO: Implementasi Strategy Pattern untuk memilih serangan acak (tidak boleh sama beruntun)
    }

    // Wajib di-override dari Entity
    @Override
    public char getSymbol() {
        return 'B'; // B untuk Boss di peta
    }
}