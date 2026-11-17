package engine;

import java.util.List;
import block.Block;
import bomb.Bomb;
import core.GameState;
import enemy.Boss;
import enemy.NormalEnemy;
import explosion.Explosion;
import map.GameMap;
import player.Player;
import powerup.PowerUp;

/**
 * Kontrak akses state dunia permainan (F00 - Inisialisasi Permainan & F09 -
 * Game Flow).
 * Selaras dengan seluruh atribut wajib sistem permainan pada Tabel F00.1
 * (Halaman 13).
 */
public interface GameWorld {
    GameMap getMap();

    Player getPlayer();

    List<NormalEnemy> getNormalEnemies();

    Boss getBoss();

    List<Bomb> getBombs();

    List<Explosion> getExplosions();

    List<Block> getBlocks();

    List<PowerUp> getPowerUps();

    void addBomb(Bomb bomb);

    void addExplosion(Explosion explosion);

    GameState getGameState();

    // TODO [Milestone 2 - F00.1, F00.4, F08 & F09]:
    // Buat class implementasi (misal `GameEngine implements GameWorld`) yang
    // mengelola:
    // - Atribut `score` (int, mulai dari 0) & `timer` (int, mulai dari 300 detik)
    // sesuai F00.1 & F00.2.
    // - Method `getScore()`, `addScore(int points)`, `getTimer()`, dan `restart()`
    // (F00.4).
    // - Sinkronisasi thread-safe (synchronized / Lock / Concurrent collections)
    // untuk Concurrency Loop (F09.3).
}
