package ui;

import javax.swing.JFrame;

public class GameFrame extends JFrame {
    public GameFrame() {
        this.setTitle("Red Mountain - Boss Hades");
        this.setSize(800, 600);
        this.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.setLocationRelativeTo(null);
        this.setResizable(false);

        // TODO [Milestone 2 - F09 & B01 GUI]:
        // 1. Hubungkan `GameFrame` dengan instance `engine.GameEngine`
        // (`engine.GameWorld`).
        // 2. Tambahkan panel Menu Utama: Start Game, How to Play, Exit (F09.1).
        // 3. Tambahkan GamePanel untuk merender grid 14x10 tile (Player, NormalEnemy,
        // Boss Hades, Block, Bomb, Explosion, LavaTile, PowerUp).
        // 4. Tambahkan HUD informasi permainan: Nyawa (lives), Score (`getScore()`),
        // Timer (`getTimer()`, mulai 300 detik),
        // dan Jenis Bomb yang sedang dipilih (F02.3.3 & F09.3.5).
        // 5. Pasang KeyListener / KeyBindings untuk input real-time:
        // - Gerak: W/A/S/D
        // - Pasang Bomb: misal B / Space
        // - Pilih Bomb (Normal / Pumped / Remote): misal E / 1 / 2 / 3
        // - Detonasi Remote Bomb: misal Q (F02.3.3)
        // - Pause / Resume / Restart: misal P / Esc -> panggil `gameEngine.pause()`,
        // `resume()`, atau `restart()` (F09.5 & F00.4)
    }
}
