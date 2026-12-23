package id.ac.cocoavision.domain

import kotlinx.serialization.Serializable

@Serializable
data class MappedTree(
    val block: String, val row: String, val code: String,
    val latitude: Double, val longitude: Double,
    val accuracyMeters: Double? = null, val order: Int? = null,
    val recordedAt: String? = null, val notes: String? = null, val sourceRecord: Int = 0,
) {
    val key: List<String> get() = listOf(block, row, code)
}

@Serializable
data class GardenMap(
    val id: String, val version: Int, val trees: List<MappedTree>,
    val sourceName: String, val sourcePath: String, val sourceSha256: String,
    val importedAt: Long,
) {
    val blocks: List<String> get() = trees.map { it.block }.distinct().sortedWith(naturalCodeOrder)
    val rowCount: Int get() = trees.map { it.block to it.row }.distinct().size
    fun rows(block: String): List<String> = trees.filter { it.block == block }.map { it.row }.distinct().sortedWith(naturalCodeOrder)
}

@Serializable
data class Garden(
    val id: String, val name: String, val location: String, val notes: String,
    val createdAt: Long, val maps: List<GardenMap>, val archivedAt: Long? = null,
) {
    val activeMap: GardenMap? get() = maps.maxByOrNull { it.version }
}

val naturalCodeOrder = Comparator<String> { first, second ->
    val partsA = Regex("\\d+|\\D+").findAll(first).map { it.value }.toList()
    val partsB = Regex("\\d+|\\D+").findAll(second).map { it.value }.toList()
    var difference = 0
    for (i in 0 until minOf(partsA.size, partsB.size)) {
        val a = partsA[i]; val b = partsB[i]
        difference = if (a.first().isDigit() && b.first().isDigit()) a.toBigInteger().compareTo(b.toBigInteger()) else a.compareTo(b, ignoreCase = true)
        if (difference != 0) break
    }
    if (difference == 0) partsA.size.compareTo(partsB.size).takeIf { it != 0 } ?: first.compareTo(second) else difference
}

data class MapDifference(val added: Int, val removed: Int, val changed: Int)
fun compareMaps(previous: List<MappedTree>, next: List<MappedTree>): MapDifference {
    val old = previous.associateBy { it.key }; val new = next.associateBy { it.key }
    return MapDifference((new.keys - old.keys).size, (old.keys - new.keys).size,
        (old.keys intersect new.keys).count { key -> old.getValue(key).copy(sourceRecord = 0) != new.getValue(key).copy(sourceRecord = 0) })
}

@Serializable
data class FinalReport(val counts: FruitCounts, val workers: Int, val finalizedAt: Long, val rowCount: Int, val treeCount: Int)

fun createMappedSurvey(id: String, garden: Garden, block: String, parameters: HarvestParameters, now: Long): Observation {
    require(parameters.validate() == null) { parameters.validate().orEmpty() }
    val map = requireNotNull(garden.activeMap) { "Impor data peta kebun terlebih dahulu." }
    require(block in map.blocks) { "Blok tidak ditemukan dalam versi peta ini." }
    val trees = map.trees.filter { it.block == block }
    val rows = map.rows(block).map { code ->
        val members = trees.filter { it.row == code }.sortedWith(compareBy<MappedTree> { it.order ?: Int.MAX_VALUE }.thenComparator { a, b -> naturalCodeOrder.compare(a.code, b.code) })
        RowSurvey("$id-row-${map.rows(block).indexOf(code)}", code, members.size,
            assignmentMode = AssignmentMode.ROW, mappedTrees = members)
    }
    return Observation(id, garden.name, block, rows.size, parameters, now, now, rows,
        gardenId = garden.id, mapVersionId = map.id, mapVersionNumber = map.version,
        mapSourceSha256 = map.sourceSha256, snapshotTrees = trees)
}

fun finalizeSurvey(item: Observation, now: Long): Observation {
    require(item.finalReport == null) { "Sesi ini sudah final. Buat pengamatan baru untuk perubahan." }
    require(item.canFinalize) { "Periksa dan simpan hasil seluruh baris sebelum menyelesaikan blok." }
    val counts = requireNotNull(item.totalCounts)
    return item.copy(finalReport = FinalReport(counts, item.parameters.workersFor(counts.ripe), now, item.rows.size, item.snapshotTrees.size), updatedAt = now)
}

