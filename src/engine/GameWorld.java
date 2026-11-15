package engine;

import java.util.List;
import map.GameMap;
import player.Player;
import enemy.NormalEnemy;
import enemy.Boss;
import bomb.Bomb;

/**
 * Kontrak akses state dunia permainan (F00 - Inisialisasi Permainan & F09 - Game Flow).
 */
public interface GameWorld {
    GameMap getMap();
    Player getPlayer();
    List<NormalEnemy> getNormalEnemies();
    Boss getBoss();
    List<Bomb> getBombs();

    // TODO [Milestone 2 - F00.1, F08 & F09]: Tambahkan method kontrak berikut pada GameWorld
    // beserta class implementasinya (misal GameEngine implements GameWorld):
    // - List<Explosion> getExplosions();           // Daftar ledakan aktif (F00.1)
    // - List<Block> getBlocks();                   // Daftar block pada map (F00.1 & F04)
    // - List<PowerUp> getPowerUps();               // Daftar Power-Up tersedia di map (F00.1 & F06)
    // - int getScore();                            // Skor pemain saat ini, mulai dari 0 (F00.1 & F08)
    // - void addScore(int points);                 // +100 NormalEnemy, +500 Boss Hades, saat WIN: +100/nyawa & +10/detik (F08.1)
    // - int getTimer();                            // Waktu tersisa, mulai dari 300 detik (F00.2)
    // - GameState getGameState();                  // MENU, PLAYING, PAUSED, WIN, LOSE (F09.2)
    // - void restart();                            // Reset seluruh entitas, map, nyawa, bomb, skor, dan timer ke awal (F00.4)
    // - Pastikan sinkronisasi thread-safe (synchronized / Lock / Concurrent collections) untuk Concurrency (F09.3)!
}
