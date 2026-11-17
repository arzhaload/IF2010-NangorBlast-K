package core;

public class Position {
    private final int x;
    private final int y;

    // posisi player saat ini
    public Position(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public Position move(Direction dir, int step) {
        int newX = x + dir.getDx() * step;
        int newY = y + dir.getDy() * step;

        return new Position(newX, newY);
    }

    public int distanceTo(Position other) {
        return (Math.abs(other.getX() - this.x) + Math.abs(other.getY() - this.y));
    }

    public boolean isWithinBounds(int width, int height) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    // supaya ga ngebandingin alamatnya, tapi ngebandingin isinya
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (!(o instanceof Position))
            return false;

        Position other = (Position) o;
        return x == other.x && y == other.y;
    }

    // supaya ga false juga, karena kan alamat positionnya bisa beda tapi isinya
    // sama
    @Override
    public int hashCode() {
        return java.util.Objects.hash(x, y);
    }
}
