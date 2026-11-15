package damageable;

public interface Damageable {
    // Digunakan saat sesuatu terkena damage (ledakan, serangan boss, lava, dll)
    void takeDamage(int amount);

    // Menandakan objek masih hidup atau sudah kalah
    boolean isAlive();
}
