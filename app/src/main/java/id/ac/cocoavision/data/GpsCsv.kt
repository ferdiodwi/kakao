package id.ac.cocoavision.data

import id.ac.cocoavision.domain.GpsSample
import id.ac.cocoavision.domain.TreeLocation
import id.ac.cocoavision.domain.validateGpsTrace
import id.ac.cocoavision.domain.validateTreeLocations

private fun csvRows(text: String, firstColumn: String): List<List<String>> {
    require(text.length <= 4_000_000) { "CSV terlalu besar, maksimal 4 MB teks." }
    val lines = text.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.toList()
    require(lines.isNotEmpty()) { "CSV kosong." }
    require(lines.first().trim() == "$firstColumn,latitude,longitude,accuracy_m") {
        "Header CSV harus: $firstColumn,latitude,longitude,accuracy_m"
    }
    return lines.drop(1).mapIndexed { index, line ->
        val cells = line.split(',').map { it.trim() }
        require(cells.size == 4) { "Baris CSV ${index + 2} harus memiliki empat kolom. Gunakan titik untuk desimal." }
        cells
    }
}

fun parseTreeLocationsCsv(text: String, treeCount: Int): List<TreeLocation> {
    val parsed = csvRows(text, "tree_number").mapIndexed { index, cells ->
        try { TreeLocation(cells[0].toInt(), cells[1].toDouble(), cells[2].toDouble(), cells[3].takeIf { it.isNotBlank() }?.toDouble()) }
        catch (_: NumberFormatException) { error("Angka pada baris CSV ${index + 2} tidak valid.") }
    }
    require(parsed.isNotEmpty()) { "CSV belum berisi koordinat pohon." }
    require(validateTreeLocations(parsed, treeCount) == null) { validateTreeLocations(parsed, treeCount).orEmpty() }
    return parsed.sortedBy { it.treeNumber }
}

fun parseGpsTraceCsv(text: String, durationMs: Long): List<GpsSample> {
    val parsed = csvRows(text, "time_ms").mapIndexed { index, cells ->
        try { GpsSample(cells[0].toLong(), cells[1].toDouble(), cells[2].toDouble(), cells[3].takeIf { it.isNotBlank() }?.toDouble()) }
        catch (_: NumberFormatException) { error("Angka pada baris CSV ${index + 2} tidak valid.") }
    }
    val error = validateGpsTrace(parsed, durationMs)
    require(error == null) { error.orEmpty() }
    return parsed
}

fun gpsTraceCsv(samples: List<GpsSample>): String = "time_ms,latitude,longitude,accuracy_m\r\n" + samples.joinToString("\r\n") {
    "${it.timeMs},${it.latitude},${it.longitude},${it.accuracyMeters ?: ""}"
} + "\r\n"

fun treeLocationsCsv(locations: List<TreeLocation>): String = "tree_number,latitude,longitude,accuracy_m\r\n" +
    locations.sortedBy { it.treeNumber }.joinToString("\r\n") {
        "${it.treeNumber},${it.latitude},${it.longitude},${it.accuracyMeters ?: ""}"
    } + "\r\n"

