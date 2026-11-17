package block;
import bomb.BombType;
import core.Position;

public class ReinforcedBlock extends Block{
    public ReinforcedBlock(Position p){
        super(p);
    }

    @Override 
    public boolean canBeDestroyedBy(BombType t){
        return t == BombType.PUMPED;
    }

    @Override 
    public char getSymbol(){
        return 'R';
    }
}
