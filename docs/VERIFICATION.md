# Catatan verifikasi CocoaVision

Versi aktif **0.6.0**, menambahkan antrean lintas blok dengan Q/T/D tetap diisi pengguna tanpa nilai otomatis. Lihat [BATCH-0.6.md](BATCH-0.6.md) dan [implementasi PRD 0.5](PRD-IMPLEMENTATION-0.5.md). Bagian berikut adalah arsip versi sebelumnya.

## Arsip 0.4.0

Tanggal: 24 Desember 2026. Cakupan tahap ini adalah acuan panen bawaan dan pencatatan sumbernya. Dataset, bobot ONNX, dan alur pengolahan semua video lahan tidak diubah. Uji HP dan lapangan tetap ditunda.

Pengamatan baru menggunakan profil yang dikunci di `domain/HarvestDefaults.kt`. Formulir awal hanya meminta kebun, blok, serta jumlah baris. Pengaturan lanjutan tetap dapat mengubah parameter setelah pengamatan dibuat.

Profil memakai Q = 187,5 buah/jam, T = 8 jam/hari, dan D = 1 hari. Rujukan kapasitas harian 1.500 buah/orang/hari dapat diperiksa pada sumber yang ditautkan di bagian **Acuan bawaan sementara** dalam README. Q adalah konversi dengan asumsi delapan jam; T dan D adalah pengaturan awal aplikasi. Profil ini bukan rata-rata mayoritas pekerja dan bukan hasil pengukuran kebun pengguna.

Nama sumber, URL, halaman, kapasitas harian, serta asumsi jam konversi disimpan bersama parameter setiap pengamatan. Hasil dan CSV menampilkan dasar tersebut. Catatan lama tidak diubah atau diberi atribusi sumber baru. Q yang berbeda dari konversi yang disimpan tidak dapat digunakan dengan atribusi lama.

Pemeriksaan tahap ini mencakup batas pembulatan pada kapasitas bawaan, perubahan jam/target tanpa mengganti Q, penolakan atribusi sumber yang tidak sesuai, pembacaan ulang metadata sumber, ekspor CSV, serta pembacaan parameter lama tanpa kolom acuan. Nilai hitungan dalam unit test merupakan fixture, bukan hasil video penelitian.

| Pemeriksaan | Hasil | Bukti |
| --- | --- | --- |
| Pengujian domain, sumber acuan, dan alur seluruh lahan | Lulus, 72 pengujian | [unit-tests-v4.txt](verification/unit-tests-v4.txt), `python3 scripts/verify-domain.py` |
| Kompilasi sumber Android dan Compose | Lulus melalui compiler langsung | [kotlin-compile-v4.txt](verification/kotlin-compile-v4.txt), Kotlin 2.2.20, JVM target 17, Android Platform 36 |
| Pengemasan APK debug 0.4.0 | Lulus | [apk-package-v4.txt](verification/apk-package-v4.txt), `dist/CocoaVision-0.4.0-debug.apk`, 137.354.265 byte |
| Struktur paket dan perubahan formulir | Lulus | [apk-structure-v4.json](verification/apk-structure-v4.json), 29.694 kelas DEX unik, profil bawaan dan atribusi tersedia, formulir wajib parameter lama dihapus |
| Model, tanda tangan, dan penyelarasan APK | Lulus | [apk-check-v4.txt](verification/apk-check-v4.txt), model identik dengan sumber, tanda tangan v2/v3 valid, pemeriksaan zipalign selesai dengan exit code 0 |
| Uji perangkat dan validasi produktivitas kebun | Ditunda | Tidak ada klaim rata-rata pekerja lokal atau hasil pengukuran lapangan |

APK disusun melalui compiler dan perangkat Android SDK secara langsung dengan direktori keluaran bersih. Ini bukan keberhasilan `assembleDebug`. Paket memuat ONNX Runtime untuk arm64-v8a, armeabi-v7a, x86, dan x86_64; belum ada klaim kelancaran pada setiap model HP.

---

# Verifikasi CocoaVision 0.3.0

Tanggal: 24 Desember 2026. Pengujian pada HP dan lapangan ditunda sesuai arahan pengguna. Pemeriksaan di bawah terbatas pada logika, kompilasi, dan pengemasan.

## Alur penghitungan seluruh lahan

