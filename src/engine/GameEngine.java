package engine;

import java.util.ArrayList;
import java.util.List;

import block.Block;
import bomb.Bomb;
import core.GameState;
import enemy.Boss;
import enemy.NormalEnemy;
import explosion.Explosion;
import map.GameMap;
import player.Player;
import powerup.PowerUp;

/**
 * Implementasi utama pengelola state dan alur permainan (F00 - Inisialisasi
 * Permainan,
 * F08 - Score, dan F09 - Game Flow).
 */
public class GameEngine implements GameWorld {
    public static final int INITIAL_TIMER = 300;

    private GameMap map;
    private Player player;
    private final List<NormalEnemy> normalEnemies = new ArrayList<>();
    private Boss boss;
    private final List<Bomb> bombs = new ArrayList<>();
    private final List<Explosion> explosions = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();
    private final List<PowerUp> powerUps = new ArrayList<>();
    private int score;
    private int timer;
    private GameState gameState;

    public GameEngine() {
        this.score = 0;
        this.timer = INITIAL_TIMER;
        this.gameState = GameState.MENU;
        // TODO [Milestone 2 - F00.2 Proses Inisialisasi]:
        // Saat permainan dimulai (Start Game dipilih pada Menu Utama):
        // 1. Muat `config/red_mountain.txt` ke `this.map` dan lakukan validasi peta
        // (F00.3).
        // 2. Buat objek Player (1), NormalEnemy (5), Boss Hades (1), serta daftar Block
        // dari informasi map.
        // 3. Pastikan daftar `bombs` dan `explosions` kosong di awal.
        // 4. Set `score = 0`, `timer = 300` (INITIAL_TIMER), dan jalankan mekanisme
        // lingkungan map (LavaTile).
        // 5. Ubah `this.gameState = GameState.PLAYING`.
    }

    @Override
    public GameMap getMap() {
        return map;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public List<NormalEnemy> getNormalEnemies() {
        return normalEnemies;
    }

    @Override
    public Boss getBoss() {
        return boss;
    }

    @Override
    public List<Bomb> getBombs() {
        return bombs;
    }

    @Override
    public List<Explosion> getExplosions() {
        return explosions;
    }

    @Override
    public List<Block> getBlocks() {
        return blocks;
    }

    @Override
    public List<PowerUp> getPowerUps() {
        return powerUps;
    }

    @Override
    public void addBomb(Bomb bomb) {
        // TODO [Milestone 2 - F02.3]:
        // Tambahkan `bomb` ke daftar `bombs` secara thread-safe (pastikan tile belum
        // ditempati bomb aktif lain).
    }

    @Override
    public void addExplosion(Explosion explosion) {
        // TODO [Milestone 2 - F03.2]:
        // Tambahkan `explosion` ke daftar `explosions` secara thread-safe saat bomb
        // meledak.
    }

    @Override
    public GameState getGameState() {
        return gameState;
    }

    @Override
    public int getScore() {
        return score;
    }

    @Override
    public void addScore(int points) {
        // TODO [Milestone 2 - F08.1 Aturan Score]:
        // - Tambahkan `points` ke `this.score`:
        // * Normal Enemy dikalahkan : +100
        // * Boss Hades dikalahkan : +500
        // - Saat kondisi WIN tercapai (F08.1.5), tambahkan bonus akhir:
        // * Nyawa Player tersisa : +100 per nyawa (`player.getLives() * 100`)
        // * Timer tersisa : +10 per detik (`timer * 10`)
    }

    @Override
    public int getTimer() {
        return timer;
    }

    public void start() {
        // TODO [Milestone 2 - F09.3 Game Process & Concurrency]:
        // Jalankan proses utama selama `gameState == GameState.PLAYING` secara
        // paralel/konkuren:
        // 1. User Input : Menerima input keyboard (gerak, pasang bomb, pilih bomb,
        // detonate RemoteBomb, pause).
        // 2. Player Action : Memproses aksi Player sesuai F01 & F02.
        // 3. Enemy Loop : Memperbarui pergerakan NormalEnemy (patrol/chase) & pola
        // serangan Boss Hades.
        // 4. Bomb & Map Loop : Memperbarui fuse Bomb, durasi & efek Explosion,
        // penghancuran Block, serta siklus LavaTile.
        // 5. Print/Render Map: Menampilkan kondisi map terbaru beserta HUD (nyawa,
        // score, timer, jenis bomb).
        // - Kurangi `timer` sebanyak 1 setiap detik selama kondisi PLAYING.
        // - Di akhir setiap siklus, periksa kondisi Game Over (F09.4):
        // * WIN : Seluruh NormalEnemy & Boss Hades telah dikalahkan DAN Player mencapai
        // ExitTile ('X').
        // * LOSE : Nyawa Player habis (`!player.isAlive()`) ATAU `timer <= 0`.
    }

    public void pause() {
        // TODO [Milestone 2 - F09.5 Pause]:
        // Jika `gameState == GameState.PLAYING`, ubah menjadi `GameState.PAUSED` dan
        // hentikan sementara
        // seluruh loop pergerakan enemy, waktu ledakan bomb, siklus LavaTile, dan
        // pengurangan timer.
    }

    public void resume() {
        // TODO [Milestone 2 - F09.5 Pause]:
        // Jika `gameState == GameState.PAUSED`, kembalikan menjadi `GameState.PLAYING`
        // dan lanjutkan
        // seluruh proses permainan dari kondisi terakhir sebelum dijeda.
    }

    public void restart() {
        // TODO [Milestone 2 - F00.4 Restart & F08.1.7]:
        // 1. Kembalikan posisi dan kondisi seluruh entitas (Player, 5 NormalEnemy, Boss
        // Hades, Block)
        // serta mekanisme lingkungan map (LavaTile) ke kondisi awal.
        // 2. Kosongkan daftar `bombs`, `explosions`, dan `powerUps`.
        // 3. Reset statistik Player (lives = 3, bombCapacity = 1, blastRange = 1, speed
        // = 1.0,
        // remoteUnlocked = false, selectedBombType = NORMAL).
        // 4. Reset `score = 0` dan `timer = INITIAL_TIMER` (300 detik), lalu masuk ke
        // `GameState.PLAYING`.
    }
}
