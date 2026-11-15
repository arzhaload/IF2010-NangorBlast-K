public class Main {
    public static void main(String[] args) {
        // TODO [Milestone 2 - F09.1 & F00]:
        // 1. Tampilkan Menu Utama (Start Game, How to Play, Exit) sesuai F09.1.
        // 2. Saat "Start Game" dipilih, inisialisasi GameWorld & muat config/red_mountain.txt (F00.2).
        // 3. Jalankan thread/loop konkuren (F09.3): User Input, Player Action, Enemy Loop, Bomb & Map Loop, dan Render/Print Map.
        javax.swing.SwingUtilities.invokeLater(() -> {
            ui.GameFrame window = new ui.GameFrame();
            window.setVisible(true);
        });
    }
}
