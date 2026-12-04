# B01 – GUI (Java Swing)

GUI dibuat oleh Maura, dan digabung dengan Bomb Kick (B02) serta Map Maker (B03).

## Menjalankan
```
make build
java -cp "bin:lib/*" Main          # GUI (bawaan)
java -cp "bin:lib/*" Main --cli    # versi terminal
```
Gambar dimuat dari folder `assets/`. Jalankan dari root repo.

## Arsitektur
- **Layar (Screen)**: `GameFrame` memakai `CardLayout` berisi `MenuPanel`, `GamePanel`, dan `MapMakerPanel`.
  Ketiganya mengimplementasikan interface `Screen`, jadi `GameFrame` meneruskan keyboard ke layar aktif tanpa tahu jenisnya (polymorphism).
- **Kanvas logis**: semua layar turunan `CanvasPanel` (1280×920) yang diskalakan otomatis ke ukuran jendela.
- **Concurrency**:
  - `GameSession` menjalankan `GameEngine.start()` di thread `game-loop` sendiri.
  - Thread Swing (EDT) membaca state engine di dalam `synchronized(engine)` lalu menggambar sekitar 66 FPS.
  - Input dikirim lewat `GameInput` (antrean thread-safe) yang diambil game loop dengan `poll()`.
  - Map Maker menjalankan baca/tulis file di thread `mapmaker-io`, hasilnya dikembalikan ke EDT dengan `SwingUtilities.invokeLater`.
- **Aset**: `Sprites` memuat dan meng-cache gambar (preload paralel), `Art` berisi fungsi gambar bersama, `Sound` membangkitkan efek suara lewat kode.

## Isi package `ui` (bagian GUI)
| Class | Tugas |
|---|---|
| `GameFrame` | jendela utama, navigasi layar, keyboard global (F11 layar penuh, M suara) |
| `Screen` | interface layar yang menerima input |
| `CanvasPanel` | kanvas logis berskala tetap |
| `MenuPanel` | menu utama (START GAME, MAP MAKER, HOW TO PLAY, EXIT) dan cara bermain |
| `GamePanel` | papan 14×10, HUD, efek, overlay siap/pause/menang/kalah |
| `GameSession` | satu putaran permainan: engine + thread game loop |
| `GameInput` | `InputSource` thread-safe untuk GUI |
| `MapMakerPanel` | tampilan Map Maker (B03) |
| `Sprites`, `Art`, `Sound`, `ButtonList`, `Embers` | pendukung: gambar, gaya, suara, tombol, partikel |

## Performa
- Gambar sprite disimpan per ukuran layar dan ditempel 1:1 (tanpa diskalakan ulang tiap frame).
- Latar gunung, bingkai papan, lantai, dan Indestructible Block digambar sekali ke gambar cache.
- Teks bergaris tepi (judul, HUD) di-cache sebagai gambar.
- Di layar besar / HiDPI, kanvas digambar pada skala ≤ 1.3 lalu diperbesar k kali (bilangan bulat) dengan nearest-neighbor.
  Atur dengan `-Dnb.maxScale=…`, misalnya `java -Dnb.maxScale=1.0 -cp "bin:lib/*" Main` (paling ringan)
  atau `-Dnb.maxScale=2.0` (lebih tajam, lebih berat).
- Hasil ukur (render software, tanpa GPU): 1280×950 sekitar 55–64 FPS (sebelumnya 12 FPS), 1920×1080 sekitar 34 FPS (sebelumnya 8 FPS).
