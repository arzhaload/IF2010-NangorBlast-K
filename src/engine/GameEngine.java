package engine;

import java.util.ArrayList;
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

public class GameEngine implements GameWorld {
    public static final int INITIAL_TIMER = 300;

    private GameMap map;
    private Player player;
    private final List<NormalEnemy> normalEnemies = new ArrayList<>();
    private Boss boss;
    private final List<Bomb> bombs = new ArrayList<>();
    private final List<Explosion> explosions = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();
    private final List<PowerUp> powerUps = new ArrayList<>();
    private int score;
    private int timer;
    private GameState gameState;

    public GameEngine() {
        this.score = 0;
        this.timer = INITIAL_TIMER;
        this.gameState = GameState.MENU;
    }

    @Override
    public GameMap getMap() {
        return map;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public List<NormalEnemy> getNormalEnemies() {
        return normalEnemies;
    }

    @Override
    public Boss getBoss() {
        return boss;
    }

    @Override
    public List<Bomb> getBombs() {
        return bombs;
    }

    @Override
    public List<Explosion> getExplosions() {
        return explosions;
    }

    @Override
    public List<Block> getBlocks() {
        return blocks;
    }

    @Override
    public List<PowerUp> getPowerUps() {
        return powerUps;
    }

    @Override
    public void addBomb(Bomb bomb) {
        // TODO M2 (F02): tambahkan bomb ke daftar
    }

    @Override
    public void addExplosion(Explosion explosion) {
        // TODO M2 (F03): tambahkan explosion ke daftar
    }

    @Override
    public GameState getGameState() {
        return gameState;
    }

    @Override
    public int getScore() {
        return score;
    }

    @Override
    public void addScore(int points) {
        // TODO M2 (F08): tambah skor
    }

    @Override
    public int getTimer() {
        return timer;
    }

    public void start() {
        // TODO M2 (F09.3): jalankan game loop dan thread
    }

    public void pause() {
        // TODO M2 (F09.5)
    }

    public void resume() {
        // TODO M2 (F09.5)
    }

    public void restart() {
        // TODO M2 (F00.4): kembalikan semua ke kondisi awal
    }
}