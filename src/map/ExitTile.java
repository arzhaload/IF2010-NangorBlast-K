package map;

import core.Position;
import core.Tile;

/**
 * Pintu keluar (simbol 'X'). Player menang kalau memasuki tile ini setelah semua
 * Normal Enemy dan Boss dikalahkan (F09.4). Pengecekan menang dilakukan
 * GameEngine, tile ini hanya menandai lokasinya.
 */
public class ExitTile extends Tile {
    public ExitTile(Position position) {
        super(position);
    }

    @Override
    public char getSymbol() {
        return 'X';
    }
}
