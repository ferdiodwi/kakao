package id.ac.cocoavision.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.CocoaState
import id.ac.cocoavision.GardenImport
import id.ac.cocoavision.domain.*
import kotlin.math.*

@Composable
fun BrandImage(name: String, modifier: Modifier, crop: Boolean = false) {
    val context = LocalContext.current
    val bitmap = remember(name) { context.assets.open("brand/$name.png").use { BitmapFactory.decodeStream(it).asImageBitmap() } }
    Image(bitmap, if (name == "logo") "Logo CocoaVision" else "Buah kakao pada pohon", modifier,
        contentScale = if (crop) ContentScale.Crop else ContentScale.Fit)
}

@Composable
fun Choice(label: String, selected: String, options: List<String>, enabled: Boolean = true, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Ink)
        Box {
            OutlinedButton({ open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(14.dp)) {
                Text(selected.ifBlank { "Pilih…" }, Modifier.weight(1f), color = if (selected.isBlank()) Muted else Ink)
                Icon(Icons.Outlined.ExpandMore, null)
            }
            DropdownMenu(open, { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                options.forEach { option -> DropdownMenuItem(text = { Text(option.ifEmpty { "Tidak digunakan" }) }, onClick = { onSelect(option); open = false }) }
            }
        }
    }
}

@Composable
fun GardenStats(blocks: Int, rows: Int, trees: Int) {
    Surface(color = Paper, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Blok" to blocks, "Baris" to rows, "Pohon" to trees).forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = Forest)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }
    }
}

@Composable
fun Dashboard(state: CocoaState, start: () -> Unit, add: () -> Unit, gardens: () -> Unit, detail: (String) -> Unit, resume: (String) -> Unit, queue: () -> Unit) {
    Page {
        PageHeading("Estimasi panen kakao", "Hitung kebutuhan tenaga kerja panen.")
        BrandImage("cocoa_photo", Modifier.fillMaxWidth().aspectRatio(1.8f).clip(MaterialTheme.shapes.medium), crop = true)
        PrimaryAction("Mulai Pemindaian", start, !state.busy, Icons.Outlined.Videocam)
        SecondaryAction("Antrean Pengolahan Semua Blok", queue, !state.busy)
        Text("Rekam semua blok terlebih dahulu, lalu proses pasangan video yang lengkap melalui antrean.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Data Kebun", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(gardens) { Text("Lihat semua") }
        }
        val garden = state.gardens.firstOrNull { it.archivedAt == null }
        if (garden == null) Panel {
            Icon(Icons.Outlined.Park, null, Modifier.size(32.dp), tint = Forest)
            Text("Kebun belum ditambahkan", style = MaterialTheme.typography.titleMedium)
            Text("Impor CSV hasil pemetaan SW Maps. Jumlah blok, baris, dan pohon akan dihitung otomatis.", color = Muted)
            SecondaryAction("Tambah Kebun", add, !state.busy)
        } else GardenCard(garden, { detail(garden.id) })
        state.sessions.firstOrNull { it.finalReport == null && it.mapVersionId != null }?.let { session ->
            Panel {
                Text("Lanjutkan pengamatan", style = MaterialTheme.typography.titleMedium)
                Text("${session.farm} · Blok ${session.block}")
                Text("${session.completedRows}/${session.expectedRows} baris disimpan", color = Muted)
                SecondaryAction("Buka pengamatan", { resume(session.id) }, !state.busy)
            }
        }
    }
}

@Composable
fun GardenCard(garden: Garden, onOpen: () -> Unit) {
    val map = garden.activeMap ?: return
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Park, null, tint = Forest, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(garden.name, style = MaterialTheme.typography.titleMedium)
                if (garden.location.isNotBlank()) Text(garden.location, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            StatusLabel("Peta v${map.version}")
        }
        GardenStats(map.blocks.size, map.rowCount, map.trees.size)
        Text("Diperbarui ${dateLabel(map.importedAt)}", color = Muted, style = MaterialTheme.typography.bodySmall)
        SecondaryAction("Lihat Detail", onOpen)
    }
}

