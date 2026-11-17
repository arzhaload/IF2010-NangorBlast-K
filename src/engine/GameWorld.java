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

    int getScore();

    void addScore(int points);

    int getTimer();

    // TODO [Milestone 2 - F09.3]: pastikan akses ke state ini thread-safe
    // (synchronized / Lock / Concurrent collections) untuk Concurrency Loop.
}