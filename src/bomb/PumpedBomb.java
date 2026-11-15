package bomb; 
import core.Position;
import player.Player;

public class PumpedBomb extends Bomb {
    public PumpedBomb(Position position, Player owner, int playerBlastRange) {
        super(position, BombType.PUMPED, owner, 4.5, Math.min(playerBlastRange + 2, 7));
    }

    @Override 
    public int getBossDamage() {
        return 2; 
    }

    @Override 
    public boolean canDestroyReinforcedBlock() { 
        return true; 
    }
}