@Composable
fun GardenList(gardens: List<Garden>, add: () -> Unit, open: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    Page {
        PageHeading("Kebun", "Kelola data pemetaan kebun kakao.")
        Input(search, { search = it }, "Cari kebun")
        PrimaryAction("Tambah Kebun", add, icon = Icons.Outlined.Add)
        val filtered = gardens.filter { it.archivedAt == null && (it.name.contains(search, true) || it.location.contains(search, true)) }
        Text("${filtered.size} kebun", style = MaterialTheme.typography.titleMedium)
        if (filtered.isEmpty()) Notice("Belum ada kebun yang ditampilkan", "Tambahkan kebun dengan mengimpor CSV atau ubah kata pencarian.")
        filtered.forEach { garden -> GardenCard(garden) { open(garden.id) } }
    }
}

@Composable
fun AddGarden(existing: Garden?, busy: Boolean, select: (Uri, String, String, String) -> Unit) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var location by rememberSaveable(existing?.id) { mutableStateOf(existing?.location.orEmpty()) }
    var notes by rememberSaveable(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { select(it, name, location, notes) } }
    Page {
        PageHeading(if (existing == null) "Tambah kebun" else "Perbarui peta kebun", "Gunakan data pemetaan dari SW Maps.")
        Panel {
            Text("Informasi kebun", style = MaterialTheme.typography.titleMedium)
            Input(name, { name = it; error = null }, "Nama kebun *", enabled = !busy && existing == null)
            Input(location, { location = it }, "Lokasi / alamat", enabled = !busy && existing == null)
            Input(notes, { notes = it }, "Catatan", enabled = !busy && existing == null)
        }
        Panel {
            Icon(Icons.Outlined.UploadFile, null, tint = Forest, modifier = Modifier.size(36.dp))
            Text("Impor CSV SW Maps", style = MaterialTheme.typography.titleMedium)
            Text("Wajib: block_id, row_id, tree_id, latitude, longitude. Nama kolom bisa disesuaikan setelah memilih file.", color = Muted)
            Text("CSV UTF-8 · pemisah koma atau titik koma · koordinat WGS84", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (existing != null) Notice("Peta disimpan sebagai versi baru", "Pengamatan yang sudah dibuat tetap memakai salinan peta lamanya.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PrimaryAction("Pilih File CSV", {
            if (name.isBlank()) error = "Isi nama kebun terlebih dahulu." else picker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
        }, !busy, Icons.Outlined.FolderOpen)
    }
}

