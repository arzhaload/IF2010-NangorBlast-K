public abstract class Tile {
    protected Position position;

    public Tile(Position position){
        this.position = position;
    }

    public boolean isWalkable(){
        return true;
        //defaultnya true
    }

    //untuk tau apakah ledakan bombnya nyampe ke tile yg ditempatin player atau engga
    public boolean blocksExplosion(){
        return false;
    }

    public abstract char getSymbol();
}
