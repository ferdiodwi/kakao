package id.ac.cocoavision.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import id.ac.cocoavision.domain.VideoSurvey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VideoReader(private val context: Context) {
    suspend fun open(uri: Uri): VideoSurvey = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "Pilih video melalui pemilih berkas Android." }
        val resolver = context.contentResolver
        val ownVideo = uri.authority == "${context.packageName}.videos"
        val alreadyRetained = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        try {
            if (!ownVideo) resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (error: SecurityException) {
            throw IllegalArgumentException("Izin baca video tidak dapat disimpan. Pilih berkas dari penyimpanan HP. Jika izin sudah penuh, hapus pengamatan yang tidak diperlukan.", error)
        }
        val retriever = MediaMetadataRetriever()
        try {
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: "Video pilihan"
            retriever.setDataSource(context, uri)
            fun metadata(key: Int) = retriever.extractMetadata(key)
            val duration = metadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            require(duration > 0) { "Durasi video tidak dapat dibaca. Pilih video lain." }
            val width = metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            require(width > 0 && height > 0) { "Berkas tidak memiliki gambar video yang dapat dibaca." }
            val extractor = MediaExtractor()
            val nominalFps = try {
                extractor.setDataSource(context, uri, null)
                (0 until extractor.trackCount).map { extractor.getTrackFormat(it) }
                    .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                    ?.let { if (it.containsKey(MediaFormat.KEY_FRAME_RATE)) it.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble() else null }
                    ?.takeIf { it.isFinite() && it > 0 }
            } finally { extractor.release() }
            VideoSurvey(
                uri = uri.toString(), name = name, durationMs = duration,
                width = width, height = height,
                frameRate = nominalFps ?: metadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                    ?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 },
                rotationDegrees = metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0,
            )
        } catch (error: Exception) {
            if (!alreadyRetained) release(setOf(uri.toString()))
            throw error
        } finally {
            retriever.release()
        }
    }

    suspend fun canRead(uri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { true } ?: false }.getOrDefault(false)
    }

    fun release(uris: Set<String>) {
        uris.forEach { uri ->
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }
}

