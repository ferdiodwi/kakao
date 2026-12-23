package id.ac.cocoavision.inference

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.Closeable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt

/** Streaming decode: one output image per encoded frame; no timestamp resampling. */
class SequentialVideoDecoder(context: Context, uri: String, private val rotation: Int) : Closeable {
    private val extractor = MediaExtractor()
    private var codec: MediaCodec? = null
    private var inputEnded = false
    private var outputEnded = false
    private var lastPtsUs = Long.MIN_VALUE
    private val info = MediaCodec.BufferInfo()
    val declaredFps: Int?
    val estimatedFrames: Int

    init {
        try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            val track = (0 until extractor.trackCount).firstOrNull { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                ?: error("Track video tidak ditemukan.")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
            declaredFps = if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) format.getInteger(MediaFormat.KEY_FRAME_RATE).takeIf { it > 0 } else null
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            estimatedFrames = (durationUs / 1_000_000.0 * (declaredFps ?: 30)).roundToInt().coerceAtLeast(1)
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            format.setInteger("rotation-degrees", 0)
            codec = MediaCodec.createDecoderByType(mime).also { it.configure(format, null, null, 0); it.start() }
        } catch (error: Exception) { close(); throw error }
    }

    data class Frame(val bitmap: Bitmap, val timeMs: Long)

    suspend fun next(): Frame? {
        val decoder = requireNotNull(codec)
        var idleSince = System.nanoTime()
        while (!outputEnded) {
            currentCoroutineContext().ensureActive()
            var advanced = false
            if (!inputEnded) {
                val inputIndex = decoder.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val buffer = requireNotNull(decoder.getInputBuffer(inputIndex))
                    val count = extractor.readSampleData(buffer, 0)
                    if (count < 0) { decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEnded = true }
                    else { decoder.queueInputBuffer(inputIndex, 0, count, extractor.sampleTime, 0); extractor.advance() }
                    advanced = true
                }
            }
            val index = decoder.dequeueOutputBuffer(info, 10_000)
            if (index >= 0) {
                try {
                    outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        require(info.presentationTimeUs >= lastPtsUs) { "Urutan frame decoder tidak kronologis. Video belum dapat diproses pada perangkat ini." }
                        lastPtsUs = info.presentationTimeUs
                        val image = decoder.getOutputImage(index) ?: error("Decoder HP tidak menyediakan gambar YUV. Gunakan video H.264/MP4 atau uji decoder perangkat.")
                        val raw = image.use { toRgb(it, decoder.outputFormat) }
                        val bitmap = if (rotation % 360 == 0) raw else try {
                            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
                        } finally { raw.recycle() }
                        return Frame(bitmap, (info.presentationTimeUs / 1000).coerceAtLeast(0))
                    }
                } finally { decoder.releaseOutputBuffer(index, false) }
                advanced = true
            } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) advanced = true
            if (advanced) idleSince = System.nanoTime()
            check(System.nanoTime() - idleSince < 30_000_000_000L) { "Decoder tidak merespons selama 30 detik. Coba video lain." }
        }
        return null
    }

    private fun toRgb(image: Image, format: MediaFormat): Bitmap {
        require(image.format == ImageFormat.YUV_420_888) { "Format gambar decoder belum didukung: ${image.format}." }
        val crop = image.cropRect; val width = crop.width(); val height = crop.height()
        require(width > 0 && height > 0 && width.toLong() * height <= 16_777_216) { "Dimensi frame terlalu besar untuk pengolahan lokal." }
        val planes = image.planes
        val full = format.containsKey(MediaFormat.KEY_COLOR_RANGE) && format.getInteger(MediaFormat.KEY_COLOR_RANGE) == MediaFormat.COLOR_RANGE_FULL
        val bt709 = format.containsKey(MediaFormat.KEY_COLOR_STANDARD) && format.getInteger(MediaFormat.KEY_COLOR_STANDARD) == MediaFormat.COLOR_STANDARD_BT709
        val pixels = IntArray(width * height)
        val origins = planes.map { it.buffer.position() }
        fun sample(plane: Int, x: Int, y: Int): Int {
            val p = planes[plane]
            return p.buffer.get(origins[plane] + y * p.rowStride + x * p.pixelStride).toInt() and 255
        }
        for (y in 0 until height) for (x in 0 until width) {
            val sx = crop.left + x; val sy = crop.top + y
            val luma = sample(0, sx, sy).toDouble()
            val u = (sample(1, sx / 2, sy / 2) - 128) * if (full) 1.0 else 255.0 / 224
            val v = (sample(2, sx / 2, sy / 2) - 128) * if (full) 1.0 else 255.0 / 224
            val yy = if (full) luma else (luma - 16) * 255.0 / 219
            val red = (yy + (if (bt709) 1.5748 else 1.402) * v).roundToInt().coerceIn(0, 255)
            val green = (yy - (if (bt709) .187324 else .344136) * u - (if (bt709) .468124 else .714136) * v).roundToInt().coerceIn(0, 255)
            val blue = (yy + (if (bt709) 1.8556 else 1.772) * u).roundToInt().coerceIn(0, 255)
            pixels[y * width + x] = (255 shl 24) or (red shl 16) or (green shl 8) or blue
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    override fun close() {
        codec?.let { runCatching { it.stop() }; runCatching { it.release() } }; codec = null
        runCatching { extractor.release() }
    }
}
