package id.ac.cocoavision.domain

data class CsvRecord(val number: Int, val values: List<String>)
data class CsvTable(val headers: List<String>, val records: List<CsvRecord>, val delimiter: Char)
data class ColumnMapping(
    val block: String = "", val row: String = "", val tree: String = "",
    val latitude: String = "", val longitude: String = "", val accuracy: String = "",
    val order: String = "", val recordedAt: String = "", val notes: String = "",
)
data class ImportIssue(val record: Int?, val message: String)
data class GardenValidation(val trees: List<MappedTree>, val errors: List<ImportIssue>, val warnings: List<ImportIssue>, val totalRecords: Int) {
    val canSave get() = trees.isNotEmpty() && errors.isEmpty()
    val blocks get() = trees.map { it.block }.distinct().size
    val rows get() = trees.map { it.block to it.row }.distinct().size
    val uniqueTrees get() = trees.map { it.key }.distinct().size
}

fun parseGardenCsv(text: String, separator: Char? = null): CsvTable {
    require(text.length <= 8_000_000) { "CSV terlalu besar. Maksimal 8 MB teks untuk prototipe ini." }
    val source = text.removePrefix("\uFEFF")
    require(source.isNotBlank()) { "Berkas CSV kosong." }
    fun countDelimiter(candidate: Char): Int {
        var quoted = false; var count = 0
        for (char in source) {
            if (char == '"') quoted = !quoted
            if (!quoted && (char == '\n' || char == '\r')) break
            if (!quoted && char == candidate) count++
        }
        return count
    }
    val delimiter = separator ?: if (countDelimiter(';') > countDelimiter(',')) ';' else ','
    require(delimiter == ',' || delimiter == ';')
    val records = mutableListOf<CsvRecord>()
    var line = 1; var recordLine = 1; var quoted = false; var endedQuote = false
    val cells = mutableListOf<String>(); val field = StringBuilder()
    var i = 0
    fun finishField() { cells += field.toString(); field.setLength(0); endedQuote = false }
    fun finishRecord() {
        finishField()
        if (cells.any { it.isNotBlank() }) records += CsvRecord(recordLine, cells.toList())
        cells.clear()
        require(records.size <= 50001) { "Maksimal 50.000 record pohon per berkas." }
    }
    while (i < source.length) {
        val char = source[i]
        when {
            quoted && char == '"' && source.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
            quoted && char == '"' -> { quoted = false; endedQuote = true }
            quoted -> { field.append(char); if (char == '\n') line++ }
            char == '"' -> { require(field.isEmpty() && !endedQuote) { "Tanda kutip tidak valid pada baris $line." }; quoted = true }
            char == delimiter -> finishField()
            char == '\n' || char == '\r' -> {
                finishRecord()
                if (char == '\r' && source.getOrNull(i + 1) == '\n') i++
                line++; recordLine = line
            }
            endedQuote && !char.isWhitespace() -> error("Karakter setelah kutip penutup tidak valid pada baris $line.")
            !endedQuote -> field.append(char)
        }
        i++
    }
    require(!quoted) { "Tanda kutip CSV belum ditutup pada record mulai baris $recordLine." }
    if (field.isNotEmpty() || cells.isNotEmpty() || endedQuote) finishRecord()
    require(records.isNotEmpty()) { "CSV belum memiliki header." }
    val headers = records.first().values.map { it.trim() }
    require(headers.all { it.isNotBlank() } && headers.distinct().size == headers.size) { "Nama kolom CSV tidak boleh kosong atau berulang." }
    require(headers.size >= 5) { "CSV membutuhkan kolom blok, baris, pohon, lintang, dan bujur." }
    return CsvTable(headers, records.drop(1), delimiter)
}

fun inferColumns(headers: List<String>): ColumnMapping {
    fun find(vararg aliases: String): String = headers.firstOrNull { header ->
        header.lowercase().filter { it.isLetterOrDigit() } in aliases
    }.orEmpty()
    return ColumnMapping(
        find("blockid", "blok", "block", "idblok", "kodeblok"),
        find("rowid", "baris", "row", "idbaris", "kodebaris"),
        find("treeid", "pohon", "tree", "idpohon", "nomorpohon", "kodepohon", "name"),
        find("latitude", "lat", "lintang"), find("longitude", "lon", "lng", "bujur", "long"),
        find("accuracym", "accuracy", "akurasi", "ketelitian", "horizontalaccuracy"),
        find("treeorder", "urutan", "order", "urutanpohon"),
        find("recordedat", "timestamp", "datetime", "waktu", "tanggal"), find("notes", "catatan", "description", "deskripsi"),
    )
}

