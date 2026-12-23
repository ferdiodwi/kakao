import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import id.ac.cocoavision.domain.decodeYolo
import java.io.File
import java.nio.FloatBuffer

fun main(args: Array<String>) {
    val model = File(args.single())
    val environment = OrtEnvironment.getEnvironment()
    OrtSession.SessionOptions().use { options ->
        options.setIntraOpNumThreads(2)
        environment.createSession(model.readBytes(), options).use { session ->
            val inputName = session.inputNames.single()
            val input = session.inputInfo.getValue(inputName).info as TensorInfo
            val output = session.outputInfo.values.single().info as TensorInfo
            check(input.type == OnnxJavaType.FLOAT && input.shape.contentEquals(longArrayOf(1, 3, 640, 640)))
            check(output.type == OnnxJavaType.FLOAT && output.shape.contentEquals(longArrayOf(1, 7, 8400)))
            val names = session.metadata.customMetadata.getValue("names").replace(Regex("\\s"), "")
            check(names == "{0:'matang',1:'mentah',2:'busuk'}" || names == "{\"0\":\"matang\",\"1\":\"mentah\",\"2\":\"busuk\"}")
            println("Model: ${model.name} (${model.length()} bytes)")
            println("Input float32: ${input.shape.contentToString()}")
            println("Output float32: ${output.shape.contentToString()}")
            println("Labels: $names")
            val grayImage = FloatBuffer.wrap(FloatArray(3 * 640 * 640) { 114f / 255f })
            OnnxTensor.createTensor(environment, grayImage, input.shape).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { result ->
                    val flat = (result[0] as OnnxTensor).floatBuffer
                    check(flat.remaining() == 7 * 8400)
                    val values = Array(7) { FloatArray(8400).also { flat.get(it) } }
                    check(values.all { channel -> channel.all { it.isFinite() } })
                    println("PASS: CPU inference returned 58,800 finite values.")
                    println("Decoded detections on a plain gray test image: ${decodeYolo(values, 640, 640).size}")
                    println("This checks model execution and decoding only; it does not measure cocoa detection accuracy.")
                }
            }
        }
    }
}
