# CocoaVision — Android 0.6.0

Aplikasi native **Kotlin + Jetpack Compose**, dirancang ulang mengikuti [PRD_CocoaVision.md](PRD_CocoaVision.md) dan referensi [Stitch](stitch_cocoavision_android_app). Tema hijau hutan, kartu putih, navigasi Beranda–Kebun–Riwayat–Panduan, serta logo dan foto memakai aset yang disediakan.

## Alur aplikasi

1. **Kebun → Tambah Kebun**: isi nama, pilih CSV SW Maps, cocokkan kolom, tinjau validasi, lalu simpan. Blok, baris, dan pohon dihitung dari data sebenarnya.
2. Buka detail kebun untuk memeriksa peta titik offline dan daftar identitas. Pembaruan CSV membuat versi peta baru; sesi lama tetap memakai snapshot awal.
3. **Mulai Pemindaian**: pilih kebun/blok, isi **Q (buah/orang/jam), T (jam/hari), D (hari)**, lalu konfirmasi cakupan/arah lintasan. Kolom dimulai kosong tanpa nilai otomatis. Q/T harus positif, T maksimal 24, D bilangan bulat positif. Parameter disimpan per sesi dan riwayat lama tetap utuh.
4. Pilih baris. Rekam kanan dari awal ke akhir, tinjau, simpan; kemudian kiri dari akhir ke awal. Pemilihan video dari perangkat juga tersedia. Penggantian rekaman membatalkan hasil sisi terkait dan tinjauan baris.
5. Setelah kanan–kiri disimpan, lanjutkan merekam baris/blok berikutnya. Tidak ada deteksi otomatis saat menyimpan. Setelah seluruh perekaman selesai, buka **Antrean Pengolahan Semua Blok** dari Beranda, pilih pengamatan, lalu **Proses Semua Rekaman Lengkap**. Pasangan lengkap diproses satu per satu, hasil selesai dilewati, pasangan belum lengkap tetap menunggu. Semua frame diproses stride 1; tracker direset per video. Tinjau hasil tiga kelas, lalu **Simpan Hasil Baris**.
6. Setelah semua baris ditinjau, **Selesaikan Blok → Simpan Hasil Blok**. Laporan final dikunci, tersedia di Riwayat dan bisa diekspor sebagai CSV.

GPS bersifat opsional dan hanya mendokumentasikan posisi perekam. Sistem utama **tidak menghasilkan jumlah buah per pohon dari GPS**. ID pohon digunakan untuk dokumentasi dan cakupan peta; hitungan buah utama per baris dan blok. Data contoh pada gambar desain tidak dimasukkan ke penyimpanan pengguna.

## CSV pemetaan

```csv
block_id,row_id,tree_id,latitude,longitude,accuracy_m,tree_order,recorded_at,notes
```

Lima kolom pertama wajib; sisanya opsional. Nama kolom dapat dipetakan dari ekspor berbahasa Indonesia. Mendukung UTF-8/BOM, pemisah koma/titik koma, nilai berpetik, dan baris baru di dalam petikan. Koordinat WGS84 dalam derajat desimal; ketelitian yang tidak diketahui dikosongkan. Jangan menggunakan koordinat UTM pada kolom latitude/longitude.

ID disimpan sebagai teks, termasuk nol di depan. Kombinasi blok–baris–pohon harus unik dalam satu kebun. ID pohon yang sama di baris berbeda diperbolehkan. Koordinat identik atau berdekatan menghasilkan peringatan dan tidak digabung otomatis. Kesalahan menggagalkan penyimpanan seluruh impor. CSV asli, checksum, waktu impor, dan setiap versi peta diarsipkan.

## Model dan penghitungan

Model asli `best.onnx` tetap utuh; salinan bundel berada di `app/src/main/assets/models/`. Manifest mencatat checksum, pemetaan kelas, preprocessing, parameter tracker, dan runtime. Sesi menyimpan salinan manifest agar konfigurasi dapat ditelusuri.

- YOLOv8 ONNX FP32, input RGB NCHW `[1,3,640,640]`, output `[1,7,8400]`; kelas 0 matang, 1 mentah, 2 busuk, diverifikasi saat model dimuat.
- Letterbox 640 dengan padding 114, normalisasi 1/255, NMS per kelas IoU 0,45, skor minimum 0,10, maksimal 300 deteksi/frame.
- ByteTrack Kotlin eksperimental: Kalman + Hungarian, ambang tinggi 0,25, rendah 0,10, track baru 0,35, buffer hilang 1.000 ms. Implementasi laptop belum diverifikasi setara.
- Satu ID diterima dihitung sekali per video. Kelas akhir: jumlah observasi terbanyak → jumlah confidence tertinggi → class ID terkecil. Audit per ID menyimpan waktu awal/akhir serta bukti kelas.
- Decoder streaming MediaExtractor/MediaCodec membaca frame kronologis tanpa sampling waktu. Warna mengikuti standar/range format decoder, fallback BT.601 limited jika metadata hilang. Rotasi mengikuti metadata. Decoder yang tidak menyediakan YUV menghasilkan error yang dapat dicoba ulang, bukan hasil nol.

