package block;
import bomb.BombType;
import powerup.PowerUp;
import core.Position;

public class DestructibleBlock extends Block{
    private PowerUp hiddenPowerUp;

    public DestructibleBlock(Position p){
        super(p);
    }

    public void setPowerUp(PowerUp pu){
        this.hiddenPowerUp = pu;
    }

    public PowerUp getPowerUp(){
        return hiddenPowerUp;
    }

    @Override 
    public boolean canBeDestroyedBy(BombType t){
        return true;
    }

    @Override 
    public char getSymbol(){
        return 'D';
    }
}
