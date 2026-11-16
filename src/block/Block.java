package block;

import bomb.BombType;
import core.Entity;
import core.Position;

public abstract class Block extends Entity{
    public Block(Position position){
        super(position);
    }

    public boolean isWalkable(){
        return !active;
    }

    public boolean blocksExplosion(){
        return active;
    }

    public abstract boolean canBeDestroyedBy(BombType type);

    public void destroy(){
        this.active = false;
    }
}
