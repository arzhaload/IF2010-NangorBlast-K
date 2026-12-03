package map;

import core.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Model grid 14x10 yang dapat disunting pada fitur Bonus B03 (Map Maker) untuk
 * peta bertema Red Mountain (F07.3.3).
 *
 * Seluruh simbol mengikuti Legenda F07.2 dan divalidasi lewat {@link GameMap}
 * sehingga aturan validasi editor selalu konsisten dengan aturan game.
 */
public class MapDraft {
    public static final int ROWS = GameMap.DEFAULT_ROWS;
    public static final int COLS = GameMap.DEFAULT_COLS;

    /**
     * Kuas / elemen yang bisa ditempatkan di grid Map Maker.
     */
    public enum Tool {
        EMPTY('.', "Lantai", "Lantai kosong (hapus)", false),
        INDESTRUCTIBLE('#', "Batu", "Indestructible Block (#)", false),
        DESTRUCTIBLE('D', "Bata", "Destructible Block (D)", false),
        REINFORCED('R', "Baja", "Reinforced Block (R)", false),
        LAVA('H', "Lava", "Lava Tile Red Mountain (H)", false),
        PLAYER('P', "Player", "Spawn Player (wajib 1)", true),
        ENEMY('E', "Enemy", "Spawn Normal Enemy (wajib 5)", false),
        BOSS('B', "Hades", "Spawn Boss Hades (wajib 1)", true),
        EXIT('X', "Exit", "Pintu Keluar (wajib 1)", true),
        PU_BOMB('+', "+Bom", "Power-Up Bomb Up (+)", false),
        PU_FIRE('f', "+Api", "Power-Up Fire Up (f)", false),
        PU_SPEED('s', "+Cepat", "Power-Up Speed Up (s)", false),
        PU_REMOTE('r', "Remote", "Power-Up Remote Detonator (r)", false),
        PU_HEART('h', "+Nyawa", "Power-Up Heart (h)", false);

        private final char symbol;
        private final String shortLabel;
        private final String description;
        private final boolean unique;

        Tool(char symbol, String shortLabel, String description, boolean unique) {
            this.symbol = symbol;
            this.shortLabel = shortLabel;
            this.description = description;
            this.unique = unique;
        }

        public char getSymbol() {
            return symbol;
        }

        public String getShortLabel() {
            return shortLabel;
        }

        public String getDescription() {
            return description;
        }

        /** True untuk simbol yang jumlahnya tepat 1 di map (P, B, X). */
        public boolean isUnique() {
            return unique;
        }

        public static Tool fromSymbol(char symbol) {
            for (Tool tool : values()) {
                if (tool.symbol == symbol) {
                    return tool;
                }
            }
            return null;
        }
    }

    /** Salinan immutable dari kondisi draft untuk dirender secara thread-safe oleh View. */
    public static final class Snapshot {
        public final char[][] grid;
        public final String mapName;
        public final boolean modified;
        public final List<String> errors;
        public final Set<Position> unreachableTargets;
        public final int playerCount;
        public final int enemyCount;
        public final int bossCount;
        public final int exitCount;
        public final int indestructibleCount;
        public final int destructibleCount;
        public final int reinforcedCount;
        public final int lavaCount;
        public final int powerUpCount;

