# B02 – Bomb Kick

## Cara main
Jalan ke arah bomb yang sedang diam → bomb ditendang ke arah itu. Player **tidak ikut pindah**.
Bomb meluncur 1 tile tiap `Bomb.SLIDE_INTERVAL` (0.08 s ≈ 12.5 tile/detik) sampai tile berikutnya terhalang.

## Aturan (sesuai spek B02 + F02)
| Kasus | Perilaku |
|---|---|
| Tile berikutnya di luar map / tidak walkable (tembok) | bomb berhenti |
| Ada Block aktif (Destructible / Reinforced / Indestructible) | bomb berhenti |
| Ada Bomb aktif lain | bomb berhenti (tidak menembus, tidak mendorong bomb lain) |
| Ada Normal Enemy / Boss / Player | bomb berhenti tepat di depannya |
| Power-Up, lava, exit | **tidak** menghalangi, bomb lewat di atasnya |
| Fuse | tetap berjalan selama meluncur; bisa meledak di tengah jalan |
| Kena ledakan lain saat meluncur | `triggerNow()` seperti biasa → meledak di posisi saat itu (chain reaction tetap jalan) |
| Bomb yang sudah menempel penghalang | `kick()` ditolak (return false) |
| Remote Bomb | bisa ditendang, tetap meledak saat tekan Q |

Spek F02: *"Bomb yang telah dipasang tidak dapat dipindahkan, kecuali melalui bonus Bomb Kick."* → satu-satunya jalur yang mengubah posisi bomb adalah `Bomb.kick()`.

## File yang berubah
| File | Perubahan |
|---|---|
| `bomb/Bomb.java` | field `slideDirection`, `slideTimer`; method `kick()`, `slide()`, `isBlocked()`, `stopSliding()`, `isSliding()`, `getSlideDirection()`, `getId()` (counter static); `update()` memanggil `slide()` setelah cek meledak |
| `player/Player.java` | di `move()`: kalau `canOccupy` gagal → `tryKick()`; method baru `tryKick()` |
| `ui/gui/WorldSnapshot.java` | `Thing` dapat `id`, `dx`, `dy` (bomb dilacak per identitas, bukan per posisi) |
| `ui/gui/PlayScreen.java` | `bombBirth` di-key per id; `easeBombs()` animasi luncur mulus; efek "TENDANG!", debu, suara |
| `ui/gui/HowToScreen.java` | teks kontrol: "jalan (ke bom = tendang)" |

## Konsep OOP yang bisa ditanya asisten
- **Encapsulation**: state luncur (`slideDirection`, `slideTimer`) private di `Bomb`. Player cuma minta `bomb.kick(dir, world)`; dia tidak tahu cara bomb meluncur.
- **Single Responsibility / Tell, don't ask**: Player memutuskan *kapan* menendang, Bomb memutuskan *bagaimana* meluncur dan *kapan* berhenti.
- **Polymorphism / Inheritance**: `kick()` ada di `Bomb` (abstract parent), jadi `NormalBomb`, `PumpedBomb`, dan `RemoteBomb` otomatis bisa ditendang tanpa diubah.
- **Interface `GameWorld`**: `Bomb.isBlocked()` hanya bergantung pada interface `GameWorld`, tidak pada `GameEngine` konkret (Dependency Inversion).
- **Tickable**: luncuran di-update dari `update(dt, world)` yang sama dengan fuse, jadi pause otomatis menghentikan luncuran juga.
- **Thread safety**: semua perubahan terjadi di dalam `GameEngine.tick()` yang `synchronized`. GUI hanya membaca `WorldSnapshot` yang immutable.

## Kenapa bomb di GUI dilacak pakai `id`
Dulu `bombBirth` memakai kunci `"x,y"`. Begitu bomb pindah tile, GUI mengira itu bomb baru: suara pasang bunyi lagi dan animasi fuse reset. Sekarang kuncinya `bomb.getId()`: nomor unik dari counter `static` di `Bomb`, yang tidak berubah walau posisi bomb pindah. Sengaja tidak memakai `System.identityHashCode`, karena nilainya tidak dijamin unik.

## Uji
`test/KickTest.java`: tes engine tanpa GUI, 12 skenario, semua PASS. Folder ini di luar `src/`, jadi tidak ikut ter-compile oleh Makefile.
```
make build
javac -cp bin -d /tmp/kt test/KickTest.java
java -cp "bin:lib/*:/tmp/kt" KickTest
```
