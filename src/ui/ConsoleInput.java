package ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Input dari terminal. Thread tersendiri membaca baris dari System.in, jadi
 * game loop tidak ikut terblokir saat menunggu pemain mengetik.
 *
 * Satu baris boleh berisi beberapa huruf, misalnya "ddd" untuk jalan tiga
 * langkah ke kanan. Perintah: w/a/s/d gerak, b atau spasi pasang bomb,
 * 1/2/3 pilih bomb, q detonasi remote, p pause/lanjut, r restart, x keluar.
 */
public class ConsoleInput implements InputSource, Runnable {
    private static final String EOF_MARK = new String("<EOF>");

    private final BufferedReader reader;
    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedDeque<Command> pending = new ConcurrentLinkedDeque<>();

    public ConsoleInput(InputStream in) {
        this.reader = new BufferedReader(new InputStreamReader(in));
    }

    public void start() {
        Thread t = new Thread(this, "console-input");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void run() {
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            // input ditutup, anggap sama dengan EOF
        }
        lines.add(EOF_MARK);
    }

    @Override
    public Command poll() {
        if (pending.isEmpty()) {
            String line = lines.peek();
            if (line == null || line == EOF_MARK) {
                return null;
            }
            lines.poll();
            for (char c : line.toLowerCase().toCharArray()) {
                Command cmd = toCommand(c);
                if (cmd != null) {
                    pending.add(cmd);
                }
            }
        }
        return pending.poll();
    }

    @Override
    public void pushBack(Command cmd) {
        pending.addFirst(cmd);
    }

    @Override
    public String readLine() throws InterruptedException {
        String line = lines.take();
        if (line == EOF_MARK) {
            lines.add(EOF_MARK);
            return null;
        }
        return line;
    }

    @Override
    public void clear() {
        pending.clear();
        String line;
        while ((line = lines.peek()) != null && line != EOF_MARK) {
            lines.poll();
        }
    }

    static Command toCommand(char c) {
        switch (c) {
            case 'w':
                return Command.UP;
            case 's':
                return Command.DOWN;
            case 'a':
                return Command.LEFT;
            case 'd':
                return Command.RIGHT;
            case 'b':
            case ' ':
                return Command.PLACE_BOMB;
            case '1':
                return Command.SELECT_NORMAL;
            case '2':
                return Command.SELECT_PUMPED;
            case '3':
                return Command.SELECT_REMOTE;
            case 'q':
                return Command.DETONATE;
            case 'p':
                return Command.PAUSE;
            case 'r':
                return Command.RESTART;
            case 'x':
                return Command.QUIT;
            default:
                return null;
        }
    }
}
