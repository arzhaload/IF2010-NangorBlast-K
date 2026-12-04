# Hades – Area Pertarungan 9×9

**Perubahan:** Hades hanya **memulai serangan baru** bila Player berada di kotak 9×9 berpusat di Hades
(radius 4 tile, jarak Chebyshev ≤ 4). Di luar area itu Hades tetap di status "MENGINTAI".
Serangan yang sudah berjalan (Warning/Attacking) tetap selesai seperti biasa. Begitu Player masuk area
dan cooldown sudah habis, Hades langsung masuk Warning 1 detik.

**Dasar di spek (F05.3.1):**
- Poin 2: pemilihan serangan dilakukan *"sesuai kondisi dan jangkauannya"*.
- Aturan Umum Boss poin 6 menyebut *"batas area pertarungan"* Boss.

Semua aturan lain tetap: Warning 1 detik, cooldown 5 detik, rentan 4 detik setelah Heavy Punch / Spin Attack,
pola tidak berulang dua kali berturut-turut, 8 health, fase 2 di 4 health, area tiap serangan sesuai tabel Hades.

**Kode:**
- `enemy/Boss.java`: konstanta `ARENA_RADIUS = 4`, method `isInArena(Player)`, dicek di `update()` sebelum `startWarning()`.
- `ui/GamePanel.java`: `drawBossArena()` menggambar garis putus-putus area (lebih merah saat Player di dalam).
- `ui/MenuPanel.java`: teks cara bermain menyebut area 9×9.
- `test/SpecTest.java`: uji "tidak menyerang di luar area" dan "langsung bersiap saat masuk area".
