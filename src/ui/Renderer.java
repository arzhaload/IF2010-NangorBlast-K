package ui;

import engine.GameWorld;
import engine.MapMakerController;

/**
 * Cara menampilkan permainan. ConsoleRenderer untuk terminal; GUI Swing nanti
 * cukup membuat implementasi baru dari interface ini.
 */
public interface Renderer {
    void renderMenu();

    /** Tampilkan menu lagi disertai pesan bahwa pilihan tidak valid (F09.1.2 poin 6). */
    void renderInvalidMenuChoice();

    void renderHowToPlay();

    void render(GameWorld world);

    void renderGameOver(GameWorld world);

    /**
     * Buka tampilan Bonus B03 Map Maker dan tunggu hingga pemain memilih kembali ke
     * menu atau langsung memainkan map kustom yang valid.
     */
    default MapMakerController.Outcome openMapMaker(MapMakerController controller, InputSource input)
            throws InterruptedException {
        return MapMakerController.Outcome.backToMenu();
    }
}
