package core;

public abstract class Entity {
    protected Position position;
    protected boolean active;

    public Entity(Position position) {
        this.position = position;
        this.active = true;
    }

    public Position getPosition() {
        return this.position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public boolean isActive() {
        return this.active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    // ini nanti return char kayak di map '#', 'P', 'E', dst supaya map bisa muncul
    // sesuai yg kita mau
    public abstract char getSymbol();
}
