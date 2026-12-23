# Product Requirements Document (PRD)
# CocoaVision — Sistem Estimasi Tenaga Kerja Panen Kakao

| Informasi | Keterangan |
|---|---|
| Nama produk | CocoaVision |
| Versi dokumen | 1.0 — Rancangan pengembangan |
| Tanggal | 24 Desember 2026 |
| Jenis produk | Prototipe aplikasi Android untuk penelitian Teknik Pertanian |
| Judul penelitian | Pengembangan Sistem Computer Vision Berbasis Deep Learning untuk Estimasi Tenaga Kerja Panen Menggunakan Mobile Android |
| Lokasi penelitian sesuai proposal | Pusat Penelitian Kopi dan Kakao Indonesia (Puslitkoka), Kabupaten Jember |
| Perangkat sasaran | OPPO A60 |
| Bahasa antarmuka | Bahasa Indonesia |
| Status implementasi | Rancangan. Percobaan pelatihan awal telah dilakukan di Colab, model final penelitian dan aplikasi belum diverifikasi. |

Dokumen ini menjadi acuan bersama untuk rancangan UI/UX, pengumpulan data, pengembangan model, implementasi Android, dan pengujian sistem. PRD tidak mengubah proposal akademik secara langsung. Setiap tambahan fitur yang memengaruhi metode penelitian perlu dikonfirmasi dengan peneliti dan pembimbing sebelum diadopsi.

**Panduan membaca prioritas**

- **P0** — wajib untuk prototipe utama dan alur penelitian.
- **P1** — fitur pendukung yang disarankan setelah P0 berjalan.
- **P2** — pengembangan lanjutan yang memerlukan konfirmasi dan pengujian tambahan.

---

## Daftar isi

