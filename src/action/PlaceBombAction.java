package action;

import engine.GameWorld;
import player.Player;

/** Memasang bomb yang sedang dipilih (F02.3.1). */
public class PlaceBombAction implements PlayerAction {
    @Override
    public boolean execute(Player player, GameWorld world) {
        return player.placeBomb(world);
    }
}
