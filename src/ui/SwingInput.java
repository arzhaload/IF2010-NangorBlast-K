package ui;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Input dari keyboard jendela Swing (bonus GUI).
 * keyPressed()/keyReleased() dipanggil di thread Swing (EDT), poll() dipanggil di
 * thread game loop, jadi semua antrean memakai koleksi yang thread-safe.
 *
 * Berbeda dengan terminal, Swing tahu kapan tombol dilepas. Selama tombol gerak
 * ditahan, poll() terus memberi perintah gerak itu, jadi Player berjalan mulus
 * tanpa jeda auto-repeat keyboard dan langsung berhenti saat tombol dilepas.
 */
public class SwingInput extends KeyAdapter implements InputSource {
    private final BlockingQueue<String> keys = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedDeque<Command> pending = new ConcurrentLinkedDeque<>();
    private final Deque<Command> held = new ArrayDeque<>(); // tombol gerak yang sedang ditahan, terbaru di akhir
    private Command fromHeld; // perintah terakhir yang berasal dari tombol yang ditahan (hanya thread game loop)
    private final java.util.Map<Command, Long> releasedAt = new java.util.EnumMap<>(Command.class); // hanya EDT

    @Override
    public void keyPressed(KeyEvent e) {
        String key = toKeyName(e);
        if (key == null) {
            return;
        }
        Command cmd = KeyboardInput.toCommand(key);
        if (cmd != null && cmd.isMovement()) {
            boolean repeat;
            synchronized (held) {
                // Auto-repeat keyboard: tombol masih tercatat ditahan, atau baru "dilepas" beberapa
                // milidetik lalu (di Linux auto-repeat mengirim pasangan lepas+tekan)
                Long rel = releasedAt.get(cmd);
                repeat = held.contains(cmd) || (rel != null && System.currentTimeMillis() - rel < 40);
                held.remove(cmd);
                held.addLast(cmd);
            }
            if (repeat) {
                return; // tidak perlu antre lagi: poll() sudah memberi perintah gerak selama ditahan
            }
        }
        keys.add(key);
    }

    @Override
    public void keyReleased(KeyEvent e) {
        String key = toKeyName(e);
        Command cmd = key == null ? null : KeyboardInput.toCommand(key);
        if (cmd != null && cmd.isMovement()) {
            synchronized (held) {
                held.remove(cmd);
                releasedAt.put(cmd, System.currentTimeMillis());
            }
        }
    }

    /** Lepas semua tombol gerak, misalnya saat jendela kehilangan fokus. */
    public void releaseAll() {
        synchronized (held) {
            held.clear();
        }
        pending.removeIf(Command::isMovement);
    }

    /** Dipanggil tombol di layar (misalnya Start Game), sama seperti menekan tombol keyboard. */
    public void press(String key) {
        keys.add(key);
    }

    // Ubah tombol Swing ke nama yang sama dengan KeyboardInput ("w", "up", " ", ...)
    private static String toKeyName(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.VK_UP:
                return "up";
            case KeyEvent.VK_DOWN:
                return "down";
            case KeyEvent.VK_LEFT:
                return "left";
            case KeyEvent.VK_RIGHT:
                return "right";
            default:
                char c = e.getKeyChar();
                return c == KeyEvent.CHAR_UNDEFINED ? null : String.valueOf(c);
        }
    }

    @Override
    public Command poll() {
        String key;
        while ((key = keys.poll()) != null) {
            Command cmd = KeyboardInput.toCommand(key);
            if (cmd != null) {
                enqueue(cmd);
            }
        }
        Command next = pending.poll();
        fromHeld = null;
        if (next == null) {
            synchronized (held) {
                next = held.peekLast(); // tombol gerak masih ditahan: terus berjalan
            }
            fromHeld = next;
        }
        return next;
    }

    // Tombol gerak yang ditahan cukup disimpan yang terbaru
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
        if (cmd == fromHeld) {
            // Berasal dari tombol yang ditahan: tidak perlu disimpan, poll() berikutnya
            // memberikannya lagi selama tombol masih ditahan. Dengan begitu Player
            // berhenti tepat saat tombol dilepas.
            fromHeld = null;
            return;
        }
        pending.addFirst(cmd);
    }

    @Override
    public String readLine() throws InterruptedException {
        return keys.take();
    }

    @Override
    public void clear() {
        pending.clear();
        keys.clear();
    }
}
