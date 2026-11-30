package map;

/**
 * Dilempar saat file map tidak bisa dibaca atau tidak memenuhi aturan validasi
 * (F00.3). Game tidak boleh dimulai kalau exception ini muncul.
 *
 * Sengaja unchecked (RuntimeException) supaya pemanggil tidak dipaksa menulis
 * try-catch di setiap tempat, tapi tetap bisa menangkapnya di satu titik, yaitu
 * saat tombol Start Game ditekan.
 */
public class InvalidMapException extends RuntimeException {
    public InvalidMapException(String message) {
        super(message);
    }

    public InvalidMapException(String message, Throwable cause) {
        super(message, cause);
    }
}
