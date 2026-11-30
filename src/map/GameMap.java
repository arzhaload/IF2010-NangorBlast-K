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

    private void clearState() {
        blocks.clear();
        lavaTiles.clear();
        enemySpawns.clear();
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
    // Validasi (F00.3)
    // ------------------------------------------------------------------

    /**
     * Periksa aturan F00.3. Kalau ada yang dilanggar, lempar InvalidMapException
     * berisi alasan yang jelas.
     *
     * @return true jika map valid (selain itu exception dilempar)
     */
    public boolean validateMap() {
        // 1. Ukuran wajib 14 x 10
        if (cols != DEFAULT_COLS || rows != DEFAULT_ROWS) {
            throw new InvalidMapException("Ukuran map " + cols + " x " + rows + ", seharusnya "
                    + DEFAULT_COLS + " x " + DEFAULT_ROWS);
        }

        // 2. Jumlah spawn dan pintu keluar
        if (playerSpawnCount != 1) {
            throw new InvalidMapException("Spawn Player 'P' ada " + playerSpawnCount + ", seharusnya 1");
        }
        if (enemySpawns.size() != EXPECTED_ENEMY_SPAWNS) {
            throw new InvalidMapException("Spawn Normal Enemy 'E' ada " + enemySpawns.size()
                    + ", seharusnya " + EXPECTED_ENEMY_SPAWNS);
        }
        if (bossSpawnCount != 1) {
            throw new InvalidMapException("Spawn Boss 'B' ada " + bossSpawnCount + ", seharusnya 1");
        }
        if (exitCount != 1) {
            throw new InvalidMapException("Pintu keluar 'X' ada " + exitCount + ", seharusnya 1");
        }

        // F07.1.3 Setiap map wajib punya Indestructible Block dan Destructible Block
        boolean hasIndestructible = false;
        boolean hasDestructible = false;
        for (Block block : blocks) {
            if (block instanceof IndestructibleBlock) {
                hasIndestructible = true;
            } else if (block instanceof DestructibleBlock) {
                hasDestructible = true;
            }
        }
        if (!hasIndestructible || !hasDestructible) {
            throw new InvalidMapException("Map wajib punya minimal satu Indestructible Block ('#') dan satu Destructible Block ('D')");
        }

        // 3. Semua spawn harus di tile walkable, bukan di bawah Block, dan tidak saling menumpuk
        List<Position> spawns = new ArrayList<>(enemySpawns);
        spawns.add(playerSpawn);
        spawns.add(bossSpawn);
        Set<Position> seen = new HashSet<>();
        for (Position spawn : spawns) {
            if (!getTile(spawn.getY(), spawn.getX()).isWalkable() || findBlock(spawn) != null) {
                throw new InvalidMapException("Spawn di (" + spawn.getX() + ", " + spawn.getY()
                        + ") tidak berada di tile yang bisa dilalui");
            }
            if (!seen.add(spawn)) {
                throw new InvalidMapException("Dua spawn menumpuk di (" + spawn.getX() + ", "
                        + spawn.getY() + ")");
            }
        }

        // 4. Player harus bisa mencapai Boss dan pintu keluar
        Set<Position> reachable = reachableFrom(playerSpawn);
        if (!reachable.contains(bossSpawn)) {
            throw new InvalidMapException("Player tidak punya jalur ke area Boss");
        }
        if (!reachable.contains(exitPosition)) {
            throw new InvalidMapException("Player tidak punya jalur ke pintu keluar");
        }
        return true;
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
}