- [1. Ringkasan produk](#1-ringkasan-produk)
- [2. Latar belakang, masalah, dan tujuan](#2-latar-belakang-masalah-dan-tujuan)
- [3. Keputusan ruang lingkup dan status](#3-keputusan-ruang-lingkup-dan-status)
- [4. Kondisi awal proyek](#4-kondisi-awal-proyek)
- [5. Alur penggunaan utama](#5-alur-penggunaan-utama)
- [6. Kebutuhan pemetaan dan koordinat](#6-kebutuhan-pemetaan-dan-koordinat)
- [7. Kebutuhan fungsional](#7-kebutuhan-fungsional)
- [8. Arsitektur informasi dan UI/UX](#8-arsitektur-informasi-dan-uiux)
- [9. Aturan penghitungan dan estimasi tenaga kerja](#9-aturan-penghitungan-dan-estimasi-tenaga-kerja)
- [10. Arsitektur teknis aplikasi](#10-arsitektur-teknis-aplikasi)
- [11. Struktur data dan penyimpanan](#11-struktur-data-dan-penyimpanan)
- [12. Kebutuhan nonfungsional](#12-kebutuhan-nonfungsional)
- [13. Rencana pengembangan model penelitian](#13-rencana-pengembangan-model-penelitian)
- [14. Evaluasi penelitian dan pengujian Android](#14-evaluasi-penelitian-dan-pengujian-android)
- [15. Rencana pengujian fungsional (black-box dan unit)](#15-rencana-pengujian-fungsional-black-box-dan-unit)
- [16. Risiko dan mitigasi](#16-risiko-dan-mitigasi)
- [17. Roadmap dan gerbang penyelesaian](#17-roadmap-dan-gerbang-penyelesaian)
- [18. Keputusan desain dan pertanyaan terbuka](#18-keputusan-desain-dan-pertanyaan-terbuka)
- [19. Artefak acuan](#19-artefak-acuan)

---

## 1. Ringkasan produk

CocoaVision membantu peneliti dan pengelola kebun memperkirakan kebutuhan tenaga kerja panen kakao berdasarkan jumlah buah matang. Pengguna mengimpor data koordinat pohon dari SW Maps, memilih blok kebun, merekam setiap baris dari sisi kanan dan kiri, kemudian aplikasi memproses video menggunakan model YOLOv8 dan pelacak ByteTrack.

Sistem menghitung jumlah ID buah matang pada masing-masing video, menjumlahkan kedua sisi untuk memperoleh jumlah per baris, lalu menjumlahkan seluruh baris untuk memperoleh perkiraan total buah matang satu blok. Total tersebut digunakan untuk menghitung estimasi tenaga kerja berdasarkan produktivitas pemanen, waktu kerja efektif, dan target hari panen.

Pemetaan pohon dilakukan sekali dan dapat digunakan kembali selama kondisi kebun tetap sama. Identitas blok, baris, dan pohon dibaca dari CSV. Pengguna tidak perlu mengisi jumlah blok, baris, atau pohon secara manual setiap kali melakukan pengamatan.

**Prinsip utama produk**

1. Hasil berasal dari rekaman, data pemetaan, serta parameter yang dimasukkan pengguna.
2. Aplikasi dapat menjalankan pengolahan utama secara lokal pada smartphone Android.
3. Perhitungan utama mengikuti metode dua lintasan per baris dan agregasi satu blok dalam proposal.
4. GPS membantu identifikasi lokasi dan dokumentasi pengamatan. Kemampuan mengenali pohon secara otomatis belum terbukti.
5. Hasil pengamatan tidak boleh ditampilkan sebagai hitungan pasti tanpa menjelaskan keterbatasan deteksi dan pelacakan.
6. Data asli, video sumber, dan anotasi penelitian harus tetap utuh. Semua transformasi dilakukan pada salinan atau data turunan.

## 2. Latar belakang, masalah, dan tujuan

### 2.1 Masalah yang ingin diselesaikan

- Penghitungan buah siap panen secara manual membutuhkan waktu dan tenaga.
- Buah yang terlihat pada banyak frame dapat terhitung berulang jika hasil deteksi dijumlahkan langsung.
- Buah kakao memiliki kondisi visual berbeda menurut tingkat kematangan, klon, dan lingkungan kebun.
- Buah dapat tertutup daun, batang, atau buah lain sehingga tidak terdeteksi.
- Data pohon, blok, dan baris perlu dikelola agar rekaman setiap lintasan jelas sumbernya.
- Estimasi kebutuhan tenaga kerja membutuhkan perkiraan jumlah buah matang serta parameter kerja yang sesuai kondisi lapangan.

### 2.2 Tujuan produk

| ID | Tujuan | Indikator keberhasilan |
|---|---|---|
| G-01 | Mempermudah administrasi data kebun | CSV valid dapat diimpor, blok dan baris terbentuk otomatis, ID pohon dapat ditelusuri. |
| G-02 | Memperoleh deteksi buah kakao | Model menghasilkan bounding box, kelas, dan confidence untuk matang, mentah, dan busuk. |
| G-03 | Menghitung buah dari video | Buah terlacak menggunakan ID dalam setiap lintasan dan tercatat per sisi serta per baris. |
| G-04 | Memperkirakan kebutuhan tenaga kerja | Hasil satu blok dihitung menggunakan rumus yang benar dan parameter Q, T, D yang valid. |
| G-05 | Menyediakan prototipe Android | Alur dapat berjalan pada OPPO A60, hasil tersimpan dan dapat dibuka kembali. |
| G-06 | Menyediakan bukti kinerja penelitian | Metrik deteksi, galat penghitungan, perbandingan mandor, ukuran model, waktu inferensi, FPS, dan selisih hitungan dapat dilaporkan. |

Target numerik akurasi model dan kecepatan belum ditetapkan sebagai syarat kelulusan. Peneliti menetapkannya berdasarkan hasil pengujian yang nyata dan persetujuan pembimbing. PRD ini tidak menetapkan target mAP, counting error, ataupun FPS yang belum memiliki dasar empiris.

### 2.3 Pengguna sasaran

| Pengguna | Kebutuhan |
|---|---|
| Peneliti/mahasiswa | Memetakan kebun, mengumpulkan video, mengevaluasi hasil model dan menyimpan data yang dapat ditelusuri. |
| Petugas pengamatan/pengelola kebun | Memilih blok, mengikuti petunjuk perekaman, dan melihat jumlah buah serta estimasi pekerja. |
| Mandor/pembimbing | Meninjau estimasi dan data pendukung untuk membandingkan dengan pengamatan serta taksiran lapangan. |

Satu orang dapat menjalankan seluruh aktivitas di APK. Prototipe tidak memerlukan pendaftaran akun atau sistem hak akses multi-pengguna.

## 3. Keputusan ruang lingkup dan status

### 3.1 Metode inti yang dipertahankan

| Komponen | Ketentuan |
|---|---|
| Tanaman | Kakao. |
| Cakupan penelitian | Satu blok dengan sensus seluruh pohon. Aplikasi dapat menyimpan beberapa kebun dan blok untuk penggunaan ulang. |
| Model deteksi | YOLOv8 dengan transfer learning, tiga kelas buah. |
| Pembagian data | 70% training dan 30% validation berdasarkan baris asal. Tidak ada set test independen sesuai proposal saat ini. |
| Video | Dua file terpisah untuk setiap baris, kanan lalu kiri. 1920 × 1080 piksel/1080p dan 30 FPS sebagai spesifikasi pengambilan. |
| Dataset final penelitian | Citra hasil ekstraksi video setiap dua detik, disertai identitas baris. |
| Tracking | ByteTrack, ID unik dalam satu lintasan setelah pelacakan. |
| Counting | Jumlah ID matang kanan + kiri; seluruh baris dijumlahkan menjadi total blok. |
| Estimasi tenaga kerja | TK = ceil(total matang blok / (Q × T × D)). |
| Android | Kotlin, pemrosesan lokal pada OPPO A60, format model TFLite atau ONNX. |

### 3.2 Ruang lingkup MVP (P0)

- Beranda, manajemen kebun, panduan, tentang, riwayat.
- Pendaftaran kebun dan impor file CSV koordinat pohon dari SW Maps.
- Validasi, normalisasi, preview data, serta pembentukan daftar blok dan baris otomatis.
- Tampilan peta titik pohon dan daftar baris lokal, termasuk saat peta dasar internet tidak tersedia.
- Pemilihan kebun dan blok, input parameter Q, T, D.
- Perekaman serta penyimpanan video kanan dan kiri untuk setiap baris.
- Pencatatan GPS selama perekaman jika tersedia, termasuk waktu dan estimasi akurasi. Pengguna memilih baris secara eksplisit.
- Pengolahan video lokal dengan YOLOv8 dan ByteTrack setelah rekaman tersimpan.
- Rekap tiga kelas hasil deteksi; jumlah matang merupakan nilai utama per lintasan, baris, dan blok.
- Penyimpanan progres survei, perhitungan TK, riwayat dan detail hasil.
- Pengujian fungsional dan pencatatan metrik penelitian sesuai proposal.

### 3.3 Fitur pendukung (P1)

- Impor video yang sudah ada di penyimpanan untuk memudahkan uji laptop dan Android, dengan penetapan sesi/baris/sisi yang eksplisit.
- Peta interaktif berbasis MapLibre dan peta dasar jika tersedia.
- Perkiraan pohon terdekat dari GPS pada baris aktif, beserta informasi ketidakpastian dan pilihan konfirmasi manual. Aktifkan sebagai petunjuk lokasi setelah uji lapangan.
- Ekspor laporan CSV dan berbagi laporan melalui dialog berbagi Android.
- Preview video dengan overlay hasil deteksi pada frame terpilih, tanpa kewajiban membuat video beranotasi penuh.
- Pencatatan atau impor sensus manual di aplikasi. Untuk MVP, sensus manual dan analisis dapat dilakukan pada spreadsheet/Python secara terpisah.

### 3.4 Di luar cakupan saat ini (P2 atau tidak termasuk penelitian)

- Deteksi batang sebagai kelas keempat YOLOv8.
- Penghitungan buah otomatis per pohon berdasarkan posisi GPS atau bounding box batang.
- Pencocokan identitas buah antara lintasan kanan dan kiri serta koreksi hitung ganda.
- Estimasi berat buah/biji dalam kilogram, nilai ekonomi, atau optimasi jadwal kerja.
- Segmentasi buah, pelacakan lintas video, dan pembuatan model peta 3D.
- Sinkronisasi cloud, login, administrasi multi-pengguna, serta dashboard web.
- Inferensi langsung dari kamera sebagai mode utama, pelatihan model pada smartphone, atau analisis perbandingan banyak perangkat.
- Uji kegunaan formal oleh pengguna sebagai bagian dari penelitian saat ini.

### 3.5 Tambahan dan keputusan yang perlu dikonfirmasi

| Hal | Keputusan/rancangan |
|---|---|
| Koordinat pohon | Tambahan fitur yang dipilih dalam diskusi produk. Proposal asli menggunakan input identitas kebun, blok, dan baris. Pembaruan metode/dokumen perlu diselaraskan. |
| Akurasi GPS di kebun | Jarak antarpohon sekitar 4 m menurut informasi pengguna. Akurasi OPPO A60 di bawah tajuk belum diukur. Aplikasi tidak menganggap GPS cukup untuk mengidentifikasi setiap pohon dengan pasti. |
| Identifikasi per pohon | Pemetaan menyimpan identitas tetap setiap pohon. Penghitungan final masih per baris/blok. GPS tidak digunakan untuk menetapkan kepemilikan buah atau menghapus hitung ganda. |
| Dataset lama | Dataset awal mungkin berbeda dengan dataset final hasil video per baris. Sumber baris dan keterkaitan gambar-video perlu dikonfirmasi. |
| Model terbaik | Proposal memilih bobot berdasarkan validation loss minimum. Ultralytics pada percobaan awal memakai kriteria terbaik bawaan. Metrik pemilihan bobot final dan definisi loss agregat perlu ditetapkan sebelum pelatihan final. |
| Format mobile | ONNX direkomendasikan untuk prototipe pembanding dengan PyTorch, TFLite tetap alternatif. Pilihan final ditentukan setelah uji kesetaraan dan kinerja di OPPO A60. |
| Kelas yang berubah selama tracking | Usulan awal menggunakan satu kelas akhir per ID berdasarkan mayoritas deteksi valid. Aturan ini harus disepakati dan dibekukan bersama konfigurasi penelitian sebelum evaluasi. |
| Pengujian tambahan | Bila identifikasi GPS otomatis dijadikan variabel penelitian, susun metrik, prosedur dan verifikasi GPS tersendiri, serta perbarui proposal. |

## 4. Kondisi awal proyek

### 4.1 Data yang telah tersedia

Audit arsip `labelss.zip` yang sebelumnya disediakan menemukan 1.473 file anotasi YOLO (di luar dua `classes.txt`). Kedua daftar kelas sama, dengan urutan 0 matang, 1 mentah, 2 busuk. Berikut jumlah label yang diperiksa pada arsip.

| Split arsip | File label | Kotak matang | Kotak mentah | Kotak busuk | Total kotak |
|---|---:|---:|---:|---:|---:|
| train | 1.180 | 3.074 | 37 | 917 | 4.028 |
| val | 293 | 822 | 7 | 245 | 1.074 |
| Total | 1.473 | 3.896 | 44 | 1.162 | 5.102 |

Arsip tersebut berisi anotasi, sehingga jumlah file label tidak otomatis membuktikan jumlah foto unik atau jumlah pohon. Informasi pengguna tentang 1.180 gambar dan folder kelas perlu dicocokkan dengan gambar asli serta metadata yang tersedia. Nama gambar berakhiran augmentasi telah ditemukan pada data historis. Audit sebelumnya menemukan 74 kelompok nama sumber yang muncul di kedua bagian split lama. Kelompok nama tersebut berbeda dari ID baris kebun. Identitas baris asal masih merupakan kebutuhan data utama.

### 4.2 Percobaan awal Google Colab

Berdasarkan log yang diberikan pengguna, percobaan `CocoaVision_Colab_T4.ipynb` berhasil memasangkan 1.301 gambar dengan label pada split percobaan setelah penyaringan berdasarkan kelompok nama gambar. Hasilnya sebagai berikut.

| Split percobaan | Gambar | Matang | Mentah | Busuk |
|---|---:|---:|---:|---:|
| Train | 1.116 | 3.033 | 34 | 838 |
| Validation | 185 | 755 | 3 | 121 |

| Kelas | Precision | Recall | mAP@0,5 | mAP@0,5:0,95 |
|---|---:|---:|---:|---:|
| Keseluruhan | 0,618 | 0,554 | 0,528 | 0,361 |
| Matang | 0,904 | 0,751 | 0,853 | 0,564 |
| Mentah | 0,156 | 0,333 | 0,0563 | 0,0507 |
| Busuk | 0,793 | 0,579 | 0,675 | 0,468 |

Percobaan menggunakan YOLOv8n pada GPU Tesla T4 dengan citra masukan 640, batch 8, maksimum 30 epoch, patience 10. Training berhenti pada epoch 27, bobot terbaik menurut kriteria training percobaan berada pada epoch 17. Ukuran `best.pt` tercatat sekitar 6,2 MB. Bobot dan arsip keluaran training belum diterima untuk diverifikasi secara mandiri dalam dokumen ini.

Hasil tersebut merupakan baseline percobaan. Split percobaan belum memenuhi pembagian 70/30 berdasarkan baris dan hanya mempunyai tiga anotasi mentah dalam validasi. Nilai tersebut tidak digunakan sebagai hasil akhir penelitian. Data penerapan lintasan video, sensus manual, koordinat hasil lapangan, produktivitas, taksiran mandor, model mobile, dan APK masih perlu dilengkapi serta diuji.

---

## 5. Alur penggunaan utama

### 5.1 Pemetaan kebun — dilakukan pada awal

1. Peneliti membuat proyek survei di SW Maps dengan layer bertipe Point.
2. Peneliti membuat atribut blok, baris, dan nomor/ID pohon di SW Maps.
3. Petugas menyimpan satu titik koordinat untuk setiap pohon beserta atributnya. Penentuan blok dan baris dilakukan saat pemetaan.
4. Peneliti mengecek cakupan titik berdasarkan kondisi kebun yang sesungguhnya dan mengekspor CSV.
5. Pengguna membuka CocoaVision dan mendaftarkan kebun.
6. Pengguna memilih CSV, meninjau kolom, memperbaiki jika ada kesalahan, dan menyimpan data yang valid.
7. Aplikasi membentuk kelompok blok dan baris berdasarkan atribut. Jumlah pohon dihitung dari identitas pohon unik.

Pengguna dapat membuka peta dan daftar pohon kapan saja. Jika tidak ada internet, koordinat tetap tersedia secara lokal dan dapat divisualisasikan pada peta titik dengan jarak relatif.

### 5.2 Pengamatan panen — diulang setiap periode panen

1. Pengguna menekan **Mulai Pemindaian** pada Beranda.
2. Aplikasi menampilkan pilihan kebun dan blok yang telah terdaftar. Bila belum ada kebun, arahkan ke Tambah Kebun.
3. Pengguna mengisi Q, T, D untuk survei tersebut.
4. Aplikasi membuat sesi survei dan menampilkan daftar baris terdaftar pada blok.
5. Pengguna memilih baris yang akan direkam.
6. Pengguna membaca panduan pengambilan video dan merekam lintasan kanan dari awal sampai akhir baris.
7. Pengguna meninjau dan menyimpan video kanan.
8. Pengguna merekam lintasan kiri dari akhir kembali ke awal baris, lalu meninjau dan menyimpannya.
9. Aplikasi mendeteksi dan melacak buah untuk setiap video secara terpisah.
10. Pengguna meninjau hasil per baris dan menyimpan hasilnya.
11. Lanjutkan baris berikutnya sampai seluruh baris dalam blok selesai.
12. Aplikasi menghitung total blok dan estimasi tenaga kerja.
13. Pengguna menyimpan hasil akhir. Riwayat tersedia untuk dibuka kembali.

Sesi belum lengkap dapat dilanjutkan. Hasil sementara diberi label jelas. Aplikasi hanya menampilkan estimasi final satu blok setelah seluruh baris yang menjadi cakupan sesi telah selesai ditinjau.

```mermaid
flowchart TD
    A[Beranda] --> B{Kebun terdaftar?}
    B -->|Belum| C[Tambah kebun dan impor CSV]
    C --> D[Validasi dan simpan peta pohon]
    D --> E[Pilih kebun dan blok]
    B -->|Sudah| E
    E --> F[Isi Q, T, D dan buat sesi]
    F --> G[Pilih baris]
    G --> H[Rekam kanan dan simpan]
    H --> I[Rekam kiri dan simpan]
    I --> J[Proses kedua video terpisah]
    J --> K[Tinjau dan simpan hasil baris]
    K --> L{Semua baris selesai?}
    L -->|Belum| G
    L -->|Ya| M[Hitung total blok dan TK]
    M --> N[Simpan laporan]
    N --> O[Riwayat]
```

### 5.3 Rancangan dua lintasan

Setiap baris memiliki arah referensi yang ditetapkan saat pendataan pohon, misalnya dari nomor pohon awal menuju nomor pohon akhir. Istilah kanan dan kiri merujuk pada sisi baris yang tetap selama satu sesi.

- Kanan — awal menuju akhir baris.
- Kiri — akhir menuju awal baris melalui sisi seberangnya.
- Satu video disimpan untuk setiap lintasan. Kedua lintasan memiliki ID baris yang sama.
- Posisi kamera, jarak, tinggi kamera, kecepatan berjalan, dan waktu pengamatan dibuat seseragam mungkin. Nilai operasional ditentukan saat uji lapangan.
- Rekam baris yang sama dari kedua sisi dalam rentang waktu berdekatan.
- Selesaikan kedua sisi sebelum mengambil rekaman baris berikutnya.
- Jangan memindahkan atau memanen buah antara kedua lintasan dan sensus acuan yang berkaitan, kecuali perubahan dicatat dan cakupannya disesuaikan.

## 6. Kebutuhan pemetaan dan koordinat

### 6.1 Kontrak data CSV

CSV ekspor SW Maps dapat memiliki nama kolom berbeda bergantung pada konfigurasi atribut atau versi aplikasi. CocoaVision menyediakan pemetaan kolom sebelum validasi. Isian minimal yang dibutuhkan secara logis adalah sebagai berikut.

| Kolom normalisasi | Tipe | Wajib | Aturan |
|---|---|---|---|
| `block_id` | Text | Ya | Identitas blok dalam satu kebun. Contoh format B01. |
| `row_id` | Text | Ya | Identitas baris dalam blok. Contoh format R01. |
| `tree_id` | Text | Ya | Identitas pohon dalam baris. Contoh format P001. |
| `latitude` | Decimal | Ya | Koordinat WGS84, antara -90 dan 90. |
| `longitude` | Decimal | Ya | Koordinat WGS84, antara -180 dan 180. |
| `accuracy_m` | Decimal nullable | Tidak | Estimasi akurasi horizontal GPS dalam meter, jika tersedia. |
| `tree_order` | Integer nullable | Tidak | Urutan pohon sesuai arah referensi baris. Nilai bilangan bulat positif, unik per baris. |
| `recorded_at` | Datetime nullable | Tidak | Waktu pemetaan bila tersedia. |
| `notes` | Text nullable | Tidak | Catatan pendataan atau kondisi pohon. |

Nama kolom minimum yang direncanakan di SW Maps adalah Blok, Baris, Pohon, Latitude, dan Longitude. Jika hanya ada satu atribut ID gabungan, pengguna terlebih dahulu memetakan atau memisahkan komponennya sebelum impor.

Contoh format daftar identitas berikut hanya untuk menjelaskan pengelompokan. Tanda `—` adalah tempat bagi hasil pengukuran asli dan tidak valid sebagai nilai koordinat pada proses impor.

| Blok | Baris | Pohon | Latitude | Longitude |
|---|---|---|---|---|
| B01 | R01 | P001 | — | — |
| B01 | R01 | P002 | — | — |
| B01 | R01 | P003 | — | — |
| B01 | R02 | P001 | — | — |
| B01 | R02 | P002 | — | — |
| B01 | R02 | P003 | — | — |

Dari enam baris contoh tersebut sistem dapat membaca satu blok, dua baris pohon, dan enam identitas pohon unik. Tidak ada koordinat lapangan yang dikarang.

### 6.2 Validasi impor

- Baca berkas UTF-8, dengan/tanpa BOM, serta delimiter koma atau titik koma yang dapat dipilih/dideteksi. Gunakan parser CSV yang menangani tanda kutip.
- Tampilkan pemetaan kolom dan pratinjau sebelum menyimpan.
- Pertahankan ID sebagai teks agar nol di depan tidak hilang. Hilangkan spasi di awal/akhir secara konsisten dan simpan nilai asli bila diperlukan untuk penelusuran.
- Wajib ada nilai blok, baris, ID pohon, latitude, dan longitude pada tiap record. Nilai koordinat harus numerik, dalam rentang yang sesuai, dan menggunakan sistem referensi koordinat yang benar.
- Usulan identitas bisnis pohon adalah kombinasi `garden_id + block_id + row_id + tree_id`. P001 dapat digunakan di R01 dan R02.
- Identitas bisnis yang berulang dalam impor harus ditampilkan sebagai konflik. Jangan otomatis menghapus atau menggabungkan titik tanpa verifikasi pengguna.
- Titik yang berdekatan atau identik secara geografis diberi peringatan untuk diperiksa. Koordinat yang berdekatan bukan bukti bahwa identitas pohonnya sama.
- Jika `accuracy_m` hilang, simpan sebagai tidak tersedia. Jika bernilai tidak valid, beri peringatan atau minta koreksi; jangan mengganti dengan akurasi buatan.
- Bila `tree_order` tidak ada, urutan perekaman ditentukan melalui nomor/ID yang disahkan pengguna atau konfirmasi daftar arah. Jangan menyimpulkan susunan pohon dari kedekatan geografis yang tidak andal.
- Impor berhasil disimpan dalam satu transaksi. Berkas yang gagal tidak boleh meninggalkan sebagian pohon terdaftar.
- Jika pengguna memperbarui peta, tampilkan perbedaan, simpan versi peta baru, dan jangan mengubah snapshot pengamatan yang telah dibuat.
- Simpan salinan CSV sumber yang diimpor, tanggal impor, dan checksum agar asal data dapat ditelusuri.
- Sediakan ringkasan record valid, kesalahan, peringatan dan nomor record yang perlu diperbaiki.

Jumlah blok dihitung dari `block_id` unik. Jumlah baris dihitung dari kombinasi `block_id + row_id`. Jumlah pohon dihitung dari kombinasi `block_id + row_id + tree_id` di kebun tersebut. Jumlah ini menunjukkan **jumlah pohon terdaftar** dan memerlukan konfirmasi bahwa data terdaftar telah mencakup seluruh pohon sasaran di lapangan.

### 6.3 Fungsi GPS selama perekaman

GPS merekam posisi perangkat, bukan posisi buah atau batang yang ada di dalam gambar.

- Pada setiap sesi, pengguna memilih baris yang direkam secara manual dari daftar hasil impor.
- Jika izin lokasi diberikan, aplikasi menyimpan latitude, longitude, estimasi akurasi, dan waktu pengukuran. Gunakan waktu monoton/elapsed time untuk menyelaraskan log dengan waktu video, dengan catatan waktu mulai sesi dan video.
- Interval pencatatan GPS sekitar satu detik dapat menjadi konfigurasi awal yang diusulkan. Interval aktual tergantung perangkat; pembacaan yang terlambat, kosong, atau tidak tersedia diberi tanda.
- Tampilan kamera menyatakan status lokasi, misalnya “GPS tersedia”, “Akurasi lokasi rendah”, atau “GPS tidak tersedia”. Nilai akurasi adalah perkiraan dari perangkat.
- Fitur P1 dapat mengusulkan pohon terdekat dalam baris aktif. Gunakan jarak horizontal yang sesuai dan arah/urutan baris sebagai konteks. Batasi kandidat pada baris tersebut dan jangan menetapkan ID pasti saat hasil ambigu.
- Rekam konfirmasi manual sebagai peristiwa lokasi dengan timestamp. Konfirmasi posisi tidak mengubah hitungan ID buah dan tidak menilai kepemilikan buah di pohon tersebut.
- Jika GPS mati, pengguna masih dapat merekam sesuai SOP pada baris terpilih. Tampilkan peringatan dan tandai data lokasi sebagai tidak tersedia; jangan membuat koordinat pengganti seolah-olah terukur.

### 6.4 Uji kelayakan GPS sebelum identifikasi otomatis

Jarak antarpohon yang disebutkan pengguna sekitar 4 m. Sebagai uji eksplorasi awal, catat posisi di beberapa pohon berurutan berulang kali pada waktu/kondisi berbeda, bandingkan dengan identitas pohon yang diperiksa langsung, dan ukur jarak menggunakan alat ukur lapangan. Periksa apakah titik berdekatan tertukar, bagaimana variasi posisi ketika merekam di samping baris, dan berapa pembacaan yang tidak tersedia.

Untuk mengevaluasi akurasi absolut koordinat diperlukan posisi referensi yang lebih akurat, seperti alat ukur survei/GNSS berakurasi memadai. Pengukuran jarak dan identitas manual dapat digunakan untuk evaluasi konsistensi relatif, tanpa mengklaim akurasi absolut. Ketidakpastian posisi HP, ketidakpastian titik pohon, dan posisi kamera di samping pohon seluruhnya berpengaruh. Galat posisi kurang dari separuh jarak tanam bukan jaminan identifikasi benar.

Jika ingin menguji identifikasi pohon otomatis lebih jauh, metrik tambahan yang diusulkan meliputi persentase identitas benar terhadap verifikasi manual, persentase pembacaan ambigu dan GPS tidak tersedia. Kriteria kelulusan belum ditentukan. Fitur tersebut tetap bersifat pendukung sampai desain penelitiannya disetujui dan hasil verifikasi lapangan memadai.

## 7. Kebutuhan fungsional

| ID | Prioritas | Kebutuhan | Kriteria penerimaan |
|---|---|---|---|
| FR-01 | P0 | Beranda | Tombol Mulai Pemindaian dan navigasi Beranda, Kebun, Riwayat, Panduan bekerja; Tentang dapat dibuka dari header. |
| FR-02 | P0 | Daftar dan pendaftaran kebun | Pengguna dapat menambah kebun dengan nama, lokasi dan deskripsi opsional serta melihat daftar tersimpan. |
| FR-03 | P0 | Impor dan validasi CSV | Pengguna dapat memilih file, memetakan kolom, melihat kesalahan dan menyimpan hanya data valid. CSV sumber tetap utuh. |
| FR-04 | P0 | Pengelompokan otomatis | Blok, baris, dan jumlah pohon terdaftar dihitung dari identitas unik. Pengguna tidak memasukkan jumlahnya ulang. |
| FR-05 | P0 | Detail peta kebun | Pengguna dapat melihat titik dan daftar pohon, memfilter blok/baris, serta meninjau ID dan koordinat. Informasi tetap tersedia tanpa koneksi. |
| FR-06 | P0 | Pengelolaan perubahan peta | Versi peta baru dapat diimpor setelah konfirmasi. Sesi lama tetap memakai snapshot awal. |
| FR-07 | P0 | Rencana panen | Pilih kebun/blok dan isi Q, T, D yang valid. Sistem menyimpan parameter dan cakupan baris. |
| FR-08 | P0 | Daftar progres baris | Semua baris dalam cakupan blok muncul dengan status kanan, kiri, pengolahan, dan pemeriksaan. |
| FR-09 | P0 | Persiapan perekaman | Aplikasi menampilkan ID baris, sisi, arah lintasan dan panduan pengambilan video. |
| FR-10 | P0 | Rekam kanan | Satu file video kanan tersimpan dengan metadata sesi, baris, sisi, resolusi, FPS dan durasi aktual. |
| FR-11 | P0 | Rekam kiri | Alur kiri tersedia setelah video kanan disimpan. Metadata kiri menggunakan ID baris yang sama. |
| FR-12 | P0 | Log GPS | Lokasi dan timestamp disimpan saat izin tersedia; kualitas/tidak tersedianya GPS dicatat. |
| FR-13 | P0 | Tinjau dan rekam ulang | Video dapat diputar dan diterima atau diulang. Penggantian video tidak menyebabkan hasil lama ditambahkan ke hasil baru. |
| FR-14 | P0 | Pengolahan lokal | Kedua video diproses berurutan, dengan deteksi tiga kelas dan ByteTrack yang direset pada setiap video. |
| FR-15 | P0 | Progres pengolahan | Tampilkan fase dan frame yang telah diproses berdasarkan status nyata. Error dapat dijelaskan dan pengguna dapat mencoba ulang. |
| FR-16 | P0 | Hitung ID unik per sisi | Aplikasi merekap ID valid berdasarkan kelas akhir yang telah disepakati. ID berulang dalam video tidak ditambahkan berulang. |
| FR-17 | P0 | Hasil per baris | Total per kelas merupakan jumlah sisi kanan dan kiri. Tampilkan keterbatasan hitung ganda antar sisi. |
| FR-18 | P0 | Finalisasi blok | Hanya dapat dilakukan setelah seluruh baris dalam snapshot sesi selesai ditinjau. Total matang blok dari semua baris. |
| FR-19 | P0 | Estimasi TK | Rumus, input, satuan, total matang, dan hasil pembulatan ke atas ditampilkan secara benar. |
| FR-20 | P0 | Simpan sesi dan riwayat | Progres dapat dilanjutkan. Laporan final dapat dibuka kembali tanpa menghitung ulang. |
| FR-21 | P0 | Panduan dan Tentang | Panduan pemetaan, lintasan, interpretasi hasil, dan batasan GPS tersedia dalam bahasa Indonesia. |
| FR-22 | P0 | Pencatatan versi dan diagnostik | Model/config yang digunakan, metadata pengolahan serta metrik kinerja dapat ditelusuri. |
| FR-23 | P1 | Pemilihan video eksternal | Video perangkat dapat ditetapkan ke satu sisi, divalidasi metadata, dan diproses dengan konfigurasi sama. |
| FR-24 | P1 | Perkiraan pohon terdekat | Tampilkan perkiraan ID dan kondisi ambigu setelah uji GPS. Sediakan konfirmasi manual tanpa mengubah agregasi buah. |
| FR-25 | P1 | Ekspor laporan | CSV berisi hasil sesi, data tiap baris/sisi, serta metadata dan parameter; berbagi melalui dialog Android. |
| FR-26 | P1 | Preview bounding box | Preview frame memuat kotak, label kelas, confidence, dan ID bila ada. Koordinat sesuai orientasi video. |
| FR-27 | P1 | Arsip dan penghapusan | Pengguna dapat mengarsipkan kebun/sesi atau menghapus data setelah konfirmasi dengan keterangan dampak. |

## 8. Arsitektur informasi dan UI/UX

### 8.1 Navigasi

Empat tujuan utama pada bottom navigation adalah **Beranda**, **Kebun**, **Riwayat**, dan **Panduan**. Halaman Tentang dapat diakses melalui ikon informasi pada header Beranda. Halaman sekunder menggunakan tombol kembali dan judul. Bottom navigation disembunyikan ketika merekam atau memproses video dan pada alur tugas yang memerlukan fokus. Tidak ada login.

```mermaid
flowchart TD
    A[CocoaVision] --> H[Beranda]
    A --> K[Kebun]
    A --> R[Riwayat]
    A --> P[Panduan]
    H --> T[Tentang]
    H --> S[Mulai pemindaian]
    K --> N[Tambah dan impor CSV]
    K --> D[Detail peta]
    D --> S
    R --> E[Detail laporan]
    S --> F[Rencana panen]
    F --> B[Daftar baris]
    B --> C[Rekam dan tinjau video]
    C --> V[Pengolahan]
    V --> B
    B --> L[Hasil blok]
    L --> R
```

### 8.2 Daftar halaman

| ID | Halaman | Komponen utama | Aksi utama dan kondisi khusus |
|---|---|---|---|
| UI-01 | Splash (P1) | Logo dan nama aplikasi | Lewati otomatis setelah inisialisasi. Tidak perlu layar pembuka panjang. |
| UI-02 | Beranda | Header, foto kakao, tombol scan, ringkasan kebun/empty state, bottom nav | Mulai Pemindaian. Jika kebun belum ada, arahkan impor. Jika sesi belum selesai, tampilkan Lanjutkan Sesi. |
| UI-03 | Kebun | Daftar, pencarian, jumlah blok/baris/pohon, empty state | Tambah Kebun atau Lihat Detail. |
| UI-04 | Tambah Kebun | Nama, lokasi, catatan, pilih file CSV | Lanjutkan ke validasi impor. |
| UI-05 | Validasi CSV | Nama file, pemetaan kolom, preview, jumlah valid, error, peringatan | Simpan Data Kebun jika valid, Ganti File jika perlu. |
| UI-06 | Detail dan Peta Kebun | Peta titik, filter blok/baris, daftar pohon, detail marker, versi data | Mulai Pemindaian; ubah data peta melalui impor baru. |
| UI-07 | Rencana Panen | Pemilihan blok, jumlah baris/pohon otomatis, input Q, T, D | Lanjutkan untuk membuat sesi. Tampilkan satuan yang jelas. |
| UI-08 | Pemindaian Blok/Pilih Baris | Ringkasan cakupan, progres, daftar baris dan status kedua sisi | Mulai Rekam/Lanjutkan/Lihat Hasil; Selesaikan Blok jika siap. |
| UI-09 | Persiapan Perekaman | Informasi baris, diagram arah, status kamera/GPS, panduan | Mulai Rekam Sisi Kanan/Kiri sesuai urutan. |
| UI-10 | Kamera | Preview kamera, timer, indikator perekaman, baris/sisi, konfigurasi video, status GPS | Rekam/Stop. Tidak ada overlay deteksi langsung dalam alur utama. |
| UI-11 | Tinjau Rekaman | Pemutar video, metadata aktual, baris/sisi, status GPS | Simpan Rekaman atau Rekam Ulang. Setelah kanan, lanjut kiri. Setelah kiri, proses kedua video. |
| UI-12 | Pengolahan | Tahap, progres yang terukur, status kanan/kiri, pesan error | Tunggu, Batalkan atau Coba Lagi. Simpan rekaman sebelum pengolahan. |
| UI-13 | Hasil Per Baris | Rekap tiga kelas kanan/kiri/total, catatan metode, bukti frame jika ada | Simpan Hasil Baris; kembali ke daftar baris; proses ulang jika perlu. |
| UI-14 | Hasil Estimasi Panen | TK, total matang blok, parameter, jumlah baris selesai, tabel per baris, catatan batasan | Simpan Hasil; Ekspor Laporan (P1). |
| UI-15 | Riwayat | Daftar sesi tersimpan, filter kebun/tanggal, ringkasan hasil, empty state | Buka Detail Riwayat. Pisahkan sesi belum selesai bila ditampilkan. |
| UI-16 | Detail Riwayat | Data final, parameter, breakdown, versi model/peta, tanggal | Buka rincian, ekspor (P1), arsip/hapus setelah konfirmasi (P1). |
| UI-17 | Panduan | Panduan bertahap, diagram dua lintasan, petunjuk impor, interpretasi GPS dan hasil | Baca topik panduan. |
| UI-18 | Tentang | Logo, versi APK, judul penelitian, identitas peneliti yang diverifikasi, tujuan dan batasan | Kembali ke halaman sebelumnya. |

### 8.3 Arah desain visual

Gunakan rancangan Beranda revisi `CocoaVision_Home_V2.png` sebagai referensi gaya. Implementasi dapat memakai komponen Jetpack Compose Material 3 dengan penyesuaian tema.

| Token | Nilai/arah |
|---|---|
| Primary | Forest green `#24543A` |
| Primary container | Sage green `#E5EDE2` |
| Background | Off-white `#F8F9F5` |
| Surface | `#FFFFFF` |
| Text utama | `#18261E` |
| Text sekunder | `#69736C` |
| Border | `#E0E5E0` |
| Success | `#35834B` dengan label status |
| Warning | `#C58A24` dengan label status |
| Error | `#BD4545` dengan label status |
| Font | Roboto atau jenis huruf lain yang konsisten dan mudah dibaca |
| Layout | Sekitar 360 × 800 dp sebagai viewport desain awal, adaptif mengikuti ukuran layar aktual |
| Spacing | Skala 8 dp, margin layar 16–24 dp |
| Card | Radius 12–16 dp; garis batas halus; bayangan minimal |
| Tombol | Area sentuh minimal 48 dp sebagai target desain |
| Ikon | Material Symbols atau keluarga ikon konsisten |

Warna kelas untuk overlay deteksi dapat memakai hijau (matang), kuning/amber (mentah), dan merah (busuk), disertai teks kelas. Warna UI adalah keputusan visual, berbeda dari warna kulit buah yang sebenarnya. Jangan mengandalkan warna saja untuk menyampaikan kondisi.

Pedoman desain:

- Tampilan modern, tenang, profesional, dan sesuai aplikasi penelitian lapangan.
- Fotografi kakao yang natural pada Beranda atau panduan. Gunakan izin aset yang sesuai. Foto ilustrasi UI bukan sumber dataset atau hasil eksperimen.
- Minimalisasi hirarki visual yang tidak diperlukan, dekorasi AI, gradien, efek kaca, badge berlebih dan kartu berulang tanpa fungsi.
- Prioritaskan keterbacaan dalam cahaya luar ruangan dan penggunaan dengan satu tangan.
- Gunakan bahasa Indonesia singkat, angka dengan satuan, dan label input yang jelas.
- Data nyata hanya ditampilkan jika tersedia; kondisi kosong menggunakan tanda “—” atau pesan yang tepat. Contoh desain diberi label simulasi.

### 8.4 Kondisi antarmuka yang harus dirancang

| Kondisi | Perilaku UI |
|---|---|
| Belum ada kebun | Arahkan impor CSV; tidak membuat blok/pohon palsu. |
| CSV salah format atau kolom hilang | Tampilkan kolom yang kurang, baris bermasalah dan cara memperbaiki. |
| ID duplikat | Tampilkan konflik; jangan menghitung dua kali atau menyimpan diam-diam. |
| GPS tidak tersedia/rendah | Tampilkan status dan lanjutkan berbasis baris terpilih jika pengguna mengonfirmasi kondisi. |
| Izin kamera ditolak | Jelaskan kebutuhan kamera dan tawarkan akses pengaturan atau kembali. |
| Video belum lengkap | Tampilkan sisi yang belum tersedia; tombol proses baris dinonaktifkan. |
| Metadata video di luar spesifikasi | Peringatan untuk penelitian; pengguna memperbaiki rekaman. Video tidak sesuai tidak boleh disamarkan sebagai 1080p30. |
| Pengolahan berjalan | Indikator kemajuan aktual; cegah pekerjaan ganda. |
| Pengolahan gagal | Tampilkan sisi dan penyebab yang diketahui; rekaman asli tetap tersedia. |
| Ruang penyimpanan kurang | Tampilkan kebutuhan ruang dan pilihan membatalkan/membebaskan ruang secara sadar. |
| Sesi belum lengkap | Dapat dilanjutkan, tidak ditandai selesai. |
| Tidak ada buah terdeteksi | Tampilkan 0 jika proses sukses; bedakan dari error atau belum diproses. |
| Semua baris selesai | Tampilkan total blok dan TK, lalu simpan. |

---

## 9. Aturan penghitungan dan estimasi tenaga kerja

### 9.1 Definisi kelas

| ID model | Nama | Definisi operasional |
|---:|---|---|
| 0 | matang | Buah siap dipanen sesuai karakteristik kematangan klon dan pedoman anotasi. |
| 1 | mentah | Buah yang belum siap dipanen. |
| 2 | busuk | Buah mengalami kerusakan yang dilabeli sebagai busuk. |

Urutan kelas di atas sesuai daftar kelas arsip awal. Model final harus membawa manifest pemetaan kelas dan diperiksa saat dimuat. Jika urutan model berbeda, sesuaikan pemetaan berdasarkan metadata yang terverifikasi. Jangan mengasumsikan urutan dari nama folder saja.

### 9.2 Penghitungan tiap video

Setiap video diproses menggunakan urutan frame kronologis. Deteksi tiap frame memberikan kelas, confidence, dan bounding box. ByteTrack mengasosiasikan deteksi antar-frame menjadi track ID. Penghitungan menggunakan ID yang valid diterima oleh pelacak pada satu lintasan.

Untuk implementasi yang konsisten, satu track ID harus berkontribusi maksimal satu kali ke hasil akhir lintasan. Jalankan tracker secara terpisah untuk kanan dan kiri serta setiap baris baru. ID numerik yang sama pada dua video tidak dianggap mewakili buah yang sama.

Usulan P0 untuk kebijakan label track (perlu disetujui sebelum eksperimen final): pilih kelas berdasarkan jumlah deteksi terasosiasi valid terbanyak dalam track; jika seri, pilih berdasarkan jumlah confidence yang lebih tinggi, lalu class ID terkecil sebagai tie-break deterministik. Simpan jumlah observasi dan confidence untuk audit. Hitungan sementara dapat berubah ketika kelas akhir track berubah. Bekukan kebijakan ini bersama konfigurasi model dan pelacak, serta gunakan implementasi setara di laptop dan Android. Apabila pembimbing menetapkan aturan lain seperti himpunan ID yang pernah terdeteksi matang, deklarasikan perbedaannya dan gunakan satu aturan konsisten untuk semua evaluasi.

Notasi:

- `C(b,s,c)` = jumlah ID unik berkategori akhir c pada video sisi s di baris b.
- `c ∈ {matang, mentah, busuk}`.
- `s ∈ {kanan, kiri}`.

```text
C(b, s, c) = jumlah ID unik pada kelas c dalam lintasan terkait
N_b(c)     = C(b, kanan, c) + C(b, kiri, c)
N_blok(c)  = jumlah N_b(c) untuk seluruh baris b pada blok
M          = N_blok(matang)
```

Buah mentah dan busuk dapat dilaporkan sebagai informasi pendukung. Hanya buah matang menjadi beban panen produktif.

**Batasan penting** — ByteTrack mempertahankan ID selama asosiasi antar-frame berhasil. ID dapat berubah ketika buah hilang dari pandangan atau terjadi kesalahan tracking. Buah juga dapat terlihat dari kedua sisi dan dihitung dua kali. Buah yang tidak terlihat dari dua sisi tidak dihitung. Sistem belum mempunyai koreksi otomatis atas kondisi tersebut. Catatan ini harus tampil dalam laporan akhir maupun panduan.

### 9.3 Rumus estimasi

```text
Q  = Nh / t
TK = ceil(M / (Q × T × D))
```

| Variabel | Pengertian | Satuan |
|---|---|---|
| Nh | Jumlah buah matang yang dipanen seorang pemanen selama pengamatan produktivitas | buah |
| t | Durasi kerja pemanen untuk Nh | jam |
| Q | Produktivitas seorang pemanen yang diukur di lapangan | buah/orang/jam |
| T | Waktu kerja efektif per hari per orang | jam/hari |
| D | Target waktu penyelesaian panen yang ditetapkan pengguna | hari |
| M | Total buah matang hasil sistem pada seluruh blok | buah |
| TK | Estimasi kebutuhan tenaga kerja panen | orang |

Aturan masukan:

- Q dan T berupa angka positif yang masuk akal dan terbatas (finite). T tidak melebihi 24 jam/hari. D berupa bilangan bulat positif untuk target hari pada rancangan MVP. Jika penelitian mengizinkan target pecahan hari, perubahan aturan D perlu dikonfirmasi.
- Q berasal dari pengamatan produktivitas pemanen, bukan nilai universal atau angka default buatan. T berasal dari waktu kerja efektif yang diobservasi, D ditentukan pengguna.
- Jangan melakukan pembulatan prematur pada M/(Q × T × D). Hitung dengan presisi yang mencukupi, lalu bulatkan ke atas.
- Jika M = 0 dan semua video telah diproses lengkap, TK = 0. Ini berbeda dari sesi belum lengkap, yang tidak memiliki hasil final.
- Jika Q, T, D kosong, nol, negatif, atau tidak valid, jangan menghitung TK. Tampilkan pesan input yang harus diperbaiki.
- Hasil akhir tidak menggunakan rata-rata per pohon yang dikalikan jumlah pohon, karena penelitian menggunakan sensus penuh serta penghitungan seluruh baris.
- Penyimpanan ulang atau pemrosesan ulang baris tidak boleh menambahkan hasil lama ke jumlah blok.

Contoh rumus untuk pengujian unit, **data sintetis, bukan hasil penelitian**: M = 601, Q = 100, T = 3, D = 2 menghasilkan ceil(601/600) = 2 orang. Nilai ini hanya untuk memverifikasi operasi pembulatan.

---

## 10. Arsitektur teknis aplikasi

### 10.1 Teknologi yang direkomendasikan

| Lapisan | Teknologi/kebutuhan | Alasan dan status |
|---|---|---|
| Pengembangan Android | Kotlin, Android Studio, Gradle | Target aplikasi native Android. |
| UI | Jetpack Compose, Material 3 | Konsistensi tampilan dan pendekatan komponen. |
| Navigasi | Navigation Compose | Menangani alur empat menu utama dan alur survei. |
| State dan async | ViewModel, StateFlow, coroutines | Memisahkan state layar dari pengolahan video yang berat. |
| Kamera | CameraX | Kandidat perekaman video dan preview. Kemampuan resolusi/FPS aktual perlu diuji. |
| Lokasi | API lokasi Android | Mengambil posisi dan estimasi akurasi saat perekaman. |
| Penyimpanan | Room (SQLite), penyimpanan file privat aplikasi, DataStore untuk preferensi | Data lokal terstruktur, video tidak disimpan sebagai BLOB pada database. |
| Pemilihan file | Storage Access Framework (SAF) | Memilih CSV/video dari dokumen pengguna dan mengekspor hasil dengan persetujuan. |
| Peta | Render titik lokal; MapLibre Native Android sebagai P1 | Visualisasi offline sederhana dan opsi basemap interaktif. |
| Pemutar video | Media3 atau komponen pemutar Android yang sesuai | Preview video sebelum dan sesudah proses. |
| Dekode frame | MediaExtractor/MediaCodec atau pipeline dekode setara | Pembacaan frame kronologis dan penggunaan memori terkontrol. |
| Inferensi | ONNX Runtime Android sebagai kandidat awal; TensorFlow Lite sebagai alternatif | Format final berdasarkan uji kesetaraan dan kinerja perangkat. |
| Pelacakan | Implementasi ByteTrack di Kotlin atau native C++ melalui JNI jika diperlukan | Pelacak berjalan di perangkat, dengan konfigurasi dan logika yang setara dengan referensi laptop. |
| Pelatihan/analisis | Python, PyTorch, Ultralytics YOLOv8, Google Colab dengan GPU jika tersedia | Training, evaluasi awal, pelacakan referensi, konversi dan analisis penelitian. |
| Pengujian | JUnit, pengujian Android/Compose, log pengolahan, notebook Python | Memeriksa fungsi inti dan membandingkan hasil perangkat. |

Versi dependensi, SDK, ABI, provider inferensi, dan opsi build harus ditetapkan berdasarkan lingkungan pengembangan aktual dan OS OPPO A60. PRD tidak mengunci versi pustaka atau minimum SDK yang belum diuji. Pemilihan library, lisensi distribusi model dan dependensi, penggunaan foto, serta ketentuan penyedia peta harus diperiksa sebelum APK atau sumber kode didistribusikan.

### 10.2 Struktur arsitektur

Gunakan pemisahan sederhana berdasarkan tanggung jawab. Struktur berikut merupakan usulan untuk satu proyek Android, sehingga dapat dikembangkan bertahap tanpa membutuhkan backend.

```mermaid
flowchart TD
    UI[UI Compose dan ViewModel] --> D[Domain dan aturan bisnis]
    D --> R[Repository data]
    D --> E[Mesin pengolahan video]
    R --> DB[(Room database)]
    R --> FS[(File privat aplikasi)]
    R --> CSV[Parser CSV dan impor]
    E --> DEC[Dekode dan preprocessing]
    DEC --> ML[Inferensi YOLOv8]
    ML --> POST[Postprocessing dan NMS]
    POST --> TR[ByteTrack]
    TR --> COUNT[Rekap ID dan metrik]
    COUNT --> R
```

Contoh paket logis:

```text
com.cocoavision
├── app/                 # Inisialisasi aplikasi, tema, dan navigasi
├── ui/
│   ├── home/
│   ├── garden/
│   ├── survey/
│   ├── recording/
│   ├── processing/
│   ├── results/
│   ├── history/
│   └── guide/
├── domain/              # Entitas domain, validasi, rumus TK, use case
├── data/
│   ├── local/           # Entity, DAO, database, migrasi
│   ├── repository/      # Garden, survey, recording, result
│   ├── importer/        # Parser, mapping, dan validasi CSV
│   └── storage/         # Penyimpanan media dan manifest
├── camera/              # Perekaman dan metadata video
├── location/            # Log GPS dan estimasi pohon (opsional)
├── vision/
│   ├── decoder/         # Dekode frame dan timestamp
│   ├── detector/        # Model, preprocessing, postprocessing
│   ├── tracker/         # ByteTrack
│   └── counting/        # Agregasi track ID
└── diagnostics/         # Logging dan benchmark
```

### 10.3 Pipeline video lokal

1. Buka video yang ditetapkan pada sesi/baris/sisi tertentu.
2. Baca metadata asli, orientasi/rotasi, durasi, frame rate dan timestamp. Validasi video dapat dibaca.
3. Dekode frame secara berurutan berdasarkan waktu video. Jangan memuat seluruh video ke RAM.
4. Ubah warna dan ukuran citra menjadi format input model. Terapkan letterbox/resize dan normalisasi identik dengan pipeline referensi laptop; simpan parameter transformasi untuk memetakan kotak ke koordinat gambar asli.
5. Jalankan inferensi YOLOv8 pada runtime Android yang dipilih.
6. Interpretasikan tensor keluaran berdasarkan manifest ekspor yang aktual. Terapkan confidence filtering dan NMS sesuai konfigurasi, kecuali sudah dikerjakan dalam model ekspor. Hindari NMS ganda.
7. Ubah bounding box ke skala dan orientasi yang digunakan pelacak serta tampilan.
8. Masukkan deteksi ke ByteTrack dengan urutan dan timestamp konsisten, termasuk frame tanpa deteksi untuk memperbarui umur track.
9. Rekam ID yang diterima serta bukti kelas selama satu video. Jangan menjumlahkan bounding box dari setiap frame secara langsung.
10. Setelah semua frame yang ditetapkan diproses, finalisasi kelas track dan jumlah per kelas.
11. Simpan hasil lintasan dan log secara atomik. Reset state tracker serta agregator sebelum memproses video berikutnya.
12. Setelah kedua sisi sukses, hitung hasil baris. Simpan hasil baris apabila pengguna menyetujuinya.

Interval dua detik pada proposal hanya untuk ekstraksi citra penyusun dataset training/validation. Video untuk tracking menggunakan frame berurutan. Pipeline referensi memproses semua frame yang dapat didekode. Bila perangkat terlalu lambat, pengurangan frame dapat diteliti sebagai konfigurasi alternatif dengan frame stride yang jelas, pengaturan tracker yang sesuai, dan evaluasi ulang terhadap laptop serta sensus. Jangan menyamakan FPS perekaman 30 dengan FPS inferensi pada HP atau mengurangi frame diam-diam.

### 10.4 Model dan runtime

- Gunakan antarmuka `Detector` yang menerima frame dan mengembalikan daftar deteksi, serta antarmuka `Tracker` yang mengembalikan daftar track. Dengan demikian, runtime ONNX/TFLite dapat diuji tanpa mengubah logika survei.
- Mulai dengan YOLOv8n sebagai kandidat ringan, sesuai uji coba awal. Ukuran input 640 × 640 merupakan baseline eksperimen, bukan nilai final yang wajib sebelum pengujian.
- Prioritaskan hasil ekspor FP32 untuk kesetaraan awal dengan bobot referensi. Optimasi FP16/int8 dipertimbangkan jika dibutuhkan, dengan evaluasi ulang mAP, tracking, hitungan, ukuran, dan kecepatan. Jika kalibrasi diperlukan, gunakan data pelatihan sesuai protokol.
- ONNX/TFLite adalah format inferensi model deteksi. ByteTrack harus dijalankan sebagai komponen pascaproses terpisah pada Android dan tidak otomatis tersedia hanya karena model YOLO berhasil diekspor.
- Mulai dengan eksekusi CPU apabila dapat berjalan stabil pada perangkat. Akselerasi NNAPI/GPU/provider lain hanya diaktifkan setelah pengujian kompatibilitas dan kesetaraan hasil. Sediakan fallback yang dapat ditelusuri.
- Simpan manifest model bersama artefak dan identitas bobot. Satu sesi menggunakan satu versi model dan konfigurasi yang tetap. Bila model diganti, hasil lama tetap terkait dengan versi lama.

Contoh skema manifest (struktur, nilai final ditetapkan berdasarkan ekspor dan uji nyata):

```yaml
model_id: <identitas model final>
source_weights_sha256: <checksum best.pt yang dipilih>
artifact_sha256: <checksum model mobile>
format: <onnx atau tflite>
input_shape: <bentuk tensor ekspor>
input_dtype: <tipe data tensor>
input_layout: <layout tensor>
classes: [matang, mentah, busuk]
preprocessing: <konfigurasi resize dan normalisasi>
output_schema: <struktur tensor, apakah NMS terintegrasi>
confidence_threshold: <ditetapkan melalui evaluasi>
nms_iou_threshold: <ditetapkan melalui evaluasi>
tracker_config: <versi dan parameter ByteTrack>
frame_stride: <1 untuk baseline semua frame>
track_class_policy: <aturan label track yang disepakati>
runtime_version: <versi runtime>
```

Jaga pemetaan kelas, threshold, konfigurasi NMS, aturan hitungan, ukuran input, dan parameter ByteTrack tetap konsisten dalam perbandingan laptop vs HP. Jangan mengandalkan threshold default yang berbeda antarlibrary. Semua perubahan setelah baseline dievaluasi dan didokumentasikan.

### 10.5 Kinerja, proses latar, dan pemulihan

- Jalankan dekode, inferensi, tracking, serta operasi file berat pada worker/dispatcher yang tidak memblokir UI.
- Proses satu lintasan pada satu waktu untuk membatasi pemakaian memori. Atur penggunaan thread inferensi sesuai hasil profiling.
- Progres diperbarui dari jumlah frame/timestamp yang benar-benar diproses. Jika total frame tidak dapat dipastikan, gunakan indikator tidak terukur atau progres berbasis waktu video dengan label perkiraan.
- Pengembangan awal dapat memakai proses foreground yang jelas bagi pengguna. Dukungan pemrosesan sambil layar mati atau berpindah aplikasi hanya diaktifkan setelah implementasi service yang kompatibel dengan batasan Android dan pengujian stabilitas.
- Jika proses dihentikan, dibatalkan, aplikasi ditutup paksa, atau HP memulai ulang, simpan status lintasan sebagai belum selesai/gagal. Lintasan yang belum lengkap diproses ulang dari awal agar ID tidak terduplikasi. Hasil lintasan yang sudah lengkap dapat digunakan kembali jika file dan konfigurasi tidak berubah.
- Pengolahan yang membutuhkan banyak ruang atau daya harus memberikan informasi yang sesuai. Tidak ada penghapusan otomatis video sumber untuk mengatasi kekurangan ruang.
- Ukur suhu/perilaku throttling bila relevan dalam pengujian teknis. Hindari mengklaim pemrosesan real-time sebelum kinerja di OPPO A60 diketahui.

## 11. Struktur data dan penyimpanan

### 11.1 Entitas utama

Nama tabel berikut merupakan model logis. Tipe dan normalisasi fisik disesuaikan saat implementasi Room.

| Entitas | Field utama | Peran |
|---|---|---|
| `Garden` | `id`, `name`, `location_text`, `notes`, `created_at`, `active_map_version_id`, `archived_at?` | Data kebun. |
| `MapVersion` | `id`, `garden_id`, `version_no`, `source_file`, `source_sha256`, `imported_at` | Versi pemetaan yang tersimpan. |
| `Block` | `id`, `map_version_id`, `code` | Blok dalam versi peta; code unik per versi. |
| `TreeRow` | `id`, `block_id`, `code`, `reference_direction_confirmed?` | Baris pohon; code unik per blok. |
| `Tree` | `id`, `row_id`, `code`, `latitude`, `longitude`, `accuracy_m?`, `tree_order?`, `surveyed_at?`, `notes?` | Identitas dan koordinat pohon; code unik per baris. |
| `SurveySession` | `id`, `garden_id`, `map_version_id`, `block_id`, `q`, `t`, `d`, `model_id`, `config_id`, `created_at`, `status`, `completed_at?` | Satu pengamatan panen pada satu blok. |
| `RowSurvey` | `id`, `session_id`, `row_id`, `status`, `reviewed_at?` | Cakupan baris dari snapshot saat sesi dibuat. |
| `Recording` | `id`, `row_survey_id`, `side`, `file_path`, `sha256?`, `duration_ms`, `width`, `height`, `fps_actual`, `rotation`, `started_at`, `active_revision`, `status` | Video satu lintasan dan versi rekaman. |
| `LocationSample` | `id`, `recording_id`, `offset_ms`, `latitude`, `longitude`, `accuracy_m?`, `fix_status` | Riwayat posisi perangkat pada video. |
| `LocationConfirmation` (P1) | `id`, `recording_id`, `offset_ms`, `tree_id`, `source` | Konfirmasi manual terhadap posisi yang dipilih pengguna. |
| `ProcessingRun` | `id`, `recording_id`, `model_id`, `config_id`, `started_at`, `finished_at?`, `status`, `decoded_frames`, `processed_frames`, `metrics_path`, `error_message?` | Jejak eksekusi pengolahan. |
| `TrackSummary` | `run_id`, `track_id`, `final_class`, `observations`, `first_offset_ms`, `last_offset_ms`, `class_evidence` | Ringkasan track untuk audit hitungan. Dapat disimpan sebagai file tabular per lintasan. |
| `SideResult` | `row_survey_id`, `side`, `recording_id`, `run_id`, `mature_count`, `immature_count`, `rotten_count` | Hasil aktif satu sisi. |
| `RowResult` | `row_survey_id`, `right_result_ref`, `left_result_ref`, `mature_count`, `immature_count`, `rotten_count`, `reviewed_at` | Rekap baris yang telah diperiksa. |
| `BlockResult` | `session_id`, `rows_completed`, `rows_total`, `trees_registered`, `mature_count`, `immature_count`, `rotten_count`, `q`, `t`, `d`, `workforce`, `finalized_at` | Snapshot laporan final satu blok. |
| `ModelVersion` | `id`, `artifact_path`, `artifact_sha256`, `manifest`, `created_at` | Identitas model dan konfigurasi untuk reproduksibilitas. |

```mermaid
erDiagram
    GARDEN ||--o{ MAP_VERSION : memiliki
    MAP_VERSION ||--o{ BLOCK : mencakup
    BLOCK ||--o{ TREE_ROW : memuat
    TREE_ROW ||--o{ TREE : memuat
    BLOCK ||--o{ SURVEY_SESSION : diamati
    SURVEY_SESSION ||--o{ ROW_SURVEY : mencakup
    TREE_ROW ||--o{ ROW_SURVEY : direkam
    ROW_SURVEY ||--o{ RECORDING : memiliki
    RECORDING ||--o{ LOCATION_SAMPLE : mencatat
    RECORDING ||--o{ PROCESSING_RUN : diproses
    PROCESSING_RUN ||--o{ TRACK_SUMMARY : menghasilkan
    PROCESSING_RUN ||--o| SIDE_RESULT : menghasilkan
    ROW_SURVEY ||--o{ SIDE_RESULT : merekap
    ROW_SURVEY ||--o| ROW_RESULT : memiliki
    SURVEY_SESSION ||--o| BLOCK_RESULT : menghasilkan
    MODEL_VERSION ||--o{ SURVEY_SESSION : digunakan
```

### 11.2 Integritas dan riwayat

- Cakupan sesi harus merujuk `map_version_id` yang tetap dan daftar baris blok pada saat sesi dibuat. Perubahan peta kebun tidak mengubah hasil lama.
- Hanya satu rekaman aktif untuk pasangan `row_survey_id + side`. Versi lama dapat dipertahankan untuk bukti penelitian tanpa ikut dihitung.
- Sebuah `SideResult` aktif hanya sah apabila berasal dari rekaman aktif yang sudah sukses diproses, dengan model dan konfigurasi sesi yang sama.
- Sebuah `RowResult` aktif harus merujuk dua hasil sisi yang sah. Rekam ulang salah satu sisi menandai hasil baris sebagai perlu diproses/diperiksa kembali.
- Jika sesi final kemudian diperbaiki, gunakan sesi/revisi baru yang tertaut dengan laporan asal, dan pertahankan laporan lama sebagai arsip. Jangan mengubah angka laporan final tanpa catatan.
- Simpan hasil dan status dalam transaksi database. Idempotensi proses berarti pengulangan pengolahan tidak menambah hasil yang seharusnya diganti.
- Data sensus manual serta taksiran mandor disimpan dalam tabel penelitian tersendiri atau spreadsheet pendamping. Jangan memasukkannya ke penghitungan otomatis sebagai pengganti hasil deteksi.

### 11.3 Penamaan file dan data eksperimen

Gunakan nama internal yang aman dan metadata yang konsisten. Contoh pola struktur penyimpanan berikut bukan nama kebun yang telah disurvei.

```text
files/
  gardens/<garden_uuid>/maps/<map_version_uuid>/source.csv
  surveys/<session_uuid>/
    <row_survey_uuid>/
      right/<recording_uuid>.mp4
      left/<recording_uuid>.mp4
      locations/<recording_uuid>.csv
      runs/<run_uuid>/tracks.csv
      runs/<run_uuid>/metrics.json
    result.json
  models/<model_id>/model.onnx
  models/<model_id>/manifest.yaml
```

Untuk video yang dikirim ke laptop atau diarsipkan sebagai data penelitian, gunakan pola nama yang terbaca, misalnya `<sesi>_<blok>_<baris>_<sisi>_<timestamp>.mp4`. Nama file melengkapi metadata dan bukan satu-satunya sumber identitas. Simpan detik/frame asal, ID baris, sisi, serta versi/asal augmentasi pada setiap citra training.

### 11.4 Status alur survei

| Objek | Status | Keterangan |
|---|---|---|
| Sesi | `DRAFT` | Sesi dibuat dengan parameter dan peta yang valid. |
| Sesi | `ACTIVE` | Perekaman/pemrosesan/pemeriksaan baris berlangsung. |
| Sesi | `READY_TO_FINALIZE` | Semua baris aktif telah diperiksa. |
| Sesi | `COMPLETED` | Hasil blok dan estimasi tersimpan. |
| Sesi | `ARCHIVED` | Sesi diarsipkan oleh pengguna. |
| Baris | `NOT_STARTED` | Belum ada rekaman diterima. |
| Baris | `RECORDING_INCOMPLETE` | Salah satu sisi telah tersimpan. |
| Baris | `READY_TO_PROCESS` | Kedua file aktif valid. |
| Baris | `PROCESSING` | Salah satu/kedua sisi sedang diproses. |
| Baris | `NEEDS_REVIEW` | Kedua hasil sisi tersedia dan menunggu tinjauan. |
| Baris | `COMPLETED` | Hasil baris telah diperiksa dan disimpan. |
| Baris | `FAILED` | Ada bagian proses gagal; dapat dicoba ulang. |

Status diturunkan dari data valid yang tersedia. Sebagai contoh, setelah video kiri diganti, status kembali ke `READY_TO_PROCESS`, bukan `COMPLETED`. Progres blok adalah jumlah baris `COMPLETED` dibandingkan jumlah baris pada snapshot sesi.

### 11.5 Izin, privasi, dan keamanan dasar

- Minta izin kamera ketika pengguna mulai merekam. Minta izin lokasi ketika fungsi pencatatan GPS diaktifkan. Jelaskan tujuan penggunaan masing-masing izin.
- Mikrofon tidak diperlukan untuk model deteksi. Rekam audio hanya apabila memang dibutuhkan dan pengguna menyetujui. Aplikasi harus dapat menganalisis video tanpa audio.
- Gunakan pemilih dokumen Android untuk membaca file yang dipilih pengguna. Hindari meminta akses penyimpanan umum yang tidak diperlukan.
- Data penelitian, foto, video, koordinat kebun, dan log sensus disimpan secara privat di perangkat secara default. Tidak diperlukan upload video atau GPS ke server pihak ketiga untuk melakukan inferensi.
- Jika pengguna memakai peta dasar online, jelaskan bahwa koneksi ke penyedia peta mungkin diperlukan. Tampilan peta titik lokal tetap tersedia.
- Berbagi laporan/video bersifat tindakan eksplisit pengguna. Hanya ekspor data yang dipilih. Beri pertimbangan terhadap izin penggunaan data penelitian dan koordinat kebun.
- Konfirmasi penghapusan dan jelaskan apa yang ikut terhapus. Simpan cadangan penelitian sebelum penghapusan. Jangan menghapus atau mengubah arsip sumber secara otomatis.

## 12. Kebutuhan nonfungsional

| ID | Aspek | Kriteria desain/penerimaan |
|---|---|---|
| NFR-01 | Offline | Impor lokal, daftar pohon, perekaman, GPS bila perangkat dapat memperoleh fix, inferensi, counting, TK, dan riwayat dapat dijalankan tanpa layanan server. Basemap online bersifat opsional. |
| NFR-02 | Stabilitas | Alur utama berjalan penuh pada OPPO A60; gangguan tidak menghasilkan laporan final palsu atau status sukses untuk proses gagal. |
| NFR-03 | Responsivitas | Proses berat tidak membekukan UI. Progres dan status mencerminkan eksekusi sebenarnya. |
| NFR-04 | Kinerja | Ukuran model, latensi inferensi, FPS, durasi end-to-end, dan memori dicatat; sasaran angka ditetapkan setelah benchmark. |
| NFR-05 | Reproduksibilitas | Model, konfigurasi, video, data peta, parameter, hasil tiap sisi dan versi aplikasi dapat ditelusuri. |
| NFR-06 | Konsistensi | Pipeline laptop dan Android menggunakan aturan deteksi, tracking, counting, dan frame set yang terdokumentasi. |
| NFR-07 | Keterbacaan | Bahasa Indonesia, label dan satuan jelas, kontras cukup, status disampaikan dengan teks dan ikon. |
| NFR-08 | Pemulihan | Rekaman yang sudah diterima tetap tersedia setelah proses gagal; restart lintasan tidak mengakumulasi hitungan lama. |
| NFR-09 | Integritas data | Validasi dan transaksi database, hubungan sesi/video/hasil yang konsisten, tidak mengubah dataset asli. |
| NFR-10 | Transparansi | Ketidakpastian GPS, kesalahan hitung antar sisi, hasil sementara, dan batasan validasi dinyatakan dengan jelas. |
| NFR-11 | Kompatibilitas | APK, kamera, runtime dan izin diuji pada OS serta konfigurasi aktual OPPO A60. |
| NFR-12 | Maintainability | UI, domain, penyimpanan, kamera, lokasi dan inference dapat diuji secara terpisah; konfigurasi model terdokumentasi. |

---

## 13. Rencana pengembangan model penelitian

Bagian ini menjadi prasyarat integrasi model pada aplikasi. Tahapan penelitian mengikuti urutan kerja yang telah ditetapkan pengguna.

### 13.1 Tahap 1 — Audit dataset

- Inventaris gambar asli dan file anotasi yang benar-benar tersedia.
- Verifikasi pasangan gambar–label berdasarkan nama/manifest, file rusak, ekstensi, ukuran gambar, orientasi, dan duplikasi.
- Periksa `classes.txt`, `data.yaml`, atau definisi kelas tiap folder. Cocokkan ID numerik dengan kelas visual. Nama folder bukan pengganti pemeriksaan label multiobjek.
- Periksa setiap baris anotasi YOLO (`class_id x_center y_center width height`) untuk nilai numerik, ID valid, dimensi positif, dan koordinat ternormalisasi dalam batas gambar.
- Hitung jumlah gambar, label, kotak per kelas, gambar tanpa label, gambar ganda, dan gambar augmentasi.
- Periksa kualitas bounding box dan kelengkapan objek secara visual pada contoh representatif, terutama kelas mentah yang sangat sedikit.
- Pastikan asal baris pohon setiap gambar diketahui, atau tandai `row_unknown`. Jangan menerka asal baris dari nomor nama file.
- Pertahankan dataset asli read-only. Jika ada koreksi, simpan versi dataset turunan, daftar perubahan, dan alasan.

Keluaran: laporan audit yang dapat direproduksi, pemetaan kelas, manifest file, daftar masalah, dan keputusan tentang kesiapan dataset.

### 13.2 Tahap 2 — Pembagian data

- Prioritas penelitian adalah gambar hasil ekstraksi setiap dua detik dari video yang memiliki ID blok, baris, sisi dan timestamp.
- Pisahkan data 70/30 berdasarkan kelompok baris. Kedua sisi dari baris yang sama, frame-framenya, serta seluruh augmentasi dari sumber yang sama harus berada pada split yang sama.
- Jika jumlah baris sedikit atau ukurannya tidak seimbang, dokumentasikan proporsi aktual berdasarkan baris, gambar dan kotak, serta alasan penyimpangan dari target. Jangan memindahkan gambar satu per satu demi mengejar persentase.
- Pastikan tidak ada kelompok baris yang sama di kedua split. Jangan memakai label yang tidak jelas asalnya sebagai validasi resmi tanpa penyelesaian masalah sumber.
- Periksa distribusi tiga kelas tiap split. Usahakan validasi mewakili ketiganya. Bila kelas langka sangat sedikit, tambahkan pengumpulan data dari baris yang relevan atau nyatakan keterbatasan.
- Lakukan augmentasi pada data pelatihan setelah split. Validasi menggunakan citra asli yang representatif.
- Tidak ada data test independen menurut proposal. Karena validasi juga dipakai memilih bobot, nilai akhir pada validasi bukan bukti generalisasi pada kebun baru.

Keluaran: daftar baris train/validation, manifest, struktur YOLO turunan, `data.yaml`, laporan distribusi, serta pemeriksaan kebocoran data.

### 13.3 Tahap 3 — Pelatihan YOLOv8

- Gunakan transfer learning. YOLOv8n merupakan kandidat awal untuk perangkat mobile.
- Tentukan bobot awal, ukuran input, batch size, maksimum epoch, learning rate, seed, augmentasi, perangkat, versi library, early stopping, dan aturan pemilihan checkpoint sebelum pelatihan final.
- Uji konfigurasi awal Colab yang telah dicoba jika sesuai dataset final. Jangan menganggap konfigurasi percobaan sebagai konfigurasi penelitian terbaik.
- Penanganan ketidakseimbangan kelas dilakukan pada data pelatihan, misalnya perbaikan/penambahan citra mentah dan augmentasi yang layak. Hindari data validasi sintetis hanya untuk memperbaiki metrik.
- Simpan `best.pt` yang memenuhi aturan pemilihan yang disetujui, `last.pt`, konfigurasi, kurva pelatihan, log epoch, dan versi lingkungan.
- Proposal menyatakan bobot dipilih dari validation loss terkecil. Implementasikan dan catat metrik yang dimaksud secara eksplisit atau konfirmasikan revisi metode jika akan menggunakan fitness bawaan Ultralytics. Jangan mencampur kedua definisi tanpa penjelasan.

Keluaran: model kandidat, log pelatihan, dan manifest eksperimen.

### 13.4 Tahap 4 — Evaluasi deteksi

Evaluasi model terpilih pada split validasi resmi dengan anotasi acuan. Laporkan per kelas dan keseluruhan, beserta jumlah citra/kotak masing-masing kelas. Tentukan dan dokumentasikan IoU, confidence, metode pencocokan kotak, NMS, dan cara menetapkan titik operasi precision/recall/F1. Gunakan kurva confidence dan PR apabila relevan.

```text
Precision = TP / (TP + FP)
Recall    = TP / (TP + FN)
F1        = 2 × Precision × Recall / (Precision + Recall)
mAP@0,5   = rata-rata AP semua kelas yang dievaluasi pada IoU = 0,5
```

AP dihitung per kelas berdasarkan kurva precision–recall. Untuk keseluruhan precision, recall, F1, laporkan metode agregasi yang digunakan (misalnya rata-rata makro per kelas) dan terapkan konsisten. Jika penyebut nol atau salah satu kelas tidak memiliki ground truth, tandai kondisi tersebut dan ikuti kebijakan evaluator yang terdokumentasi. Jangan menafsirkan kelas yang tanpa sampel sebagai kinerja sempurna.

Keluaran: tabel metrik, confusion matrix, kurva PR/F1, contoh true positive, false positive, false negative, log evaluasi, dan catatan keterbatasan.

### 13.5 Tahap 5 — Penghitungan video pada laptop

- Gunakan bobot terpilih dan konfigurasi YOLOv8 + ByteTrack yang terdokumentasi.
- Proses video kanan dan kiri secara terpisah, frame berurutan, sesuai aturan penghitungan pada Bab 9 PRD.
- Simpan log track dan hitungan setiap lintasan/baris, lalu total blok. Log harus dapat digunakan untuk memverifikasi total.
- Bandingkan hitungan kelas matang dengan sensus manual pada pohon dan baris yang sama. Rekap data sensus seluruh buah sesuai definisi acuan, termasuk buah yang terlihat dari kedua sisi.
- Hitung counting error dan galat bertanda per baris serta blok. Laporkan kelompok baris train dan validation secara terpisah. Total blok mencakup kedua kelompok, sehingga tidak sepenuhnya independen dari data pelatihan.
- Simpan hasil referensi laptop untuk video yang akan diuji di Android menggunakan file yang sama (periksa checksum). Pengujian dilakukan sebelum dan sesudah ekspor bila diperlukan untuk mencari sumber perbedaan.

Keluaran: tabel hitungan laptop, log pelacakan, hasil evaluasi counting, daftar video referensi.

### 13.6 Tahap 6 — Ekspor model

- Ekspor bobot final ke ONNX sebagai kandidat awal, dengan TFLite sebagai alternatif.
- Periksa tensor input/output aktual, ukuran model, checksum dan pemetaan kelas.
- Verifikasi kesetaraan keluaran PyTorch dan hasil ekspor pada citra/frame yang sama: kelas, confidence, bounding box, jumlah deteksi di sekitar threshold, dan metrik deteksi sesuai kebutuhan.
- Jalankan counting dengan model ekspor melalui referensi yang setara, sebelum integrasi Android, agar perubahan hitungan akibat konversi dapat dibedakan dari perubahan pelacak.
- Pilih artefak runtime berdasarkan deteksi, counting, ukuran, kecepatan, kestabilan, serta kompatibilitas OPPO A60. Belum ada target angka yang terbukti untuk menetapkan satu format sebagai pilihan final.

Keluaran: file model mobile, manifest, laporan kesetaraan, konfigurasi preprocessing/postprocessing, keputusan runtime.

### 13.7 Tahap 7 — Android

- Implementasikan arsitektur dan PRD versi yang disetujui, dengan UI mockup atau rancangan Stitch sebagai referensi.
- Bangun pengelolaan kebun/CSV, sesi, kamera, penyimpanan, inferensi, tracker, counting, hasil, dan riwayat secara bertahap.
- Pengujian komponen yang belum memiliki model dapat memakai fixture buatan dengan label **data uji/simulasi**. Pada aplikasi penelitian final, hasil harus berasal dari deteksi model aktual.
- Lakukan pengujian ujung ke ujung pada perangkat sasaran dan bandingkan dengan hasil referensi laptop.
- Simpan source code, APK, model, log, konfigurasi, serta panduan pengoperasian.

## 14. Evaluasi penelitian dan pengujian Android

### 14.1 Data acuan yang harus dikumpulkan

| Data | Kolom minimum |
|---|---|
| Pemetaan kebun | Kebun, blok, baris, pohon, latitude, longitude, akurasi jika tersedia, urutan pohon. |
| Video lapangan | Sesi pengamatan, blok, baris, sisi, nama file, waktu, metadata aktual video dan kondisi lapangan. |
| Dataset citra | ID gambar, sumber video/foto, blok, baris, sisi, timestamp, status augmentasi/ID sumber, split. |
| Sensus manual | Sesi, blok, baris, ID pohon, jumlah matang/mentah/busuk, catatan keterlihatan matang (kanan, kiri, kedua sisi, atau tidak terlihat), pengamat. |
| Produktivitas pemanen | ID pengamatan/pemanen sesuai izin, Nh buah matang yang berhasil dipanen, waktu kerja efektif (jam), Q hasil perhitungan. |
| Parameter panen | Sesi, Q, T, D, dasar dan tanggal pengisian. |
| Taksiran mandor | Sesi/blok, TK mandor, waktu, konteks dan parameter yang digunakan untuk taksiran. |
| Hasil sistem | Sesi/blok/baris/sisi, jumlah kelas, model, konfigurasi, file video, waktu proses. |
| Benchmark mobile | Perangkat, OS, runtime, model checksum, video checksum, jumlah frame, ukuran model, waktu inferensi, FPS, hasil count. |

Sensus manual dilakukan pada cakupan yang sama dengan pengamatan sistem. Buah matang yang terlihat dari kedua sisi tetap satu buah dalam sensus. Hasil sistem tidak disesuaikan dengan sensus untuk menghilangkan selisih. Catat bila terjadi perbedaan waktu, perubahan kondisi kebun, atau pengambilan buah yang memengaruhi komparabilitas.

### 14.2 Counting error dan galat bertanda

```text
Np = jumlah buah hasil model
Na = jumlah buah acuan sensus manual
CE = abs(Np - Na) / Na × 100%, jika Na > 0
Galat bertanda = Np - Na
```

- Galat bertanda positif berarti overcounting, negatif berarti undercounting, dan nol berarti jumlahnya sama.
- Saat Na = 0, CE dalam persen tidak terdefinisi; laporkan `N/A`, nilai Np dan galat bertanda. Jangan menetapkan CE = 0% atau ∞ secara otomatis.
- Untuk CE tingkat blok, jumlahkan Np dan Na seluruh baris terlebih dahulu, kemudian hitung CE. Jika juga melaporkan rata-rata CE per baris, beri label terpisah dan jelaskan perlakuan penyebut nol.
- Laporkan kelas matang sebagai fokus penelitian. Metrik kelas mentah/busuk dapat dilaporkan jika tersedia dan aturan acuan sesuai.
- Tabel analisis menyimpan ID baris, split baris, hitungan kanan, kiri, total model, total sensus, CE dan galat bertanda. Jangan mencampur proporsi validasi dengan hasil seluruh blok tanpa penjelasan.

### 14.3 Perbandingan estimasi tenaga kerja dengan mandor

Untuk setiap pengamatan yang memiliki pasangan data sah:

```text
Selisih TK = TK_sistem - TK_mandor
```

Laporkan selisih orang, parameter Q/T/D, cakupan blok, dan pengamatan yang sepadan. Sesuai proposal, analisis Bland–Altman dapat digunakan untuk menilai kesepakatan dengan pasangan pengamatan yang memadai.

```text
x_i = (TK_sistem,i + TK_mandor,i) / 2
d_i = TK_sistem,i - TK_mandor,i
Bias = rata-rata d_i
LoA (konvensional) = Bias ± 1,96 × simpangan_baku(d_i)
```

Jika hanya ada satu pasangan estimasi pada satu blok atau jumlah pasangan tidak memadai, laporkan selisih deskriptif. Jangan membuat bias/limits of agreement yang tidak memiliki dasar pengamatan. Metode dan kebutuhan pengamatan berulang perlu dikonfirmasi dengan pembimbing jika analisis Bland–Altman menjadi keluaran wajib. Perhatikan dependensi pengamatan berulang dan asumsi analisis sebelum menggunakan rumus konvensional.

### 14.4 Uji kinerja Android

Pengujian utama mengikuti proposal: OPPO A60 dengan 2–3 video lintasan yang dipilih dari baris validasi. Gunakan video identik dengan referensi laptop. Untuk uji end-to-end dua lintasan dan finalisasi blok, pastikan cakupan video yang dibutuhkan tersedia. Bila 2–3 video lintasan belum mencakup satu blok nyata, uji finalisasi secara terpisah dengan cakupan lengkap atau fixture yang dilabeli jelas, dan jangan melaporkannya sebagai hasil estimasi blok nyata.

| Metrik | Cara mengukur |
|---|---|
| Kelancaran fungsi | Aplikasi dapat menerima/merekam video, memproses, melacak, menghitung per sisi dan baris, menghitung TK sesuai cakupan, serta menyimpan hasil tanpa kegagalan. |
| Ukuran model | Jumlah byte file model ekspor, laporkan MB dengan definisi yang konsisten; jangan disamakan dengan ukuran APK. |
| Waktu inferensi rata-rata | Catat latensi pemanggilan model setiap frame. Abaikan 10 frame awal per run, kemudian hitung rata-rata untuk frame sisanya dalam ms. |
| FPS inferensi | 1.000 / rata-rata latensi inferensi (ms). Ini kapasitas inferensi, bukan throughput penuh atau FPS video perekaman. |
| FPS pipeline (pendukung) | Jumlah frame yang diproses setelah warm-up dibagi durasi pengolahan pipeline pada frame yang sama, termasuk dekode, preprocessing, postprocessing dan tracking. |
| Durasi end-to-end (pendukung) | Waktu mulai pengolahan hingga hasil disimpan. Laporkan panjang video dan jumlah frame. |
| Selisih relatif hitungan matang | abs(N_HP - N_laptop) / N_laptop × 100%, jika N_laptop > 0. Sertakan nilai hitungan kedua perangkat dan selisih bertanda jika dibutuhkan. |

Jika jumlah frame yang diolah ≤ 10, latensi rata-rata setelah warm-up tidak dapat dihitung. Jika N_laptop = 0, persentase selisih relatif tidak terdefinisi. Laporkan nilai mentah dan `N/A`. Ukur kondisi dan konfigurasi pada setiap run, termasuk runtime, provider, thread, ukuran input, aturan NMS, frame stride, dan parameter tracker. Gunakan timing monoton pada perangkat dan sinkronisasi yang sesuai bila runtime menjalankan eksekusi asinkron.

Contoh struktur tabel benchmark, tanpa angka hasil penelitian:

| Video | Frame diproses | Model (MB) | Inferensi rata-rata (ms) | FPS inferensi | FPS pipeline | Matang laptop | Matang HP | Selisih (%) |
|---|---|---|---|---|---|---|---|---|
| Diisi saat uji | — | — | — | — | — | — | — | — |

## 15. Rencana pengujian fungsional (black-box dan unit)

Pengujian fungsional memastikan perilaku aplikasi sesuai kebutuhan dan dilakukan dengan input uji yang diketahui. Pengujian model menggunakan data penelitian dan metrik pada Bab 14. Tabel berikut berisi **skenario dan hasil yang diharapkan**, bukan bukti bahwa skenario telah lulus.

| ID | Skenario | Input/kondisi | Hasil yang diharapkan | Jenis |
|---|---|---|---|---|
| TC-01 | Aplikasi baru | Belum ada data kebun | Beranda menampilkan empty state dan mengarahkan ke impor saat mulai. | UI/black-box |
| TC-02 | Impor valid | Fixture 1 blok, 2 baris, 6 identitas pohon valid | Blok, baris, pohon tampil 1/2/6; data tersimpan. | Integrasi |
| TC-03 | Kolom wajib hilang | CSV tanpa longitude | Impor tidak disimpan; pengguna diberi petunjuk koreksi. | Unit/black-box |
| TC-04 | Koordinat salah | Nilai di luar rentang atau nonnumerik | Record ditandai invalid; tidak dianggap koordinat valid. | Unit |
| TC-05 | ID duplikat | Kombinasi blok/baris/pohon sama dua kali | Konflik tampil; tidak dihitung ganda. | Unit/black-box |
| TC-06 | ID pohon sama lintas baris | P001 di R01 dan R02 | Keduanya sah sebagai pohon berbeda. | Unit |
| TC-07 | Peta diperbarui | Sesi lama mengacu peta versi 1, impor versi 2 | Sesi lama dan hasilnya tetap memakai cakupan versi 1. | Integrasi |
| TC-08 | Parameter valid | Q, T, D positif dan sesuai tipe | Sesi dibuat dengan parameter tersimpan. | Unit/black-box |
| TC-09 | Parameter invalid | Q=0 atau T kosong atau D negatif | Validasi tampil; sesi tidak memulai penghitungan dengan parameter invalid. | Unit/black-box |
| TC-10 | Urutan perekaman | Baris baru tanpa video kanan | Arahkan ke rekam kanan; setelah disimpan, lanjut kiri. | Black-box |
| TC-11 | Video belum lengkap | Hanya video kanan | Proses hasil baris final tidak tersedia; sisi kiri ditandai belum ada. | Black-box |
| TC-12 | Izin kamera ditolak | Pengguna menolak akses | Jelaskan izin dan opsi kembali; tidak ada file rekaman palsu. | Black-box |
| TC-13 | GPS tidak tersedia | Lokasi mati/tidak ada fix | Peringatan lokasi; alur baris manual dapat dilanjutkan dengan catatan GPS tidak tersedia. | Black-box |
| TC-14 | Rekaman tidak sesuai | Metadata bukan 1080p30 sesuai toleransi protokol | Tampilkan kondisi aktual; minta perekaman yang sesuai untuk pengamatan final. | Integrasi |
| TC-15 | Video gagal dibaca | File rusak/terputus | Status gagal; tidak menghasilkan hitungan nol palsu. | Integrasi |
| TC-16 | ID sama antarframe | Fixture 1 track ID muncul pada 3 frame | Track menyumbang satu hitungan ke kelas akhir. | Unit |
| TC-17 | ID sama antarvideo | Fixture ID 7 ada di kanan dan kiri | Kedua video diproses terpisah, keduanya berkontribusi pada total sesuai metode. | Unit |
| TC-18 | Kelas track berubah | Satu ID punya observasi kelas berbeda | Satu kelas akhir ditentukan menggunakan kebijakan yang disetujui; tidak menghitung ID dua kali. | Unit |
| TC-19 | Rekam ulang | Video salah satu sisi diganti | Hasil lama sisi/baris tidak aktif; pengguna memproses ulang bagian terkait. | Integrasi |
| TC-20 | Pengolahan terputus | Aplikasi dihentikan saat tracking | Rekaman tetap tersimpan; proses belum dihitung sebagai sukses; retry memulai lintasan dengan state bersih. | Integrasi |
| TC-21 | Finalisasi belum lengkap | Satu baris belum diperiksa | Blok belum dapat difinalisasi; sisa baris terlihat. | Black-box |
| TC-22 | Rumus pembulatan TK | Fixture M=601, Q=100, T=3, D=2 | TK=2. | Unit |
| TC-23 | Nol buah matang | Semua baris selesai, M=0, parameter valid | TK=0; status sukses dibedakan dari belum diproses. | Unit/black-box |
| TC-24 | CE dengan acuan nol | Fixture Na=0 | CE=N/A, galat bertanda tetap dilaporkan. | Unit |
| TC-25 | Riwayat | Sesi telah selesai lalu aplikasi dibuka ulang | Hasil tersimpan, parameter, versi model dan cakupan dapat ditelusuri. | Black-box |
| TC-26 | Penyimpanan penuh | Ruang tidak cukup saat merekam/memproses | Error informatif; tidak menghapus video sumber otomatis. | Integrasi |
| TC-27 | Mode offline | Koneksi internet dimatikan | Fungsi inti lokal tetap bekerja dengan status lokasi/basemap yang sesuai. | Black-box |
| TC-28 | Kesetaraan runtime | File video dan konfigurasi identik dengan laptop | Catat hasil dan hitung selisih; tidak mensyaratkan angka nol tanpa bukti. | Benchmark |
| TC-29 (P1) | Ekspor laporan | Hasil final tersedia | CSV hasil sesuai snapshot dan metode; tidak berisi angka rekaan. | Black-box |

Gunakan fixture sintetis untuk menguji operasi matematis, aturan ID dan impor. Gunakan dataset serta video nyata untuk evaluasi ilmiah. Simpan tanggal uji, perangkat, versi APK, status lulus/gagal, bukti, dan catatan perbaikan pada pelaksanaan pengujian.

## 16. Risiko dan mitigasi

| Risiko | Dampak | Mitigasi | Status |
|---|---|---|---|
| Asal baris dataset lama tidak diketahui | Split 70/30 berbasis baris tidak dapat dibuktikan | Pulihkan metadata sumber atau kumpulkan video/citra teridentifikasi. Baseline lama tetap percobaan. | Terbuka |
| Kelas mentah sangat sedikit | Model dan metrik mentah tidak stabil | Audit dan tambah data yang relevan, perbaiki label, laporkan jumlah sampel dan keterbatasan. | Teridentifikasi |
| GPS tidak cukup akurat untuk jarak 4 m | ID pohon terdekat bisa salah | Label baris manual saat mapping; uji GPS; pertahankan counting per baris; status ambigu. | Perlu uji |
| CSV tidak mencakup semua pohon | Cakupan sensus blok tidak lengkap | Periksa pemetaan dengan kondisi kebun dan konfirmasi seluruh baris sebelum survei. | Terbuka |
| Buah terlihat dari dua sisi | Overcounting dan TK terlalu tinggi | Catat batasan; laporkan galat bertanda terhadap sensus; jangan klaim deduplikasi antarvideo. | Batasan metode |
| Buah tertutup dan tracking kehilangan ID | Undercount atau duplikasi ID | SOP dua sisi, kualitas rekaman, audit log, evaluasi CE dan galat bertanda. | Batasan metode |
| Confidence/kategori buah berubah antarframe | Hasil count tiga kelas tidak konsisten | Bekukan kebijakan kelas track serta konfigurasi yang sama pada laptop dan HP. | Perlu keputusan |
| Perbedaan format ekspor dan postprocessing | Hitungan mobile berbeda | Verifikasi tensor, transformasi, NMS, tracker, frame stride dan parity sebelum rilis. | Perlu uji |
| HP lambat, panas atau RAM terbatas | Proses video lama/gagal | Dekode streaming, satu lintasan, profiling, uji format dan opsi optimasi yang divalidasi. | Perlu uji |
| Data hilang saat proses terputus | Bukti dan hasil pengamatan hilang | Simpan video dulu, transaksi hasil, retry idempotent, cadangan lokal. | Mitigasi dirancang |
| Salah masukan Q, T, D | Estimasi tenaga kerja salah | Validasi satuan, sumber Q/T, input yang dapat ditinjau sebelum finalisasi. | Mitigasi dirancang |
| Validasi dipakai untuk memilih bobot dan mengevaluasi | Metrik terlalu optimistis | Nyatakan keterbatasan; pisahkan baris train/val; tidak mengklaim hasil test independen. | Batasan metode |
| Satu pasangan hasil sistem–mandor | Bland–Altman tidak dapat dipertanggungjawabkan | Kumpulkan pasangan yang memadai atau gunakan selisih deskriptif dengan persetujuan pembimbing. | Perlu konfirmasi |
| Perubahan fitur dari proposal | Ketidaksesuaian metodologi dan aplikasi | Catat GPS/peta sebagai pengembangan UI pendukung, tinjau revisi metode bersama pembimbing bila diperlukan. | Perlu konfirmasi |

---

## 17. Roadmap dan gerbang penyelesaian

Pengembangan dikerjakan per tahap. Selesai satu tahap, laporkan hasil serta masalah yang masih ada dan tunggu konfirmasi pengguna sebelum berpindah ke tahap berikutnya. Roadmap ini tidak menganggap tahapan penelitian telah selesai hanya karena percobaan atau desain UI sudah tersedia.

| Tahap | Fokus | Deliverable / gerbang siap lanjut |
|---|---|---|
| 1 | Cek dataset | Inventaris gambar/label, kelas dan konflik, kualitas anotasi, metadata baris, laporan audit disetujui. |
| 2 | Bagi data | Split 70/30 berbasis baris, distribusi kelas, tidak ada baris lintas split, dataset turunan dan YAML disetujui. |
| 3 | Training | Bobot terpilih sesuai aturan pemilihan, log dan konfigurasi lengkap. |
| 4 | Evaluasi deteksi | Precision, recall, F1, AP tiap kelas, mAP@0,5, jumlah anotasi, batasan validasi, laporan disetujui. |
| 5 | Hitung video di laptop | Dua sisi per baris, log tracking, count, perbandingan sensus, estimasi blok serta acuan laptop. |
| 6 | Ekspor model | Model mobile, manifest dan hasil verifikasi kesetaraan. Format runtime dipilih berdasarkan bukti. |
| 7 | Aplikasi Android | Implementasi P0, pengujian fungsional, benchmark OPPO A60, APK dan dokumentasi. |

Pemetaan SW Maps, pengambilan data lapangan dan sensus merupakan input yang diperlukan sebelum tahap yang bergantung padanya. Perancangan PRD/UI dapat disiapkan sekarang, sedangkan algoritma final, evaluasi dan implementasi mengikuti urutan di atas.

### 17.1 Milestone Android (rincian tahap 7)

1. Kerangka proyek Kotlin dan tema UI, navigasi Beranda/Kebun/Riwayat/Panduan.
2. Database kebun, impor dan validasi CSV, daftar serta peta titik offline.
3. Sesi survei, input Q/T/D, daftar baris dan status.
4. Perekaman dua sisi, review, penyimpanan file, metadata dan GPS log.
5. Integrasi model mobile, uji deteksi pada citra dan video.
6. Integrasi ByteTrack dengan konfigurasi referensi laptop.
7. Hitungan per lintasan, per baris, total blok, TK dan riwayat.
8. Pengujian fungsional, pemulihan error, validasi data, benchmark OPPO A60.
9. Penyelesaian APK, panduan pengguna, hasil penelitian dan dokumen reproduksi.

### 17.2 Definition of Done untuk prototipe utama

- [ ] Semua fitur P0 mempunyai implementasi yang dapat ditinjau.
- [ ] CSV koordinat riil dapat diimpor; daftar blok/baris/pohon otomatis benar dan sesuai verifikasi lapangan.
- [ ] Satu sesi blok dapat menyimpan video kanan dan kiri untuk setiap baris, dengan metadata aktual yang dapat ditelusuri.
- [ ] Model tiga kelas terlatih dan dievaluasi dengan prosedur yang disepakati.
- [ ] Model mobile dan ByteTrack dapat memproses video nyata; daftar ID dan hitungan bisa diperiksa.
- [ ] Agregasi baris/blok dan rumus TK lulus pengujian fungsional.
- [ ] Hasil sementara, nol buah, kegagalan dan hasil final dapat dibedakan.
- [ ] Sesi yang terputus dapat dilanjutkan atau lintasannya diproses ulang tanpa menggandakan hasil.
- [ ] Riwayat dan hasil final tersimpan lokal serta terkait versi peta/model/config.
- [ ] Pengujian fungsi, ukuran model, latensi, FPS dan selisih terhadap laptop tersedia dari OPPO A60.
- [ ] Evaluasi terhadap sensus dan taksiran mandor tersedia sesuai data yang benar-benar dikumpulkan.
- [ ] Keterbatasan validasi, GPS, occlusion, hitung ganda dan generalisasi dinyatakan.
- [ ] APK, source code, model, konfigurasi, dokumentasi, log, dan dataset turunan diarsipkan sesuai izin penelitian.

## 18. Keputusan desain dan pertanyaan terbuka

Hal berikut belum harus selesai untuk membuat rancangan UI, tetapi harus diselesaikan sebelum fase yang bergantung padanya.

| ID | Keputusan yang diperlukan | Waktu penyelesaian |
|---|---|---|
| OP-01 | Apakah 1.180 gambar yang disebut pengguna berasal dari arsip lama atau dataset yang berbeda, dan apakah ID baris aslinya tersedia? | Audit dataset. |
| OP-02 | Apakah semua video, sensus, parameter lapangan dan koordinat akan dikumpulkan pada blok yang sama sesuai proposal? | Perencanaan pengambilan data. |
| OP-03 | Berapa jumlah blok/baris/pohon nyata, jarak tanam antarbaris, dan orientasi referensi setiap baris? | Survei pemetaan. |
| OP-04 | Apa nama kolom CSV SW Maps yang sesungguhnya, sistem koordinat dan kualitas pengukurannya? | Saat contoh CSV tersedia. |
| OP-05 | Apakah GPS hanya mendokumentasikan lokasi, atau identifikasi pohon otomatis merupakan tujuan penelitian tambahan? | Setelah uji kelayakan GPS; sebelum mengubah cakupan. |
| OP-06 | Bagaimana definisi resmi kelas buah menurut klon, penanganan kematangan ambigu, dan kelas minoritas? | Audit dan sebelum anotasi final. |
| OP-07 | Apa kriteria pemilihan bobot terbaik dan konfigurasi deteksi/ByteTrack, termasuk kebijakan label track? | Sebelum eksperimen final. |
| OP-08 | Apakah ONNX atau TFLite memenuhi kebutuhan berdasarkan kesetaraan serta hasil uji perangkat? | Ekspor model dan integrasi. |
| OP-09 | Versi OS, kapasitas RAM/penyimpanan, dan kemampuan 1080p30 aktual pada perangkat OPPO A60 yang dipakai? | Uji perangkat. |
| OP-10 | Berapa pasangan pengamatan sistem–mandor yang tersedia untuk analisis kesepakatan? | Perencanaan dan pengumpulan data. |
| OP-11 | Apakah target D harus bulat atau diperbolehkan pecahan hari dan apakah aplikasi memerlukan ekspor laporan sejak MVP? | Finalisasi kebutuhan UI dan rumus. |

## 19. Artefak acuan

Dokumen disusun dengan mengacu pada:

- `Proposal_Skripsi_Karina_Rev10_Tahap_A_Bab4.docx`, terutama batasan penelitian, Bab 3 (Subbab 3.5.3–3.5.15) serta metode analisis Subbab 3.6. Acuan utama untuk metode, rumus, dan evaluasi penelitian.
- `labelss.zip`, hasil audit file tekstual anotasi YOLO dan daftar kelas. Jumlah kotak diperiksa ulang pada saat penyusunan PRD.
- `CocoaVision_Colab_T4.ipynb` dan log training/validation yang disampaikan pengguna dalam percakapan sebelumnya. Dasar catatan baseline eksperimen, bukan hasil resmi penelitian.
- Rancangan UI `CocoaVision_Home_V2.png` dan master prompt UI/UX CocoaVision untuk Stitch. Acuan gaya, daftar halaman dan navigasi.
- Hasil diskusi mengenai pemetaan koordinat pohon dari SW Maps, atribut blok/baris/pohon, jarak antarpohon sekitar 4 m, dan proses impor otomatis.

Tidak ada data sensus, koordinat kebun, angka produktivitas, TK mandor, atau performa APK yang ditambahkan secara fiktif. Seluruh angka uji sintetis berasal dari skenario yang secara eksplisit diberi tanda sebagai contoh. Dokumen ini bersifat rancangan yang dapat diperbarui setelah hasil setiap tahap diperoleh dan dikonfirmasi.

---

**Akhir dokumen — CocoaVision PRD v1.0**
