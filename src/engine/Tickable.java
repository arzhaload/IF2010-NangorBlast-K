package engine;

/**
 * Kontrak objek yang diperbarui setiap siklus Game Loop secara real-time
 * (F09.3).
 */
public interface Tickable {
    // TODO [Milestone 2 - F09.3]: Implementasikan interface ini pada entitas/objek
    // yang membutuhkan
    // update berkala per frame/tick (Bomb, Explosion, NormalEnemy, Boss, LavaTile,
    // Player invulnerability timer).
    void update(double dt, GameWorld world);
}
