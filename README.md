# CocoaVision

Aplikasi Android native untuk pengamatan buah kakao dan perencanaan tenaga kerja panen, menggunakan Kotlin, Jetpack Compose, CameraX, dan ONNX Runtime. Versi pengembangan saat ini: **0.4.0**. Aplikasi ditujukan untuk berbagai HP Android yang memenuhi kebutuhan aplikasi, tanpa mengunci merek atau model HP.

## Yang tersedia

- Pengamatan kebun dan blok dengan beberapa baris, identitas pohon, serta parameter produktivitas Q, jam efektif T, dan target hari D.
- Acuan panen bawaan untuk pengamatan baru, sehingga Q, T, dan D tidak perlu diketik pada formulir utama. Sumber dan asumsi disimpan bersama pengamatan, ditampilkan pada hasil, serta masuk CSV.
- Koordinat pohon dari GPS HP, isian manual, atau impor CSV; koordinat dapat diekspor kembali sebagai CSV.
- Video sisi kanan dan kiri dari penyimpanan HP atau rekaman CameraX, dengan pilihan pencatatan GPS. Perekaman biasa tidak memerlukan lokasi.
- Pengunggahan hanya menyimpan video. Penghitungan dimulai melalui tombol setelah seluruh baris dan kedua video setiap baris lengkap.
- Pratinjau pengaitan GPS per detik dan penggeser waktu untuk memeriksa kandidat pohon, jarak, selisih waktu posisi, serta alasan pengaitan belum jelas.
- Pilihan pengaitan berdasarkan GPS atau penanda waktu manual untuk setiap pohon di kedua sisi. Rincian per pohon bersifat opsional dan tidak menghalangi penghitungan total lahan. Data sumber tetap tersimpan saat berganti cara pengaitan; hasil hitungan kedua sisi dihapus agar diproses ulang.
- Inferensi `best.onnx` di HP untuk kelas **matang, mentah, busuk**, diikuti NMS per kelas dan tracker Kotlin eksperimental.
- Hitungan ID unik per video, perkiraan per pohon, buah yang belum terkait pohon, ringkasan blok, estimasi tenaga kerja, dan ekspor CSV.
- Diagnostik pengaitan GPS per frame, pengukuran waktu inferensi setelah pemanasan, dan pembatalan pengolahan. Hasil sesi baru disimpan setelah seluruh video lahan berhasil diolah; kegagalan atau pembatalan tidak mengganti catatan dengan hasil sesi yang belum lengkap.
- Penyimpanan lokal otomatis, Riwayat, Panduan, dan pemeriksaan akses video.

Model asli sudah berhasil menjalankan inferensi pada CPU komputer. Sumber Android dan logika domain sudah diperiksa. **Akurasi deteksi buah, ketepatan pengaitan pohon, dan kinerja pada HP belum divalidasi di lapangan.** Tidak ada pelatihan ulang model atau perubahan dataset dalam pengembangan ini. Rincian pemeriksaan berada di [docs/VERIFICATION.md](docs/VERIFICATION.md).

## Menjalankan

1. Buka folder ini di Android Studio.
2. Gunakan JDK 17 dan Android SDK Platform 36, lalu lakukan Gradle Sync.
3. Jalankan pada HP atau emulator Android API 26 ke atas.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

APK Gradle: `app/build/outputs/apk/debug/app-debug.apk`. APK debug lokal yang disusun untuk pemeriksaan: `dist/CocoaVision-0.4.0-debug.apk`. Build lokal tersebut menggunakan compiler dan perangkat SDK secara langsung karena pembatasan lingkungan Gradle; lihat batas verifikasinya dalam dokumentasi.

`local.properties` berisi lokasi Android SDK komputer masing-masing. ONNX Runtime Android 1.24.3 dibaca dari AAR di akar proyek bila tersedia; bila tidak, Gradle menggunakan dependensi Maven dengan versi yang sama.

## Alur penghitungan satu lahan

