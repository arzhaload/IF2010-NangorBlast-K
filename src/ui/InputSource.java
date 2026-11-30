package ui;

/**
 * Sumber input permainan. CLI memakai ConsoleInput, GUI nanti cukup membuat
 * implementasi lain (misalnya dari KeyListener) tanpa mengubah GameEngine.
 */
public interface InputSource {
    /** Ambil satu perintah berikutnya tanpa menunggu, atau null jika belum ada. */
    Command poll();

    /** Kembalikan perintah ke depan antrean (dipakai saat gerak masih menunggu jeda). */
    void pushBack(Command cmd);

    /** Baca satu baris teks (dipakai menu), menunggu sampai ada. Null jika input habis. */
    String readLine() throws InterruptedException;

    /** Buang input yang belum terproses. */
    void clear();

    /** Kembalikan terminal ke keadaan semula. Tidak perlu dilakukan oleh input yang tidak mengubah terminal. */
    default void close() {
    }
}
