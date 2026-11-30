package ui;

import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.LinkedBlockingQueue;

import org.jline.terminal.Attributes;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.NonBlockingReader;

/**
 * Input keyboard real-time memakai JLine. Setiap tombol langsung terbaca tanpa
 * menekan Enter. Thread tersendiri membaca tombol supaya game loop tidak ikut
 * terblokir.
 *
 * Tombol: w/a/s/d atau panah untuk gerak, b atau spasi pasang bomb, 1/2/3 pilih
 * bomb, q detonasi remote, p pause/lanjut, r restart, x keluar.
 */
public class KeyboardInput implements InputSource, Runnable {
    private static final String EOF_KEY = new String("<EOF>");
    private static final int ESCAPE_WAIT_MS = 30;

    private final Terminal terminal;
    private final NonBlockingReader reader;
    private final Attributes originalAttributes;
    private final BlockingQueue<String> keys = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedDeque<Command> pending = new ConcurrentLinkedDeque<>();
    private volatile boolean closed = false;

    private KeyboardInput(Terminal terminal) {
        this.terminal = terminal;
        this.reader = terminal.reader();
        this.originalAttributes = terminal.enterRawMode();
        System.out.print("\033[?25l"); // sembunyikan kursor supaya layar tidak berkedip
        System.out.flush();
        Runtime.getRuntime().addShutdownHook(new Thread(this::close, "restore-terminal"));

        Thread t = new Thread(this, "keyboard-input");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Coba buat input real-time.
     *
     * @return null jika program tidak berjalan di terminal sungguhan (misalnya
     *         Debug Console), supaya pemanggil memakai ConsoleInput sebagai cadangan
     */
    public static KeyboardInput tryCreate() {
        try {
            Terminal terminal = TerminalBuilder.builder().system(true).dumb(false).build();
            return new KeyboardInput(terminal);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public void run() {
        try {
            while (!closed) {
                int c = reader.read();
                if (c == NonBlockingReader.EOF) {
                    break;
                }
                if (c == 27) {
                    keys.add(readEscapeSequence());
                } else {
                    keys.add(String.valueOf((char) c));
                }
            }
        } catch (IOException e) {
            // terminal ditutup, anggap sama dengan EOF
        }
        keys.add(EOF_KEY);
    }

    // Tombol panah dikirim terminal sebagai ESC [ A/B/C/D (atau ESC O A/B/C/D)
    private String readEscapeSequence() throws IOException {
        int c2 = reader.read(ESCAPE_WAIT_MS);
        if (c2 != '[' && c2 != 'O') {
            return "ESC";
        }
        int c3 = reader.read(ESCAPE_WAIT_MS);
        switch (c3) {
            case 'A':
                return "UP";
            case 'B':
                return "DOWN";
            case 'C':
                return "RIGHT";
            case 'D':
                return "LEFT";
            default:
                return "ESC";
        }
    }

    @Override
    public Command poll() {
        String key;
        while ((key = keys.poll()) != null) {
            if (key == EOF_KEY) {
                enqueue(Command.QUIT);
                continue;
            }
            Command cmd = toCommand(key);
            if (cmd != null) {
                enqueue(cmd);
            }
        }
        return pending.poll();
    }

    // Tombol gerak yang ditahan menghasilkan banyak ketukan. Simpan yang terbaru saja
    // supaya Player tidak terus berjalan setelah tombol dilepas.
    private void enqueue(Command cmd) {
        if (cmd.isMovement()) {
            Command last = pending.peekLast();
            if (last != null && last.isMovement()) {
                pending.pollLast();
            }
        }
        pending.addLast(cmd);
    }

    @Override
    public void pushBack(Command cmd) {
        pending.addFirst(cmd);
    }

    @Override
    public String readLine() throws InterruptedException {
        String key = keys.take();
        if (key == EOF_KEY) {
            keys.add(EOF_KEY);
            return null;
        }
        return key;
    }

    @Override
    public void clear() {
        pending.clear();
        String key;
        while ((key = keys.peek()) != null && key != EOF_KEY) {
            keys.poll();
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            System.out.print("\033[?25h"); // tampilkan kursor lagi
            System.out.flush();
            terminal.setAttributes(originalAttributes);
            terminal.close();
        } catch (IOException | RuntimeException e) {
            // terminal sudah tertutup
        }
    }

    static Command toCommand(String key) {
        switch (key.toLowerCase()) {
            case "w":
            case "up":
                return Command.UP;
            case "s":
            case "down":
                return Command.DOWN;
            case "a":
            case "left":
                return Command.LEFT;
            case "d":
            case "right":
                return Command.RIGHT;
            case "b":
            case " ":
                return Command.PLACE_BOMB;
            case "1":
                return Command.SELECT_NORMAL;
            case "2":
                return Command.SELECT_PUMPED;
            case "3":
                return Command.SELECT_REMOTE;
            case "q":
                return Command.DETONATE;
            case "p":
                return Command.PAUSE;
            case "r":
                return Command.RESTART;
            case "x":
                return Command.QUIT;
            default:
                return null;
        }
    }
}
