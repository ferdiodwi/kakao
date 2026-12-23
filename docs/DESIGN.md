# Arah tampilan CocoaVision

**Versi 0.5 memakai PRD_CocoaVision.md dan folder stitch_cocoavision_android_app sebagai acuan aktif.** Implementasi baru memakai sans Android, hijau #24543A, latar #F8F9F5, kartu putih, navigasi empat tab termasuk Kebun, dan aset logo/foto dari Stitch. Catatan berikut dipertahankan sebagai arsip desain sebelum perombakan. Lihat [implementasi 0.5](PRD-IMPLEMENTATION-0.5.md).

Acuan: mockup CocoaVision dalam proposal Rev10 yang diberikan pengguna. Tampilan merupakan aplikasi lapangan untuk mahasiswa dan pengamat kebun, dengan bahasa Indonesia dan warna hijau serta cokelat kakao.

ENERGY 2 / RHYTHM 2 / MOTION 1.

- Hijau tua untuk tindakan utama dan judul, mengikuti identitas mockup serta konteks kebun kakao.
- Cokelat untuk konteks panen dan catatan batasan, mengikuti warna buah kakao pada mockup.
- Latar terang krem untuk membaca di kebun; versi ini sengaja menggunakan satu tema terang.
- Font sans bawaan Android untuk isian dan teks panjang agar konsisten dengan kontrol perangkat. Serif hanya pada judul utama untuk mempertahankan karakter judul mockup.
- Navigasi bawah hanya empat tujuan utama, sedangkan alur pengamatan memakai navigasi kembali agar ruang HP tetap dipakai untuk tugas aktif.
- Tombol utama selebar area isi dan minimal 54 dp; formulir serta konten panjang dapat digulir bersama keyboard.
- Panel mengelompokkan parameter, video, dan rincian pohon, bukan metrik yang belum tersedia.
- Ikon Material dipilih sesuai fungsi: video, riwayat, buku panduan, tambah, putar, jeda, dan kembali.
- Status hanya menunjukkan keadaan data sebenarnya. Tidak ada hasil buah, akurasi, atau FPS inferensi contoh.
- Ikon peluncur berhuruf C adalah penanda sementara aplikasi, bukan logo final.
- Animasi hanya perilaku bawaan kontrol dan navigasi. Tidak ada dekorasi yang bergerak terus-menerus.

## Pengembangan koordinat dan deteksi 0.2.0

- Pratinjau GPS diletakkan di panel video agar waktu posisi, jarak kandidat, dan status ambigu dapat diperiksa bersama video yang benar.
- Penggeser waktu memakai komponen Material yang sudah dipakai pemutar; ringkasan setiap detik membantu menemukan celah GPS tanpa menjalankan model.
- Pilihan GPS dan penanda manual berada di tingkat baris karena kedua sisi memakai identitas pohon serta aturan pengaitan yang sama.
- Ekspor koordinat berada bersama isian dan impor koordinat, dengan format yang bisa dibaca kembali oleh importer.
- Hasil pengolahan menampilkan alasan GPS belum jelas, sementara total buah yang belum terkait tetap terpisah dari rincian pohon.
- Warna, tipografi, jarak isi, dan navigasi mengikuti desain yang sudah ada. Tidak ada peta daring atau klaim posisi buah di dunia nyata.

## Penghitungan seluruh lahan 0.3.0

- Halaman lahan menampilkan jumlah video tersimpan terhadap seluruh video yang dibutuhkan agar pengguna dapat melihat syarat sebelum menghitung.
- Tindakan penghitungan ditempatkan di tingkat lahan setelah semua baris lengkap, sesuai cakupan rumus tenaga kerja.
- Halaman baris hanya menyiapkan video dan rincian pohon opsional; tidak memulai penghitungan sendiri.
- Kemajuan memakai jumlah seluruh video, sehingga baris baru tidak terlihat seperti proses yang dimulai ulang.
- Pengaturan Q, T, dan D dijelaskan sebagai masukan perhitungan otomatis untuk seluruh lahan. Nilainya tetap berasal dari lapangan dan target pengguna.
- Pencatatan GPS memakai pilihan yang terlihat pada halaman rekam, sehingga perekaman biasa tetap dapat dilakukan tanpa lokasi.

## Acuan panen bawaan 0.4.0

- Formulir utama mengganti tiga isian wajib Q/T/D dengan ringkasan acuan baca saja, sehingga pengguna langsung menyiapkan identitas lahan dan video.
- Asumsi waktu terlihat bersama produktivitas agar kapasitas bawaan tidak dianggap sebagai hasil pengukuran kebun.
- Halaman lahan mempertahankan pengaturan lanjutan untuk mengganti parameter ketika data pengukuran tersedia.
- Halaman hasil dan CSV menyimpan atribusi sumber bersama angka yang digunakan agar riwayat perhitungan dapat diperiksa kembali.

