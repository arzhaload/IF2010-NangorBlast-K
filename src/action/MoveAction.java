package action;

import core.Direction;
import engine.GameWorld;
import player.Player;

/** Menggerakkan Player satu tile ke arah tertentu (F01.2.1). */
public class MoveAction implements PlayerAction {
    private final Direction direction;

    public MoveAction(Direction direction) {
        this.direction = direction;
    }

    @Override
    public boolean execute(Player player, GameWorld world) {
        return player.move(direction, world);
    }
}
