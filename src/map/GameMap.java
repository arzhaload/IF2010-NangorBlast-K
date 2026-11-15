package map;

import core.Tile;

/**
 * Representasi peta permainan berukuran 14 kolom x 10 baris (F07 - Map).
 * Kelompok ini mengimplementasikan MAP TYPE C: Red Mountain (F07.3.3).
 */
public class GameMap {
    public static final int DEFAULT_COLS = 14;
    public static final int DEFAULT_ROWS = 10;

    private Tile[][] grid;
    private int rows;
    private int cols;

    public GameMap() {
        this(DEFAULT_ROWS, DEFAULT_COLS);
    }

    public GameMap(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.grid = new Tile[rows][cols];
    }

    // TODO [Milestone 2 - F00.2 & F07.3.3]: Implementasi pembacaan matriks dari
    // file config/red_mountain.txt.
    // Petakan setiap simbol pada file konfigurasi sesuai F07.2 Legenda:
    // '#' -> IndestructibleBlock
    // 'D' -> DestructibleBlock (30% peluang drop PowerUp, jamin minimal 1 Remote
    // Detonator di map sesuai F06.3.9)
    // '.' -> Walkable Tile kosong
    // 'H' -> LavaTile (siklus Red Mountain: DORMANT 3s -> WARNING 1s '!' ->
    // ERUPTING -> DORMANT)
    // 'X' -> Exit Tile (pintu keluar)
    // 'P' -> Titik spawn Player (1 titik), 'E' -> Titik spawn NormalEnemy (5
    // titik), 'B' -> Titik spawn Boss Hades (1 titik)
    public void loadMap(String filePath) {
        // TODO: Baca file dengan File I/O dan lempar custom exception (Ketentuan
        // Teknis: Exceptions) jika format tidak valid
    }

    // TODO [Milestone 2 - F00.3 Validasi Map]: Validasi peta sebelum permainan
    // dimulai:
    // 1. Ukuran wajib 14 x 10 tile.
    // 2. Tepat 1 spawn Player ('P'), 5 spawn Normal Enemy ('E'), 1 spawn Boss
    // ('B'), dan 1 pintu keluar ('X').
    // 3. Seluruh titik spawn berada pada tile walkable dan tidak saling menempati.
    // 4. Pastikan Player memiliki jalur (BFS/DFS) mencapai area Boss dan pintu
    // keluar ('X').
    public boolean validateMap() {
        // TODO: Implementasi validasi struktur & konektivitas jalur map (BFS/DFS)
        return true;
    }

    public Tile getTile(int r, int c) {
        if (r >= 0 && r < rows && c >= 0 && c < cols) {
            return grid[r][c];
        }
        return null;
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }
}
