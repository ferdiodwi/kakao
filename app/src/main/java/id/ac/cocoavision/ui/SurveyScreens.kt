package id.ac.cocoavision.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.domain.HarvestParameters
import id.ac.cocoavision.domain.HarvestDefaults
import id.ac.cocoavision.domain.Observation
import id.ac.cocoavision.domain.RowSurvey
import id.ac.cocoavision.domain.Side
import id.ac.cocoavision.domain.parseDecimal
import id.ac.cocoavision.domain.AssignmentMode

@Composable
fun NewObservationScreen(busy: Boolean, onCreate: (String, String, Int) -> Unit) {
    var farm by rememberSaveable { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf("") }
    var rows by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val rowCount = rows.toIntOrNull()
    Page {
        PageHeading("Satu blok, satu pengamatan", "Isi data sesuai kondisi lapangan. Untuk waktu panen berikutnya, buat pengamatan baru.")
        Text("Lokasi pengamatan", style = MaterialTheme.typography.titleMedium)
        Input(farm, { farm = it }, "Nama kebun", error = submitted && farm.isBlank(), enabled = !busy)
        Input(block, { block = it }, "Nama atau nomor blok", error = submitted && block.isBlank(), enabled = !busy)
        Input(rows, { rows = it }, "Jumlah baris pada blok", "Seluruh baris harus tercakup sebelum menghitung tenaga kerja. Maksimal 500 baris per pengamatan.", KeyboardType.Number,
            submitted && rowCount !in 1..500, !busy)
        HorizontalDivider()
        Panel {
            Text("Acuan panen bawaan", style = MaterialTheme.typography.titleMedium)
            Text("${HarvestDefaults.PODS_PER_PERSON_DAY} buah per orang per hari untuk pemetikan.", color = Forest)
            Text("Q = ${decimalLabel(HarvestDefaults.PRODUCTIVITY)} buah/jam · asumsi ${decimalLabel(HarvestDefaults.ASSUMED_HOURS_PER_DAY)} jam/hari · target ${HarvestDefaults.TARGET_DAYS} hari.", color = Muted, style = MaterialTheme.typography.bodySmall)
            Text("Acuan literatur sementara dari Swisscontact, bukan hasil pengukuran kebun ini. Jam kerja dan target hari merupakan asumsi aplikasi. Nilainya dapat diubah setelah pengamatan dibuat.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (submitted && (farm.isBlank() || block.isBlank() || rowCount !in 1..500)) {
            Text("Lengkapi isian yang ditandai sebelum melanjutkan.", color = MaterialTheme.colorScheme.error)
        }
        PrimaryAction("Simpan dan tambahkan baris", enabled = !busy, onClick = {
            submitted = true
            if (farm.isNotBlank() && block.isNotBlank() && rowCount in 1..500) {
                onCreate(farm, block, requireNotNull(rowCount))
            }
        })
    }
}

@Composable
fun ObservationScreen(
    item: Observation, busy: Boolean,
    onAddRow: (String, Int) -> Unit, onRow: (String) -> Unit,
    onProcess: () -> Unit, onResults: () -> Unit,
    onParameters: (HarvestParameters, () -> Unit) -> Unit, onDelete: () -> Unit,
) {
    var addDialog by rememberSaveable { mutableStateOf(false) }
    var deleteDialog by rememberSaveable { mutableStateOf(false) }
    var parametersDialog by rememberSaveable { mutableStateOf(false) }
    var rowName by rememberSaveable { mutableStateOf("") }
    var trees by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val treeCount = trees.toIntOrNull()
    val duplicate = item.rows.any { it.name.equals(rowName.trim(), ignoreCase = true) }
    Page {
        PageHeading(item.farm, "Blok ${item.block} · ${dateLabel(item.createdAt)}")
        StatusLabel(item.status)
        Panel {
            Text("Rencana kerja panen", style = MaterialTheme.typography.titleMedium)
            Detail("Produktivitas pemanen", "${decimalLabel(item.parameters.productivity)} buah/jam")
            Detail("Waktu kerja", "${decimalLabel(item.parameters.hoursPerDay)} jam/hari · ${item.parameters.targetDays} hari")
            Text(if (item.parameters.productivityReference != null) "Produktivitas memakai acuan literatur sementara. Periksa kesesuaiannya dengan kebun."
                else "Produktivitas memakai nilai isian pengguna.", color = Muted, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { parametersDialog = true }, enabled = !busy) { Text("Ubah parameter panen") }
        }
        Panel {
            Text("Video seluruh lahan", style = MaterialTheme.typography.titleMedium)
            Text("${item.uploadedVideos}/${item.expectedVideos} video tersimpan · ${item.rows.count { it.isReady }}/${item.expectedRows} baris lengkap", color = Forest)
            Text("Lengkapi video kanan dan kiri pada semua baris. Penghitungan dimulai bersama setelah seluruh video siap.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Baris pengamatan", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${item.rows.size}/${item.expectedRows}", color = Forest, style = MaterialTheme.typography.titleMedium)
        }
        if (item.rows.isEmpty()) Text("Belum ada baris. Tambahkan baris pertama sesuai penamaan di kebun.", color = Muted)
        item.rows.forEach { row ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !busy) { onRow(row.id) }.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium)
                        Text("${row.treeCount} pohon · ${listOfNotNull(row.right, row.left).size}/2 video", color = Muted)
                        Text("${row.treeLocations.size}/${row.treeCount} koordinat pohon", style = MaterialTheme.typography.bodySmall, color = Muted)
                        if (row.totalCounts != null) StatusLabel("Hasil tersedia") else if (row.isReady) StatusLabel("Video baris lengkap")
                    }
                    Icon(Icons.Outlined.ChevronRight, "Buka ${row.name}", tint = Forest)
                }
            }
        }
        if (item.rows.size < item.expectedRows) SecondaryAction("Tambahkan baris", { addDialog = true }, !busy)
        PrimaryAction("Lanjut ke penghitungan seluruh lahan", onProcess, !busy && item.isReady)
        if (!item.isReady) Text("Penghitungan tersedia setelah ${item.expectedVideos} video dari ${item.expectedRows} baris lengkap.", color = Muted, style = MaterialTheme.typography.bodySmall)
        SecondaryAction("Lihat ringkasan pengamatan", onResults, !busy)
        Text("Perubahan video dan penanda tersimpan otomatis di perangkat ini.", color = Muted, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { deleteDialog = true }, enabled = !busy) { Text("Hapus pengamatan", color = MaterialTheme.colorScheme.error) }
    }
    if (addDialog) AlertDialog(
        onDismissRequest = { if (!busy) addDialog = false },
        title = { Text("Tambahkan baris") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Input(rowName, { rowName = it }, "Nama atau nomor baris", error = tried && (rowName.isBlank() || duplicate), enabled = !busy)
                Input(trees, { trees = it }, "Jumlah pohon pada baris", "Antara 1 dan 500 pohon.", KeyboardType.Number, tried && treeCount !in 1..500, !busy)
                if (tried && duplicate) Text("Nama baris sudah digunakan.", color = MaterialTheme.colorScheme.error)
                if (tried && (rowName.isBlank() || treeCount !in 1..500)) Text("Isi nama baris dan jumlah pohon yang valid.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = {
            tried = true
            if (rowName.isNotBlank() && !duplicate && treeCount in 1..500) {
                addDialog = false
                onAddRow(rowName, requireNotNull(treeCount))
                rowName = ""; trees = ""; tried = false
            }
        }, enabled = !busy) { Text("Tambahkan") } },
        dismissButton = { TextButton(onClick = { addDialog = false }, enabled = !busy) { Text("Batal") } },
    )
    if (deleteDialog) DeleteDialog(
        "Hapus pengamatan ini?", "Catatan blok, daftar baris, dan penanda pohon akan dihapus. Berkas video asli tetap ada.",
        onDismiss = { deleteDialog = false }, onConfirm = { deleteDialog = false; onDelete() },
    )
    if (parametersDialog) ParametersDialog(item.parameters, busy,
        onDismiss = { parametersDialog = false },
        onSave = { onParameters(it) { parametersDialog = false } },
    )
}

