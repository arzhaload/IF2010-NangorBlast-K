package map;

import block.Block;
import block.DestructibleBlock;
import block.IndestructibleBlock;
import block.ReinforcedBlock;
import core.Position;
import core.Tile;
import engine.GameWorld;
import engine.Tickable;
import powerup.PowerUp;
import powerup.PowerUpFactory;
import powerup.PowerUpType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Representasi peta permainan berukuran 14 kolom x 10 baris (F07 - Map).
 * Kelompok ini mengimplementasikan MAP TYPE C: Red Mountain (F07.3.3).
 *
 * GameMap membaca file di folder config, membangun grid Tile (lantai, lava,
 * pintu keluar), dan mengumpulkan semua Block serta titik spawn. GameEngine
 * lalu mengambil daftar itu lewat getter untuk membuat Player, Enemy, dan Boss.
 */
public class GameMap implements Tickable {
    public static final int DEFAULT_COLS = 14;
    public static final int DEFAULT_ROWS = 10;
    public static final int EXPECTED_ENEMY_SPAWNS = 5;

    private Tile[][] grid;
    private int rows;
    private int cols;

    // Hasil membaca file map
    private final List<Block> blocks = new ArrayList<>();
    private final List<LavaTile> lavaTiles = new ArrayList<>();
    private final List<Position> enemySpawns = new ArrayList<>();
    private final List<PowerUp> initialPowerUps = new ArrayList<>();
    private Position playerSpawn;
    private Position bossSpawn;
    private Position exitPosition;
    private int playerSpawnCount;
    private int bossSpawnCount;
    private int exitCount;

    public GameMap() {
        this(DEFAULT_ROWS, DEFAULT_COLS);
    }

    public GameMap(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.grid = new Tile[rows][cols];
    }

    // ------------------------------------------------------------------
    // Membaca map (F00.2, F07.2)
    // ------------------------------------------------------------------

    public void loadMap(String filePath) {
        loadMap(filePath, new Random());
    }

