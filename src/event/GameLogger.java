package event;

import java.io.IOException;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Mencatat event permainan ke file logs/nangor-blast.log (bukan ke layar, supaya
 * tampilan game tidak rusak). Setiap baris memuat nama thread untuk membantu debug.
 */
public class GameLogger implements Subscriber<GameEvent> {
    private static final String LOG_DIR = "logs";
    private static final String LOG_FILE = LOG_DIR + "/nangor-blast.log";

    private static final Logger LOGGER = Logger.getLogger("nangorblast");
    private static boolean configured = false;

    public GameLogger() {
        configure();
    }

    // Handler cukup dipasang sekali. Kalau dipasang ulang pada file yang sama
    // setiap game baru, Java membuat file log bernomor (.1, .2, dan seterusnya).
    private static synchronized void configure() {
        if (configured) {
            return;
        }
        configured = true;
        LOGGER.setUseParentHandlers(false);
        LOGGER.setLevel(Level.INFO);
        try {
            new java.io.File(LOG_DIR).mkdirs();
            FileHandler handler = new FileHandler(LOG_FILE, true);
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    return String.format("%1$tF %1$tT [%2$s] %3$s - %4$s%n", record.getMillis(),
                            Thread.currentThread().getName(), record.getLevel(), record.getMessage());
                }
            });
            LOGGER.addHandler(handler);
        } catch (IOException | SecurityException e) {
            // Log hanya pelengkap, game tetap berjalan tanpa log
            LOGGER.setLevel(Level.OFF);
        }
    }

    @Override
    public void onEvent(GameEvent event) {
        LOGGER.info(event.toString());
    }
}
