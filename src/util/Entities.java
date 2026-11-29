package util;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Predicate;

import core.Entity;
import core.Position;

/**
 * Fungsi bantu generik untuk mencari entitas pada sebuah posisi.
 *
 * Sebelumnya setiap kelas menulis ulang perulangan "cari bomb/block/enemy di tile
 * ini". Dengan generics, satu method bisa dipakai untuk semua jenis entitas
 * (Bomb, Block, NormalEnemy, PowerUp, dan seterusnya) dengan tetap aman tipe.
 */
public final class Entities {
    private Entities() {
    }

    /**
     * Cari entitas pertama pada posisi tertentu yang lolos filter.
     *
     * @param items  kumpulan entitas bertipe T atau turunannya (upper bounded wildcard)
     * @param pos    posisi yang dicari
     * @param filter syarat tambahan, misalnya hanya yang masih aktif
     * @return entitas yang cocok, atau kosong jika tidak ada
     */
    public static <T extends Entity> Optional<T> findAt(Collection<? extends T> items, Position pos,
            Predicate<? super T> filter) {
        for (T item : items) {
            if (item.getPosition().equals(pos) && filter.test(item)) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    /** Cari entitas yang masih aktif pada posisi tertentu. */
    public static <T extends Entity> Optional<T> findActiveAt(Collection<? extends T> items, Position pos) {
        return findAt(items, pos, Entity::isActive);
    }

    /** True jika ada entitas pada posisi tersebut yang lolos filter. */
    public static <T extends Entity> boolean existsAt(Collection<? extends T> items, Position pos,
            Predicate<? super T> filter) {
        return findAt(items, pos, filter).isPresent();
    }

    /** True jika ada entitas aktif pada posisi tersebut. */
    public static boolean existsActiveAt(Collection<? extends Entity> items, Position pos) {
        return findActiveAt(items, pos).isPresent();
    }
}
