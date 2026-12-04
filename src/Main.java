import java.util.List;

import engine.GameEngine;
import engine.MapMakerController;
import event.GameLogger;
import ui.ConsoleInput;
import ui.ConsoleRenderer;
import ui.GameFrame;
import ui.KeyboardInput;
import ui.InputSource;
import ui.Renderer;
import ui.Sprites;

import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;

/**
 * Titik masuk permainan. Secara bawaan membuka GUI (menu utama, F09.1, lalu game
 * loop F09.3). Jalankan dengan argumen --cli untuk versi terminal.
 * Matikan kode warna layar CLI dengan opsi JVM -Dansi=false bila terminal menampilkan karakter aneh.
 */
public class Main {
    public static void main(String[] args) throws InterruptedException {
        boolean cli = args.length > 0 && "--cli".equals(args[0]);
        if (!cli && GraphicsEnvironment.isHeadless()) {
            System.out.println("Layar grafis tidak tersedia, memakai mode terminal.");
            cli = true;
        }
        if (cli) {
            runCli();
        } else {
            runGui();
        }
    }

    private static void runGui() {
        Sprites.preload(GameFrame.SPRITES);
        SwingUtilities.invokeLater(() -> {
            GameFrame frame = new GameFrame();
            frame.setVisible(true);
        });
    }

    // ------------------------------------------------------------------
    // Versi terminal (CLI)
    // ------------------------------------------------------------------

    private static void runCli() throws InterruptedException {
        boolean useAnsi = !"false".equals(System.getProperty("ansi"));

        // Coba input real-time (JLine). Jika bukan terminal sungguhan, pakai input per baris.
        InputSource input = KeyboardInput.tryCreate();
        boolean realTime = input != null;
        if (!realTime) {
            ConsoleInput console = new ConsoleInput(System.in);
            console.start();
            input = console;
        }
        Renderer renderer = new ConsoleRenderer(useAnsi, realTime);

        try {
            runMenu(input, renderer);
        } finally {
            input.close();
        }
        System.out.println();
        System.out.println("Sampai jumpa!");
    }

    private static void runMenu(InputSource input, Renderer renderer) throws InterruptedException {
        MapMakerController mapMakerController = new MapMakerController();
        boolean running = true;
        boolean invalidChoice = false;
        while (running) {
            if (invalidChoice) {
                renderer.renderInvalidMenuChoice();
            } else {
                renderer.renderMenu();
            }
            invalidChoice = false;
            String choice = input.readLine();
            if (choice == null) {
                break;
            }
            switch (choice.trim()) {
                case "1":
                    playGame(input, renderer, null);
                    break;
                case "2": {
                    // Bonus B03 Map Maker versi terminal
                    MapMakerController.Outcome outcome = renderer.openMapMaker(mapMakerController, input);
                    if (outcome != null && outcome.playRequested && outcome.mapLines != null) {
                        playGame(input, renderer, outcome.mapLines);
                    }
                    break;
                }
                case "3":
                    renderer.renderHowToPlay();
                    if (input.readLine() == null) {
                        running = false;
                    }
                    break;
                case "4":
                    running = false;
                    break;
                default:
                    invalidChoice = true;
                    break;
            }
        }
    }

    private static void playGame(InputSource input, Renderer renderer, List<String> customMapLines)
            throws InterruptedException {
        GameEngine engine = new GameEngine();
        engine.addSubscriber(new GameLogger());
        try {
            if (customMapLines != null) {
                engine.startNewGame(customMapLines);
            } else {
                engine.startNewGame();
            }
        } catch (RuntimeException e) {
            System.out.println("Gagal memulai game: " + e.getMessage());
            System.out.println("Tekan Enter untuk kembali ke menu...");
            input.readLine();
            return;
        }
        input.clear();
        engine.start(input, renderer);
        if (engine.getGameState().isGameOver()) {
            input.readLine();
        }
    }
}
