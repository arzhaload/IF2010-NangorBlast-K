package ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * InputSource untuk GUI Swing. Thread event Swing mengisi lewat press/release,
 * thread game loop mengambil lewat poll() (lihat GameEngine.processInput).
 *
 * - Perintah sekali tekan (bom, pilih bom, pause, ...) masuk antrean.
 * - Tombol arah yang ditahan terus menghasilkan perintah gerak, dibatasi
 *   supaya satu pemanggilan poll() berulang tidak membuat loop tanpa akhir.
 * - Pelepasan tombol ditunda sebentar: Linux (X11) mengirim pasangan
 *   release+press palsu saat tombol ditahan, dan itu tidak boleh dianggap
 *   ketukan baru (akibatnya pemain melangkah lebih dari yang diinginkan).
 */
public class SwingInput implements InputSource {
    private static final long HELD_GAP_NS = 20_000_000L;      // 20 ms
    private static final long RELEASE_DEBOUNCE_NS = 45_000_000L; // 45 ms

    private final Deque<Command> queue = new ArrayDeque<>();
    private final List<Command> held = new ArrayList<>();
    private final Map<Command, Long> pendingRelease = new EnumMap<>(Command.class);
    private Command tap;
    private long lastHeldEmit;
    private boolean lastFromHeld;

    /** Tombol ditekan. Perintah gerak: ketukan sekali + tahan. */
    public synchronized void press(Command c) {
        if (c.isMovement()) {
            boolean alreadyHeld = held.contains(c);
            pendingRelease.remove(c);
            if (alreadyHeld) {
                held.remove(c); // pindahkan ke posisi terbaru (arah terakhir menang)
                held.add(c);
                return;
            }
            held.add(c);
            tap = c;
        } else {
            queue.addLast(c);
        }
    }

    public synchronized void release(Command c) {
        if (c.isMovement() && held.contains(c)) {
            pendingRelease.put(c, System.nanoTime() + RELEASE_DEBOUNCE_NS);
        }
    }

    @Override
    public synchronized Command poll() {
        long now = System.nanoTime();
        if (!pendingRelease.isEmpty()) {
            pendingRelease.entrySet().removeIf(e -> {
                if (now >= e.getValue()) {
                    held.remove(e.getKey());
                    return true;
                }
                return false;
            });
        }
        lastFromHeld = false;
        if (!queue.isEmpty()) {
            return queue.pollFirst();
        }
        if (tap != null) {
            Command c = tap;
            tap = null;
            return c;
        }
        if (!held.isEmpty() && now - lastHeldEmit >= HELD_GAP_NS) {
            lastHeldEmit = now;
            lastFromHeld = true;
            return held.get(held.size() - 1);
        }
        return null;
    }

    @Override
    public synchronized void pushBack(Command cmd) {
        if (lastFromHeld) {
            // Gerak dari tombol tahan akan dihasilkan lagi oleh poll(); jangan diantrekan
            // supaya tidak ada langkah sisa setelah tombol dilepas.
            return;
        }
        if (cmd.isMovement()) {
            tap = cmd;
        } else {
            queue.addFirst(cmd);
        }
    }

    @Override
    public String readLine() {
        return null;
    }

    @Override
    public synchronized void clear() {
        queue.clear();
        held.clear();
        pendingRelease.clear();
        tap = null;
    }
}