- Memilih atau merekam video hanya menyimpan data; tidak memulai deteksi atau counting.
- Penghitungan hanya tersedia setelah jumlah baris sesuai rencana dan video kanan/kiri setiap baris lengkap. Lahan dengan tiga baris memerlukan enam video.
- Tombol penghitungan di tingkat baris dihapus. Semua video diproses berurutan dari halaman penghitungan seluruh lahan.
- Koordinat dan penanda waktu menjadi pelengkap rincian per pohon. Jika belum tersedia, buah tetap masuk total video, baris, dan lahan sebagai belum terkait pohon.
- Hanya buah matang dipakai dalam `ceil(total matang / (Q × T × D))`, dengan satu pembulatan di tingkat lahan.
- Hasil sesi disimpan setelah seluruh video berhasil; kegagalan atau pembatalan tidak menyimpan hasil sesi yang belum lengkap.
- Kemajuan menampilkan urutan video terhadap seluruh video lahan. Halaman hasil dibuka otomatis setelah sesi berhasil disimpan.
- Perekaman memiliki pilihan GPS. Jika tidak dipilih, aplikasi tidak memulai pembacaan lokasi atau mensyaratkan posisi GPS.
- Tidak ada penguncian merek HP. Kamera memakai pilihan kualitas dan kemampuan perangkat melalui CameraX; 1080p dan 30 FPS tetap menjadi acuan penelitian, sementara nilai aktual mengikuti perangkat.

