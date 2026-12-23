package id.ac.cocoavision.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.domain.Observation

@Composable
fun HomeScreen(items: List<Observation>, onNew: () -> Unit, onOpen: (String) -> Unit) {
    Page {
        Text("CATATAN PANEN KAKAO", style = MaterialTheme.typography.labelMedium, color = Cocoa)
        Text("Kenali buahnya.\nRencanakan panennya.", style = MaterialTheme.typography.headlineLarge, color = Forest)
        Text("Lengkapi video kanan dan kiri seluruh baris, lalu hitung buah matang dan kebutuhan tenaga kerja satu lahan.", color = Muted)
        Surface(color = Forest, contentColor = Color.White, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Mulai dari satu blok kebun", style = MaterialTheme.typography.titleLarge)
                Text("Catat lokasi dan waktu pengamatan, lalu masukkan video sisi kanan dan kiri.", style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.FilledTonalButton(
                    onClick = onNew, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Outlined.Add, null)
                    Text("Mulai pengamatan", Modifier.padding(horizontal = 8.dp, vertical = 7.dp))
                }
            }
        }
        if (items.isNotEmpty()) {
            Text("Lanjutkan pengamatan", style = MaterialTheme.typography.titleMedium)
            ObservationItem(items.first()) { onOpen(items.first().id) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Bekal sebelum ke kebun", style = MaterialTheme.typography.titleMedium)
            Text("Rekam kedua sisi dengan urutan pohon yang jelas. Gunakan identitas pohon yang sama meskipun arah berjalan berbalik.", style = MaterialTheme.typography.bodyMedium, color = Muted)
            HorizontalDivider()
            Text("Video tetap di perangkat", style = MaterialTheme.typography.titleSmall)
            Text("Aplikasi menyimpan tautan video dan catatan secara lokal. Pertahankan berkas video di lokasi semula.", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Notice("Hitung setelah seluruh video lengkap", "Video disimpan terlebih dahulu. Setelah semua baris lengkap, mulai penghitungan seluruh lahan. Koordinat pohon bersifat opsional untuk menambahkan rincian per pohon.")
    }
}

@Composable
fun HistoryScreen(items: List<Observation>, onNew: () -> Unit, onOpen: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val filtered = items.filter { "${it.farm} ${it.block}".contains(search.trim(), ignoreCase = true) }
    Page {
        PageHeading("Catatan dari kebun", "Setiap pengamatan merupakan satu blok pada satu waktu panen. Draf tersimpan otomatis.")
        if (items.isEmpty()) {
            Panel {
                Text("Belum ada pengamatan", style = MaterialTheme.typography.titleMedium)
                Text("Mulai dengan mengisi lokasi kebun dan blok yang ingin diamati.", color = Muted)
                PrimaryAction("Buat pengamatan pertama", onNew)
            }
        } else {
            Input(search, { search = it }, "Cari kebun atau blok")
            if (filtered.isEmpty()) Text("Tidak ada catatan yang cocok. Ubah kata pencarian.", color = Muted)
            filtered.forEach { item -> ObservationItem(item) { onOpen(item.id) } }
            SecondaryAction("Buat pengamatan baru", onNew)
        }
    }
}

@Composable
private fun ObservationItem(item: Observation, onClick: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(item.farm, style = MaterialTheme.typography.titleMedium)
                Text("Blok ${item.block} · ${item.rows.size}/${item.expectedRows} baris", style = MaterialTheme.typography.bodyMedium, color = Muted)
                Text(dateLabel(item.createdAt), style = MaterialTheme.typography.bodySmall, color = Muted)
                StatusLabel(item.status)
            }
            Icon(Icons.Outlined.ChevronRight, "Buka pengamatan", Modifier.size(24.dp), tint = Forest)
        }
    }
}

