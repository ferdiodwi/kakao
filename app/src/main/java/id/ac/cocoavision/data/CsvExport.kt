package id.ac.cocoavision.data

import id.ac.cocoavision.domain.Observation
import id.ac.cocoavision.domain.Side

fun surveyCsv(item: Observation): String {
    if (item.mapVersionId != null) return mappedSurveyCsv(item)
    fun cell(value: Any?): String {
        val text = value?.toString().orEmpty()
        val safe = if (value is String && text.trimStart().firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
        return "\"${safe.replace("\"", "\"\"") }\""
    }
    val records = mutableListOf<List<Any?>>(
        listOf("CocoaVision", "Catatan pengamatan; kolom hitungan kosong berarti belum tersedia, bukan nol"),
        listOf("id_pengamatan", item.id), listOf("kebun", item.farm), listOf("blok", item.block),
        listOf("waktu_pengamatan_epoch_ms", item.createdAt), listOf("jumlah_baris_direncanakan", item.expectedRows),
        listOf("Q_buah_per_jam", item.parameters.productivity), listOf("T_jam_per_hari", item.parameters.hoursPerDay),
        listOf("D_hari", item.parameters.targetDays), listOf("total_matang_blok", item.totalCounts?.ripe),
        listOf("tenaga_kerja_orang", item.totalCounts?.let { runCatching { item.parameters.workersFor(it.ripe) }.getOrNull() }),
        listOf("dasar_Q", if (item.parameters.productivityReference != null) "Acuan literatur sementara; bukan rata-rata mayoritas atau pengukuran kebun" else "Nilai isian pengguna"),
        listOf("sumber_Q", item.parameters.productivityReference?.title),
        listOf("sumber_Q_url", item.parameters.productivityReference?.url),
        listOf("sumber_Q_halaman", item.parameters.productivityReference?.page),
        listOf("acuan_buah_per_orang_per_hari", item.parameters.productivityReference?.podsPerPersonDay),
        listOf("asumsi_jam_untuk_konversi_Q", item.parameters.productivityReference?.assumedHoursPerDay),
        listOf("batasan", "Kanan + kiri tanpa pencocokan buah antarvideo; hitungan ganda mungkin terjadi. Per pohon adalah perkiraan posisi kamera, belum tervalidasi."),
        emptyList(),
        listOf("baris", "pohon", "sisi", "video", "mulai_ms", "akhir_ms", "matang", "mentah", "busuk", "status", "latitude_pohon", "longitude_pohon", "accuracy_pohon_m", "gps_samples"),
    )
    item.rows.forEach { row ->
        for (tree in 1..row.treeCount) Side.entries.forEach { side ->
            val video = row.video(side)
            val segment = video?.segments?.firstOrNull { it.treeNumber == tree }
            val count = video?.analysis?.perTree?.get(tree) ?: video?.counts?.get(tree)
            val location = row.treeLocations.firstOrNull { it.treeNumber == tree }
            records += listOf(row.name, tree, side.label, video?.name, segment?.startMs, segment?.endMs,
                count?.ripe, count?.unripe, count?.rotten,
                when {
                    video == null -> "video belum dipilih"
                    video.analysis != null && count == null -> "pengaitan pohon belum jelas"
                    segment == null && row.assignmentMode == id.ac.cocoavision.domain.AssignmentMode.MANUAL -> "belum ditandai"
                    count == null -> "belum diproses"
                    else -> "selesai, perkiraan GPS jika mode GPS"
                }, location?.latitude, location?.longitude, location?.accuracyMeters, video?.gpsSamples?.size)
        }
    }
    records += emptyList<Any?>()
    records += listOf("baris", "sisi", "matang_video", "mentah_video", "busuk_video", "matang_belum_terkait", "mentah_belum_terkait", "busuk_belum_terkait", "frame_gps_belum_jelas", "frame_diproses", "frame_gagal", "sampling_fps", "inferensi_ms_tanpa_10_awal", "fps_inferensi", "fps_keseluruhan", "model_bytes", "tracker")
    item.rows.forEach { row -> Side.entries.forEach { side -> row.video(side)?.analysis?.let { result ->
        val metrics = result.metrics
        records += listOf(row.name, side.label, result.total.ripe, result.total.unripe, result.total.rotten,
            result.unassigned.ripe, result.unassigned.unripe, result.unassigned.rotten, result.uncertainGpsFrames,
            metrics.processedFrames, metrics.skippedFrames, metrics.samplingFps, metrics.meanInferenceMs,
            metrics.inferenceFps, metrics.endToEndFps, metrics.modelBytes, result.trackerName)
    } } }
    records += emptyList<Any?>()
    records += listOf("baris", "sisi", "status_pengaitan_gps", "jumlah_frame")
    item.rows.forEach { row -> Side.entries.forEach { side -> row.video(side)?.analysis?.gpsStatusFrames?.forEach { (status, frames) ->
        records += listOf(row.name, side.label, status.name, frames)
    } } }
    return records.joinToString("\r\n") { record -> record.joinToString(",", transform = ::cell) } + "\r\n"
}

