package core;

public enum GameState {
    MENU,
    PLAYING,
    PAUSED,
    WIN,
    LOSE;

    public boolean isActiveGameplay() {
        return this == PLAYING;
    }

    public boolean isGameOver() {
        return this == WIN || this == LOSE;
    }
}