fun validateGardenCsv(table: CsvTable, mapping: ColumnMapping): GardenValidation {
    val errors = mutableListOf<ImportIssue>(); val warnings = mutableListOf<ImportIssue>()
    val required = listOf("blok" to mapping.block, "baris" to mapping.row, "pohon" to mapping.tree, "latitude" to mapping.latitude, "longitude" to mapping.longitude)
    required.forEach { (name, column) -> if (column !in table.headers) errors += ImportIssue(null, "Pilih kolom $name.") }
    val selected = listOf(mapping.block, mapping.row, mapping.tree, mapping.latitude, mapping.longitude, mapping.accuracy, mapping.order, mapping.recordedAt, mapping.notes).filter { it.isNotEmpty() }
    if (selected.distinct().size != selected.size) errors += ImportIssue(null, "Setiap kolom sumber hanya boleh dipakai sekali dalam pemetaan.")
    if (required.map { it.second }.filter { it.isNotEmpty() }.distinct().size != required.count { it.second.isNotEmpty() }) errors += ImportIssue(null, "Kolom wajib harus dipetakan ke kolom yang berbeda.")
    if (errors.isNotEmpty()) return GardenValidation(emptyList(), errors, warnings, table.records.size)
    fun value(record: CsvRecord, column: String): String = table.headers.indexOf(column).takeIf { it >= 0 }?.let { record.values.getOrNull(it)?.trim() }.orEmpty()
    val identities = mutableMapOf<List<String>, Int>()
    val orders = mutableMapOf<Triple<String, String, Int>, Int>()
    val points = mutableMapOf<Pair<Double, Double>, Int>()
    val trees = mutableListOf<MappedTree>()
    table.records.forEach { record ->
        if (record.values.size != table.headers.size) { errors += ImportIssue(record.number, "Jumlah kolom berbeda dengan header."); return@forEach }
        val block = value(record, mapping.block); val row = value(record, mapping.row); val code = value(record, mapping.tree)
        val lat = parseDecimal(value(record, mapping.latitude)); val lon = parseDecimal(value(record, mapping.longitude))
        val accuracyText = value(record, mapping.accuracy); val accuracy = parseDecimal(accuracyText)
        val orderText = value(record, mapping.order); val order = orderText.toIntOrNull()
        val before = errors.size
        if (block.isBlank() || row.isBlank() || code.isBlank()) errors += ImportIssue(record.number, "Blok, baris, dan ID pohon wajib diisi.")
        if (listOf(block, row, code).any { it.length > 128 }) errors += ImportIssue(record.number, "Identitas blok/baris/pohon maksimal 128 karakter.")
        if (lat == null || lon == null || !validCoordinate(lat, lon)) errors += ImportIssue(record.number, "Latitude/longitude tidak valid. Gunakan koordinat WGS84, bukan UTM.")
        if (accuracyText.isNotEmpty() && (accuracy == null || !validAccuracy(accuracy))) errors += ImportIssue(record.number, "Akurasi GPS harus angka positif atau dikosongkan.")
        if (orderText.isNotEmpty() && (order == null || order <= 0)) errors += ImportIssue(record.number, "Urutan pohon harus bilangan bulat positif.")
        val key = listOf(block, row, code)
        identities.putIfAbsent(key, record.number)?.let { previous -> errors += ImportIssue(record.number, "Identitas $block / $row / $code berulang dengan record $previous.") }
        if (order != null) orders.putIfAbsent(Triple(block, row, order), record.number)?.let { previous -> errors += ImportIssue(record.number, "Urutan pohon berulang dengan record $previous dalam baris yang sama.") }
        if (errors.size == before) {
            val tree = MappedTree(block, row, code, requireNotNull(lat), requireNotNull(lon), accuracy, order,
                value(record, mapping.recordedAt).ifBlank { null }, value(record, mapping.notes).ifBlank { null }, record.number)
            trees += tree
            points.putIfAbsent(lat to lon, record.number)?.let { previous -> warnings += ImportIssue(record.number, "Koordinat sama dengan record $previous. Identitas tetap dipertahankan.") }
        }
    }
    if (table.records.isEmpty()) errors += ImportIssue(null, "CSV belum memiliki record pohon.")
    val missingAccuracy = trees.count { it.accuracyMeters == null }
    if (missingAccuracy > 0) warnings += ImportIssue(null, "Ketelitian GPS tidak tersedia untuk $missingAccuracy pohon; disimpan sebagai kosong.")
    if (trees.any { it.order == null }) warnings += ImportIssue(null, "Sebagian urutan pohon tidak tersedia. Konfirmasi arah perekaman dari daftar ID saat memulai sesi.")
    val sorted = trees.sortedBy { it.latitude }
    var closePairs = 0
    for (index in sorted.indices) for (next in index + 1..minOf(index + 12, sorted.lastIndex)) {
        val a = sorted[index]; val b = sorted[next]
        if (a.latitude == b.latitude && a.longitude == b.longitude) continue
        if (distanceMeters(a.latitude, a.longitude, b.latitude, b.longitude) < 1) closePairs++
    }
    if (closePairs > 0) warnings += ImportIssue(null, "$closePairs pasangan titik berjarak kurang dari 1 meter. Periksa pemetaan sebelum survei.")
    return GardenValidation(trees, errors, warnings, table.records.size)
}

