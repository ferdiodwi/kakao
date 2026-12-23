package id.ac.cocoavision.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.ac.cocoavision.data.gpsAgeMs
import id.ac.cocoavision.data.gpsTraceCsv
import id.ac.cocoavision.domain.GpsSample
import id.ac.cocoavision.domain.AssignmentMode
import id.ac.cocoavision.domain.RowSurvey
import id.ac.cocoavision.domain.Side
import java.io.File

@Composable
fun RecordingScreen(row: RowSurvey, side: Side, busy: Boolean, onSave: (Uri, List<GpsSample>, () -> Unit) -> Unit, onDone: () -> Unit, onCaptureActive: (Boolean) -> Unit, onGpsStatus: (String) -> Unit = {}) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    val preview = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    val capture = remember {
        val recorder = Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD))).build()
        VideoCapture.withOutput(recorder)
    }
    var cameraReady by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var recordingStartedNs by remember { mutableLongStateOf(0L) }
    var finalizing by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var gpsCount by remember { mutableIntStateOf(0) }
    var includeGps by rememberSaveable(row.id, side) { mutableStateOf(false) }
    var allowNoGps by rememberSaveable(row.id, side) { mutableStateOf(false) }
    val samples = remember { mutableListOf<GpsSample>() }
    val gps = rememberLiveGps(enabled = includeGps) { location ->
        if (recordingStartedNs > 0 && recording != null) {
            val offset = (location.elapsedRealtimeNanos - recordingStartedNs) / 1_000_000
            if (offset >= 0 && (samples.isEmpty() || offset - samples.last().timeMs >= 900)) {
                samples += GpsSample(offset, location.latitude, location.longitude,
                    location.accuracy.takeIf { location.hasAccuracy() && it > 0 }?.toDouble())
                gpsCount = samples.size
            }
        }
    }
    val saveCallback by rememberUpdatedState(onSave)
    val gpsStatusCallback by rememberUpdatedState(onGpsStatus)
    val activeCallback by rememberUpdatedState(onCaptureActive)
    SideEffect { activeCallback(recording != null || finalizing) }
    DisposableEffect(hasCamera, owner) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        if (hasCamera) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (!disposed) try {
                    provider = future.get()
                    provider?.unbindAll()
                    val useCase = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                    provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, useCase, capture)
                    cameraReady = true
                } catch (exception: Exception) { error = "Kamera belum dapat dibuka. ${exception.message.orEmpty()}" }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose { disposed = true; recording?.stop(); provider?.unbindAll(); cameraReady = false; activeCallback(false) }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (event == Lifecycle.Event.ON_STOP && recording != null) { finalizing = true; recording?.stop() }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = recording != null || finalizing) {
        if (!finalizing) { finalizing = true; recording?.stop() }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Baris ${row.name} · Sisi ${side.label}", style = MaterialTheme.typography.titleMedium)
        Box(Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.medium).background(Color.Black)) {
            if (!hasCamera) Box(Modifier.align(Alignment.Center).padding(20.dp)) { PrimaryAction("Izinkan kamera", { permission.launch(Manifest.permission.CAMERA) }) }
            else AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
            Surface(color = Color.Black.copy(alpha = .65f), contentColor = Color.White, shape = MaterialTheme.shapes.small, modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                Text("${if (recording != null) "● REC" else "Kamera"}  ${timeLabel(elapsedMs)}", Modifier.padding(10.dp), style = MaterialTheme.typography.labelLarge)
            }
            Text("${if (side == Side.RIGHT) "Awal → akhir" else "Akhir → awal"} · target 1080p / 30 FPS", Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Dokumentasi lokasi GPS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = includeGps, onCheckedChange = { includeGps = it }, enabled = !busy && recording == null && !finalizing)
        }
        if (includeGps) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (gps.fix != null && gps.error == null) "GPS: ${gps.fix.accuracy} m · $gpsCount sampel" else "GPS belum tersedia · $gpsCount sampel", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Muted)
                if (!gps.permitted) TextButton(gps.requestPermission) { Text("Izinkan") }
            }
            if (gps.fix == null || !gps.permitted || gps.error != null || (gps.ageMs ?: Long.MAX_VALUE) > 3000) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(allowNoGps, { allowNoGps = it }, enabled = recording == null && !finalizing)
                Text("Lanjut merekam meskipun lokasi belum tersedia.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Berjalan perlahan, buah terlihat jelas. Metadata aktual diperiksa setelah merekam.", style = MaterialTheme.typography.bodySmall, color = Muted)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (recording == null && !finalizing) {
            PrimaryAction(if (includeGps) "Mulai rekam video + GPS" else "Mulai rekam video",
                enabled = !busy && cameraReady && (!includeGps || allowNoGps || (gps.permitted && gps.error == null && gps.fix != null && (gps.ageMs ?: Long.MAX_VALUE) <= 3000)), onClick = {
                error = null; samples.clear(); gpsCount = 0; elapsedMs = 0; recordingStartedNs = 0
                val directory = File(context.filesDir, "videos").apply { mkdirs() }
                val file = File(directory, "${row.id}-${side.name}-${System.currentTimeMillis()}.mp4")
                val output = FileOutputOptions.Builder(file).build()
                try {
                    recording = capture.output.prepareRecording(context, output).start(ContextCompat.getMainExecutor(context)) { event ->
                        when (event) {
                            is VideoRecordEvent.Start -> recordingStartedNs = SystemClock.elapsedRealtimeNanos()
                            is VideoRecordEvent.Status -> elapsedMs = event.recordingStats.recordedDurationNanos / 1_000_000
                            is VideoRecordEvent.Finalize -> {
                                val trace = samples.toList()
                                recording = null; recordingStartedNs = 0; finalizing = false
                                if (event.hasError()) error = "Rekaman belum berhasil diselesaikan (kode ${event.error}). Coba rekam ulang."
                                else {
                                    try {
                                        if (trace.isNotEmpty()) File(directory, file.nameWithoutExtension + ".gps.csv").writeText(gpsTraceCsv(trace))
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.videos", file)
                                        gpsStatusCallback(if (!includeGps) "nonaktif" else if (trace.isEmpty()) "aktif_tanpa_fix" else "aktif_tercatat")
                                        saveCallback(uri, trace, onDone)
                                    } catch (exception: Exception) { error = "Rekaman belum dapat disimpan. ${exception.message.orEmpty()}" }
                                }
                            }
                        }
                    }
                } catch (exception: Exception) { error = "Rekaman tidak dapat dimulai. ${exception.message.orEmpty()}" }
            })
        } else PrimaryAction(if (finalizing) "Menyiapkan rekaman…" else "Selesai dan Tinjau Video", enabled = !finalizing && !busy, onClick = { finalizing = true; recording?.stop() })
        if (recording == null && !finalizing) SecondaryAction("Kembali tanpa merekam", onDone, !busy)
    }
}

