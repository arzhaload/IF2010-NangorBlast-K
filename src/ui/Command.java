package ui;

import action.DetonateAction;
import action.MoveAction;
import action.PlaceBombAction;
import action.PlayerAction;
import action.SelectBombAction;
import bomb.BombType;
import core.Direction;

/**
 * Perintah dari pemain yang sudah diterjemahkan dari input (keyboard).
 * Dipisah dari cara inputnya supaya CLI dan GUI bisa memakai perintah yang sama.
 */
public enum Command {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    PLACE_BOMB,
    SELECT_NORMAL,
    SELECT_PUMPED,
    SELECT_REMOTE,
    DETONATE,
    PAUSE,
    RESTART,
    QUIT;

    public boolean isMovement() {
        return this == UP || this == DOWN || this == LEFT || this == RIGHT;
    }

    /**
     * Ubah perintah menjadi aksi Player (Command pattern).
     *
     * @return null untuk perintah yang mengatur permainan (pause, restart, keluar)
     *         dan bukan aksi Player
     */
    public PlayerAction toAction() {
        switch (this) {
            case UP:
                return new MoveAction(Direction.UP);
            case DOWN:
                return new MoveAction(Direction.DOWN);
            case LEFT:
                return new MoveAction(Direction.LEFT);
            case RIGHT:
                return new MoveAction(Direction.RIGHT);
            case PLACE_BOMB:
                return new PlaceBombAction();
            case SELECT_NORMAL:
                return new SelectBombAction(BombType.NORMAL);
            case SELECT_PUMPED:
                return new SelectBombAction(BombType.PUMPED);
            case SELECT_REMOTE:
                return new SelectBombAction(BombType.REMOTE);
            case DETONATE:
                return new DetonateAction();
            default:
                return null;
        }
    }
}
