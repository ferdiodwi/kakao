# Implementasi PRD — CocoaVision 0.5.0

Acuan: `PRD_CocoaVision.md` dan `stitch_cocoavision_android_app/`, 24 Desember 2026. Kode dan APK merupakan prototipe; pengujian perangkat dan penelitian dibedakan dari kompilasi. Tidak ada data kebun, video lapangan, sensus, atau angka akurasi rekaan dalam aplikasi.

## Cakupan sumber

| Kebutuhan | Implementasi |
| --- | --- |
| FR-01–02, FR-21 | Beranda/Kebun/Riwayat/Panduan, Tentang dari header, splash, pendaftaran kebun. Warna, kartu, logo dan foto mengikuti Stitch; font sans Android/Roboto. |
| FR-03–04 | CSV UTF-8/BOM, koma/titik koma, quoted fields/newlines, pemetaan kolom, validasi record, pengelompokan otomatis. ID teks/composite uniqueness; koordinat dekat/identik hanya peringatan. Impor dengan error tidak diaktifkan. |
| FR-05–06 | Peta titik offline, pan/zoom/seleksi, filter blok/baris, daftar berpaginasi, detail ID. Arsip CSV/checksum, diff sebelum konfirmasi pembaruan, versi peta dan snapshot sesi. |
| FR-07–09 | Pilih kebun/blok, Q/T/D wajib tanpa default literatur, konfirmasi cakupan/arah, daftar seluruh baris dan progres berdasarkan data nyata. |
| FR-10–13 | CameraX kanan lalu kiri, GPS opsional, status/metadata aktual, tinjau sebelum menerima. Tanpa fix dapat lanjut setelah konfirmasi. Video eksternal disalin ke internal. Rekam ulang tidak menimpa berkas asli. |
| FR-14–16 | ONNX CPU FP32 dua thread, decode semua frame stride 1, NMS, ByteTrack Kotlin eksperimental terpisah per video, kelas akhir mayoritas/confidence/ID, audit per ID. |
| FR-15 | Frame aktual dan perkiraan total dari metadata; bukan timer progres buatan. Error tidak dianggap nol, cancel dan retry dari awal. |
| FR-17–19 | Tiga kelas kanan/kiri/total, Simpan Hasil Baris, finalisasi hanya setelah semua baris ditinjau. TK dibulatkan satu kali dari total matang blok. Laporan final dikunci. |
| FR-20, FR-22 | Simpan per sisi/sesi secara atomik; riwayat/snapshot, hash model/video/CSV, manifest konfigurasi, versi peta/APK/perangkat dan metrik. |
| FR-23, FR-25 (P1) | Pilih video eksternal; ekspor CSV melalui pemilih lokasi Android, memuat parameter, hasil baris/sisi, metadata, diagnostik dan koordinat snapshot. |

Jalur baru menggunakan `CocoaViewModel`, `GardenFlow`, `HarvestFlow`, dan navigasi baru. Q/T/D tidak diisi profil literatur. Model data/default lama dipertahankan untuk kompatibilitas arsip; riwayat lama ditampilkan baca saja dan tidak diberi snapshot peta baru secara rekaan. Alur aktif tidak menghitung buah per pohon dari GPS.

## Keputusan teknis dan batas

- Repository melanjutkan **AtomicFile + mutex, skema 2; belum memakai Room/SQLite** yang direkomendasikan PRD. Pembacaan skema 1 didukung. Setiap transaksi menjaga entitas lain dan rollback berkas; data gagal dibaca tidak direset otomatis. Kinerja JSON besar perlu diukur sebelum pemakaian luas.
- Pengolahan foreground menjaga layar menyala dan dibatalkan ketika aplikasi masuk latar. Retry memulai video dari awal dan mengganti hasil aktif. Tidak ada background service atau resume pada frame terakhir.
- MediaExtractor/MediaCodec meminta YUV420 flexible tanpa Surface. Warna mengikuti standar/range format, fallback BT.601 limited; rotasi metadata diterapkan. Decoder yang tidak menyediakan YUV menghasilkan error, bukan nol. Format warna, orientasi, jumlah frame, memori dan kesetaraan laptop belum diverifikasi pada OPPO.
- Target 1080p30 ditinjau dari metadata. Kondisi berbeda/tidak diketahui memerlukan pengakuan untuk percobaan; toleransi FPS sementara 29–31 belum merupakan protokol eksperimen final.
- Voting track berbeda dari versi 0.4 yang mengutamakan confidence. Manifest sesi baru mencatat konfigurasi tersebut. Kebijakan dan ambang harus disepakati sebelum eksperimen final.
- Audit ID berupa JSON internal ditautkan dari hasil/CSV. Berkas rekaman lama tetap ada; UI pengelolaan versi rekaman dan ekspor paket penelitian lengkap belum tersedia. CSV laporan tidak memulihkan video/sesi.
- P1 belum dibuat: perkiraan pohon terdekat, overlay kotak pada preview, berbagi langsung melalui chooser, pengarsipan/penghapusan dari UI. Tidak memakai basemap/satelit daring.
- Pelatihan, audit dataset penelitian, evaluasi sensus/mandor, dan pengujian lapangan tidak dilakukan dalam tahap APK ini.

## Bukti verifikasi

Semua log versi 5 ada di `docs/verification/`:

- `unit-tests-v5.txt`: **90 tes lulus**, termasuk CSV, identitas, snapshot, pergantian video, tinjauan, rumus, serialisasi, ekspor dan voting track. Fixture sintetis hanya untuk pengujian.
- `kotlin-compile-v5.txt`: seluruh sumber Android/Compose dikompilasi dengan Kotlin 2.2.20, JVM target 17, SDK 36.
- `model-smoke-v5.txt`: inferensi CPU komputer pada model asli, bentuk tensor dan keluaran finite. Bukan metrik akurasi atau runtime HP.
- `apk-package-v5.txt`, `apk-structure-v5.json`: pengemasan debug, pemeriksaan manifest/model/aset/kelas DEX, tanda tangan dan alignment.

APK disusun dengan compiler dan Android SDK langsung karena Gradle membutuhkan socket yang dibatasi lingkungan. **Tidak disebut keberhasilan `assembleDebug` Gradle.** Proyek Gradle tetap dapat dibuka di Android Studio.

## Uji perangkat yang belum dilakukan

Tidak tersedia emulator dengan system image atau perangkat OPPO untuk sesi ini. Skenario UI/integrasi berikut belum dinyatakan lulus:

1. Instal/update, buka riwayat lama, impor CSV nyata, tutup/buka ulang, pembaruan peta sementara sesi lama tersimpan.
2. Izin kamera/lokasi ditolak, tanpa fix, rotasi/kunci layar, ruang/memori rendah, serta penerimaan hasil CameraX.
3. Video nyata: urutan/jumlah frame, warna, rotasi, ID/kelas, cancel/retry, ganti sisi, tinjauan dan finalisasi.
4. Ukuran model, ms/frame setelah 10 awal, FPS inferensi/pipeline, durasi/suhu; selisih hitungan dengan laptop pada file dan konfigurasi identik.
5. Ekspor/buka laporan, pemutar video, peta, sentuhan, layar portrait/landscape dan ukuran teks besar pada OPPO A60.
6. Evaluasi sensus dan mandor dengan data yang benar-benar dikumpulkan.

Definition of Done penelitian pada PRD belum lengkap hanya karena sumber dan APK berhasil dibuat.
