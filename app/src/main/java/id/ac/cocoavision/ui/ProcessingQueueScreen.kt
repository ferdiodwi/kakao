package id.ac.cocoavision.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.ac.cocoavision.CocoaState
import id.ac.cocoavision.domain.*
import kotlinx.coroutines.delay

@Composable
fun SavedPair(session: Observation, row: RowSurvey, next: (RowSurvey) -> Unit, anotherBlock: () -> Unit, queue: () -> Unit, rows: () -> Unit) {
    val remaining = session.rows.firstOrNull { !it.isReady }
    Page {
        PageHeading("Rekaman baris tersimpan", "${session.farm} · Blok ${session.block} · Baris ${row.name}")
        Notice("Video kanan dan kiri sudah diterima", "Deteksi belum dijalankan untuk pasangan ini. Kamu bisa lanjut merekam seluruh baris dan blok terlebih dahulu.")
        Panel {
            Side.entries.forEach { side ->
                Text("Sisi ${side.label}", style = MaterialTheme.typography.titleMedium)
                row.video(side)?.let { Text(it.name); VideoMetadata(it) }
            }
        }
        Text("${session.rows.count { it.isReady }}/${session.expectedRows} baris memiliki dua video.", color = Forest)
        if (remaining != null) PrimaryAction("Rekam Baris ${remaining.name}", { next(remaining) }, icon = Icons.Outlined.Videocam)
        else Notice("Seluruh baris blok sudah direkam", "Kamu bisa merekam blok lain sebelum mengolah semua rekaman.")
        SecondaryAction("Rekam Blok Lain", anotherBlock)
        SecondaryAction("Kembali ke Daftar Baris", rows)
        PrimaryAction("Buka Antrean Pengolahan", queue, icon = Icons.Outlined.PlayArrow)
    }
}

@Composable
fun ProcessingQueueScreen(state: CocoaState, start: (Set<String>) -> Unit, cancel: () -> Unit, open: (String) -> Unit, record: () -> Unit) {
    val sessions = state.sessions.filter { it.mapVersionId != null && it.finalReport == null && it.archivedAt == null }
    var excluded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val selected = sessions.map { it.id }.filter { it !in excluded }.toSet()
    val plan = processingQueue(sessions, selected)
    val remainingVideos = plan.sumOf { task ->
        val row = sessions.first { it.id == task.sessionId }.rows.first { it.id == task.rowId }
        Side.entries.count { !row.hasProcessedSide(it) }
    }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.busy) {
        if (state.busy) {
            val startMs = SystemClock.elapsedRealtime()
            while (true) { elapsed = SystemClock.elapsedRealtime() - startMs; delay(1000) }
        }
    }
    Page {
        PageHeading("Antrean pengolahan", "Proses rekaman lengkap dari beberapa blok secara berurutan.")
        if (state.busy) {
            Panel {
                Icon(Icons.Outlined.Analytics, null, tint = Forest, modifier = Modifier.size(36.dp))
                Text("Sedang mengolah…", style = MaterialTheme.typography.titleLarge)
                state.batch?.let { batch ->
                    Text("Baris antrean ${batch.index}/${batch.total}", style = MaterialTheme.typography.titleMedium)
                    Text("${batch.farm} · Blok ${batch.block}")
                }
                state.progress?.let { p ->
                    Text(p.phase, color = Forest)
                    if (p.side != "—") Text("Baris ${p.row} · Sisi ${p.side}")
                    if (p.frames > 0) {
                        LinearProgressIndicator(progress = { p.fraction }, modifier = Modifier.fillMaxWidth())
                        Text("${p.frame} frame diproses · perkiraan ${p.frames} frame", color = Muted)
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                } ?: LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Waktu berjalan: ${elapsed / 60000} menit ${elapsed / 1000 % 60} detik", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Notice("Tetap di halaman ini", "Biarkan aplikasi terbuka. Hasil setiap sisi yang selesai disimpan. Saat dihentikan, antrean berikutnya melanjutkan sisi yang belum selesai dari awal.")
            SecondaryAction("Hentikan Antrean", cancel)
        } else {
            state.batchSummary?.let { summary ->
                Notice("Hasil antrean terakhir", "${summary.succeeded.size} baris berhasil · ${summary.failed.size} baris gagal. Hasil yang berhasil masih perlu ditinjau dan disimpan per baris.", warning = summary.failed.isNotEmpty())
                summary.failed.forEach { failure ->
                    val s = sessions.firstOrNull { it.id == failure.item.sessionId }
                    val row = s?.rows?.firstOrNull { it.id == failure.item.rowId }
                    Text("${s?.farm.orEmpty()} · Blok ${s?.block.orEmpty()} · Baris ${row?.name.orEmpty()}: ${failure.message}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (sessions.isEmpty()) Notice("Belum ada pengamatan aktif", "Mulai perekaman blok untuk menambahkan video ke antrean.")
            else Notice("Pilih pengamatan yang akan diproses", "Hanya baris dengan pasangan kanan–kiri lengkap dan hasil belum lengkap yang masuk antrean. Baris belum lengkap dilewati; hasil selesai tidak dihitung ulang.")
            sessions.forEach { session ->
                val eligible = processingQueue(listOf(session), setOf(session.id)).size
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(session.id in selected, { checked -> excluded = if (checked) excluded - session.id else excluded + session.id }, enabled = eligible > 0)
                        Column(Modifier.weight(1f)) {
                            Text("${session.farm} · Blok ${session.block}", style = MaterialTheme.typography.titleMedium)
                            Text(dateLabel(session.createdAt), style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                    Text("$eligible baris siap antre · ${session.rows.count { !it.isReady }} belum lengkap", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Text("${session.rows.count { it.totalCounts != null && it.reviewedAt == null }} hasil perlu ditinjau · ${session.completedRows} baris disimpan", color = Muted, style = MaterialTheme.typography.bodySmall)
                    SecondaryAction("Buka Rekaman dan Hasil", { open(session.id) })
                }
            }
            Panel {
                Text("${plan.size} baris · $remainingVideos video belum selesai", style = MaterialTheme.typography.titleMedium)
                Text("Perhitungan dan parameter tetap terpisah untuk setiap blok. Antrean tidak menjumlahkan tenaga kerja lintas blok.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            PrimaryAction("Proses Semua Rekaman Lengkap", { start(selected) }, plan.isNotEmpty(), Icons.Outlined.PlayArrow)
            SecondaryAction("Lanjutkan Perekaman Blok", record)
        }
    }
}