    /**
     * Baca file map lalu validasi. Versi ini menerima Random supaya pembagian
     * Power-Up bisa dibuat tetap saat pengujian.
     *
     * @throws InvalidMapException jika file tidak terbaca atau map tidak valid
     */
    public void loadMap(String filePath, Random random) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Paths.get(filePath));
        } catch (IOException e) {
            throw new InvalidMapException("File map tidak bisa dibaca (" + filePath + ")", e);
        }
        loadFromLines(lines, random);
    }

    /**
     * Muat dan validasi peta dari daftar baris karakter (dipakai baik oleh
     * loadMap maupun fitur Bonus B03 Map Maker agar aturan validasinya tunggal).
     */
    public void loadFromLines(List<String> rawLines) {
        loadFromLines(rawLines, new Random());
    }

    public void loadFromLines(List<String> rawLines, Random random) {
        if (rawLines == null) {
            throw new InvalidMapException("Data map kosong");
        }
        List<String> lines = new ArrayList<>(rawLines);
        // Buang baris kosong di akhir file, yang biasanya muncul tanpa sengaja
        while (!lines.isEmpty() && lines.get(lines.size() - 1).trim().isEmpty()) {
            lines.remove(lines.size() - 1);
        }

        clearState();
        if (lines.isEmpty()) {
            throw new InvalidMapException("File map kosong");
        }
        this.rows = lines.size();
        this.cols = lines.get(0).length();
        this.grid = new Tile[rows][cols];

        for (int r = 0; r < rows; r++) {
            String line = lines.get(r);
            if (line.length() != cols) {
                throw new InvalidMapException("Baris " + (r + 1) + " panjangnya " + line.length()
                        + ", seharusnya " + cols);
            }
            for (int c = 0; c < cols; c++) {
                parseSymbol(line.charAt(c), r, c);
            }
        }

        validateMap();
        assignHiddenPowerUps(random);
    }

    /**
     * Validasi daftar baris map tanpa melempar exception; mengembalikan daftar
     * pesan kesalahan yang jelas (kosong jika valid). Dipakai Map Maker untuk
     * menampilkan seluruh pelanggaran aturan F00.3, F07.1, dan F07.3.3 sekaligus.
     */
    public static List<String> validateLines(List<String> rawLines) {
        List<String> errors = new ArrayList<>();
        if (rawLines == null) {
            errors.add("Data map kosong.");
            return errors;
        }
        List<String> lines = new ArrayList<>(rawLines);
        while (!lines.isEmpty() && lines.get(lines.size() - 1).trim().isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        if (lines.isEmpty()) {
            errors.add("File map kosong.");
            return errors;
        }

        GameMap probe = new GameMap();
        probe.rows = lines.size();
        probe.cols = lines.get(0).length();
        probe.grid = new Tile[probe.rows][probe.cols];

        boolean shapeOk = true;
        for (int r = 0; r < probe.rows; r++) {
            String line = lines.get(r);
            if (line.length() != probe.cols) {
                errors.add("Baris " + (r + 1) + " panjangnya " + line.length()
                        + ", seharusnya " + probe.cols + ".");
                shapeOk = false;
            }
        }
        if (!shapeOk) {
            return errors;
        }

        for (int r = 0; r < probe.rows; r++) {
            String line = lines.get(r);
            for (int c = 0; c < probe.cols; c++) {
                try {
                    probe.parseSymbol(line.charAt(c), r, c);
                } catch (InvalidMapException e) {
                    errors.add(e.getMessage());
                }
            }
        }
        if (!errors.isEmpty()) {
            return errors;
        }

        errors.addAll(probe.collectValidationErrors());
        return errors;
    }

    /**
     * Kembalikan posisi target penting (Normal Enemy, Boss, Exit) yang tidak
     * terjangkau dari spawn Player. Berguna untuk menyorot sel bermasalah di editor.
     */
    public static Set<Position> findUnreachableTargets(List<String> rawLines) {
        Set<Position> unreachable = new HashSet<>();
        if (rawLines == null || rawLines.size() != DEFAULT_ROWS) {
            return unreachable;
        }
        GameMap probe = new GameMap();
        probe.rows = DEFAULT_ROWS;
        probe.cols = DEFAULT_COLS;
        probe.grid = new Tile[DEFAULT_ROWS][DEFAULT_COLS];
        for (int r = 0; r < DEFAULT_ROWS; r++) {
            String line = rawLines.get(r);
            if (line == null || line.length() != DEFAULT_COLS) {
                return unreachable;
            }
            for (int c = 0; c < DEFAULT_COLS; c++) {
                try {
                    probe.parseSymbol(line.charAt(c), r, c);
                } catch (InvalidMapException e) {
                    return unreachable;
                }
            }
        }
        if (probe.playerSpawn == null) {
            return unreachable;
        }
        Set<Position> reachable = probe.reachableFrom(probe.playerSpawn);
        if (probe.bossSpawn != null && !reachable.contains(probe.bossSpawn)) {
            unreachable.add(probe.bossSpawn);
        }
        if (probe.exitPosition != null && !reachable.contains(probe.exitPosition)) {
            unreachable.add(probe.exitPosition);
        }
        for (Position e : probe.enemySpawns) {
            if (!reachable.contains(e)) {
                unreachable.add(e);
            }
        }
        return unreachable;
    }

    private void clearState() {
        blocks.clear();
        lavaTiles.clear();
        enemySpawns.clear();
        initialPowerUps.clear();
        playerSpawn = null;
        bossSpawn = null;
        exitPosition = null;
        playerSpawnCount = 0;
        bossSpawnCount = 0;
        exitCount = 0;
    }

    /**
     * Ubah satu simbol legenda menjadi Tile dan, bila perlu, Block atau spawn.
     * Block, titik spawn, dan lantai biasa selalu punya WalkableTile di bawahnya.
     * Posisi memakai x = kolom dan y = baris.
     */
    private void parseSymbol(char symbol, int r, int c) {
        Position pos = new Position(c, r);
        switch (symbol) {
            case '#':
                blocks.add(new IndestructibleBlock(pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'D':
                blocks.add(new DestructibleBlock(pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'R':
                blocks.add(new ReinforcedBlock(pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case '.':
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'H':
                LavaTile lava = new LavaTile(pos);
                lavaTiles.add(lava);
                grid[r][c] = lava;
                break;
            case 'X':
                exitPosition = pos;
                exitCount++;
                grid[r][c] = new ExitTile(pos);
                break;
            case 'P':
                playerSpawn = pos;
                playerSpawnCount++;
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'E':
                enemySpawns.add(pos);
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'B':
                bossSpawn = pos;
                bossSpawnCount++;
                grid[r][c] = new WalkableTile(pos);
                break;
            case '+':
                initialPowerUps.add(PowerUpFactory.create(PowerUpType.BOMB_UP, pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'f':
                initialPowerUps.add(PowerUpFactory.create(PowerUpType.FIRE_UP, pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 's':
                initialPowerUps.add(PowerUpFactory.create(PowerUpType.SPEED_UP, pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'r':
                initialPowerUps.add(PowerUpFactory.create(PowerUpType.REMOTE_DETONATOR, pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            case 'h':
                initialPowerUps.add(PowerUpFactory.create(PowerUpType.HEART, pos));
                grid[r][c] = new WalkableTile(pos);
                break;
            default:
                throw new InvalidMapException("Simbol '" + symbol + "' tidak dikenal di baris " + (r + 1)
                        + ", kolom " + (c + 1));
        }
    }

    // ------------------------------------------------------------------
    // Power-Up tersembunyi (F06.3)
    // ------------------------------------------------------------------

    /**
     * Setiap Destructible Block mendapat peluang 30% menyimpan Power-Up. Lalu
     * dijamin ada minimal satu Remote Detonator di seluruh map (F06.3.9).
     */
    private void assignHiddenPowerUps(Random random) {
        List<DestructibleBlock> destructibles = new ArrayList<>();
        boolean hasRemote = false;
        for (PowerUp initial : initialPowerUps) {
            if (initial.getType() == PowerUpType.REMOTE_DETONATOR) {
                hasRemote = true;
                break;
            }
        }

        for (Block block : blocks) {
            if (block instanceof DestructibleBlock) {
                DestructibleBlock d = (DestructibleBlock) block;
                destructibles.add(d);
                PowerUp drop = PowerUpFactory.rollDrop(d.getPosition(), random);
                d.setPowerUp(drop);
                if (drop != null && drop.getType() == PowerUpType.REMOTE_DETONATOR) {
                    hasRemote = true;
                }
            }
        }

        // Belum ada Remote Detonator, paksa satu block memegangnya
        if (!hasRemote && !destructibles.isEmpty()) {
            DestructibleBlock chosen = destructibles.get(random.nextInt(destructibles.size()));
            chosen.setPowerUp(PowerUpFactory.createGuaranteedRemote(chosen.getPosition()));
        }
    }

    // ------------------------------------------------------------------
    // Validasi (F00.3, F07.1, F07.3.3)
    // ------------------------------------------------------------------

    /**
     * Periksa aturan F00.3, F07.1, dan F07.3.3. Kalau ada yang dilanggar, lempar
     * InvalidMapException berisi alasan yang jelas.
     *
     * @return true jika map valid (selain itu exception dilempar)
     */
    public boolean validateMap() {
        List<String> errors = collectValidationErrors();
        if (!errors.isEmpty()) {
            throw new InvalidMapException(errors.get(0));
        }
        return true;
    }

    /**
     * Kumpulkan seluruh pelanggaran aturan validasi map dalam urutan yang konsisten.
     */
    public List<String> collectValidationErrors() {
        List<String> errors = new ArrayList<>();

        // 1. Ukuran wajib 14 x 10 (F00.3.1, F07.1.1)
        if (cols != DEFAULT_COLS || rows != DEFAULT_ROWS) {
            errors.add("Ukuran map " + cols + " x " + rows + ", seharusnya "
                    + DEFAULT_COLS + " x " + DEFAULT_ROWS);
        }

        // 2. Jumlah spawn dan pintu keluar (F00.3.2, F07.1.2)
        if (playerSpawnCount != 1) {
            errors.add("Spawn Player 'P' ada " + playerSpawnCount + ", seharusnya 1");
        }
        if (enemySpawns.size() != EXPECTED_ENEMY_SPAWNS) {
            errors.add("Spawn Normal Enemy 'E' ada " + enemySpawns.size()
                    + ", seharusnya " + EXPECTED_ENEMY_SPAWNS);
        }
        if (bossSpawnCount != 1) {
            errors.add("Spawn Boss 'B' ada " + bossSpawnCount + ", seharusnya 1");
        }
        if (exitCount != 1) {
            errors.add("Pintu keluar 'X' ada " + exitCount + ", seharusnya 1");
        }

        // 3. Keberadaan block (F07.1.3) dan mekanisme lingkungan Red Mountain (F07.1.4, F07.3.3)
        boolean hasIndestructible = false;
        boolean hasDestructible = false;
        for (Block block : blocks) {
            if (block instanceof IndestructibleBlock) {
                hasIndestructible = true;
            } else if (block instanceof DestructibleBlock) {
                hasDestructible = true;
            }
        }
        if (!hasIndestructible) {
            errors.add("Map wajib punya minimal satu Indestructible Block ('#')");
        }
        if (!hasDestructible) {
            errors.add("Map wajib punya minimal satu Destructible Block ('D')");
        }
        if (lavaTiles.isEmpty()) {
            errors.add("Map Red Mountain wajib punya minimal satu Lava Tile ('H')");
        }

        // 4. Semua spawn & exit harus di tile walkable, bukan di bawah Block, dan tidak saling menumpuk (F00.3.4)
        List<Position> points = new ArrayList<>(enemySpawns);
        if (playerSpawn != null) {
            points.add(playerSpawn);
        }
        if (bossSpawn != null) {
            points.add(bossSpawn);
        }
        if (exitPosition != null) {
            points.add(exitPosition);
        }
        Set<Position> seen = new HashSet<>();
        for (Position point : points) {
            Tile tile = getTile(point.getY(), point.getX());
            if (tile == null || !tile.isWalkable() || findBlock(point) != null) {
                errors.add("Titik penting di (" + point.getX() + ", " + point.getY()
                        + ") tidak berada di tile yang bisa dilalui");
            }
            if (!seen.add(point)) {
                errors.add("Dua titik spawn/exit menumpuk di (" + point.getX() + ", "
                        + point.getY() + ")");
            }
        }

        // 5. Keterjangkauan jalur dari Player ke seluruh musuh, Boss, dan Exit (F00.3.5, F00.3.6)
        if (playerSpawn != null && getTile(playerSpawn.getY(), playerSpawn.getX()) != null) {
            Set<Position> reachable = reachableFrom(playerSpawn);
            if (bossSpawn != null && !reachable.contains(bossSpawn)) {
                errors.add("Player tidak punya jalur ke area Boss ('B')");
            }
            if (exitPosition != null && !reachable.contains(exitPosition)) {
                errors.add("Player tidak punya jalur ke pintu keluar ('X')");
            }
            int unreachableEnemies = 0;
            Position firstBlockedEnemy = null;
            for (Position enemySpawn : enemySpawns) {
                if (!reachable.contains(enemySpawn)) {
                    unreachableEnemies++;
                    if (firstBlockedEnemy == null) {
                        firstBlockedEnemy = enemySpawn;
                    }
                }
            }
            if (unreachableEnemies > 0) {
                errors.add("Ada " + unreachableEnemies + " Normal Enemy tidak terjangkau dari Player (mis. di ("
                        + firstBlockedEnemy.getX() + ", " + firstBlockedEnemy.getY() + "))");
            }
        }
        return errors;
    }

    /**
     * Pencarian jalur BFS dari satu titik. Hanya Indestructible Block yang dianggap
     * dinding permanen. Destructible dan Reinforced Block dianggap bisa ditembus
     * karena Player bisa menghancurkannya (Reinforced lewat Pumped Bomb).
     */
    private Set<Position> reachableFrom(Position start) {
        Map<Position, Block> blockAt = new HashMap<>();
        for (Block block : blocks) {
            blockAt.put(block.getPosition(), block);
        }

        Set<Position> visited = new HashSet<>();
        Deque<Position> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);

        int[][] moves = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
        while (!queue.isEmpty()) {
            Position current = queue.poll();
            for (int[] m : moves) {
                Position next = new Position(current.getX() + m[0], current.getY() + m[1]);
                if (!next.isWithinBounds(cols, rows) || visited.contains(next)) {
                    continue;
                }
                if (!getTile(next.getY(), next.getX()).isWalkable()) {
                    continue;
                }
                if (blockAt.get(next) instanceof IndestructibleBlock) {
                    continue;
                }
                visited.add(next);
                queue.add(next);
            }
        }
        return visited;
    }

    private Block findBlock(Position p) {
        for (Block block : blocks) {
            if (block.getPosition().equals(p)) {
                return block;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Siklus lingkungan (F07.3.3)
    // ------------------------------------------------------------------

    // Dipanggil game loop setiap tick untuk menjalankan siklus semua LavaTile
    @Override
    public void update(double dt, GameWorld world) {
        for (LavaTile lava : lavaTiles) {
            lava.update(dt, world);
        }
    }

    // ------------------------------------------------------------------
    // Getter
    // ------------------------------------------------------------------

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

    // Daftar Block hasil membaca map. GameEngine menyalinnya ke daftar blocks miliknya.
    public List<Block> getBlocks() {
        return Collections.unmodifiableList(blocks);
    }

    public Position getPlayerSpawn() {
        return playerSpawn;
    }

    public List<Position> getEnemySpawns() {
        return Collections.unmodifiableList(enemySpawns);
    }

    public Position getBossSpawn() {
        return bossSpawn;
    }

    public Position getExitPosition() {
        return exitPosition;
    }

    public List<LavaTile> getLavaTiles() {
        return Collections.unmodifiableList(lavaTiles);
    }

    /** Power-Up awal yang ditempatkan langsung di peta (mis. lewat B03 Map Maker). */
    public List<PowerUp> getInitialPowerUps() {
        return Collections.unmodifiableList(initialPowerUps);
    }
}
