package id.ac.cocoavision.ui

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.ac.cocoavision.domain.RowSurvey
import id.ac.cocoavision.domain.Side
import id.ac.cocoavision.domain.TreeSegment
import id.ac.cocoavision.domain.VideoSurvey
import id.ac.cocoavision.domain.parseTimestampMs
import id.ac.cocoavision.domain.validateSegment
import kotlinx.coroutines.delay

@Composable
fun SegmentScreen(
    row: RowSurvey, side: Side, busy: Boolean,
    onSave: (TreeSegment, () -> Unit) -> Unit,
    onDelete: (Int) -> Unit, onDone: () -> Unit,
) {
    val video = requireNotNull(row.video(side))
    var selectedTree by rememberSaveable(row.id, side.name, video.uri) { mutableStateOf(1) }
    var showTrees by rememberSaveable { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var prepared by remember { mutableStateOf(false) }
    val saved = video.segments.firstOrNull { it.treeNumber == selectedTree }
    var start by rememberSaveable(video.uri, selectedTree) { mutableStateOf(saved?.let { secondsInput(it.startMs) }.orEmpty()) }
    var end by rememberSaveable(video.uri, selectedTree) { mutableStateOf(saved?.let { secondsInput(it.endMs) }.orEmpty()) }
    var localError by rememberSaveable(video.uri, selectedTree) { mutableStateOf<String?>(null) }
    var savedFeedback by rememberSaveable(video.uri, selectedTree) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(saved) {
        start = saved?.let { secondsInput(it.startMs) }.orEmpty()
        end = saved?.let { secondsInput(it.endMs) }.orEmpty()
    }
    Page {
        PageHeading("${row.name} · Sisi ${side.label.lowercase()}", "${video.segments.size}/${row.treeCount} penanda tersimpan. Pilih pohon sesuai identitasnya di kebun.")
        VideoPreview(video, onPosition = { currentPosition = it }, onPrepared = { prepared = it })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Pohon %02d".format(selectedTree), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { showTrees = true }, enabled = !busy) { Text("Pilih pohon") }
        }
        Text("Putar atau geser video ke awal dan akhir pengamatan pohon ini. Bagian perpindahan antar pohon boleh tidak ditandai.", style = MaterialTheme.typography.bodyMedium, color = Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { start = secondsInput(currentPosition); savedFeedback = false; localError = null },
                modifier = Modifier.weight(1f), enabled = prepared && !busy, shape = MaterialTheme.shapes.small,
            ) { Text("Tandai awal") }
            OutlinedButton(
                onClick = { end = secondsInput(currentPosition); savedFeedback = false; localError = null },
                modifier = Modifier.weight(1f), enabled = prepared && !busy, shape = MaterialTheme.shapes.small,
            ) { Text("Tandai akhir") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Input(start, { start = it; savedFeedback = false; localError = null }, "Awal (detik)",
                keyboard = KeyboardType.Decimal, enabled = !busy, modifier = Modifier.weight(1f))
            Input(end, { end = it; savedFeedback = false; localError = null }, "Akhir (detik)",
                keyboard = KeyboardType.Decimal, enabled = !busy, modifier = Modifier.weight(1f))
        }
        localError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (savedFeedback && saved != null) Text("Penanda pohon tersimpan.", color = Forest)
        PrimaryAction("Simpan penanda Pohon %02d".format(selectedTree), enabled = !busy, onClick = {
            val begin = parseTimestampMs(start)
            val finish = parseTimestampMs(end)
            if (begin == null || finish == null) {
                localError = "Isi waktu awal dan akhir dalam detik. Gunakan koma atau titik untuk desimal."
            } else {
                val segment = TreeSegment(selectedTree, begin, finish)
                localError = validateSegment(segment, row.treeCount, video.durationMs, video.segments)
                if (localError == null) onSave(segment) { savedFeedback = true }
            }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { selectedTree -= 1 }, enabled = selectedTree > 1 && !busy,
                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.small) { Text("Sebelumnya") }
            OutlinedButton(onClick = { selectedTree += 1 }, enabled = selectedTree < row.treeCount && !busy,
                modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.small) { Text("Berikutnya") }
        }
        if (saved != null) TextButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Hapus penanda pohon ini", color = MaterialTheme.colorScheme.error) }
        HorizontalDivider()
        Text("Penanda yang tersimpan", style = MaterialTheme.typography.titleMedium)
        if (video.segments.isEmpty()) Text("Belum ada penanda. Simpan rentang waktu pohon yang sedang diamati.", color = Muted)
        video.segments.forEach { segment ->
            TextButton(onClick = { selectedTree = segment.treeNumber }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Pohon %02d".format(segment.treeNumber), modifier = Modifier.align(Alignment.Start))
                    Text("${timeLabel(segment.startMs)} sampai ${timeLabel(segment.endMs)}", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Outlined.Check, "Penanda tersimpan")
            }
        }
        SecondaryAction("Selesai menandai sisi ini", onDone, !busy)
    }
    if (showTrees) AlertDialog(
        onDismissRequest = { showTrees = false }, title = { Text("Pilih identitas pohon") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn {
                items(row.treeCount) { index ->
                    val tree = index + 1
                    TextButton(onClick = { selectedTree = tree; showTrees = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Pohon %02d".format(tree), Modifier.weight(1f))
                        if (video.segments.any { it.treeNumber == tree }) Icon(Icons.Outlined.Check, "Sudah ditandai")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showTrees = false }) { Text("Tutup") } },
    )
    if (confirmDelete) DeleteDialog("Hapus penanda Pohon %02d?".format(selectedTree), "Rentang waktu pohon pada sisi ini akan dikosongkan.",
        onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; savedFeedback = false; onDelete(selectedTree) })
}

@Composable
fun VideoPreview(video: VideoSurvey, onPosition: (Long) -> Unit = {}, onPrepared: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(video.uri, context) { VideoView(context) }
    var prepared by remember(video.uri) { mutableStateOf(false) }
    var playing by remember(video.uri) { mutableStateOf(false) }
    var position by rememberSaveable(video.uri) { mutableLongStateOf(0L) }
    var dragging by remember(video.uri) { mutableStateOf(false) }
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var failed by remember(video.uri) { mutableStateOf(false) }
    val reportPosition by rememberUpdatedState(onPosition)
    val reportPrepared by rememberUpdatedState(onPrepared)
    DisposableEffect(player, lifecycle) {
        player.setOnPreparedListener {
            prepared = true
            player.seekTo(position.toInt())
            reportPrepared(true)
        }
        player.setOnCompletionListener { playing = false; position = video.durationMs; reportPosition(position) }
        player.setOnErrorListener { _, _, _ ->
            failed = true; prepared = false; playing = false; reportPrepared(false); true
        }
        player.setVideoURI(Uri.parse(video.uri))
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) { player.pause(); playing = false; foreground = false }
            if (event == Lifecycle.Event.ON_RESUME) foreground = true
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.stopPlayback()
            reportPrepared(false)
        }
    }
    LaunchedEffect(player, prepared, foreground) {
        while (prepared && foreground) {
            if (!dragging) {
                position = player.currentPosition.toLong().coerceIn(0, video.durationMs)
                reportPosition(position)
            }
            delay(150)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (failed) Notice("Video belum dapat diputar", "Kembali ke halaman baris dan pilih video yang masih tersedia di perangkat.", warning = true)
        else {
            Surface(color = androidx.compose.ui.graphics.Color.Black, shape = MaterialTheme.shapes.medium) {
                AndroidView(factory = { player }, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            }
            if (!prepared) Text("Menyiapkan pemutar video…", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Slider(
            value = position.toFloat(),
            onValueChange = { dragging = true; position = it.toLong(); reportPosition(position) },
            onValueChangeFinished = { player.seekTo(position.toInt()); dragging = false },
            valueRange = 0f..video.durationMs.toFloat(), enabled = prepared,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (playing) player.pause() else {
                    if (position >= video.durationMs - 200) player.seekTo(0)
                    player.start()
                }
                playing = !playing
            }, enabled = prepared, shape = MaterialTheme.shapes.small) {
                Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null)
                Text(if (playing) "Jeda" else "Putar", Modifier.padding(start = 6.dp))
            }
            Text("${timeLabel(position)} / ${timeLabel(video.durationMs)}", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

