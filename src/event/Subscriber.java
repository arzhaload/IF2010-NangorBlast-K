package event;

/**
 * Pihak yang ingin diberi tahu ketika sebuah event terjadi (Observer pattern).
 *
 * @param <E> jenis event yang didengarkan
 */
@FunctionalInterface
public interface Subscriber<E> {
    void onEvent(E event);
}
