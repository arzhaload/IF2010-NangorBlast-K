package action;

import engine.GameWorld;
import player.Player;

/**
 * Satu aksi yang bisa dilakukan Player (Command pattern). Aksi dibungkus sebagai
 * objek sehingga pemanggil (GameEngine) tidak perlu tahu cara kerja tiap aksi, dan
 * aksi yang sama bisa dijalankan untuk Player mana pun (berguna untuk multiplayer).
 */
@FunctionalInterface
public interface PlayerAction {
    /**
     * @return true jika aksi berhasil dijalankan (misalnya Player benar-benar bergerak)
     */
    boolean execute(Player player, GameWorld world);
}