        Snapshot(char[][] grid, String mapName, boolean modified, List<String> errors, Set<Position> unreachableTargets) {
            this.grid = grid;
            this.mapName = mapName;
            this.modified = modified;
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
            this.unreachableTargets = Collections.unmodifiableSet(new HashSet<>(unreachableTargets));
            int p = 0, e = 0, b = 0, x = 0, ind = 0, des = 0, rei = 0, lav = 0, pu = 0;
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    switch (grid[r][c]) {
                        case 'P':
                            p++;
                            break;
                        case 'E':
                            e++;
                            break;
                        case 'B':
                            b++;
                            break;
                        case 'X':
                            x++;
                            break;
                        case '#':
                            ind++;
                            break;
                        case 'D':
                            des++;
                            break;
                        case 'R':
                            rei++;
                            break;
                        case 'H':
                            lav++;
                            break;
                        case '+':
                        case 'f':
                        case 's':
                        case 'r':
                        case 'h':
                            pu++;
                            break;
                        default:
                            break;
                    }
                }
            }
            this.playerCount = p;
            this.enemyCount = e;
            this.bossCount = b;
            this.exitCount = x;
            this.indestructibleCount = ind;
            this.destructibleCount = des;
            this.reinforcedCount = rei;
            this.lavaCount = lav;
            this.powerUpCount = pu;
        }

        public boolean isValid() {
            return errors.isEmpty();
        }
    }

    private static final List<String> FALLBACK_RED_MOUNTAIN = Collections.unmodifiableList(Arrays.asList(
            "##############",
            "#P..D...H...X#",
            "#.##.##.H##E.#",
            "#...H...H....#",
            "###.###.###..#",
            "#DE.H...D....#",
            "#.##.###.##H.#",
            "#...HE...B...#",
            "#E..D....H..E#",
            "##############"));

    private final char[][] grid = new char[ROWS][COLS];
    private String mapName = "custom_red_mountain";
    private boolean modified = false;

    public MapDraft() {
        loadLinesInternal(FALLBACK_RED_MOUNTAIN);
    }

    public static boolean isSupportedSymbol(char symbol) {
        return Tool.fromSymbol(symbol) != null;
    }

    public char getCell(int row, int col) {
        checkBounds(row, col);
        return grid[row][col];
    }

    /**
     * Tempatkan simbol secara langsung (tanpa memindahkan simbol unik lain).
     * Mengembalikan true jika isi sel berubah.
     */
    public boolean setCell(int row, int col, char symbol) {
        checkBounds(row, col);
        if (!isSupportedSymbol(symbol)) {
            throw new IllegalArgumentException("Simbol '" + symbol + "' tidak didukung di Map Maker Red Mountain");
        }
        if (grid[row][col] == symbol) {
            return false;
        }
        grid[row][col] = symbol;
        modified = true;
        return true;
    }

    /**
     * Tempatkan tool pada sel. Untuk elemen unik (P, B, X), posisi lama otomatis
     * dikosongkan ke '.' supaya pemindahan spawn lebih nyaman.
     */
    public boolean placeTool(int row, int col, Tool tool) {
        checkBounds(row, col);
        if (tool == null) {
            return false;
        }
        if (grid[row][col] == tool.getSymbol()) {
            return false;
        }
        if (tool.isUnique()) {
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    if (grid[r][c] == tool.getSymbol()) {
                        grid[r][c] = '.';
                    }
                }
            }
        }
        grid[row][col] = tool.getSymbol();
        modified = true;
        return true;
    }

    public boolean eraseCell(int row, int col) {
        return setCell(row, col, '.');
    }

    /** Isi ulang dengan template kosong berdinding batu di tepi luar. */
    public void resetToBlank() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                boolean border = (r == 0 || r == ROWS - 1 || c == 0 || c == COLS - 1);
                grid[r][c] = border ? '#' : '.';
            }
        }
        grid[1][1] = 'P';
        modified = true;
    }

    /** Isi ulang dengan layout default Red Mountain. */
    public void resetToLines(List<String> lines, String name, boolean markModified) {
        loadLinesChecked(lines);
        if (name != null && !name.trim().isEmpty()) {
            this.mapName = name.trim();
        }
        this.modified = markModified;
    }

    /** Muat daftar baris menjadi grid 14x10 (tetap memeriksa ukuran & simbol dikenal). */
    public void loadLinesChecked(List<String> rawLines) {
        if (rawLines == null) {
            throw new InvalidMapException("File map kosong");
        }
        List<String> lines = new ArrayList<>(rawLines);
        while (!lines.isEmpty() && lines.get(lines.size() - 1).trim().isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        if (lines.size() != ROWS) {
            throw new InvalidMapException("Jumlah baris map " + lines.size() + ", seharusnya " + ROWS);
        }
        for (int r = 0; r < ROWS; r++) {
            String line = lines.get(r);
            if (line.length() != COLS) {
                throw new InvalidMapException("Baris " + (r + 1) + " panjangnya " + line.length()
                        + ", seharusnya " + COLS);
            }
            for (int c = 0; c < COLS; c++) {
                char sym = line.charAt(c);
                if (!isSupportedSymbol(sym)) {
                    throw new InvalidMapException("Simbol '" + sym + "' tidak dikenal di baris "
                            + (r + 1) + ", kolom " + (c + 1));
                }
            }
        }
        loadLinesInternal(lines);
    }

    private void loadLinesInternal(List<String> lines) {
        for (int r = 0; r < ROWS; r++) {
            String line = lines.get(r);
            for (int c = 0; c < COLS; c++) {
                grid[r][c] = line.charAt(c);
            }
        }
    }

    public List<String> toLines() {
        List<String> lines = new ArrayList<>(ROWS);
        for (int r = 0; r < ROWS; r++) {
            lines.add(new String(grid[r]));
        }
        return lines;
    }

    public List<String> validate() {
        return GameMap.validateLines(toLines());
    }

    public boolean isValid() {
        return validate().isEmpty();
    }

    public int count(char symbol) {
        int total = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (grid[r][c] == symbol) {
                    total++;
                }
            }
        }
        return total;
    }

    public String getMapName() {
        return mapName;
    }

    public void setMapName(String mapName) {
        if (mapName != null && !mapName.trim().isEmpty()) {
            this.mapName = mapName.trim();
        }
    }

    public boolean isModified() {
        return modified;
    }

    public void setModified(boolean modified) {
        this.modified = modified;
    }

    public Snapshot snapshot() {
        char[][] copy = new char[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            System.arraycopy(grid[r], 0, copy[r], 0, COLS);
        }
        List<String> lines = toLines();
        return new Snapshot(copy, mapName, modified, GameMap.validateLines(lines), GameMap.findUnreachableTargets(lines));
    }

    /** Daftar posisi simbol default bila file red_mountain.txt tidak ditemukan. */
    public static List<String> defaultFallbackLines() {
        return FALLBACK_RED_MOUNTAIN;
    }

    /** Kumpulkan himpunan simbol yang didukung (untuk dokumentasi / pengujian). */
    public static Set<Character> supportedSymbols() {
        Set<Character> set = new HashSet<>();
        for (Tool t : Tool.values()) {
            set.add(t.getSymbol());
        }
        return Collections.unmodifiableSet(set);
    }

    private static void checkBounds(int row, int col) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS) {
            throw new IndexOutOfBoundsException("Koordinat (" + col + ", " + row + ") di luar grid 14x10");
        }
    }
}
