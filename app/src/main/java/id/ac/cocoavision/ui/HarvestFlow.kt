package id.ac.cocoavision.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.PendingVideo
import id.ac.cocoavision.domain.*
import id.ac.cocoavision.inference.AnalysisProgress

const val COUNTING_LIMIT = "Hitungan kanan + kiri tanpa pencocokan buah antarvideo. Buah dapat terhitung dua kali, terlewat karena tertutup, atau mendapat ID baru saat tracking terputus. Hasil perlu dibandingkan dengan sensus manual."

@Composable
fun HarvestPlan(gardens: List<Garden>, sessions: List<Observation>, initialGarden: String?, initialBlock: String?, busy: Boolean, add: () -> Unit, resume: (String) -> Unit, create: (String, String, HarvestParameters) -> Unit) {
    val active = gardens.filter { it.archivedAt == null && it.activeMap != null }
    if (active.isEmpty()) { Page { PageHeading("Rencana panen"); Notice("Tambahkan kebun terlebih dahulu", "Impor CSV pemetaan agar cakupan blok dan baris tersedia."); PrimaryAction("Tambah Kebun", add, !busy) }; return }
    var gardenId by rememberSaveable { mutableStateOf(initialGarden?.takeIf { id -> active.any { it.id == id } } ?: active.first().id) }
    val garden = active.firstOrNull { it.id == gardenId } ?: active.first()
    val map = requireNotNull(garden.activeMap)
    var block by rememberSaveable(map.id) { mutableStateOf(initialBlock?.takeIf { it in map.blocks } ?: map.blocks.first()) }
    var checked by rememberSaveable(map.id, block) { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    var t by rememberSaveable { mutableStateOf("") }
    var d by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val existing = sessions.firstOrNull { it.gardenId == garden.id && it.block == block && it.mapVersionId == map.id && it.finalReport == null && it.archivedAt == null }
    val trees = map.trees.filter { it.block == block }
    Page {
        PageHeading("Rencana perekaman", "Pilih blok. Rekam seluruh baris sekarang, proses nanti.")
        Panel {
            Text("Lokasi pemindaian", style = MaterialTheme.typography.titleMedium)
            Choice("Kebun", garden.name, active.map { "${it.name} · ${it.id.take(6)}" }, !busy) { selection -> gardenId = active.first { "${it.name} · ${it.id.take(6)}" == selection }.id }
            Choice("Blok", block, map.blocks, !busy) { block = it }
            GardenStats(1, map.rows(block).size, trees.size)
            Text("Menggunakan peta v${map.version}. Semua baris pada blok ini masuk cakupan pengamatan.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Panel {
            Text("Parameter tenaga kerja", style = MaterialTheme.typography.titleMedium)
            Text("Isi berdasarkan pengukuran atau kondisi kerja kebun. Tidak ada nilai otomatis.", color = Muted, style = MaterialTheme.typography.bodyMedium)
            Input(q, { q = it; error = null }, "Produktivitas Q *", "buah / orang / jam", KeyboardType.Decimal, enabled = !busy)
            Input(t, { t = it; error = null }, "Jam kerja efektif T *", "jam / hari · maksimal 24", KeyboardType.Decimal, enabled = !busy)
            Input(d, { d = it; error = null }, "Target penyelesaian D *", "hari · bilangan bulat positif", KeyboardType.Number, enabled = !busy)
        }
        existing?.let { old -> Panel {
            Text("Pengamatan blok masih tersimpan", style = MaterialTheme.typography.titleMedium)
            Text("${dateLabel(old.createdAt)} · ${old.uploadedVideos}/${old.expectedVideos} video", color = Muted)
            Text("Parameter sesi tersimpan: Q ${decimalLabel(old.parameters.productivity)}, T ${decimalLabel(old.parameters.hoursPerDay)}, D ${old.parameters.targetDays}.", color = Muted, style = MaterialTheme.typography.bodySmall)
            PrimaryAction("Lanjutkan Pengamatan Tersimpan", { resume(old.id) }, !busy)
        } }
        Notice("Periksa urutan lintasan", "Kanan: pohon awal → akhir. Kiri: pohon akhir → awal. Jika CSV tidak memuat urutan, tentukan titik awal dan akhir di lapangan dari daftar ID; urutan geografis tidak ditebak.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked, { checked = it }, enabled = !busy)
            Text("Cakupan blok dan arah lintasan sudah saya periksa.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PrimaryAction(if (existing == null) "Mulai Rekam Blok" else "Buat Pengamatan Baru", {
            val parameters = HarvestParameters(parseDecimal(q) ?: Double.NaN, parseDecimal(t) ?: Double.NaN, d.trim().toIntOrNull() ?: 0)
            error = parameters.validate()
            if (error == null) create(garden.id, block, parameters)
        }, !busy && checked, Icons.AutoMirrored.Outlined.ArrowForward)
    }
}

@Composable
fun SurveyRows(session: Observation, busy: Boolean, open: (RowSurvey) -> Unit, finish: () -> Unit, queue: () -> Unit, anotherBlock: () -> Unit) {
    Page {
        Panel {
            Text(session.farm, style = MaterialTheme.typography.bodySmall, color = Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Blok ${session.block}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                StatusLabel("${session.completedRows}/${session.expectedRows} selesai")
            }
            Text("${session.snapshotTrees.size} pohon terpetakan · Peta v${session.mapVersionNumber ?: "lama"}", color = Muted, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { if (session.expectedRows > 0) session.completedRows.toFloat() / session.expectedRows else 0f }, modifier = Modifier.fillMaxWidth())
        }
        if (session.snapshotTrees.isNotEmpty()) MapPlot(session.snapshotTrees)
        if (session.finalReport == null) {
            Notice("Kumpulkan rekaman terlebih dahulu", "Simpan kanan–kiri setiap baris, lalu lanjutkan blok lain. Setelah perekaman selesai, jalankan antrean lintas blok dari Beranda.")
            SecondaryAction("Rekam Blok Lain", anotherBlock, !busy)
            PrimaryAction("Buka Antrean Pengolahan", queue, !busy, Icons.Outlined.PlayArrow)
        }
        Text("Daftar baris pohon", style = MaterialTheme.typography.titleLarge)
        session.rows.forEach { row ->
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Baris ${row.name}", style = MaterialTheme.typography.titleMedium); Text("${row.treeCount} pohon", color = Muted, style = MaterialTheme.typography.bodySmall) }
                    StatusLabel(row.workflowStatus)
                }
                Row(Modifier.fillMaxWidth().background(Paper, MaterialTheme.shapes.small).padding(12.dp)) {
                    Side.entries.forEach { side ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Sisi ${side.label}", style = MaterialTheme.typography.bodySmall, color = Muted)
                            Text(if (row.video(side) != null) "✓ Tersimpan" else "○ Belum direkam", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (row.totalCounts != null) SecondaryAction("Lihat Hasil", { open(row) }, !busy)
                else PrimaryAction(if (row.isReady) "Lihat Rekaman" else if (row.right == null) "Mulai Rekam" else "Lanjutkan Rekam", { open(row) }, !busy, Icons.Outlined.Videocam)
                row.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
        PrimaryAction(if (session.finalReport != null) "Lihat Laporan Blok" else "Selesaikan Blok", finish, !busy && (session.canFinalize || session.finalReport != null), Icons.Outlined.TaskAlt)
        if (!session.canFinalize && session.finalReport == null) Text("Simpan hasil setiap baris terlebih dahulu agar laporan blok dapat diselesaikan.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun RecordingPreparation(session: Observation, row: RowSurvey, side: Side, busy: Boolean, record: () -> Unit, upload: (Uri) -> Unit, results: () -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(upload) }
    var replace by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun guarded(action: () -> Unit) { if (row.video(side) != null) { pendingAction = action; replace = true } else action() }
    Page {
        PageHeading("Persiapan perekaman", "${session.farm} · Blok ${session.block} · Baris ${row.name}")
        Panel {
            Text("Rekam sisi ${side.label.lowercase()}", style = MaterialTheme.typography.titleLarge, color = Forest)
            Text("${row.treeCount} pohon terpetakan dalam baris ini.")
            Text(if (side == Side.RIGHT) "Lintasan kanan: awal → akhir" else "Lintasan kiri: akhir → awal", fontWeight = FontWeight.SemiBold)
            val ordered = row.mappedTrees.takeIf { it.all { tree -> tree.order != null } }
            if (ordered != null && ordered.isNotEmpty()) {
                val first = if (side == Side.RIGHT) ordered.first().code else ordered.last().code
                val last = if (side == Side.RIGHT) ordered.last().code else ordered.first().code
                Text("Pohon $first → $last", color = Muted)
            } else Text("Urutan belum lengkap pada CSV. Gunakan titik awal dan akhir yang sudah diperiksa di lapangan.", color = Muted)
        }
        Panel {
            Text("Sebelum merekam", style = MaterialTheme.typography.titleMedium)
            listOf("Bersihkan lensa dan gunakan posisi HP yang stabil.", "Berjalan perlahan sepanjang satu sisi baris, buah terlihat jelas.", "Rekam seluruh cakupan baris tanpa berpindah ke baris lain.", "Target video 1080p, 30 FPS; metadata aktual akan diperiksa.").forEachIndexed { index, text -> Text("${index + 1}. $text", style = MaterialTheme.typography.bodyMedium) }
        }
        Notice("GPS sebagai dokumentasi", "Lokasi perekam boleh disertakan. GPS tidak menentukan pemilik buah per pohon dan tidak mengubah hitungan baris.")
        if (row.isReady) {
            Notice("Dua sisi sudah tersimpan", "Kamu dapat mengolah pasangan video ini atau mengganti rekamannya. Hasil yang lama akan dibatalkan jika video diganti.")
            PrimaryAction(if (row.totalCounts != null) "Lihat Hasil Baris" else "Proses Kedua Video", results, !busy, Icons.Outlined.Analytics)
        }
        PrimaryAction("${if (row.video(side) != null) "Rekam Ulang" else "Mulai Rekam"} Sisi ${side.label}", { guarded(record) }, !busy, Icons.Outlined.Videocam)
        SecondaryAction("Pilih Video dari Perangkat", { guarded { picker.launch(arrayOf("video/*")) } }, !busy)
        row.video(side)?.let { video -> Panel { Text("Rekaman aktif", style = MaterialTheme.typography.titleMedium); Text(video.name); VideoMetadata(video) } }
    }
    if (replace) AlertDialog(onDismissRequest = { replace = false }, title = { Text("Ganti video sisi ${side.label.lowercase()}?") },
        text = { Text("Hasil pengolahan sisi ini dan tinjauan baris akan dibatalkan setelah video pengganti disimpan. Berkas asli tetap diarsipkan.") },
        confirmButton = { TextButton({ replace = false; pendingAction?.invoke() }) { Text("Lanjutkan") } }, dismissButton = { TextButton({ replace = false }) { Text("Batal") } })
}

@Composable
fun VideoMetadata(video: VideoSurvey) {
    Text("${video.width} × ${video.height} · ${video.frameRate?.let { "${decimalLabel(it)} FPS" } ?: "FPS tidak tersedia"} · ${timeLabel(video.durationMs)}", color = Muted, style = MaterialTheme.typography.bodySmall)
    Text("Rotasi ${video.rotationDegrees}° · ${video.gpsSamples.size} sampel GPS · ${video.gpsStatus.replace('_', ' ')}", color = Muted, style = MaterialTheme.typography.bodySmall)
}

@Composable
fun ReviewRecording(pending: PendingVideo?, session: Observation?, row: RowSurvey?, busy: Boolean, save: () -> Unit, retake: () -> Unit) {
    if (pending == null || session == null || row == null) { Page { Notice("Rekaman belum tersedia", "Pilih atau rekam video kembali."); SecondaryAction("Kembali", retake) }; return }
    var prepared by remember(pending.video.uri) { mutableStateOf(false) }
    val v = pending.video
    val target = minOf(v.width, v.height) == 1080 && maxOf(v.width, v.height) == 1920 && v.frameRate?.let { it in 29.0..31.0 } == true
    var acknowledge by rememberSaveable(v.uri) { mutableStateOf(false) }
    Page {
        PageHeading("Tinjau rekaman", "Baris ${row.name} · Sisi ${pending.side.label.lowercase()}")
        VideoPreview(v, onPrepared = { prepared = it })
        Panel {
            Text("Informasi rekaman", style = MaterialTheme.typography.titleMedium)
            Text("${session.farm} · Blok ${session.block}")
            Text(v.name)
            VideoMetadata(v)
        }
        if (!target) {
            Notice("Periksa standar video", "Metadata belum menunjukkan target 1080p, 30 FPS. Video ini dapat dipakai untuk percobaan, tetapi kondisi aktual harus dicatat dalam evaluasi.", warning = true)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(acknowledge, { acknowledge = it }); Text("Saya menerima kondisi video ini untuk percobaan.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) }
        }
        Notice("Pastikan cakupan lengkap", "Periksa baris, sisi, arah berjalan, dan ketajaman buah sebelum menyimpan. Penyimpanan belum menjalankan deteksi.")
        PrimaryAction("Simpan Rekaman", save, !busy && prepared && (target || acknowledge), Icons.Outlined.Check)
        SecondaryAction("Ulangi / Ganti Rekaman", retake, !busy)
    }
}

@Composable
fun ProcessingView(row: RowSurvey, busy: Boolean, progress: AnalysisProgress?, start: () -> Unit, cancel: () -> Unit, results: () -> Unit) {
    var rerun by remember { mutableStateOf(false) }
    Page {
        PageHeading("Pengolahan video", "Baris ${row.name} · seluruh frame diproses di HP.")
        Panel {
            Icon(Icons.Outlined.Analytics, null, Modifier.size(48.dp), tint = Forest)
            Text(if (busy) "Sedang mengolah…" else if (row.totalCounts != null) "Pengolahan selesai" else "Siap mengolah dua sisi", style = MaterialTheme.typography.titleLarge)
            if (progress != null) {
                Text("Video ${progress.videoIndex}/${progress.videoCount} · Sisi ${progress.side}")
                Text(progress.phase, color = Forest, style = MaterialTheme.typography.bodyMedium)
                if (progress.frames > 0) {
                    LinearProgressIndicator(progress = { progress.overallFraction }, modifier = Modifier.fillMaxWidth())
                    Text("${progress.frame} frame diproses · perkiraan ${progress.frames} frame", color = Muted)
                } else LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Menyiapkan model atau menyimpan hasil…", color = Muted) }
            else Text("Kanan lalu kiri, dengan ID pelacakan baru pada setiap video.", color = Muted)
            Side.entries.forEach { side -> Text("${side.label}: ${row.video(side)?.analysis?.let { "${it.metrics.processedFrames} frame selesai" } ?: "menunggu pengolahan"}", style = MaterialTheme.typography.bodyMedium) }
        }
        if (busy) {
            Notice("Tetap di halaman ini", "Biarkan layar menyala selama pengolahan. Jika aplikasi ditinggalkan atau proses dibatalkan, jalankan ulang dari awal; hasil belum lengkap tidak dianggap nol.")
            SecondaryAction("Batalkan Pengolahan", cancel)
        } else if (row.totalCounts != null) {
            PrimaryAction("Tinjau Hasil Baris", results)
            SecondaryAction("Proses Ulang dari Awal", { rerun = true })
        }
        else {
            row.lastError?.let { Notice("Pengolahan belum berhasil", it, warning = true) }
            PrimaryAction(if (row.lastError != null) "Coba Lagi dari Awal" else "Mulai Pengolahan", start, row.isReady)
        }
    }
    if (rerun) AlertDialog(onDismissRequest = { rerun = false }, title = { Text("Proses ulang kedua video?") }, text = { Text("Hasil dan tinjauan baris sebelumnya akan diganti oleh pengolahan baru. Penghitungan dimulai dari awal tanpa menambahkan ID dari proses lama.") },
        confirmButton = { TextButton({ rerun = false; start() }) { Text("Proses Ulang") } }, dismissButton = { TextButton({ rerun = false }) { Text("Batal") } })
}

@Composable
fun CountTable(right: FruitCounts, left: FruitCounts) {
    val total = right + left
    Panel {
        Text("Rincian per sisi", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth()) { listOf("Kategori", "Kanan", "Kiri", "Total").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium) } }
        HorizontalDivider()
        listOf(listOf("Matang", right.ripe, left.ripe, total.ripe), listOf("Mentah", right.unripe, left.unripe, total.unripe), listOf("Busuk", right.rotten, left.rotten, total.rotten)).forEach { cells ->
            Row(Modifier.fillMaxWidth()) { cells.forEach { Text(it.toString(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}

@Composable
fun RowResults(session: Observation, row: RowSurvey, busy: Boolean, save: () -> Unit, back: () -> Unit, change: (Side) -> Unit, retry: () -> Unit) {
    val right = row.right?.analysis; val left = row.left?.analysis
    if (right == null || left == null) { Page { Notice("Hasil belum lengkap", "Kedua sisi harus berhasil diolah."); SecondaryAction("Kembali ke baris", back) }; return }
    val total = right.total + left.total
    Page {
        PageHeading("Hasil Baris ${row.name}", "${session.farm} · Blok ${session.block}")
        StatusLabel(if (row.reviewedAt != null) "Hasil tersimpan" else "Perlu ditinjau")
        Surface(color = Leaf, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("BUAH MATANG", style = MaterialTheme.typography.labelLarge, color = Forest)
                Text(total.ripe.toString(), style = MaterialTheme.typography.displayMedium, color = Forest, fontWeight = FontWeight.Bold)
                Text("Total sisi kanan dan kiri", color = Forest)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f)) { Text("Mentah", color = Muted); Text(total.unripe.toString(), style = MaterialTheme.typography.headlineMedium) }
            Panel(Modifier.weight(1f)) { Text("Busuk", color = Muted); Text(total.rotten.toString(), style = MaterialTheme.typography.headlineMedium) }
        }
        CountTable(right.total, left.total)
        Notice("Batasan penghitungan", COUNTING_LIMIT, warning = true)
        Panel {
            Text("Catatan pengolahan", style = MaterialTheme.typography.titleMedium)
            Side.entries.forEach { side -> row.video(side)?.let { video -> video.analysis?.let { analysis ->
                Text("Sisi ${side.label}", fontWeight = FontWeight.SemiBold)
                VideoMetadata(video)
                val m = analysis.metrics
                Text("${m.processedFrames} frame · stride ${m.frameStride} · model ${decimalLabel(m.modelBytes / 1_048_576.0)} MB", style = MaterialTheme.typography.bodySmall, color = Muted)
                Text("Inferensi: ${m.meanInferenceMs?.let { "${decimalLabel(it)} ms/frame" } ?: "belum cukup frame setelah 10 awal"}\nFPS inferensi: ${m.inferenceFps?.let(::decimalLabel) ?: "—"} · FPS pipeline: ${m.pipelineFps?.let(::decimalLabel) ?: "—"}", style = MaterialTheme.typography.bodySmall, color = Muted)
            } } }
            Text("ByteTrack Kotlin eksperimental · kelas akhir: mayoritas deteksi, seri confidence lalu ID kelas terkecil.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (session.finalReport == null) {
            PrimaryAction("Simpan Hasil Baris", save, !busy && row.reviewedAt == null, Icons.Outlined.Save)
            SecondaryAction("Kembali ke Daftar Baris", back, !busy)
            Side.entries.forEach { side -> TextButton({ change(side) }, enabled = !busy) { Text("Ganti rekaman sisi ${side.label.lowercase()}") } }
            TextButton(retry, enabled = !busy) { Text("Proses ulang kedua sisi") }
        } else SecondaryAction("Kembali ke Laporan", back)
    }
}

@Composable
fun BlockReport(session: Observation, busy: Boolean, finish: () -> Unit, export: () -> Unit, rows: () -> Unit, openRow: (String) -> Unit) {
    if (session.mapVersionId == null) { LegacyReport(session, export); return }
    val final = session.finalReport
    val counts = final?.counts ?: session.totalCounts
    var confirm by remember { mutableStateOf(false) }
    Page {
        PageHeading(if (final != null) "Hasil estimasi tenaga kerja" else "Tinjau laporan blok", "${session.farm} · Blok ${session.block}")
        if (final == null) Notice("Draf — belum final", "${session.completedRows}/${session.expectedRows} baris telah diperiksa dan disimpan. Estimasi final tersedia setelah semua baris selesai.", warning = true)
        Surface(color = Forest, contentColor = Color.White, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ESTIMASI TENAGA KERJA", style = MaterialTheme.typography.labelLarge)
                Text(final?.let { "${it.workers} orang" } ?: "Belum final", style = MaterialTheme.typography.headlineLarge)
                Text("${counts?.ripe?.toString() ?: "—"} buah matang · ${session.expectedRows} baris · ${session.snapshotTrees.size} pohon terpetakan", style = MaterialTheme.typography.bodyMedium)
            }
        }
        counts?.let { Panel { Text("Total deteksi blok", style = MaterialTheme.typography.titleMedium); Text("${it.ripe} matang · ${it.unripe} mentah · ${it.rotten} busuk") } }
        Panel {
            Text("Dasar perhitungan", style = MaterialTheme.typography.titleMedium)
            val p = session.parameters
            Detail("Q · produktivitas", "${decimalLabel(p.productivity)} buah / orang / jam")
            Detail("T · jam kerja efektif", "${decimalLabel(p.hoursPerDay)} jam / hari")
            Detail("D · target penyelesaian", "${p.targetDays} hari")
            session.parameterNote?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider()
            Text("TK = ceil(total matang / (Q × T × D))", fontWeight = FontWeight.SemiBold)
            final?.let { Text("ceil(${it.counts.ripe} / (${decimalLabel(p.productivity)} × ${decimalLabel(p.hoursPerDay)} × ${p.targetDays})) = ${it.workers} orang", color = Forest) }
        }
        Panel {
            Text("Rekap hasil per baris", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth()) { listOf("Baris", "Matang", "Mentah", "Busuk").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium) } }
            session.rows.forEach { row ->
                val count = row.totalCounts
                TextButton({ openRow(row.id) }, Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    listOf(row.name, count?.ripe, count?.unripe, count?.rotten).forEach { Text(it?.toString() ?: "—", Modifier.weight(1f), color = Ink) }
                }
            }
        }
        Notice("Interpretasi hasil", COUNTING_LIMIT, warning = true)
        Panel {
            Text("Jejak data", style = MaterialTheme.typography.titleMedium)
            Text("Sesi ${session.id}\nPeta v${session.mapVersionNumber ?: "tidak tercatat pada versi lama"}\nDibuat ${dateLabel(session.createdAt)}", style = MaterialTheme.typography.bodySmall, color = Muted)
            final?.let { Text("Difinalkan ${dateLabel(it.finalizedAt)}", style = MaterialTheme.typography.bodySmall, color = Muted) }
            Text("Model SHA-256: ${session.modelId ?: "tidak tercatat"}\nKonfigurasi: ${session.configId ?: "versi lama"}", style = MaterialTheme.typography.bodySmall, color = Muted)
            Text("Aplikasi ${session.appVersion ?: "tidak tercatat"}\n${session.deviceInfo.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (final == null) PrimaryAction("Simpan Hasil Blok", { confirm = true }, !busy && session.canFinalize, Icons.Outlined.Save)
        else PrimaryAction("Ekspor Laporan CSV", export, !busy, Icons.Outlined.FileDownload)
        SecondaryAction(if (final == null) "Kembali ke Daftar Baris" else "Lihat Semua Baris", rows, !busy)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Selesaikan laporan blok?") }, text = { Text("Hasil dan parameter sesi ini akan dikunci. Untuk pengamatan berikutnya, buat sesi baru.") },
        confirmButton = { TextButton({ confirm = false; finish() }) { Text("Simpan Final") } }, dismissButton = { TextButton({ confirm = false }) { Text("Periksa Lagi") } })
}

@Composable
private fun LegacyReport(session: Observation, export: () -> Unit) {
    Page {
        PageHeading("Riwayat versi lama", "${session.farm} · Blok ${session.block}")
        Notice("Arsip sebelum alur pemetaan CSV", "Data lama dipertahankan sebagai catatan baca saja. Sesi ini tidak memiliki snapshot peta dan aturan tinjauan versi baru. Mulai pengamatan baru untuk alur PRD saat ini.", warning = true)
        Text(dateLabel(session.createdAt), color = Muted)
        session.rows.forEach { row -> Panel {
            Text("Baris ${row.name}", style = MaterialTheme.typography.titleMedium)
            Text(row.totalCounts?.let { "${it.ripe} matang · ${it.unripe} mentah · ${it.rotten} busuk" } ?: "Hasil belum tersedia")
            Side.entries.forEach { side -> row.video(side)?.let { Text("${side.label}: ${it.name}", color = Muted, style = MaterialTheme.typography.bodySmall) } }
        } }
        val p = session.parameters
        Text("Parameter tersimpan: Q ${decimalLabel(p.productivity)} buah/orang/jam · T ${decimalLabel(p.hoursPerDay)} jam/hari · D ${p.targetDays} hari", color = Muted)
        p.productivityReference?.let { Text("Acuan pada versi lama: ${it.title}. ${it.page}. ${it.url}", color = Muted, style = MaterialTheme.typography.bodySmall) }
        PrimaryAction("Ekspor Catatan Lama", export, icon = Icons.Outlined.FileDownload)
    }
}

@Composable
fun SessionHistory(sessions: List<Observation>, open: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Semua") }
    Page {
        PageHeading("Riwayat", "Pengamatan tersimpan di perangkat ini.")
        Choice("Tampilkan", filter, listOf("Semua", "Selesai", "Draf")) { filter = it }
        val selected = sessions.filter { when (filter) { "Selesai" -> it.finalReport != null; "Draf" -> it.finalReport == null; else -> true } }
        if (selected.isEmpty()) Notice("Belum ada riwayat", "Sesi yang kamu buat dan laporan yang disimpan akan muncul di sini.")
        selected.forEach { session -> Panel {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(session.farm, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); StatusLabel(if (session.mapVersionId == null) "Versi lama" else session.status) }
            Text("Blok ${session.block} · ${dateLabel(session.createdAt)}", color = Muted, style = MaterialTheme.typography.bodySmall)
            session.finalReport?.let { Text("${it.counts.ripe} buah matang · ${it.workers} orang", color = Forest, fontWeight = FontWeight.SemiBold) }
                ?: Text("${session.completedRows}/${session.expectedRows} baris ditinjau", color = Muted)
            SecondaryAction(if (session.finalReport != null || session.mapVersionId == null) "Lihat Detail" else "Lanjutkan Pengamatan", { open(session.id) })
        } }
    }
}

@Composable
fun ProductGuide(about: Boolean = false) {
    Page {
        if (about) {
            BrandImage("logo", Modifier.size(96.dp).align(Alignment.CenterHorizontally))
            PageHeading("CocoaVision", "Prototipe Android · versi 0.6.0")
            Panel {
                Text("Pengembangan Sistem Computer Vision Berbasis Deep Learning untuk Estimasi Tenaga Kerja Panen Menggunakan Mobile Android (Kakao).")
                Text("Kotlin · Jetpack Compose · YOLOv8 ONNX · ByteTrack Kotlin eksperimental", color = Muted, style = MaterialTheme.typography.bodyMedium)
                Text("Model: best.onnx. Kelas: 0 matang, 1 mentah, 2 busuk. Seluruh deteksi dan penyimpanan dilakukan secara lokal.", color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
            Notice("Status penelitian", "Belum ada hasil validasi lapangan atau klaim akurasi dari aplikasi ini. Uji perangkat, sensus manual, dan perbandingan laptop tetap diperlukan.", warning = true)
        } else {
            PageHeading("Panduan", "Dari pemetaan kebun sampai estimasi panen.")
            listOf(
                "1. Petakan kebun" to "Catat pohon di SW Maps. Ekspor CSV UTF-8 dengan blok, baris, ID pohon, latitude, longitude. Tambahkan urutan pohon dan ketelitian GPS jika tersedia.",
                "2. Impor data kebun" to "Buka Kebun → Tambah Kebun. Pilih CSV, cocokkan kolom, periksa kesalahan dan peringatan. ID pohon harus unik dalam kombinasi blok dan baris.",
                "3. Buat rencana perekaman" to "Pilih kebun dan blok. Isi Q dalam buah/orang/jam, T dalam jam/hari, dan D dalam hari berdasarkan kondisi kerja kebun. Kolom dimulai kosong tanpa nilai otomatis. Sesi lama mempertahankan parameter sebelumnya.",
                "4. Rekam kanan dan kiri" to "Untuk setiap baris, rekam sisi kanan dari awal ke akhir, lalu sisi kiri dari akhir ke awal. Jalan perlahan, hindari guncangan dan buah tertutup. Tinjau dan simpan setiap rekaman.",
                "5. Olah dan periksa" to "Kumpulkan video seluruh blok terlebih dahulu. Buka Antrean Pengolahan, pilih pengamatan, lalu Proses Semua Rekaman Lengkap. Pasangan belum lengkap dilewati, hasil selesai tidak diulang. Biarkan aplikasi terbuka. Tinjau hasil tiap baris dan tekan Simpan Hasil Baris.",
                "6. Selesaikan blok" to "Setelah seluruh baris diperiksa, simpan laporan blok. Hanya total buah matang yang dipakai untuk TK = ceil(M / (Q × T × D)). Hasil dibulatkan ke atas dalam satuan orang.",
            ).forEach { (title, body) -> Panel { Text(title, style = MaterialTheme.typography.titleMedium); Text(body, style = MaterialTheme.typography.bodyMedium, color = Muted) } }
            Notice("GPS bersifat opsional", "GPS perekam hanya mendokumentasikan posisi. Titik peta tidak dipakai untuk mengatribusikan buah ke pohon; jarak tanam 4 meter tidak menjamin GPS HP dapat membedakan pohon.")
        }
        Notice("Batasan hasil", COUNTING_LIMIT, warning = true)
        Text("Tidak ada unggahan otomatis ke server. Menghapus data aplikasi atau mencopot APK akan menghapus data lokal; ekspor laporan yang diperlukan terlebih dahulu.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}
