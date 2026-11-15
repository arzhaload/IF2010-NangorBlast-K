package core;
public abstract class Tile {
    protected Position position;

    public Tile(Position position){
        this.position = position;
    }

    public Position getPosition(){
        return position;
    }

    public boolean isWalkable(){
        return true;
        //defaultnya true
    }

    //apakah tile menghentikan penyebaran ledakan
    public boolean blocksExplosion(){
        return false;
    }

    public abstract char getSymbol();
}
