package id.ac.cocoavision.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.data.surveyCsv
import id.ac.cocoavision.domain.Observation
import id.ac.cocoavision.domain.Side
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ProcessingScreen(item: Observation, busy: Boolean, accessIssues: List<String>?, onCheck: () -> Unit, onResults: () -> Unit,
    modelChecked: Boolean?, onModelCheck: () -> Unit, onProcess: (Int) -> Unit) {
    var fps by rememberSaveable { mutableStateOf(30) }
    LaunchedEffect(item.id) { onCheck() }
    Page {
        PageHeading("Hitung seluruh lahan", "${item.farm} · Blok ${item.block}")
        Panel {
            CheckLine("Seluruh baris ditambahkan", item.rows.size == item.expectedRows, "${item.rows.size}/${item.expectedRows} baris")
            CheckLine("Video kanan dan kiri seluruh baris", item.isReady, "${item.uploadedVideos}/${item.expectedVideos} video · ${item.rows.count { it.isReady }}/${item.expectedRows} baris lengkap")
            CheckLine("Akses berkas video", accessIssues?.isEmpty() == true, when {
                accessIssues == null && busy -> "Sedang memeriksa berkas…"
                accessIssues == null -> "Belum diperiksa. Tekan periksa ulang."
                accessIssues.isNotEmpty() -> "Ada berkas yang tidak dapat dibaca."
                else -> "Video yang dipilih dapat dibaca."
            })
        }
        accessIssues?.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!item.isReady) Notice("Video lahan belum lengkap", "Lengkapi video kanan dan kiri pada seluruh ${item.expectedRows} baris. Penghitungan belum dapat dimulai.", warning = true)
        Text("Koordinat dan penanda waktu bersifat opsional untuk rincian per pohon. Kebutuhan tenaga kerja dihitung dari total buah matang semua baris.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Panel {
            Text("Model buah best.onnx", style = MaterialTheme.typography.titleMedium)
            Text("Kelas: matang, mentah, busuk. Model dijalankan di HP menggunakan ONNX Runtime.", color = Muted)
            Text(when (modelChecked) { true -> "Model berhasil dimuat dan menjalankan inferensi pada perangkat ini."; false -> "Pemeriksaan model belum berhasil. Lihat pesan kesalahan."; null -> "Model disertakan; belum diuji pada perangkat ini." }, style = MaterialTheme.typography.bodySmall, color = Muted)
            SecondaryAction("Uji model di HP ini", onModelCheck, !busy)
            Text("Pengujian memakai gambar polos untuk memeriksa mesin inferensi. Akurasi buah memerlukan video kakao berlabel.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Text("Frekuensi pembacaan video", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30).forEach { value -> FilterChip(selected = fps == value, onClick = { fps = value }, enabled = !busy, label = { Text("$value FPS") }) }
        }
        Text("Default 30 FPS. Memilih lebih sedikit frame dapat mengubah hasil tracking. Ini frekuensi sampling video, bukan kecepatan inferensi HP.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Notice("Pencocokan GPS masih eksperimental", "Total video mencakup seluruh ID buah yang terhitung. Perkiraan per pohon hanya memakai pengaitan yang cukup jelas menurut aturan jarak dan ketelitian GPS; buah lain dicatat terpisah.", warning = true)
        PrimaryAction("Mulai hitung seluruh lahan", { onProcess(fps) }, !busy && item.isReady && accessIssues?.isEmpty() == true)
        SecondaryAction("Periksa ulang berkas", onCheck, !busy)
        PrimaryAction("Lihat ringkasan pengamatan", onResults, !busy)
    }
}

@Composable
private fun CheckLine(title: String, complete: Boolean, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (complete) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            if (complete) "Lengkap" else "Belum lengkap", tint = if (complete) Forest else Muted)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
fun ResultsScreen(item: Observation, busy: Boolean, onSave: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            exporting = true
            feedback = null
            try {
                val csv = surveyCsv(item)
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri) ?: error("Lokasi ekspor tidak dapat dibuka.")
                    output.bufferedWriter(Charsets.UTF_8).use { it.write('\uFEFF'.toString()); it.write(csv) }
                }
                feedback = "Catatan CSV berhasil diekspor ke lokasi yang dipilih."
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                feedback = "Ekspor belum berhasil. ${error.message.orEmpty()}"
            } finally { exporting = false }
        }
    }
    val total = item.totalCounts
    Page {
        PageHeading(item.farm, "Blok ${item.block} · ${dateLabel(item.createdAt)}")
        Panel {
            Text("Buah matang seluruh blok", style = MaterialTheme.typography.titleMedium)
            Text(total?.ripe?.let { "$it buah" } ?: "Belum tersedia", style = MaterialTheme.typography.headlineMedium, color = Forest)
            HorizontalDivider()
            Text("Kebutuhan tenaga kerja", style = MaterialTheme.typography.titleMedium)
            val workers = total?.let { runCatching { item.parameters.workersFor(it.ripe) }.getOrNull() }
            Text(workers?.let { "$it orang" } ?: "Belum dapat dihitung", style = MaterialTheme.typography.titleLarge, color = Cocoa)
            if (item.parameters.productivityReference != null) Text("Estimasi memakai acuan literatur sementara. Sumber dan asumsi tercantum di bawah.", color = Muted, style = MaterialTheme.typography.bodySmall)
            if (total == null) Text("Menunggu hasil deteksi lengkap dari semua baris.", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Notice("Penjumlahan dua sisi", "Hitungan kanan dan kiri dijumlahkan tanpa pencocokan antarvideo. Buah yang terlihat dari kedua sisi berpotensi terhitung dua kali.", warning = true)
        if (item.rows.any { it.assignmentMode == id.ac.cocoavision.domain.AssignmentMode.GPS }) {
            Notice("Hasil per pohon adalah perkiraan GPS", "GPS menunjukkan posisi kamera. Pengaitan buah ke pohon belum divalidasi terhadap sensus. Total baris juga mencakup buah yang belum dapat dikaitkan ke pohon tertentu.", warning = true)
        }
        Text("Rincian hasil setiap baris", style = MaterialTheme.typography.titleMedium)
        if (item.rows.isEmpty()) Text("Tambahkan baris dan video untuk mulai menyiapkan pengamatan.", color = Muted)
        item.rows.forEach { row ->
            Panel {
                Text(row.name, style = MaterialTheme.typography.titleMedium)
                Text("Matang per baris: ${row.totalCounts?.ripe?.let { "$it buah" } ?: "belum tersedia"}", color = Forest)
                Side.entries.forEach { side -> row.video(side)?.analysis?.let { analysis ->
                    Text("${side.label}: ${analysis.total.ripe} matang · ${analysis.total.unripe} mentah · ${analysis.total.rotten} busuk", style = MaterialTheme.typography.bodyMedium)
                    Text("Belum terkait pohon: ${analysis.unassigned.ripe} matang · ${analysis.unassigned.unripe} mentah · ${analysis.unassigned.rotten} busuk", style = MaterialTheme.typography.bodySmall, color = Cocoa)
                    if (row.assignmentMode == id.ac.cocoavision.domain.AssignmentMode.GPS) {
                        Text("${analysis.uncertainGpsFrames} frame dengan pengaitan GPS belum jelas", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    analysis.gpsStatusFrames.filterKeys { it != id.ac.cocoavision.domain.GpsMatchStatus.CLEAR_NEAREST }.forEach { (status, frames) ->
                        Text("${gpsStatusLabel(status)}: $frames frame", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                } }
                HorizontalDivider()
                for (tree in 1..row.treeCount) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pohon %02d".format(tree), style = MaterialTheme.typography.titleSmall)
                        Side.entries.forEach { side ->
                            val video = row.video(side)
                            val segment = video?.segments?.firstOrNull { it.treeNumber == tree }
                            val count = video?.analysis?.perTree?.get(tree) ?: video?.counts?.get(tree)
                            val detail = when {
                                video == null -> "video belum dipilih"
                                video.analysis != null && count == null -> "lokasi pohon belum teramati dengan jelas"
                                row.assignmentMode == id.ac.cocoavision.domain.AssignmentMode.GPS && video.gpsSamples.isEmpty() -> "jejak GPS belum ada"
                                segment == null && row.assignmentMode == id.ac.cocoavision.domain.AssignmentMode.MANUAL -> "belum ditandai"
                                count == null -> "belum diproses"
                                else -> "${count.ripe} matang · ${count.unripe} mentah · ${count.rotten} busuk"
                            }
                            Text("${side.label}: $detail", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        row.countsForTree(tree)?.let { Text("Total matang: ${it.ripe} buah", color = Forest) }
                    }
                    if (tree != row.treeCount) HorizontalDivider()
                }
            }
        }
        Text("Dasar perhitungan", style = MaterialTheme.typography.titleMedium)
        Text("Q = ${decimalLabel(item.parameters.productivity)} buah/jam\nT = ${decimalLabel(item.parameters.hoursPerDay)} jam/hari\nD = ${item.parameters.targetDays} hari", color = Muted)
        item.parameters.productivityReference?.let { reference ->
            Text("Acuan produktivitas: ${reference.title}. ${reference.page}.", style = MaterialTheme.typography.bodySmall, color = Muted)
            Text("Q dikonversi dari ${reference.podsPerPersonDay} buah/orang/hari dengan asumsi ${decimalLabel(reference.assumedHoursPerDay)} jam acuan. Ini acuan pemetikan sementara, bukan rata-rata mayoritas pekerja atau hasil pengukuran kebun ini.", style = MaterialTheme.typography.bodySmall, color = Muted)
            TextButton(onClick = {
                try { uriHandler.openUri(reference.url) }
                catch (_: Exception) { feedback = "Sumber belum dapat dibuka. Tautannya tersedia pada ekspor CSV." }
            }) { Text("Buka sumber acuan") }
        }
        Text("TK = ceil(total matang blok ÷ (Q × T × D))", style = MaterialTheme.typography.bodyMedium)
        Text("Hanya buah matang yang masuk rumus tenaga kerja. Buah mentah dan busuk ditampilkan sebagai informasi.", style = MaterialTheme.typography.bodySmall, color = Muted)
        item.rows.forEach { row -> Side.entries.forEach { side -> row.video(side)?.analysis?.let { analysis ->
            val metrics = analysis.metrics
            Panel {
                Text("Kinerja ${row.name} · ${side.label.lowercase()}", style = MaterialTheme.typography.titleMedium)
                Text("${metrics.processedFrames} frame diproses · ${metrics.skippedFrames} gagal dibaca · sampling ${metrics.samplingFps} FPS", style = MaterialTheme.typography.bodySmall, color = Muted)
                Detail("Rata-rata inferensi (10 frame awal diabaikan)", metrics.meanInferenceMs?.let { "${decimalLabel(it)} ms/frame (${metrics.timedFrames} frame diukur)" } ?: "Belum cukup frame setelah pemanasan.")
                Detail("FPS inferensi", metrics.inferenceFps?.let(::decimalLabel) ?: "Belum tersedia")
                Detail("FPS keseluruhan pengolahan", metrics.endToEndFps?.let(::decimalLabel) ?: "Belum tersedia")
                Detail("Ukuran model", "${decimalLabel(metrics.modelBytes / 1_000_000.0)} MB")
            }
        } } }
        feedback?.let { Text(it, color = Forest) }
        PrimaryAction("Simpan catatan ke Riwayat", enabled = !busy && !exporting, onClick = {
            onSave { feedback = "Catatan sudah tersimpan di Riwayat." }
        })
        SecondaryAction(if (exporting) "Mengekspor catatan…" else "Ekspor catatan CSV", enabled = !busy && !exporting, onClick = {
            exporter.launch("cocoavision-${item.id.take(8)}.csv")
        })
    }
}