private fun mappedSurveyCsv(item: Observation): String {
    val final = item.finalReport
    val records = mutableListOf<List<Any?>>(
        listOf("CocoaVision", "Laporan pengamatan lokal; nilai kosong berarti belum tersedia, bukan nol"),
        listOf("status", if (final != null) "FINAL" else "DRAF"),
        listOf("session_id", item.id), listOf("garden_id", item.gardenId), listOf("kebun", item.farm), listOf("blok", item.block),
        listOf("created_at_epoch_ms", item.createdAt), listOf("finalized_at_epoch_ms", final?.finalizedAt),
        listOf("map_version_id", item.mapVersionId), listOf("map_version", item.mapVersionNumber), listOf("source_csv_sha256", item.mapSourceSha256),
        listOf("mapped_trees", item.snapshotTrees.size), listOf("reviewed_rows", item.completedRows), listOf("expected_rows", item.expectedRows),
        listOf("coverage_direction_confirmed_at", item.coverageDirectionConfirmedAt),
        listOf("Q_buah_per_orang_per_jam", item.parameters.productivity), listOf("T_jam_per_hari", item.parameters.hoursPerDay), listOf("D_hari", item.parameters.targetDays),
        listOf("matang_blok", final?.counts?.ripe ?: item.totalCounts?.ripe), listOf("mentah_blok", final?.counts?.unripe ?: item.totalCounts?.unripe), listOf("busuk_blok", final?.counts?.rotten ?: item.totalCounts?.rotten),
        listOf("TK_final_orang", final?.workers), listOf("rumus", "ceil(total_matang_blok / (Q * T * D))"),
        listOf("model_sha256", item.modelId), listOf("config_id", item.configId), listOf("config_snapshot", item.configSnapshot),
        listOf("app_version", item.appVersion), listOf("device_info", item.deviceInfo),
        listOf("parameter_note", item.parameterNote),
        listOf("batasan", "Kanan + kiri tanpa pencocokan buah antarvideo. Hitung ganda, buah tertutup, dan ID terputus dapat menimbulkan galat. GPS hanya dokumentasi lokasi perekam; tidak ada jumlah buah per pohon. Belum divalidasi terhadap sensus manual."),
        emptyList(), listOf("baris", "pohon_terpetakan", "status", "reviewed_at_epoch_ms", "matang", "mentah", "busuk"),
    )
    item.rows.forEach { row -> records += listOf(row.name, row.treeCount, row.workflowStatus, row.reviewedAt, row.totalCounts?.ripe, row.totalCounts?.unripe, row.totalCounts?.rotten) }
    records += emptyList<Any?>()
    records += listOf("baris", "sisi", "video", "video_sha256", "accepted_at_epoch_ms", "width", "height", "rotation_deg", "fps_metadata", "duration_ms", "gps_status", "gps_samples", "matang", "mentah", "busuk", "processed_frames", "stride", "warmup_excluded", "timed_frames", "mean_inference_ms", "inference_fps", "pipeline_fps", "elapsed_ms", "end_to_end_fps", "model_bytes", "model_sha256", "config_id", "track_audit_path")
    item.rows.forEach { row -> Side.entries.forEach { side ->
        val video = row.video(side); val result = video?.analysis; val m = result?.metrics
        records += listOf(row.name, side.label, video?.name, video?.sha256, video?.acceptedAt, video?.width, video?.height, video?.rotationDegrees, video?.frameRate, video?.durationMs,
            video?.gpsStatus, video?.gpsSamples?.size, result?.total?.ripe, result?.total?.unripe, result?.total?.rotten,
            m?.processedFrames, m?.frameStride, if (m != null) 10 else null, m?.timedFrames, m?.meanInferenceMs, m?.inferenceFps, m?.pipelineFps, m?.elapsedMs, m?.endToEndFps, m?.modelBytes, result?.modelSha256, result?.configId, result?.trackAuditPath)
    } }
    records += emptyList<Any?>()
    records += listOf("peta_blok", "peta_baris", "peta_pohon", "latitude", "longitude", "accuracy_m", "tree_order", "recorded_at")
    item.snapshotTrees.forEach { tree -> records += listOf(tree.block, tree.row, tree.code, tree.latitude, tree.longitude, tree.accuracyMeters, tree.order, tree.recordedAt) }
    fun cell(value: Any?): String {
        val text = value?.toString().orEmpty()
        val safe = if (value is String && text.trimStart().firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
        return "\"${safe.replace("\"", "\"\"")}\""
    }
    return records.joinToString("\r\n") { it.joinToString(",", transform = ::cell) } + "\r\n"
}

