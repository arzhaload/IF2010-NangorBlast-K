package event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pengirim event generik (Subject pada Observer pattern).
 *
 * Daftar subscriber memakai CopyOnWriteArrayList supaya aman ditambah atau
 * dikurangi dari thread lain (misalnya thread render atau input) saat event
 * sedang dikirim oleh game loop.
 *
 * Subscriber tidak boleh melakukan pekerjaan berat atau menunggu thread lain,
 * karena event dikirim langsung di thread yang memicunya.
 *
 * @param <E> jenis event yang dikirim
 */
public class EventPublisher<E> {
    private final List<Subscriber<? super E>> subscribers = new CopyOnWriteArrayList<>();

    public void subscribe(Subscriber<? super E> subscriber) {
        subscribers.add(subscriber);
    }

    public void unsubscribe(Subscriber<? super E> subscriber) {
        subscribers.remove(subscriber);
    }

    public void publish(E event) {
        for (Subscriber<? super E> subscriber : subscribers) {
            subscriber.onEvent(event);
        }
    }
}