Rujukan pengaturan kamera: [CameraX VideoCapture](https://developer.android.com/media/camera/camerax/video-capture). Tidak ada klaim seluruh model HP sudah kompatibel sebelum pengujian perangkat dilakukan.

| Pemeriksaan | Hasil | Bukti |
| --- | --- | --- |
| Pengujian domain dan alur penghitungan | Lulus, 67 pengujian | [unit-tests-v3.txt](verification/unit-tests-v3.txt), `python3 scripts/verify-domain.py` |
| Kompilasi seluruh sumber Kotlin dan Compose | Lulus melalui compiler langsung | [kotlin-compile-v3.txt](verification/kotlin-compile-v3.txt), Kotlin 2.2.20, JVM target 17, Android Platform 36 |
| Pengemasan APK debug 0.3.0 | Lulus | [apk-package-v3.txt](verification/apk-package-v3.txt), `dist/CocoaVision-0.3.0-debug.apk`, 137.354.265 byte |
| Struktur APK dan kelengkapan model | Lulus | [apk-structure-v3.json](verification/apk-structure-v3.json), model identik dengan sumber, 29.692 kelas DEX unik, aksi penghitungan seluruh lahan tersedia dan aksi lama per baris dihapus |
| Tanda tangan dan penyelarasan APK | Lulus | [apk-check-v3.txt](verification/apk-check-v3.txt), skema v2/v3 valid, `zipalign -c -P 16 4` selesai dengan exit code 0 |
| Uji HP, video kebun, dan akurasi | Ditunda | Belum dijalankan pada tahap ini |

Pengujian baru mencakup penolakan penghitungan ketika baru dua dari tiga baris tersedia, penolakan ketika video keenam belum ada, kesiapan enam video tanpa koordinat, urutan pengolahan seluruh video, pengecualian mentah/busuk dari rumus tenaga kerja, pembulatan dari total lahan, kegagalan video di baris terakhir, pembatalan, dan metadata video yang tidak valid. Angka dalam pengujian adalah fixture, bukan hasil penelitian.

Model `best.onnx` dan dataset tidak diubah. Hasil pemeriksaan model sebelumnya tercatat pada bagian 0.2.0. Tidak dilakukan pelatihan ulang atau pengukuran kinerja HP pada tahap ini. Format penyimpanan pengamatan tetap dapat membaca catatan sebelumnya.

APK disusun melalui compiler dan perangkat Android SDK secara langsung karena pembatasan Gradle yang dicatat di bagian 0.2.0. Direktori hasil kelas, resource Java, dan DEX dibersihkan sebelum penyusunan akhir untuk menghindari kelas lama tertinggal. Ini bukan keberhasilan `assembleDebug`, dan belum membuktikan kelancaran aplikasi pada HP.

## Skenario perangkat untuk tahap uji berikutnya

1. Buat lahan tiga baris; pastikan pada dua baris atau lima video tombol penghitungan belum aktif.
2. Lengkapi video keenam tanpa koordinat/GPS; pastikan mengunggah tetap tidak menjalankan counting.
3. Mulai penghitungan seluruh lahan; periksa urutan video 1/6 sampai 6/6 dan halaman hasil otomatis.
4. Bandingkan jumlah matang setiap sisi, setiap baris, total lahan, dan TK dari total tersebut.
5. Batalkan sesi atau cabut akses salah satu video; pastikan tidak ada hasil sesi yang belum lengkap menggantikan catatan.
6. Rekam tanpa GPS, lalu rekam dengan pilihan GPS; periksa izin, resolusi aktual, dan perilaku pada beberapa HP Android.

---

# Verifikasi CocoaVision 0.2.0

Tanggal: 24 Desember 2026. Bagian tahap awal di bawah dipertahankan sebagai catatan versi 0.1.0.

## Pemeriksaan pengembangan koordinat dan deteksi

| Pemeriksaan | Hasil | Bukti |
| --- | --- | --- |
| Pengujian domain dan alur penghitungan | Lulus, 60 pengujian | [unit-tests-v2.txt](verification/unit-tests-v2.txt), `python3 scripts/verify-domain.py` |
| Kompilasi seluruh sumber Android dan Compose | Lulus melalui compiler langsung | [kotlin-compile-v2.txt](verification/kotlin-compile-v2.txt), Kotlin 2.2.20, target JVM 17, Android Platform 36 |
| Model ONNX asli pada CPU komputer | Lulus | [model-inference-v2.txt](verification/model-inference-v2.txt), ONNX Runtime JVM 1.24.3 |
| Pengemasan APK debug 0.2.0 | Lulus | [apk-package-v2.txt](verification/apk-package-v2.txt), `dist/CocoaVision-0.2.0-debug.apk`, 137.338.367 byte |
| Struktur APK, model, dan library native | Lulus | [apk-structure-v2.json](verification/apk-structure-v2.json), model identik dengan sumber, 29.805 kelas DEX unik, runtime untuk empat ABI tersedia |
| Tanda tangan dan penyelarasan APK | Lulus | [apk-check-v2.txt](verification/apk-check-v2.txt), skema v2/v3 valid dan `zipalign -c -P 16 4` selesai dengan exit code 0 |
| Gradle standar | Terhalang lingkungan sebelum build proyek | [gradle-v2.txt](verification/gradle-v2.txt), pembuatan soket lokal untuk FileLockContentionHandler tidak diizinkan |
| Peluncuran dan interaksi Android pada HP/emulator | Belum diuji | ADB tidak dapat membuka listener lokal dalam lingkungan ini |

Model yang diperiksa adalah `app/src/main/assets/models/best.onnx`, 12.239.947 byte. Metadata kelas sesuai `0=matang`, `1=mentah`, `2=busuk`; input float32 `[1,3,640,640]`; output float32 `[1,7,8400]`. Inferensi pada gambar polos menghasilkan 58.800 nilai hingga dan dapat dibaca decoder aplikasi. Angka ini memeriksa bentuk tensor dan keberhasilan eksekusi, bukan akurasi deteksi kakao. Tidak ada klaim mAP, precision, recall, FPS HP, atau pelatihan ulang.

APK lokal disusun memakai compiler Kotlin, AAPT2, D8, zipalign, serta apksigner dari dependensi dan SDK yang tersedia. Ini bukan keberhasilan Gradle Sync atau `assembleDebug`. Pemeriksaan paket memastikan model tidak dikompresi, otoritas FileProvider sudah menjadi `id.ac.cocoavision.videos`, entry point tersedia, tidak ada kelas DEX ganda, dan CRC ZIP valid. Ukuran APK mencakup ONNX Runtime untuk arm64-v8a, armeabi-v7a, x86, serta x86_64. Keberhasilan pengemasan belum membuktikan peluncuran pada perangkat.

Script pemeriksaan model dapat dijalankan setelah pengujian domain:

```sh
python3 scripts/verify-domain.py
python3 scripts/verify-model.py --runtime-jar /lokasi/onnxruntime-1.24.3.jar
```

JAR kedua merupakan ONNX Runtime JVM untuk komputer, terpisah dari AAR Android yang dibundel aplikasi. Script tidak mengunduh berkas. Compiler dan dependensi pengujian perlu sudah tersedia dalam cache Gradle.

## Perilaku yang diuji

- Pengaitan pohon membandingkan ketidakpastian seluruh kandidat, termasuk pohon ketiga dengan ketelitian survei lebih buruk daripada kandidat kedua.
- Jarak kamera ditambah ketelitian GPS dan pohon harus tetap di dalam batas 12 meter, termasuk jika hanya ada satu pohon.
- Ketelitian yang tidak diketahui, waktu posisi terlalu jauh, posisi ambigu, dan jarak berlebih tidak menghasilkan pengaitan otomatis.
- Posisi terdekat waktunya dipilih tanpa interpolasi; pada selisih waktu yang sama dipilih posisi sebelumnya. Selisih waktu tetap diperiksa ketika hasil posisi disimpan dalam cache.
- Pratinjau setiap satu detik mencakup bagian video di antara titik GPS, sehingga celah jejak tidak hilang dari pemeriksaan.
- CSV koordinat dapat diekspor lalu diimpor kembali dengan nomor pohon dan ketelitian kosong tetap terjaga.
- Berganti GPS/manual mempertahankan URI video, koordinat, jejak GPS, dan penanda, serta menghapus hasil kedua sisi untuk diproses ulang. Memilih mode yang sama mempertahankan hasil.
- Decoder membalikkan letterbox untuk video lanskap dan potret, termasuk pembulatan dimensi ganjil, pemotongan kotak di tepi, serta penolakan kotak di area padding dan skor tidak valid.
- Track yang hilang atau tidak menerima frame lebih lama dari buffer tidak dapat diaktifkan kembali memakai ID lama.
- Alur tensor keluaran sintetis → decoder → tracker → pengaitan GPS → penghitung mempertahankan satu hitungan per ID dan identitas `total = per pohon + belum terkait`.
- Diagnostik GPS tersimpan bersama analisis, masuk CSV, dan data analisis lama tanpa kolom baru masih dapat dibaca.

Seluruh nilai buah dan koordinat dalam unit test adalah fixture. Gambar polos pada pemeriksaan model tidak mewakili buah kakao. Tidak ada video lapangan atau sensus berlabel yang dipakai untuk mengukur akurasi.

## Pemeriksaan perangkat yang masih diperlukan

1. Instal dan jalankan APK pada OPPO A60; buka **Uji model di HP ini** sampai inferensi selesai.
2. Izinkan/tolak lokasi presisi dan kamera, kembali dari pengaturan izin, serta periksa GPS berhenti saat aplikasi masuk latar belakang.
3. Simpan koordinat dari HP, impor CSV yang memperbarui pohon aktif, pindah identitas pohon, dan ekspor/impor ulang.
4. Rekam video kanan/kiri beserta GPS, periksa sinkronisasi awal video dengan timestamp posisi, dan uji penghentian saat aplikasi masuk latar belakang.
5. Geser pratinjau GPS, termasuk bagian jejak yang renggang dan pohon berjarak sekitar empat meter dengan ketelitian GPS buruk.
6. Ganti ke penanda manual, lengkapi kedua sisi, proses ulang, dan pastikan hasil mode sebelumnya tidak dipakai.
7. Proses video lanskap/potret, batalkan pengolahan, buka ulang Riwayat, dan ekspor hasil beserta diagnostik GPS.
8. Bandingkan deteksi, ID tracker, kepemilikan pohon, dan total buah dengan anotasi serta sensus manual. Ukur waktu, memori, dan suhu perangkat pada video kebun yang mewakili penggunaan sebenarnya.

---

# Verifikasi tahap aplikasi awal

Tanggal: 23 Desember 2026.

## Pemeriksaan yang telah dijalankan

| Pemeriksaan | Hasil | Bukti |
| --- | --- | --- |
| Seluruh sumber Kotlin, termasuk Compose dan plugin serialization | Lulus | Kotlin compiler 2.2.20, JVM target 17, Android Platform 36, exit code 0 |
| Pengujian domain dan ekspor | Lulus | JUnit 4.13.2, `OK (16 tests)` |
| XML manifest dan resource aplikasi | Lulus | Seluruh XML berhasil dibaca parser; resource berhasil dikompilasi dan dihubungkan AAPT2 |
| Dependensi runtime pada verifikasi lokal | Lulus | Pemeriksaan nama kelas tidak menemukan kelas ganda pada classpath terpilih |
| Kontras warna teks utama | Lulus | Rasio teks/latar 13,39:1; teks sekunder/latar 6,07:1; putih/hijau 8,70:1; hijau/latar hijau muda 7,27:1; teks catatan/latar cokelat muda 9,05:1 |
| Pengemasan APK debug | Lulus | `dist/CocoaVision-0.1.0-debug.apk`, 15.458.347 byte |
| Tanda tangan APK | Lulus | `apksigner verify --verbose`, skema v2 dan v3 valid |
| Penyelarasan berkas APK | Lulus | `zipalign -c -P 16 4`, exit code 0 |
| Identitas aplikasi | Lulus | `aapt dump badging`: `id.ac.cocoavision`, versi 0.1.0, min SDK 26, target SDK 35, MainActivity terdaftar |
| Isi paket | Lulus | CRC ZIP valid, tidak ada kelas DEX ganda, kelas pembuka aplikasi dan initializer tersedia, dispatcher Android tersedia |

Pengujian logika mencakup pembulatan TK dari total blok, angka desimal, parameter tidak valid, hitungan negatif, batas waktu video, rentang bertumpuk, penandaan kiri dalam urutan terbalik, kelengkapan pohon, hasil yang belum ada, penjumlahan dua sisi, kelengkapan blok, desimal Indonesia, ekspor CSV, serta pembacaan ulang data terserialisasi.

Angka dalam pengujian merupakan fixture pengujian, bukan hasil penelitian. Tidak ada hasil deteksi buatan yang ditampilkan dalam aplikasi.

## Cara verifikasi build di lingkungan ini

Gradle standar dicoba dalam mode offline menggunakan Gradle 8.14. Proses berhenti sebelum evaluasi proyek karena lingkungan melarang pembuatan soket lokal (`Could not determine a usable wildcard IP`, `Socket creation failed`). Batasan ini tidak diubah.

Sebagai alternatif lokal, sumber dikompilasi langsung menggunakan Kotlin compiler, plugin Compose dan serialization, Android SDK, serta dependensi yang telah tersedia di cache. Resource diproses dengan AAPT2, kode DEX menggunakan D8 8.11.18 dari Android Gradle Plugin 8.11.1, lalu APK diselaraskan dan ditandatangani dengan kunci debug lokal. Jalur alternatif ini tidak merupakan keberhasilan Gradle Sync atau `assembleDebug`.

D8 melaporkan penghapusan informasi variabel lokal untuk dua metode dari dependensi coroutines. Proses tetap selesai dengan exit code 0. Pengujian pada perangkat belum dilakukan, sehingga kompatibilitas runtime belum dinyatakan lulus.

Log kompilasi, pengujian, pengemasan, dan struktur APK berada di [verification/](verification/).

Proyek tetap menyediakan konfigurasi Gradle dan wrapper standar untuk dibuka di Android Studio. Perintah normal yang perlu digunakan di lingkungan pengembangan Android:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

## Pemeriksaan interaksi melalui kode

Belum ada emulator atau sesi HP yang digunakan untuk menjalankan aplikasi. Daftar berikut diperiksa melalui alur kode, bukan melalui klik pada perangkat:

| Kontrol | Perilaku yang diimplementasikan |
| --- | --- |
| Navigasi Beranda, Riwayat, Panduan, Tentang | Membuka tujuan Compose yang tersedia |
| Mulai pengamatan | Membuka formulir kosong |
| Simpan formulir | Memeriksa isian, lalu menyimpan pengamatan sebelum membuka halaman blok |
| Tambahkan baris | Memeriksa nama duplikat dan jumlah pohon |
| Ubah parameter panen | Memvalidasi Q, T, dan D sebelum menyimpan |
| Pilih video | Membuka pemilih dokumen Android dan membaca metadata pada thread IO |
| Ganti video | Menampilkan konfirmasi; penanda dihapus hanya setelah berkas pengganti berhasil dibaca dan disimpan |
| Putar, jeda, penggeser waktu | Terhubung dengan VideoView; pemutar dijeda saat aplikasi masuk latar belakang |
| Pilih pohon, sebelumnya, berikutnya | Mengganti identitas pohon yang sedang ditandai |
| Tandai awal/akhir | Mengisi waktu dari posisi pemutar |
| Simpan penanda | Menolak waktu tidak valid atau bertumpuk sebelum penyimpanan |
| Hapus penanda, baris, pengamatan | Meminta konfirmasi dan memperbarui penyimpanan lokal |
| Periksa kesiapan | Memeriksa baris, video, penanda, dan akses berkas; menyatakan model belum tersedia |
| Hasil pengamatan | Menampilkan rincian persiapan data; tidak mengganti hasil yang belum ada dengan nol |
| Simpan catatan | Menyimpan pengamatan dan memperbarui waktu perubahan |
| Ekspor CSV | Membuka pemilih lokasi, menulis pada thread IO, dan menampilkan hasil atau kesalahan |
| Pencarian riwayat | Menyaring nama kebun dan blok |

## Pengujian perangkat yang masih diperlukan

- Instalasi dan peluncuran pada OPPO A60.
- Tampilan pada ukuran layar dan pembesaran teks HP yang digunakan.
- Formulir saat keyboard tampil, rotasi layar, dan kembali setelah proses aplikasi ditutup.
- Pemilihan, pemutaran, dan penggeseran video 1080p dari penyimpanan HP.
- Penanda pohon kanan/kiri, pergantian berkas, izin video yang dicabut, serta pemuatan ulang riwayat.
- Ekspor CSV melalui penyedia dokumen Android.

Belum ada klaim kelancaran pada HP, akurasi deteksi, waktu inferensi, atau FPS pengolahan.

