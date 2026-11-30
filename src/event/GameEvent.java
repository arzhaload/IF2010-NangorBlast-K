package event;

/** Kejadian penting dalam permainan yang dikirim lewat EventPublisher. */
public final class GameEvent {
    public enum Type {
        GAME_STARTED,
        GAME_PAUSED,
        GAME_RESUMED,
        BOMB_PLACED,
        EXPLOSION,
        ENEMY_DEFEATED,
        BOSS_DEFEATED,
        GAME_WON,
        GAME_LOST
    }

    private final Type type;
    private final String detail;

    public GameEvent(Type type, String detail) {
        this.type = type;
        this.detail = detail;
    }

    public GameEvent(Type type) {
        this(type, "");
    }

    public Type getType() {
        return type;
    }

    public String getDetail() {
        return detail;
    }

    @Override
    public String toString() {
        return detail.isEmpty() ? type.name() : type.name() + " " + detail;
    }
}
