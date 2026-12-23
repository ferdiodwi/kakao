package id.ac.cocoavision.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.ac.cocoavision.data.PhoneGps
import id.ac.cocoavision.data.gpsAgeMs
import id.ac.cocoavision.data.treeLocationsCsv
import id.ac.cocoavision.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LiveGps(val permitted: Boolean, val fix: Location?, val ageMs: Long?, val error: String?, val requestPermission: () -> Unit)

@Composable
fun rememberLiveGps(enabled: Boolean = true, onNewFix: (Location) -> Unit = {}): LiveGps {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var permissionRevision by remember { mutableIntStateOf(0) }
    var fix by remember { mutableStateOf<Location?>(null) }
    var age by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val callback by rememberUpdatedState(onNewFix)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissionRevision++ }
    val granted = remember(permissionRevision) { ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED }
    DisposableEffect(enabled, granted, lifecycle) {
        val reader = if (enabled && granted) PhoneGps(context, { location -> fix = location; age = gpsAgeMs(location); error = null; callback(location) }, { error = it }) else null
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) reader?.start()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && enabled) { permissionRevision++; reader?.start() }
            if (event == Lifecycle.Event.ON_PAUSE) { reader?.close(); fix = null; age = null }
        }
        lifecycle.addObserver(observer)
        onDispose { reader?.close(); lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(enabled) { if (!enabled) { fix = null; age = null; error = null } }
    LaunchedEffect(fix) { while (true) { age = fix?.let(::gpsAgeMs); delay(1000) } }
    return LiveGps(granted, fix, age, error) {
        permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}

@Composable
fun LiveGpsPanel(gps: LiveGps) {
    Panel {
        Text("Posisi HP saat ini", style = MaterialTheme.typography.titleMedium)
        when {
            !gps.permitted -> {
                Text("Izinkan lokasi presisi saat menggunakan aplikasi untuk mencatat GPS.", color = Muted)
                SecondaryAction("Izinkan lokasi presisi", gps.requestPermission)
            }
            gps.fix == null -> Text(gps.error ?: "Menunggu posisi GPS baru. Buka area dengan pandangan langit lebih luas.", color = Muted)
            else -> {
                Text("${gps.fix.latitude}, ${gps.fix.longitude}", style = MaterialTheme.typography.bodyMedium)
                Text("Radius ketelitian yang dilaporkan: ${if (gps.fix.hasAccuracy()) "${decimalLabel(gps.fix.accuracy.toDouble())} m" else "tidak tersedia"}", color = Muted, style = MaterialTheme.typography.bodySmall)
                Text("Usia posisi: ${(gps.ageMs ?: 0) / 1000} detik", color = Muted, style = MaterialTheme.typography.bodySmall)
                gps.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun TreeGpsScreen(row: RowSurvey, busy: Boolean, onSave: (TreeLocation, () -> Unit) -> Unit, onImport: (Uri) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var tree by rememberSaveable { mutableIntStateOf(1) }
    var chooser by rememberSaveable { mutableStateOf(false) }
    val saved = row.treeLocations.firstOrNull { it.treeNumber == tree }
    var latitude by rememberSaveable(tree, saved) { mutableStateOf(saved?.latitude?.toString().orEmpty()) }
    var longitude by rememberSaveable(tree, saved) { mutableStateOf(saved?.longitude?.toString().orEmpty()) }
    var accuracy by rememberSaveable(tree, saved) { mutableStateOf(saved?.accuracyMeters?.toString().orEmpty()) }
    var error by rememberSaveable(tree) { mutableStateOf<String?>(null) }
    var feedback by rememberSaveable(tree) { mutableStateOf<String?>(null) }
    val gps = rememberLiveGps()
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImport(uri) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            exporting = true; error = null; feedback = null
            try {
                val csv = treeLocationsCsv(row.treeLocations)
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Lokasi ekspor tidak dapat dibuka.")
                    output.bufferedWriter(Charsets.UTF_8).use { it.write(csv) }
                }
                feedback = "Koordinat CSV berhasil diekspor."
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                error = "Ekspor koordinat belum berhasil. ${exception.message.orEmpty()}"
            } finally { exporting = false }
        }
    }
    Page {
        PageHeading("Koordinat ${row.name}", "${row.treeLocations.size}/${row.treeCount} pohon tersimpan. Pemetaan ini dilakukan sebelum merekam video.")
        Notice("Percobaan GPS, jarak tanam 4 meter", "GPS HP dapat sulit membedakan pohon yang berdekatan. Radius ketelitian merupakan perkiraan. Buah dikaitkan berdasarkan posisi perekam, sehingga kamera perlu mengamati satu pohon utama.", warning = true)
        LiveGpsPanel(gps)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Pohon %02d".format(tree), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { chooser = true }, enabled = !busy) { Text("Pilih pohon") }
        }
        Text("Untuk memakai posisi HP, berdirilah dekat pangkal pohon yang dipilih dan tunggu pembacaan baru. Koordinat hasil survei juga dapat diisi atau diimpor.", color = Muted, style = MaterialTheme.typography.bodyMedium)
        SecondaryAction("Gunakan posisi HP untuk pohon ini", enabled = !busy && gps.fix != null && (gps.ageMs ?: Long.MAX_VALUE) <= 3000, onClick = {
            gps.fix?.let { location ->
                latitude = location.latitude.toString(); longitude = location.longitude.toString()
                accuracy = location.accuracy.takeIf { location.hasAccuracy() && it > 0 }?.toString().orEmpty()
                feedback = null; error = null
            }
        })
        Input(latitude, { latitude = it; feedback = null }, "Lintang / latitude", "Gunakan tanda minus untuk lintang selatan.", KeyboardType.Text, enabled = !busy)
        Input(longitude, { longitude = it; feedback = null }, "Bujur / longitude", keyboard = KeyboardType.Decimal, enabled = !busy)
        Input(accuracy, { accuracy = it; feedback = null }, "Ketelitian pengukuran (meter)", "Kosongkan jika tidak diketahui. Sistem akan menandai pencocokan sebagai belum pasti.", KeyboardType.Decimal, enabled = !busy)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        feedback?.let { Text(it, color = Forest) }
        PrimaryAction("Simpan koordinat Pohon %02d".format(tree), enabled = !busy, onClick = {
            val lat = parseDecimal(latitude); val lon = parseDecimal(longitude)
            val acc = if (accuracy.isBlank()) null else parseDecimal(accuracy)
            if (lat == null || lon == null || !validCoordinate(lat, lon) || (accuracy.isNotBlank() && (acc == null || !validAccuracy(acc)))) error = "Isi lintang, bujur, dan ketelitian dengan angka yang valid."
            else onSave(TreeLocation(tree, lat, lon, acc)) { feedback = "Koordinat pohon tersimpan."; error = null }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { tree-- }, enabled = tree > 1 && !busy, modifier = Modifier.weight(1f)) { Text("Sebelumnya") }
            OutlinedButton(onClick = { tree++ }, enabled = tree < row.treeCount && !busy, modifier = Modifier.weight(1f)) { Text("Berikutnya") }
        }
        HorizontalDivider()
        Text("Impor koordinat CSV", style = MaterialTheme.typography.titleMedium)
        Text("Header:\ntree_number,latitude,longitude,accuracy_m\n\nGunakan titik untuk desimal dan data pengukuran sebenarnya. Kolom ketelitian boleh kosong.", style = MaterialTheme.typography.bodySmall, color = Muted)
        SecondaryAction("Pilih CSV koordinat pohon", { importer.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }, !busy)
        SecondaryAction(if (exporting) "Mengekspor koordinat…" else "Ekspor koordinat pohon (CSV)",
            { exporter.launch("koordinat-${row.id.take(8)}.csv") }, !busy && !exporting && row.treeLocations.isNotEmpty())
        SecondaryAction("Kembali ke video baris", onDone, !busy)
    }
    if (chooser) AlertDialog(onDismissRequest = { chooser = false }, title = { Text("Identitas pohon") }, text = {
        LazyColumn { items(row.treeCount) { index ->
            TextButton(onClick = { tree = index + 1; chooser = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Pohon %02d%s".format(index + 1, if (row.treeLocations.any { it.treeNumber == index + 1 }) " · tersimpan" else ""))
            }
        } }
    }, confirmButton = { TextButton(onClick = { chooser = false }) { Text("Tutup") } })
}

fun gpsStatusLabel(status: GpsMatchStatus): String = when (status) {
    GpsMatchStatus.CLEAR_NEAREST -> "Kandidat pohon cukup jelas"
    GpsMatchStatus.AMBIGUOUS -> "Ambigu: ketidakpastian posisi bertumpuk atau melewati batas jarak"
    GpsMatchStatus.NO_TRACE -> "Jejak GPS belum tersedia"
    GpsMatchStatus.STALE_FIX -> "Posisi GPS terlalu jauh dari waktu video"
    GpsMatchStatus.UNKNOWN_ACCURACY -> "Ketelitian HP atau koordinat pohon belum diketahui"
    GpsMatchStatus.TOO_FAR -> "Posisi HP terlalu jauh dari pohon"
    GpsMatchStatus.NO_TREES -> "Koordinat pohon belum tersedia"
}

private data class GpsPreview(val matcher: GpsMatcher, val points: List<TimedGpsMatch>)

@Composable
fun GpsTracePreview(video: VideoSurvey, locations: List<TreeLocation>, busy: Boolean) {
    var preview by remember { mutableStateOf<GpsPreview?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var position by rememberSaveable(video.uri) { mutableFloatStateOf(0f) }
    LaunchedEffect(video.uri, video.durationMs, video.gpsSamples, locations) {
        preview = null; error = null
        try {
            preview = withContext(Dispatchers.Default) {
                val traceError = validateGpsTrace(video.gpsSamples, video.durationMs)
                require(traceError == null) { traceError.orEmpty() }
                val matcher = GpsMatcher(video.gpsSamples, locations)
                GpsPreview(matcher, previewGpsTrace(video.durationMs, matcher))
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            error = exception.message ?: "Jejak GPS belum dapat diperiksa."
        }
    }
    Text("Periksa pengaitan GPS", style = MaterialTheme.typography.titleSmall)
    error?.let { Text(it, color = Cocoa, style = MaterialTheme.typography.bodySmall) }
    val data = preview
    if (data == null && error == null) Text("Memeriksa cakupan jejak GPS…", color = Muted, style = MaterialTheme.typography.bodySmall)
    if (data != null) {
        val counts = remember(data) { data.points.groupingBy { it.match.status }.eachCount() }
        val visited = remember(data) { data.points.mapNotNull { it.match.assignedTree }.distinct().size }
        Text("Pratinjau tiap 1 detik: ${counts[GpsMatchStatus.CLEAR_NEAREST] ?: 0}/${data.points.size} waktu dengan kandidat jelas · $visited/${locations.size} pohon tercakup.",
            style = MaterialTheme.typography.bodySmall, color = Muted)
        counts.filterKeys { it != GpsMatchStatus.CLEAR_NEAREST }.forEach { (status, count) ->
            Text("${gpsStatusLabel(status)}: $count waktu", style = MaterialTheme.typography.bodySmall, color = Cocoa)
        }
        val timeMs = (position.coerceIn(0f, 1f) * (video.durationMs - 1)).toLong()
        val match = data.matcher.match(timeMs)
        Text("Waktu video: ${timeLabel(timeMs)}", style = MaterialTheme.typography.bodySmall)
        Slider(value = position, onValueChange = { position = it }, enabled = !busy,
            modifier = Modifier.fillMaxWidth())
        Text(gpsStatusLabel(match.status), color = if (match.assignedTree != null) Forest else Cocoa,
            style = MaterialTheme.typography.bodySmall)
        match.candidateTree?.let { tree ->
            Text("Kandidat Pohon %02d · jarak %s m".format(tree, decimalLabel(requireNotNull(match.distanceMeters))),
                style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        match.fixTimeMs?.let { fixTime ->
            Text("Waktu posisi: ${timeLabel(fixTime)} · selisih ${match.fixGapMs} ms · ketelitian HP: ${match.accuracyMeters?.let { "${decimalLabel(it)} m" } ?: "tidak diketahui"}",
                style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Text("Pratinjau ini tidak menjalankan deteksi. Ketelitian yang dilaporkan GPS tetap perlu diperiksa di lapangan.",
            style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