@Composable
private fun ParametersDialog(initial: HarvestParameters, busy: Boolean, onDismiss: () -> Unit, onSave: (HarvestParameters) -> Unit) {
    var q by rememberSaveable { mutableStateOf(initial.productivity.toString().replace('.', ',')) }
    var t by rememberSaveable { mutableStateOf(initial.hoursPerDay.toString().replace('.', ',')) }
    var d by rememberSaveable { mutableStateOf(initial.targetDays.toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Parameter tenaga kerja") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Input(q, { q = it }, "Produktivitas (buah/jam)", keyboard = KeyboardType.Decimal, enabled = !busy)
                Input(t, { t = it }, "Jam efektif per hari", keyboard = KeyboardType.Decimal, enabled = !busy)
                Input(d, { d = it }, "Target hari", keyboard = KeyboardType.Number, enabled = !busy)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text("Mengubah Q memakai nilai isian pengguna. Mengubah jam atau target hari menghitung ulang estimasi tanpa mengulang deteksi.", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        },
        confirmButton = { TextButton(onClick = {
            val parsedQ = parseDecimal(q)
            val parsedT = parseDecimal(t)
            val parsedD = d.toIntOrNull()
            if (parsedQ == null || parsedT == null || parsedD == null) error = "Isi semua parameter dengan angka yang valid."
            else {
                val next = HarvestParameters(parsedQ, parsedT, parsedD,
                    productivityReference = initial.productivityReference.takeIf { parsedQ == initial.productivity })
                error = next.validate()
                if (error == null) onSave(next)
            }
        }, enabled = !busy) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Batal") } },
    )
}

@Composable
fun RowScreen(
    item: Observation, row: RowSurvey, busy: Boolean,
    onVideo: (Side, Uri) -> Unit, onMark: (Side) -> Unit,
    onDelete: () -> Unit, onDone: () -> Unit,
    onGps: () -> Unit, onTrace: (Side, Uri) -> Unit,
    onRecord: (Side) -> Unit,
    onAssignmentMode: (AssignmentMode) -> Unit,
) {
    var pickingSide by rememberSaveable { mutableStateOf(Side.RIGHT.name) }
    var replacing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var traceSide by rememberSaveable { mutableStateOf(Side.RIGHT.name) }
    var replaceWithRecording by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onVideo(Side.valueOf(pickingSide), uri)
    }
    val tracePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onTrace(Side.valueOf(traceSide), uri) }
    fun pick(side: Side) { pickingSide = side.name; picker.launch(arrayOf("video/*")) }
    Page {
        PageHeading(row.name, "${item.farm} · Blok ${item.block} · ${row.treeCount} pohon")
        Notice("Dua sisi, identitas pohon yang sama", "Pohon 01 pada video kanan harus merujuk pohon yang sama pada video kiri, meskipun urutan perekamannya berbalik.")
        Panel {
            Text("Rincian per pohon (opsional)", style = MaterialTheme.typography.titleMedium)
            Text("Koordinat dan penanda waktu hanya dipakai untuk rincian per pohon. Total buah matang dan kebutuhan tenaga kerja seluruh lahan tetap bisa dihitung tanpa keduanya.", style = MaterialTheme.typography.bodySmall, color = Muted)
            Column {
                FilterChip(selected = row.assignmentMode == AssignmentMode.GPS,
                    onClick = { onAssignmentMode(AssignmentMode.GPS) }, enabled = !busy, label = { Text("Koordinat GPS") })
                FilterChip(selected = row.assignmentMode == AssignmentMode.MANUAL,
                    onClick = { onAssignmentMode(AssignmentMode.MANUAL) }, enabled = !busy, label = { Text("Penanda waktu manual") })
            }
            Text("Jika GPS sulit membedakan pohon, pilih penanda waktu manual lalu tandai setiap pohon di kedua video. Mengganti cara pengaitan menghapus hasil hitungan agar dapat diproses ulang. Video, koordinat, dan penanda tetap tersimpan.", style = MaterialTheme.typography.bodySmall, color = Muted)
            Text("${row.treeLocations.size}/${row.treeCount} koordinat pohon tersimpan", color = Muted)
            SecondaryAction("Atur koordinat pohon", onGps, !busy)
            Text("GPS menunjukkan posisi HP. Untuk video dari galeri, sertakan jejak GPS bertimestamp. Rekam video + GPS dari aplikasi agar jejaknya tersimpan bersama.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Side.entries.forEach { side ->
            val video = row.video(side)
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.VideoLibrary, null, tint = Forest)
                    Text("Sisi ${side.label.lowercase()}", style = MaterialTheme.typography.titleMedium)
                }
                if (video == null) {
                    Text("Belum ada video untuk sisi ini.", color = Muted)
                    PrimaryAction("Pilih video ${side.label.lowercase()}", { pick(side) }, !busy && (side == Side.RIGHT || row.right != null))
                    SecondaryAction("Rekam video", { onRecord(side) }, !busy && (side == Side.RIGHT || row.right != null))
                    if (side == Side.LEFT && row.right == null) Text("Pilih video kanan terlebih dahulu.", style = MaterialTheme.typography.bodySmall, color = Muted)
                } else {
                    Text(video.name, style = MaterialTheme.typography.bodyMedium)
                    Text("${timeLabel(video.durationMs)} · ${video.width} × ${video.height}", color = Muted, style = MaterialTheme.typography.bodySmall)
                    Text(video.frameRate?.let { "Metadata kamera: ${decimalLabel(it)} FPS" } ?: "FPS tidak tercantum dalam metadata video.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    if (maxOf(video.width, video.height) != 1920 || minOf(video.width, video.height) != 1080) {
                        Text("Resolusi berbeda dari acuan 1080p penelitian. Video tetap dapat ditandai.", color = Cocoa, style = MaterialTheme.typography.bodySmall)
                    }
                    if (row.assignmentMode == AssignmentMode.GPS) {
                        StatusLabel("${video.gpsSamples.size} titik jejak GPS")
                        Text(video.gpsSource ?: "Jejak GPS belum dimasukkan.", style = MaterialTheme.typography.bodySmall, color = Muted)
                        SecondaryAction(if (video.gpsSamples.isEmpty()) "Impor jejak GPS video (CSV)" else "Ganti jejak GPS video (CSV)", enabled = !busy, onClick = {
                            traceSide = side.name
                            tracePicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
                        })
                        if (video.gpsSamples.isNotEmpty()) GpsTracePreview(video, row.treeLocations, busy)
                    } else {
                        StatusLabel("${video.segments.size}/${row.treeCount} pohon ditandai")
                        PrimaryAction("Tandai pohon sisi ${side.label.lowercase()}", { onMark(side) }, !busy)
                    }
                    video.analysis?.let { analysis ->
                        Text("Hasil video: ${analysis.total.ripe} matang · ${analysis.total.unripe} mentah · ${analysis.total.rotten} busuk", color = Forest, style = MaterialTheme.typography.bodyMedium)
                        Text("Belum terkait pohon: ${analysis.unassigned.ripe} matang · ${analysis.unassigned.unripe} mentah · ${analysis.unassigned.rotten} busuk", color = Cocoa, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { replaceWithRecording = false; replacing = side.name }, enabled = !busy) { Text("Ganti video dari berkas") }
                    TextButton(onClick = { replaceWithRecording = true; replacing = side.name }, enabled = !busy) { Text("Rekam ulang video") }
                }
            }
        }
        Notice("Simpan berkas video aslinya", "Aplikasi membaca video dari lokasi yang kamu pilih. Jika dipindah atau dihapus, pilih kembali berkasnya.")
        if (row.assignmentMode == AssignmentMode.GPS) Text("Format jejak GPS CSV:\ntime_ms,latitude,longitude,accuracy_m\n\nWaktu dihitung dari awal video dalam milidetik. GPS metadata tunggal bukan jejak perjalanan.", style = MaterialTheme.typography.bodySmall, color = Muted)
        Text(if (row.isReady) "Kedua video baris ini sudah tersimpan. Lengkapi video baris lain, lalu mulai penghitungan dari halaman lahan."
            else "Lengkapi video kanan dan kiri baris ini. Video akan dihitung setelah semua baris pada lahan lengkap.", style = MaterialTheme.typography.bodySmall, color = Muted)
        SecondaryAction("Kembali ke daftar baris", onDone, !busy)
        TextButton(onClick = { deleting = true }, enabled = !busy) { Text("Hapus baris", color = MaterialTheme.colorScheme.error) }
    }
    replacing?.let { value ->
        AlertDialog(
            onDismissRequest = { replacing = null }, title = { Text("Ganti video sisi ${Side.valueOf(value).label.lowercase()}?") },
            text = { Text("Jika video diganti, jejak GPS, penanda, dan hasil pengolahan sisi ini akan diganti. Video asli tidak dihapus.") },
            confirmButton = { TextButton(onClick = { replacing = null; if (replaceWithRecording) onRecord(Side.valueOf(value)) else pick(Side.valueOf(value)) }) { Text(if (replaceWithRecording) "Buka perekaman" else "Pilih video pengganti") } },
            dismissButton = { TextButton(onClick = { replacing = null }) { Text("Batal") } },
        )
    }
    if (deleting) DeleteDialog("Hapus ${row.name}?", "Tautan video dan penanda pada baris ini akan dihapus. Berkas video asli tetap ada.",
        onDismiss = { deleting = false }, onConfirm = { deleting = false; onDelete() })
}

@Composable
fun DeleteDialog(title: String, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

