# Antrean lintas blok dengan parameter isian — 0.6.0

Pengumpulan rekaman boleh selesai di seluruh blok sebelum pengolahan. Q/T/D tetap diisi pengguna sebagaimana alur PRD, tanpa hardcode atau nilai otomatis. Tidak ada perubahan dataset atau bobot model.

## Perilaku

- Pengamatan baru meminta Q buah/orang/jam, T jam/hari, dan D hari. Kolom awal kosong. Validasi menolak kosong, tidak finite, Q/T tidak positif, T di atas 24, dan D bukan bilangan bulat positif. Parameter dan catatan isian disimpan dalam sesi/CSV.
- Sesi lama, termasuk yang belum final, mempertahankan parameter sebelumnya. Halaman rencana menawarkan melanjutkan sesi tersimpan dan menampilkan nilainya, atau membuat sesi baru dengan parameter isian baru.
- Simpan kanan → rekam kiri → simpan pasangan → lanjut baris/blok lain. Menyimpan tidak menjalankan model. Perekaman tetap memakai satu pasangan video terpisah per baris.
- Beranda menyediakan Antrean Pengolahan Semua Blok. Pengguna dapat memilih pengamatan, dengan nama kebun, blok dan tanggal agar beberapa sesi blok yang sama tidak tertukar.
- Antrean hanya memuat pasangan lengkap yang hasil barisnya belum lengkap, pada sesi peta aktif/nonfinal/nonarsip yang dipilih. Baris belum lengkap dan hasil yang sudah tersedia dilewati. Hasil tersedia tetapi belum ditinjau tetap bisa dibuka untuk pemeriksaan.
- Pemrosesan berurutan, dengan model/session ONNX digunakan bersama selama satu antrean. Tracker/counter tetap direset setiap video. Kelas, threshold, preprocessing dan frame stride tidak diubah. Warm-up metrik tetap 10 frame per video; waktu analisis per video mengecualikan pemuatan model bersama.
- Setiap sisi yang berhasil diproses disimpan sebelum sisi berikutnya. Sisi yang belum selesai diulang dari awal ketika antrean dijalankan lagi; sisi yang berhasil dilewati. Hasil tidak ditambahkan ke hasil lama. Tombol proses ulang manual per baris tetap dapat mengulang kedua sisi secara eksplisit.
- Error sebuah video menandai baris gagal, lalu antrean melanjutkan baris lain. Jika penulisan status/hasil sendiri gagal, pekerjaan berhenti dan menampilkan error. Nol hanya berasal dari pengolahan yang berhasil.
- Hentikan Antrean atau berpindah ke latar membatalkan pekerjaan. Rekaman dan sisi selesai tetap tersimpan. Pilihan antrean dan ringkasan run bersifat sementara di ViewModel; daftar dapat dibentuk ulang dari hasil tersimpan setelah restart, tanpa melanjutkan tepat di frame terakhir.
- Progres kini menunjukkan fase nyata: memuat model, menyiapkan decoder, membaca frame pertama, deteksi pertama, memproses frame, menyimpan hasil. Frame pertama dilaporkan langsung. Timer hanya waktu berjalan; tidak mengarang estimasi selesai.
- Hasil/tinjauan/finalisasi tetap per blok. Menjalankan antrean tidak otomatis menyetujui hasil baris atau menggabungkan tenaga kerja lintas blok.

## Pemeriksaan

`ProcessingQueueTest` menguji pemilihan sesi, urutan lintas blok, pengecualian final/arsip/legacy, pasangan belum lengkap, hasil menunggu tinjauan, penyimpanan kanan sebelum kiri, retry hanya sisi belum selesai, idempotensi, kelanjutan setelah error, propagasi cancellation, penolakan hasil tanpa frame, pelestarian parameter lama, serta parameter berbeda yang menghasilkan perhitungan berbeda pada tiap sesi. Validasi parameter juga diuji pada tes domain yang sudah ada.

Log versi 6 berada di `docs/verification/`: `unit-tests-v6.txt`, `kotlin-compile-v6.txt`, `apk-package-v6.txt`, `apk-check-v6.txt`, `apk-structure-v6.json`, dan `checksums-v6.txt`. Build APK memakai compiler/SDK langsung seperti versi 0.5, bukan klaim keberhasilan Gradle assembleDebug dalam lingkungan ini.

Belum ada uji langsung APK ini di OPPO A60 atau emulator. Perlu diperiksa: rekam dua blok dan pilih antrean, kegagalan satu video, batalkan saat memuat model/deteksi, buka ulang aplikasi, verifikasi sisi selesai tidak diolah ulang, tinjau/finalisasi per blok, serta waktu dan penggunaan memori nyata. Penggunaan ulang model belum membuktikan kecepatan tertentu. Bukti akurasi/sensus dan kesetaraan laptop tetap memerlukan data lapangan.
