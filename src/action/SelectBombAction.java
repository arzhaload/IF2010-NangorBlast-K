package action;

import bomb.BombType;
import engine.GameWorld;
import player.Player;

/** Memilih jenis bomb berikutnya (F02.3.2). */
public class SelectBombAction implements PlayerAction {
    private final BombType type;

    public SelectBombAction(BombType type) {
        this.type = type;
    }

    @Override
    public boolean execute(Player player, GameWorld world) {
        return player.selectBombType(type);
    }
}
