package action;

import engine.GameWorld;
import player.Player;

/** Meledakkan semua Remote Bomb milik Player (F02.3.3). */
public class DetonateAction implements PlayerAction {
    @Override
    public boolean execute(Player player, GameWorld world) {
        return player.detonateRemoteBombs(world);
    }
}
