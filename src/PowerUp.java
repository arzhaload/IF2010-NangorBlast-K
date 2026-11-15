public class PowerUp extends Entity {
    private final PowerUpType type; 

    public PowerUp(Position position, PowerUpType type) {
        super(position);
        this.type = type;
    }

    public PowerUpType getType() {
        return type; 
    }

    @Override 
    public char getSymbol() { 
        return type.getSymbol();
    }
}
