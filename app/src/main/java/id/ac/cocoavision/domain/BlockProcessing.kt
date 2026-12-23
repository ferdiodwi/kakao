package id.ac.cocoavision.domain

suspend fun analyzeBlock(
    observation: Observation,
    analyzeVideo: suspend (RowSurvey, Side) -> VideoAnalysis,
): Observation {
    require(observation.isReady) { "Lengkapi video kanan dan kiri pada seluruh ${observation.expectedRows} baris sebelum menghitung lahan." }
    val rows = observation.rows.map { row ->
        val right = analyzeVideo(row, Side.RIGHT)
        val left = analyzeVideo(row, Side.LEFT)
        row.copy(
            right = requireNotNull(row.right).copy(analysis = right, counts = right.perTree),
            left = requireNotNull(row.left).copy(analysis = left, counts = left.perTree),
        )
    }
    return observation.copy(rows = rows)
}
