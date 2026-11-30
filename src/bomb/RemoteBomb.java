package bomb;

import core.Position;
import player.Player;

public class RemoteBomb extends Bomb {
    public RemoteBomb(Position position, Player owner, int playerBlastRange) {
        // fuse time dibuat tak hingga karena tergantung perintah DETONATE
        super(position, BombType.REMOTE, owner, Double.POSITIVE_INFINITY, playerBlastRange);
    }

    // Perintah DETONATE (F02.2.3.3): meledak pada tick berikutnya
    public void detonate() {
        triggerNow();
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