1. Buat pengamatan dengan mengisi kebun, blok, dan jumlah baris. Acuan panen bawaan terisi otomatis. Tambahkan baris dan jumlah pohon.
2. Pilih atau rekam video kanan dan kiri setiap baris. Video tersimpan tanpa langsung menjalankan deteksi atau counting.
3. Lengkapi seluruh baris yang direncanakan. Contoh alur: lahan berisi tiga baris membutuhkan enam video. Empat video pada dua baris belum cukup untuk memulai penghitungan lahan tersebut.
4. Setelah video lengkap, buka **Lanjut ke penghitungan seluruh lahan**. Aplikasi memeriksa akses berkas video.
5. Tekan **Mulai hitung seluruh lahan**. Keenam video pada contoh tadi diolah berurutan. Hasil kedua sisi dijumlahkan per baris, kemudian seluruh baris dijumlahkan. Hanya total buah matang yang dipakai dalam rumus tenaga kerja, dengan pembulatan satu kali di tingkat lahan.
6. Setelah seluruh video berhasil, hasil disimpan dan halaman hasil terbuka otomatis. Jika salah satu video gagal atau proses dibatalkan, hasil sesi yang belum lengkap tidak disimpan.
7. Koordinat dan penanda waktu boleh belum tersedia. Dalam keadaan tersebut, jumlah video, baris, lahan, serta estimasi tenaga kerja tetap tersedia setelah pemrosesan. Rincian per pohon tetap kosong, dan buah dicatat sebagai belum terkait pohon.

Q, T, dan D memakai acuan bawaan pada pengamatan baru, kemudian dipakai otomatis untuk seluruh lahan. Nilainya dapat diubah melalui **Ubah parameter panen** setelah pengamatan dibuat, tanpa mengulang deteksi. Q tidak diturunkan dari durasi video perekaman.

### Acuan bawaan sementara

