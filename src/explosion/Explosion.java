package explosion;
import core.Entity;
import core.Position;
import player.Player;

public class Explosion extends Entity {
    private final int blastRange;
    private double duration; 
    private final Player owner; 

    public Explosion(Position position, int blastRange, Player owner) { 
        super(position);
        this.blastRange = blastRange;
        this.duration = 0.5;
        this.owner = owner;
    }

    public void update(double dt) {
        duration -= dt;
    }

    public boolean isFinished() {
        return duration <= 0;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public Player getOwner() { 
        return owner;
    }

    @Override 
    public char getSymbol() {
        return '*';
    }
}
