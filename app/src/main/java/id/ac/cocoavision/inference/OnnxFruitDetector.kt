package id.ac.cocoavision.inference

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import id.ac.cocoavision.domain.Detection
import id.ac.cocoavision.domain.LetterboxTransform
import id.ac.cocoavision.domain.decodeYolo
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OnnxFruitDetector(context: Context) : Closeable {
    private val environment = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val inputName: String
    private val canvasBitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
    private val pixels = IntArray(640 * 640)
    private val buffer = ByteBuffer.allocateDirect(1 * 3 * 640 * 640 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val modelBytes: Long
    val modelSha256: String

    init {
        val bytes = context.assets.open("models/best.onnx").use { it.readBytes() }
        val manifest = context.assets.open("models/manifest.json").bufferedReader().use { org.json.JSONObject(it.readText()) }
        modelSha256 = id.ac.cocoavision.sha256(bytes)
        require(manifest.getJSONObject("model").getString("sha256") == modelSha256) { "Checksum model ONNX berbeda dari manifest." }
        modelBytes = bytes.size.toLong()
        session = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            environment.createSession(bytes, options)
        }
        try {
            inputName = session.inputNames.single()
            val input = session.inputInfo.getValue(inputName).info as? TensorInfo ?: error("Masukan ONNX bukan tensor.")
            require(input.type == OnnxJavaType.FLOAT && input.shape.contentEquals(longArrayOf(1, 3, 640, 640))) { "Model harus memiliki masukan float32 [1,3,640,640]." }
            val output = session.outputInfo.values.single().info as? TensorInfo ?: error("Keluaran ONNX bukan tensor.")
            require(output.type == OnnxJavaType.FLOAT && output.shape.contentEquals(longArrayOf(1, 7, 8400))) { "Model harus memiliki keluaran float32 [1,7,8400], tanpa NMS bawaan." }
            val labels = session.metadata.customMetadata["names"].orEmpty().replace(Regex("\\s"), "")
            require(labels == "{0:'matang',1:'mentah',2:'busuk'}" || labels == "{\"0\":\"matang\",\"1\":\"mentah\",\"2\":\"busuk\"}") { "Urutan kelas model harus 0=matang, 1=mentah, 2=busuk." }
        } catch (error: Exception) { session.close(); canvasBitmap.recycle(); throw error }
    }

    data class Prediction(val detections: List<Detection>, val inferenceMs: Double)

    fun detect(bitmap: Bitmap): Prediction {
        val transform = LetterboxTransform(bitmap.width, bitmap.height)
        Canvas(canvasBitmap).apply {
            drawColor(Color.rgb(114, 114, 114))
            drawBitmap(bitmap, null, Rect(transform.left, transform.top,
                transform.left + transform.resizedWidth, transform.top + transform.resizedHeight), paint)
        }
        canvasBitmap.getPixels(pixels, 0, 640, 0, 0, 640, 640)
        buffer.clear()
        for (shift in intArrayOf(16, 8, 0)) for (pixel in pixels) buffer.put(((pixel shr shift) and 255) / 255f)
        buffer.rewind()
        return OnnxTensor.createTensor(environment, buffer, longArrayOf(1, 3, 640, 640)).use { tensor ->
            val start = System.nanoTime()
            session.run(mapOf(inputName to tensor)).use { result ->
                val elapsed = (System.nanoTime() - start) / 1_000_000.0
                val tensorOutput = result[0] as? OnnxTensor ?: error("Keluaran model tidak dapat dibaca.")
                val flat = tensorOutput.floatBuffer
                val output = Array(7) { FloatArray(8400).also { flat.get(it) } }
                Prediction(decodeYolo(output, bitmap.width, bitmap.height), elapsed)
            }
        }
    }

    fun verifyInference() {
        val bitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.rgb(114, 114, 114))
            detect(bitmap)
        } finally { bitmap.recycle() }
    }

    override fun close() { session.close(); canvasBitmap.recycle() }
}