@Composable
fun GuideScreen() {
    val instructions = listOf(
        "Buat pengamatan blok" to "Isi kebun, blok, dan jumlah baris. Aplikasi memakai acuan pemetikan bawaan dengan asumsi waktu yang dijelaskan di formulir. Sumber dan asumsi disimpan dalam pengamatan. Jika tersedia pengukuran kebun, ubah parameter panen pada halaman lahan.",
        "Tambahkan baris dan pohon" to "Beri nama baris yang berbeda dalam satu blok. Jumlah pohon menentukan daftar identitas Pohon 01, Pohon 02, dan seterusnya.",
        "Masukkan video seluruh baris" to "Pilih video dari penyimpanan atau rekam sisi kanan, lalu sisi kiri setiap baris. Video tersimpan tanpa langsung dihitung. Lahan dengan tiga baris membutuhkan enam video sebelum penghitungan dimulai.",
        "Rekam sesuai kemampuan HP" to "Acuan penelitian adalah 1080p dan 30 FPS, tanpa audio. Resolusi dan FPS aktual mengikuti kemampuan kamera HP yang digunakan. GPS dapat diaktifkan jika ingin menyiapkan rincian per pohon; perekaman biasa tidak memerlukan izin lokasi.",
        "Mulai penghitungan seluruh lahan" to "Setelah seluruh video lengkap, pilih Lanjut ke penghitungan seluruh lahan, lalu Mulai hitung seluruh lahan. Sistem memproses setiap video berurutan, menjumlahkan buah matang semua baris, lalu otomatis menampilkan kebutuhan tenaga kerja. Hasil sesi disimpan setelah seluruh video berhasil dihitung.",
        "Tambahkan koordinat jika memerlukan rincian pohon" to "Koordinat bersifat opsional untuk hasil per pohon. Isi atau impor koordinat setiap pohon beserta ketelitiannya. Untuk video dari penyimpanan, impor CSV jejak GPS dengan waktu relatif awal video. Header: time_ms,latitude,longitude,accuracy_m. Jangan mengisi ketelitian dengan angka tebakan.",
        "Periksa pencocokan GPS" to "Pratinjau pada halaman baris memeriksa pengaitan setiap detik tanpa menjalankan model. Geser waktunya untuk melihat kandidat pohon, jarak, dan selisih waktu posisi. Buah yang belum dapat dikaitkan tetap masuk total video dan ditampilkan terpisah. GPS menunjukkan posisi HP; ketelitian yang dilaporkan tidak menjamin kepemilikan buah benar.",
        "Gunakan penanda manual bila GPS ambigu" to "Pada halaman baris, pilih Penanda waktu manual. Tandai awal dan akhir setiap pohon pada kedua video. Mode ini tidak memerlukan koordinat atau jejak GPS. Berganti cara pengaitan menghapus hasil hitungan untuk diproses ulang, sementara video dan penanda tetap tersimpan.",
        "Baca hasil dengan batasannya" to "Hitungan kanan dan kiri akan dijumlahkan tanpa pencocokan buah antarvideo. Buah yang tampak dari kedua sisi dapat terhitung dua kali; buah yang tidak terlihat dapat terlewat. Periksa hasil terhadap sensus manual.",
        "Hitung tenaga kerja dari total blok" to "TK = pembulatan ke atas dari total buah matang ÷ (Q × T × D). Semua baris dalam blok harus selesai sebelum kebutuhan tenaga kerja dihitung. Buah mentah dan busuk tidak masuk beban panen produktif.",
    )
    Page {
        PageHeading("Dari video ke catatan panen", "Panduan pengambilan video dan penyiapan data di CocoaVision.")
        instructions.forEachIndexed { index, (title, body) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${index + 1}. $title", style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
            if (index != instructions.lastIndex) HorizontalDivider()
        }
    }
}

@Composable
fun AboutScreen() {
    Page {
        PageHeading("CocoaVision", "Prototipe penelitian · Versi 0.4.0")
        Text("Pengembangan Sistem Computer Vision Berbasis Deep Learning untuk Estimasi Tenaga Kerja Panen Menggunakan Mobile Android.", style = MaterialTheme.typography.bodyLarge)
        Panel {
            Detail("Komoditas", "Kakao")
            Detail("Tahap aplikasi", "Percobaan deteksi buah dan pengaitan GPS")
            Detail("Model disertakan", "best.onnx, matang, mentah, dan busuk")
            Detail("Pelacakan", "Implementasi Kotlin ByteTrack, eksperimental")
        }
        Notice("Validasi lapangan belum tersedia", "Model diberikan pengguna. Akurasi model, kesesuaian tracker dengan laptop, dan pengaitan per pohon belum diuji pada video kebun. Metrik inferensi ditampilkan setelah video diproses.")
        Text("Penyimpanan lokal", style = MaterialTheme.typography.titleMedium)
        Text("Catatan disimpan di penyimpanan internal aplikasi. Video dibaca dari berkas yang kamu pilih, tanpa diunggah ke server. Menghapus aplikasi akan menghapus catatan lokal. Ekspor catatan dari halaman hasil jika ingin menyimpan salinannya.", color = Muted)
        Text("Batasan GPS", style = MaterialTheme.typography.titleMedium)
        Text("Identitas pohon diperkirakan dari koordinat HP terhadap koordinat pohon yang disimpan. Tidak ada deteksi batang atau pengukuran posisi buah di dunia nyata. Tidak ada pencocokan buah antar sisi.", color = Muted)
    }
}

