public enum GameState {
    MENU,
    PLAYING,
    PAUSED,
    WIN,
    LOSE;

    public boolean isActiveGameplay(){
        return this == PLAYING;
    }

    public boolean isGameover(){
        return this == WIN || this == LOSE;
    }
}
