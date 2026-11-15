package player; 
import bomb.BombType;
import core.Direction;
import core.Entity;
import core.Position;
import damageable.Damageable;

public class Player extends Entity implements Damageable {
    private Direction direction; 
    private int lives; 
    private int bombCapacity;
    private int activeBombs;
    private int blastRange; 
    private double speed; 
    private boolean invulnerable;
    private boolean remoteUnlocked; 
    private BombType selectedBombType;

    public Player(Position position) { 
        super(position);
        this.direction = Direction.DOWN;
        this.lives = 3; 
        this.bombCapacity = 1; 
        this.activeBombs = 0; 
        this.blastRange = 1; 
        this.speed = 1.0;
        this.invulnerable = false; 
        this.remoteUnlocked = false; 
        this.selectedBombType = BombType.NORMAL;
    }

    @Override 
    public void takeDamage(int amount) {

    }

    @Override  
    public boolean isAlive() { 
        return lives > 0;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getLives() { 
        return lives; 
    }

    public int getBombCapacity() { 
        return bombCapacity;
    }

    public int getActiveBombs() { 
        return activeBombs;
    }

    public int getBlastRange() { 
        return blastRange;
    }

    public boolean isInvulnerable() {
        return invulnerable;
    }

    public boolean isRemoteUnlocked() {
        return remoteUnlocked;
    }

    public BombType getSelectedBombType() {
        return selectedBombType;
    }

    // Dipanggil kalau pemain menekan tombol untuk pilih bom yang lain 
    public void selectBombType(BombType type) {
        this.selectedBombType = type;
    }

    @Override 
    public char getSymbol() {
        return 'P';
    }
}
