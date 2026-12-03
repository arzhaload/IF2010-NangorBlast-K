package ui;

/** Layar yang menerima input keyboard dari GameFrame (menu, permainan). */
interface Screen {
    /** repeat = true untuk tombol yang hanya terulang karena ditahan. */
    void key(int keyCode, boolean pressed, boolean repeat);

    /** Jendela kehilangan fokus: lepas semua tombol yang sedang ditahan. */
    default void focusLost() {
    }
}
