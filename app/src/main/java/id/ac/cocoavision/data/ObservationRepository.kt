package id.ac.cocoavision.data

import android.content.Context
import android.util.AtomicFile
import id.ac.cocoavision.domain.Observation
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class SurveyFile(val schemaVersion: Int = 1, val observations: List<Observation> = emptyList())

class ObservationRepository(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "observations.json"))
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    suspend fun read(): List<Observation> = withContext(Dispatchers.IO) {
        mutex.withLock { readFile() }
    }

    suspend fun upsert(observation: Observation): List<Observation> = mutate { current ->
        current.filterNot { it.id == observation.id } + observation
    }

    suspend fun delete(id: String): List<Observation> = mutate { it.filterNot { item -> item.id == id } }

    private suspend fun mutate(transform: (List<Observation>) -> List<Observation>): List<Observation> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val next = transform(readFile()).sortedByDescending { it.updatedAt }
                val bytes = json.encodeToString(SurveyFile(observations = next)).toByteArray(Charsets.UTF_8)
                val stream = file.startWrite()
                try {
                    stream.write(bytes)
                    file.finishWrite(stream)
                } catch (error: Exception) {
                    file.failWrite(stream)
                    throw error
                }
                next
            }
        }

    private fun readFile(): List<Observation> {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return emptyList()
        val saved = json.decodeFromString<SurveyFile>(file.openRead().bufferedReader().use { it.readText() })
        check(saved.schemaVersion == 1) { "Versi data tidak didukung. Data asli tetap disimpan." }
        return saved.observations.sortedByDescending { it.updatedAt }
    }
}

