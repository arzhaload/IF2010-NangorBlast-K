package engine;

import java.util.List;

import bomb.Bomb;
import core.GameState;
import enemy.Boss;
import enemy.NormalEnemy;
import explosion.Explosion;
import map.GameMap;
import player.Player;
import powerup.PowerUp;

public interface GameWorld {
    GameMap getMap();
    Player getPlayer();
    List<NormalEnemy> getNormalEnemies();
    Boss getBoss();
    List<Bomb> getBombs();
    List<Explosion> getExplosions();
    List<PowerUp> getPowerUps();
    void addBomb(Bomb bomb);
    void addExplosion(Explosion explosion);
    GameState getGameState();
}