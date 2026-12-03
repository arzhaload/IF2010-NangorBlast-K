# B01 – GUI (Java Swing)

## Menjalankan
```
make build
java -cp "bin:lib/*" Main gui     # versi GUI
java -cp "bin:lib/*" Main         # versi terminal (tetap jalan seperti biasa)
```
Gambar dimuat dari folder `assets/`. Jalankan dari root repo.

## Desain
- **Strategy pattern**: `SwingRenderer` dan `SwingInput` mengimplementasikan interface `Renderer` dan `InputSource` yang sudah ada. `GameEngine` tidak diubah untuk GUI; `Main` hanya memilih implementasi berdasarkan argumen `gui`.
- **Thread**
  - Game loop (GameEngine) tetap jalan di thread-nya sendiri.
  - Thread `gui-snapshot` menyalin dunia ke `WorldSnapshot` (immutable) sekitar 60x/detik di dalam `synchronized (world)`.
  - EDT menggambar dari snapshot terbaru dan tidak pernah memegang kunci GameEngine, jadi tidak ada deadlock.
- **State pattern**: `Screen` → `TitleScreen`, `HowToScreen`, `PlayScreen`.

## Isi package `ui.gui`
| Class | Tugas |
|---|---|
| `GameCanvas` | kanvas utama, timer 60 FPS, pindah antar `Screen` |
| `Screen` | interface satu layar (State pattern) |
| `TitleScreen` | layar judul + menu |
| `HowToScreen` | cara bermain dengan ikon asli game |
| `PlayScreen` | layar permainan 2.5D, HUD, animasi, efek |
| `WorldSnapshot` | salinan immutable keadaan dunia |
| `Art` | muat & cache gambar dari `assets/`, helper menggambar |
| `Fx` | partikel & teks melayang (efek visual) |
| `Sound` | efek suara & musik, disintesis oleh kode (tanpa file audio) |
| `Theme` | palet warna terpusat |
| `MenuList` | daftar tombol menu yang bisa dipakai dengan keyboard |

## Kontrol
WASD/panah jalan (jalan ke bom = tendang, lihat `B02_BombKick.md`) · B/Spasi pasang bom · 1/2/3 pilih bom · Q ledakkan Remote · Esc/P pause · R ulang · X ke menu · M suara · F11 layar penuh