@Composable
fun CsvValidationScreen(draft: GardenImport?, previous: Garden?, busy: Boolean, mapping: (ColumnMapping) -> Unit, save: () -> Unit, back: () -> Unit) {
    if (draft == null) { Page { Notice("Pilih CSV kembali", "Berkas impor belum disimpan."); SecondaryAction("Kembali", back) }; return }
    var confirmed by rememberSaveable(draft.fileName, draft.validation) { mutableStateOf(false) }
    val validation = draft.validation
    Page {
        PageHeading("Validasi dan impor CSV", "Periksa kolom dan isi data sebelum menyimpan.")
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Description, null, tint = Forest)
                Column { Text(draft.fileName, fontWeight = FontWeight.SemiBold); Text("${draft.bytes.size} byte · pemisah '${draft.table.delimiter}'", color = Muted, style = MaterialTheme.typography.bodySmall) }
            }
        }
        Panel {
            Text("Pemetaan kolom", style = MaterialTheme.typography.titleMedium)
            val m = draft.mapping; val headers = listOf("") + draft.table.headers
            Choice("Blok *", m.block, headers, !busy) { mapping(m.copy(block = it)) }
            Choice("Baris *", m.row, headers, !busy) { mapping(m.copy(row = it)) }
            Choice("ID pohon *", m.tree, headers, !busy) { mapping(m.copy(tree = it)) }
            Choice("Latitude *", m.latitude, headers, !busy) { mapping(m.copy(latitude = it)) }
            Choice("Longitude *", m.longitude, headers, !busy) { mapping(m.copy(longitude = it)) }
            Choice("Akurasi GPS (m)", m.accuracy, headers, !busy) { mapping(m.copy(accuracy = it)) }
            Choice("Urutan pohon", m.order, headers, !busy) { mapping(m.copy(order = it)) }
            Choice("Waktu pemetaan", m.recordedAt, headers, !busy) { mapping(m.copy(recordedAt = it)) }
            Choice("Catatan", m.notes, headers, !busy) { mapping(m.copy(notes = it)) }
        }
        Notice(if (validation.canSave) "Validasi berhasil" else "Data perlu diperbaiki",
            "${validation.totalRecords} record dibaca · ${validation.errors.size} kesalahan · ${validation.warnings.size} peringatan", warning = !validation.canSave)
        GardenStats(validation.blocks, validation.rows, validation.uniqueTrees)
        (validation.errors.take(30) + validation.warnings.take(30)).forEach { issue ->
            Text("${issue.record?.let { "Baris file $it: " }.orEmpty()}${issue.message}", color = if (issue in validation.errors) MaterialTheme.colorScheme.error else Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (validation.errors.size > 30 || validation.warnings.size > 30) Text("Hanya 30 pesan pertama tiap jenis ditampilkan. Perbaiki CSV lalu impor kembali.", color = Muted)
        Panel {
            Text("Pratinjau data", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Blok     Baris     Pohon          Latitude          Longitude", fontWeight = FontWeight.SemiBold)
                validation.trees.take(8).forEach { Text("${it.block}     ${it.row}     ${it.code}          ${it.latitude}          ${it.longitude}", style = MaterialTheme.typography.bodySmall) }
            }
            Text("${minOf(8, validation.trees.size)} dari ${validation.trees.size} record valid ditampilkan.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        previous?.activeMap?.let { old ->
            val diff = compareMaps(old.trees, validation.trees)
            Notice("Perubahan dari peta v${old.version}", "${diff.added} ditambahkan · ${diff.removed} dihapus · ${diff.changed} berubah. Versi lama tetap tersimpan.", warning = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(confirmed, { confirmed = it }, enabled = !busy)
            Text("Saya sudah memeriksa data dan peringatannya.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        PrimaryAction("Simpan Data Kebun", save, validation.canSave && confirmed && !busy, Icons.Outlined.Check)
        SecondaryAction("Ganti File", back, !busy)
    }
}

@Composable
fun MapPlot(trees: List<MappedTree>, modifier: Modifier = Modifier, onSelect: (MappedTree) -> Unit = {}) {
    var zoom by remember(trees) { mutableFloatStateOf(1f) }
    var pan by remember(trees) { mutableStateOf(Offset.Zero) }
    var selected by remember(trees) { mutableStateOf<List<String>?>(null) }
    val projected = remember(trees) {
        if (trees.isEmpty()) emptyList() else {
            val lat = trees.map { it.latitude }.average(); val lon = trees.map { it.longitude }.average()
            val points = trees.map { Offset(((it.longitude - lon) * cos(Math.toRadians(lat))).toFloat(), -(it.latitude - lat).toFloat()) }
            val center = Offset((points.minOf { it.x } + points.maxOf { it.x }) / 2, (points.minOf { it.y } + points.maxOf { it.y }) / 2)
            points.map { it - center }
        }
    }
    Box(modifier.fillMaxWidth().height(290.dp).clip(MaterialTheme.shapes.medium).background(Color(0xFFEEF2E9))) {
        Canvas(Modifier.fillMaxSize()
            .pointerInput(trees) { detectTransformGestures { _, offset, scale, _ -> zoom = (zoom * scale).coerceIn(.5f, 15f); pan += offset } }
            .pointerInput(trees, zoom, pan) {
                detectTapGestures { tap ->
                    if (projected.isNotEmpty()) {
                        val spanX = ((projected.maxOf { it.x } - projected.minOf { it.x })).coerceAtLeast(.00002f)
                        val spanY = ((projected.maxOf { it.y } - projected.minOf { it.y })).coerceAtLeast(.00002f)
                        val scale = min((size.width - 80f) / spanX, (size.height - 80f) / spanY) * zoom
                        val center = Offset(size.width / 2f, size.height / 2f) + pan
                        val closest = projected.indices.minByOrNull { (projected[it] * scale + center - tap).getDistance() }
                        if (closest != null && (projected[closest] * scale + center - tap).getDistance() < 48.dp.toPx()) {
                            selected = trees[closest].key; onSelect(trees[closest])
                        }
                    }
                }
            }) {
            for (x in 0..8) drawLine(Color(0xFFDCE5D8), Offset(size.width * x / 8, 0f), Offset(size.width * x / 8, size.height), 1f)
            for (y in 0..6) drawLine(Color(0xFFDCE5D8), Offset(0f, size.height * y / 6), Offset(size.width, size.height * y / 6), 1f)
            if (projected.isNotEmpty()) {
                val spanX = (projected.maxOf { it.x } - projected.minOf { it.x }).coerceAtLeast(.00002f)
                val spanY = (projected.maxOf { it.y } - projected.minOf { it.y }).coerceAtLeast(.00002f)
                val scale = min((size.width - 80f) / spanX, (size.height - 80f) / spanY) * zoom
                val center = Offset(size.width / 2, size.height / 2) + pan
                projected.forEachIndexed { i, point ->
                    val position = point * scale + center
                    drawCircle(Color.White, 10.dp.toPx(), position)
                    drawCircle(if (selected == trees[i].key) Color(0xFFC58A24) else Forest, 6.dp.toPx(), position)
                }
            }
        }
        Text("U ↑  ·  Peta titik offline", Modifier.align(Alignment.TopStart).padding(12.dp), style = MaterialTheme.typography.labelSmall, color = Forest)
        Column(Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
            FilledTonalIconButton({ zoom = (zoom * 1.4f).coerceAtMost(15f) }) { Icon(Icons.Outlined.Add, "Perbesar peta") }
            FilledTonalIconButton({ zoom = (zoom / 1.4f).coerceAtLeast(.5f) }) { Icon(Icons.Outlined.Remove, "Perkecil peta") }
            FilledTonalIconButton({ zoom = 1f; pan = Offset.Zero }) { Icon(Icons.Outlined.CenterFocusStrong, "Pusatkan peta") }
        }
    }
}

@Composable
fun GardenDetail(garden: Garden, busy: Boolean, update: () -> Unit, start: (String) -> Unit) {
    val map = garden.activeMap ?: return
    var block by rememberSaveable(map.id) { mutableStateOf(map.blocks.first()) }
    var row by rememberSaveable(map.id, block) { mutableStateOf("Semua baris") }
    var selected by remember(map.id, block, row) { mutableStateOf<MappedTree?>(null) }
    var list by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable(map.id, block, row) { mutableIntStateOf(0) }
    val trees = map.trees.filter { it.block == block && (row == "Semua baris" || it.row == row) }
    Page {
        PageHeading(garden.name, garden.location.ifBlank { "Pemetaan kebun kakao" })
        GardenStats(map.blocks.size, map.rowCount, map.trees.size)
        Text("Peta v${map.version} · ${dateLabel(map.importedAt)}", style = MaterialTheme.typography.bodySmall, color = Muted)
        Choice("Blok", block, map.blocks) { block = it }
        Choice("Baris", row, listOf("Semua baris") + map.rows(block)) { row = it }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${trees.size} titik pohon", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton({ list = !list }) { Text(if (list) "Lihat peta" else "Lihat daftar") }
        }
        if (!list) {
            MapPlot(trees, onSelect = { selected = it })
            Text("Geser atau cubit untuk mengatur peta. Ketuk titik untuk melihat identitas pohon. Peta tanpa citra satelit.", style = MaterialTheme.typography.bodySmall, color = Muted)
        } else {
            trees.drop(page * 100).take(100).forEach { tree -> OutlinedButton({ selected = tree }, Modifier.fillMaxWidth()) { Text("${tree.code} · Baris ${tree.row}") } }
            if (trees.size > 100) Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ page-- }, enabled = page > 0) { Text("Sebelumnya") }
                Text("${page + 1}/${(trees.size + 99) / 100}", Modifier.weight(1f))
                TextButton({ page++ }, enabled = (page + 1) * 100 < trees.size) { Text("Berikutnya") }
            }
        }
        selected?.let { tree -> Panel {
            Text("Pohon ${tree.code}", style = MaterialTheme.typography.titleMedium)
            Text("Blok ${tree.block} · Baris ${tree.row} · Urutan ${tree.order ?: "belum tersedia"}")
            Text("${tree.latitude}, ${tree.longitude}", color = Muted)
            Text("Akurasi: ${tree.accuracyMeters?.let { "$it m" } ?: "tidak tersedia"}", style = MaterialTheme.typography.bodySmall, color = Muted)
        } }
        PrimaryAction("Mulai Pemindaian", { start(block) }, !busy, Icons.Outlined.Videocam)
        SecondaryAction("Perbarui CSV Pemetaan", update, !busy)
        Text("Sumber: ${map.sourceName}\nSHA-256: ${map.sourceSha256}", style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}
