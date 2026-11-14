public class Position {
    public int x;
    public int y;

    //posisi player saat ini
    public Position(int x, int y){
        this.x = x;
        this.y = y;
    }

    public int getX(){
        return x;
    }

    public int getY(){
        return y;
    }

    public Position move(Direction dir, int step){
        Position baru = new Position(this.getX(), this.getY());
        
        if (dir.equals("UP")){
            baru.y += step;
            if (baru.y > 10){
                baru.y = 10;
            }
        } 
        
        if (dir.equals("DOWN")){
            baru.y -= step;
            if (baru.y < 0){
                baru.y = 0;
            }
        } 

        if (dir.equals("LEFT")){
            baru.x -= step;
            if (baru.x < 0){
                baru.x = 0;
            }
        }  

        if (dir.equals("RIGHT")){
            baru.y += step;
            if (baru.y > 14){
                baru.y = 14;
            }
        } 

        return baru;
    }

    public int distanceTo(Position other){
        return (Math.abs(other.getX() - this.x) + Math.abs(other.getY() - this.y));
    }

    public boolean isWithinBounds(int x, int y){
        return ((x >= 0 || x <= 14) && (y >= 0 || y <= 10));
    }

    //supaya ga ngebandingin alamatnya, tapi ngebandingin isinya
    @Override 
    public boolean equals(Object o){
        if (this == o) return true;
        if (!(o instanceof Position)) return false;

        Position other = (Position) o;
        return x == other.x && y == other.y;
    }

    //supaya ga false juga, karena kan alamat positionnya bisa beda tapi isinya sama
    @Override 
    public int hashCode(){
        return java.util.Objects.hash(x, y);
    }
}
