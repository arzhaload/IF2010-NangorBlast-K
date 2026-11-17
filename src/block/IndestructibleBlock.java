package block;

import bomb.BombType;
import core.Position;

public class IndestructibleBlock extends Block{
    public IndestructibleBlock(Position p){
        super(p);
    }

    @Override 
    public boolean canBeDestroyedBy(BombType t){
        return false;
    }

    @Override 
    public char getSymbol(){
        return '#';
    }
}