Profil bawaan menggunakan acuan pemetikan 1.500 buah/orang/hari dari [Swisscontact, bagian 8.5.13, halaman cetak 74–75](https://www.swisscontact.org/_Resources/Persistent/e/a/2/6/ea26b3ba7eb0c60f0cca67a7e597eb637f7dd87f/Bank_Training_Manual_Part_1_-_Bahasa_-_web_rev.pdf#page=38). Angka harian tersebut juga tercantum pada [Hulu Hilir Kakao, halaman cetak 60](https://dinaspertanian.banyuwangikab.go.id/doc/Hulu_Hilir_Kakao.pdf#page=64).

- Q = 187,5 buah/orang/jam, dikonversi dari acuan harian menggunakan asumsi delapan jam.
- T = 8 jam/orang/hari dan D = 1 hari sebagai pengaturan awal aplikasi.
- Dengan pengaturan awal tersebut, kapasitas per orang untuk target panen adalah 1.500 buah.

Sumber tidak menetapkan jam kerja yang dipakai untuk angka hariannya. Delapan jam dan target satu hari adalah asumsi aplikasi, bukan statistik hasil penelitian. Profil ini tidak disebut rata-rata mayoritas pekerja dan belum divalidasi pada kebun pengguna. Cakupan acuannya adalah pemetikan; tidak memasukkan pembelahan atau pengolahan biji.

Konstanta berada di `domain/HarvestDefaults.kt`. Nilai dan sumber disalin ke setiap pengamatan baru sehingga perubahan konstanta di versi berikutnya tidak mengganti hasil riwayat. Catatan lama mempertahankan Q, T, dan D sebelumnya tanpa mendapatkan label sumber literatur secara otomatis. Mengubah Q melalui pengaturan akan melepas sumber acuan lama; mengubah T/D mempertahankan sumber konversi Q dan mengubah kapasitas waktu yang tersedia.

Pada halaman pemeriksaan, **Uji model di HP ini** memuat model dan menjalankan satu inferensi pada gambar polos. Ini memeriksa mesin inferensi, bukan akurasi kakao. Uji perangkat dan lapangan ditunda sampai pengguna siap melakukannya; keberhasilan build tidak menjamin seluruh model HP sudah kompatibel.

## Menambahkan rincian per pohon

Buka **Atur koordinat pohon** untuk mengisi posisi dan ketelitian setiap pohon, atau impor hasil survei. Untuk pengaitan GPS, video juga memerlukan jejak posisi HP dengan waktu relatif awal video. Aktifkan **Sertakan GPS untuk rincian per pohon** saat merekam, atau impor CSV jejak untuk video dari penyimpanan. Posisi tunggal dalam metadata video tidak menggantikan jejak perjalanan.

Pratinjau GPS memeriksa pengaitan tiap satu detik, tanpa menjalankan model. Penggeser dapat memeriksa waktu di antaranya. Identitas pohon kanan/kiri harus sama. Mengubah koordinat atau jejak GPS menghapus hasil terkait agar diproses ulang melalui penghitungan seluruh lahan.

GPS menunjukkan posisi HP. Kamera perlu mengamati satu pohon utama sebelum berpindah. Koordinat buah dalam ruang nyata tidak dihitung oleh aplikasi.

### Format koordinat pohon

```csv
tree_number,latitude,longitude,accuracy_m
```

Satu baris per pohon, nomor 1 sampai jumlah pohon pada baris. Impor memperbarui pohon dengan nomor yang tercantum dan mempertahankan pohon lainnya. Lintang/bujur menggunakan derajat desimal, dengan titik sebagai pemisah desimal. `accuracy_m` merupakan ketelitian hasil pengukuran dalam meter; kosongkan jika tidak diketahui. Jangan mengisi ketelitian dengan angka tebakan. Ekspor koordinat memakai format yang sama dan dapat diimpor kembali.

### Format jejak GPS video

```csv
time_ms,latitude,longitude,accuracy_m
```

`time_ms` dihitung relatif terhadap awal video, meningkat, dan tidak berulang. Kolom ketelitian boleh kosong. Metadata lokasi tunggal pada video tidak dapat menggantikan jejak perjalanan. Sinkronisasi rekaman aplikasi memakai event mulai CameraX dan jam monotonik lokasi; selisih terhadap waktu tangkapan video masih perlu diuji di HP.

### Aturan pengaitan GPS

- Memilih posisi yang waktunya paling dekat, tanpa interpolasi. Jika dua posisi sama dekat waktunya, posisi sebelumnya dipakai.
- Selisih waktu maksimum 2.500 ms; jarak kamera maksimum 12 meter.
- Ketelitian posisi HP dan semua koordinat pohon harus diketahui untuk pengaitan otomatis.
- Jarak ke kandidat ditambah ketelitian HP dan pohon harus masih di bawah batas jarak, serta terpisah dari batas jarak minimum **seluruh** kandidat lain.
- Posisi ambigu, terlalu jauh, terlalu lama, atau tanpa informasi ketelitian tidak mengaitkan buah secara otomatis.
- Ketelitian GPS adalah perkiraan, bukan jaminan batas kesalahan. Aturan ini tidak menjamin bahwa buah yang terlihat berasal dari pohon terdekat.

## Jika GPS sulit membedakan pohon

Pada halaman baris, pilih **Penanda waktu manual**. Pilih video kedua sisi, buka **Tandai pohon**, lalu simpan awal/akhir pengamatan setiap pohon yang ingin dirinci. Koordinat dan jejak GPS tidak menjadi syarat dalam mode ini. Gunakan identitas yang sama meskipun urutan perekaman berbalik. Rentang antar pohon tidak boleh bertumpuk; waktu perpindahan boleh tidak ditandai. Bagian video tanpa penanda tetap masuk total video sebagai buah belum terkait pohon.

Satu ID buah dikaitkan ke paling banyak satu pohon berdasarkan mayoritas pengamatan track. Jika mayoritas tidak jelas, ID tetap masuk hitungan video sebagai buah belum terkait. Tidak ada pengenalan batang pohon atau pencocokan buah antar sisi.

## Model dan penghitungan

Model bundel berada di `app/src/main/assets/models/best.onnx`. Kontrak yang diperiksa saat model dimuat:

- Input float32 RGB NCHW `[1,3,640,640]`, normalisasi 0–1.
- Output float32 `[1,7,8400]`, tanpa NMS bawaan.
- Metadata kelas `0=matang`, `1=mentah`, `2=busuk`.

Gambar diubah ukurannya dengan letterbox berwarna 114. Transformasi yang sama dipakai untuk mengembalikan koordinat kotak setelah pembulatan dimensi gambar. NMS hanya menekan kotak kelas yang sama, ambang IoU 0,45, maksimum 300 deteksi per frame. Skor minimum decoder 0,10 dipertahankan untuk asosiasi track berskor rendah. Tracker menggunakan ambang tinggi 0,25 dan track baru 0,35, dengan masa hilang maksimum 1.000 ms. Implementasi ini belum diklaim setara dengan ByteTrack laptop.

Setiap ID dihitung sekali dan kelas akhirnya memakai akumulasi skor. ID berlaku dalam satu video. Total video mencakup buah yang belum dapat dikaitkan ke pohon.

```text
Matang baris = ID matang kanan + ID matang kiri
Matang blok = jumlah matang seluruh baris dalam pengamatan
TK = ceil(matang blok / (Q × T × D))
```

Buah yang terlihat pada kedua sisi dapat terhitung dua kali; buah tersembunyi dapat terlewat. Validasi terhadap sensus manual tetap diperlukan. Nol pada pohon berarti lokasinya teramati tanpa ID buah yang terkait; pohon yang belum teramati dengan jelas tetap ditampilkan sebagai belum tersedia.

Frekuensi sampling 5/10/15/30 FPS adalah frekuensi pembacaan video, bukan kecepatan HP. Mengubahnya dapat mengubah hasil tracking. Rata-rata inferensi mengabaikan 10 frame awal; video pendek dapat belum memiliki metrik tersebut. FPS keseluruhan turut mencakup pembacaan video dan pengolahan. Batas satu video: dua jam pada 30 FPS.

## Penyimpanan dan izin

Catatan disimpan secara atomik dalam `observations.json` di penyimpanan internal. Data yang gagal dibaca tidak otomatis dihapus atau ditimpa. Video impor tetap memakai URI dengan izin baca berkelanjutan; video yang dipindah, dihapus, atau dicabut izinnya perlu dipilih kembali. Rekaman aplikasi disimpan di direktori internal `videos`, beserta CSV jejak jika GPS diaktifkan dan posisi berhasil dicatat.

CSV hasil merupakan ekspor catatan, bukan cadangan pengamatan yang dapat diimpor. CSV koordinat bisa diimpor kembali. Menghapus aplikasi menghapus data lokal. Aplikasi meminta kamera dan lokasi presisi ketika digunakan, tanpa audio, izin internet, atau akses menyeluruh penyimpanan. Maksimum 500 baris per pengamatan dan 500 pohon per baris.

## Pengujian tambahan tanpa Gradle

Jika dependensi compiler dan JUnit sudah tersedia di cache Gradle, logika Kotlin dapat diuji langsung:

```sh
python3 scripts/verify-domain.py
```

Pemeriksaan model pada CPU komputer membutuhkan JAR ONNX Runtime JVM 1.24.3, terpisah dari AAR Android. Script tidak mengunduh dependensi:

```sh
python3 scripts/verify-model.py --runtime-jar /lokasi/onnxruntime-1.24.3.jar
```

Pemeriksaan tersebut memakai gambar polos dan decoder aplikasi; hasilnya tidak mengukur presisi, recall, atau mAP.

## Susunan kode

```text
app/src/main/java/id/ac/cocoavision/
  SurveyViewModel.kt       Tindakan pengguna, penyimpanan, dan pengolahan
  domain/                 Pengamatan, GPS, decoding YOLO, tracking, rumus panen
  data/                   Repository, video, GPS HP, impor/ekspor CSV
  inference/              ONNX Runtime dan pengolahan frame video
  ui/                     Halaman Compose, perekaman, pratinjau GPS, hasil
app/src/test/             Pengujian domain dan alur penghitungan
scripts/                  Pengujian lokal menggunakan dependensi yang tersedia
docs/                     Desain dan hasil verifikasi
```