```text
Total kelas per baris = kanan + kiri
Total kelas blok = seluruh baris dalam snapshot sesi
TK = ceil(total matang blok / (Q × T × D))
```

TK memakai Q/T/D yang tersimpan pada masing-masing sesi blok; antrean tidak menggabungkan blok menjadi satu laporan atau menerapkan satu parameter ke semua blok.

Tidak ada pencocokan buah antar sisi. Buah yang terlihat dari dua sisi dapat dihitung dua kali, buah tertutup bisa terlewat, dan kehilangan tracking bisa menghasilkan ID baru. **Belum ada klaim akurasi atau validasi sensus.**

Model dimuat sekali per antrean, sementara tracker/counter dibuat baru untuk setiap video. Progres menjelaskan pemuatan model, pembacaan frame pertama, deteksi pertama, dan penyimpanan. Waktu inferensi mengukur `session.run`, mengabaikan 10 frame pertama per video. FPS pipeline memakai frame setelah pemanasan beserta waktu decode–preprocessing–inferensi–tracking untuk frame yang sama. Durasi analisis per video tidak memasukkan pemuatan model bersama; timer antrean menampilkan waktu berjalan, bukan estimasi selesai. Belum ada pengukuran percepatan pada HP.

## Build dan pasang

Gunakan JDK 17, SDK Platform 36, dan Android Studio. Minimum Android 8/API 26.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:installDebug
```

APK Gradle: `app/build/outputs/apk/debug/app-debug.apk`.
APK debug hasil pemeriksaan lokal: [dist/CocoaVision-0.6.0-debug.apk](dist/CocoaVision-0.6.0-debug.apk).

```sh
adb install -r dist/CocoaVision-0.6.0-debug.apk
adb shell am start -n id.ac.cocoavision/.MainActivity
```

ONNX Runtime Android 1.24.3 memakai AAR di akar proyek bila tersedia, atau dependensi Maven dengan versi sama. Build di lingkungan terbatas ini memakai compiler Kotlin dan Android SDK secara langsung karena Gradle membutuhkan socket yang dibatasi. Tidak ada klaim bahwa APK sudah dijalankan pada OPPO A60.

## Penyimpanan dan pemulihan

`observations.json` memakai AtomicFile dan mutex, skema 2, dengan pembacaan skema 1. Data kebun dan sesi disimpan dalam transaksi berkas yang sama. Ini melanjutkan penyimpanan proyek sebelumnya; rekomendasi Room pada PRD belum diadopsi. Riwayat lama tetap dapat dibuka sebagai arsip baca saja.

CSV asli berada di `files/gardens/…/maps/…/source.csv`; video diterima berada di penyimpanan internal `files/videos`, video eksternal disalin saat diterima; audit track di `files/track-audits`. Berkas asli tidak ditimpa saat rekam ulang. Checksum menolak isi video sama yang digunakan pada sisi/baris lain dalam sesi.

Setiap sisi yang berhasil diolah disimpan. Satu baris gagal tidak membatalkan baris lain di antrean; kegagalan menyimpan data dapat menghentikan antrean agar hasil tidak hilang diam-diam. Error/pembatalan tidak membuat hasil nol. Menjalankan antrean lagi melewati hasil yang sudah selesai dan mengulang sisi yang belum selesai dari awal dengan tracker baru. Proses ulang manual per baris tetap mengganti kedua hasil sisi. Pengolahan didukung saat aplikasi terbuka; layar dijaga menyala dan berpindah ke latar membatalkan pekerjaan. Antrean dibentuk ulang dari rekaman tersimpan setelah aplikasi dibuka kembali; tidak otomatis berjalan di latar atau melanjutkan frame terakhir.

Kamera dan lokasi diminta saat digunakan, tanpa audio, izin internet, atau izin seluruh penyimpanan. Mencopot aplikasi/menghapus data aplikasi menghapus data lokal. Ekspor CSV merupakan laporan, bukan cadangan video/arsip yang dapat diimpor kembali.

## Verifikasi

```sh
python3 scripts/verify-domain.py
python3 scripts/verify-model.py --runtime-jar /lokasi/onnxruntime-1.24.3.jar
```

Lihat [perubahan versi 0.6](docs/BATCH-0.6.md) dan [implementasi PRD 0.5](docs/PRD-IMPLEMENTATION-0.5.md) untuk cakupan, bukti pemeriksaan, dan uji perangkat yang masih diperlukan. Catatan sebelum perombakan tersedia di [arsip README 0.4](docs/README-0.4.0-arsip.md).
