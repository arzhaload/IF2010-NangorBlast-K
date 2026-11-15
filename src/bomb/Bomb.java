package bomb; 
import core.Entity;
import core.Position;
import player.Player;

public abstract class Bomb extends Entity {
    private final BombType type; 
    private final Player owner; 
    private double fuseTime; 
    private final int blastRange; 

    public Bomb(Position position, BombType type, Player owner, double fuseTime, int blastRange) {
        super(position);
        this.type = type;
        this.owner = owner;
        this.fuseTime = fuseTime;
        this.blastRange = blastRange;
    }

    public void update(double dt) { 
        fuseTime -= dt;
    }

    public boolean isReadyToExplode() { 
        return fuseTime <= 0;
    }

    public abstract int getBossDamage();
    public abstract boolean canDestroyReinforcedBlock();

    public BombType getType() {
        return type;
    }

    public Player getOwner() { 
        return owner; 
    }

    public int getBlastRange() { 
        return blastRange;
    }

    @Override 
    public char getSymbol() {
        return type.getSymbol();
    }
}
