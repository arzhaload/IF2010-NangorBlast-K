package ui;

import engine.GameWorld;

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
}
