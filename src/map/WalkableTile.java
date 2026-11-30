package map;

import core.Position;
import core.Tile;

/**
 * Lantai biasa yang bisa dilalui Player dan Enemy (simbol '.').
 * Spawn point dan tile di bawah Block juga memakai tile ini.
 */
public class WalkableTile extends Tile {
    public WalkableTile(Position position) {
        super(position);
    }

    @Override
    public char getSymbol() {
        return '.';
    }
}
