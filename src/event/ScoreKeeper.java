package event;

import engine.GameWorld;

/**
 * Menghitung score (F08) dengan mendengarkan event permainan. Aturan score cukup
 * diubah di sini tanpa menyentuh game loop.
 */
public class ScoreKeeper implements Subscriber<GameEvent> {
    public static final int SCORE_NORMAL_ENEMY = 100;
    public static final int SCORE_BOSS = 500;
    public static final int SCORE_PER_LIFE = 100;
    public static final int SCORE_PER_SECOND = 10;

    private final GameWorld world;

    public ScoreKeeper(GameWorld world) {
        this.world = world;
    }

    @Override
    public void onEvent(GameEvent event) {
        switch (event.getType()) {
            case ENEMY_DEFEATED:
                world.addScore(SCORE_NORMAL_ENEMY);
                break;
            case BOSS_DEFEATED:
                world.addScore(SCORE_BOSS);
                break;
            case GAME_WON:
                // Bonus nyawa dan timer hanya diberikan ketika WIN (F08.1.5)
                world.addScore(world.getPlayer().getLives() * SCORE_PER_LIFE
                        + world.getTimer() * SCORE_PER_SECOND);
                break;
            default:
                break;
        }
    }
}
