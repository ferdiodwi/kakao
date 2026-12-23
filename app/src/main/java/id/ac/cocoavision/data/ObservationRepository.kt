package id.ac.cocoavision.data

import android.content.Context
import android.util.AtomicFile
import id.ac.cocoavision.domain.Observation
import id.ac.cocoavision.domain.Garden
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class SurveyFile(val schemaVersion: Int = 2, val observations: List<Observation> = emptyList(), val gardens: List<Garden> = emptyList())

class ObservationRepository(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "observations.json"))
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    suspend fun read(): List<Observation> = withContext(Dispatchers.IO) {
        mutex.withLock { readFile().observations.sortedByDescending { it.updatedAt } }
    }

    suspend fun readGardens(): List<Garden> = withContext(Dispatchers.IO) { mutex.withLock { readFile().gardens } }

    suspend fun upsertGarden(garden: Garden): List<Garden> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readFile()
            val next = current.copy(gardens = (current.gardens.filterNot { it.id == garden.id } + garden).sortedByDescending { it.createdAt })
            writeFile(next)
            next.gardens
        }
    }

    suspend fun upsert(observation: Observation): List<Observation> = mutate { current ->
        current.filterNot { it.id == observation.id } + observation
    }

    suspend fun delete(id: String): List<Observation> = mutate { it.filterNot { item -> item.id == id } }

    private suspend fun mutate(transform: (List<Observation>) -> List<Observation>): List<Observation> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = readFile()
                val next = transform(current.observations).sortedByDescending { it.updatedAt }
                writeFile(current.copy(observations = next))
                next
            }
        }

    private fun writeFile(snapshot: SurveyFile) {
        val bytes = json.encodeToString(snapshot.copy(schemaVersion = 2)).toByteArray(Charsets.UTF_8)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun readFile(): SurveyFile {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return SurveyFile()
        val saved = json.decodeFromString<SurveyFile>(file.openRead().bufferedReader().use { it.readText() })
        check(saved.schemaVersion in 1..2) { "Versi data tidak didukung. Data asli tetap disimpan." }
        return saved
    }
}

