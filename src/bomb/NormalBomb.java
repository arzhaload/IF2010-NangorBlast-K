package bomb; 
import core.Position;
import player.Player;

public class NormalBomb extends Bomb {
    public NormalBomb(Position position, Player owner, int playerBlastRange) {
        super(position, BombType.NORMAL, owner, 3.0, playerBlastRange);
    }

    @Override 
    public int getBossDamage() {
        return 1; 
    }

    @Override 
    public boolean canDestroyReinforcedBlock() {
        return false;
    }
}
