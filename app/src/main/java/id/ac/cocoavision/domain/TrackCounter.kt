package id.ac.cocoavision.domain

class TrackCounter {
    private data class Evidence(val classes: DoubleArray = DoubleArray(3), val votes: IntArray = IntArray(3), val trees: MutableMap<Int, Int> = mutableMapOf(), var observations: Int = 0, var firstMs: Long = 0, var lastMs: Long = 0)
    private val identities = linkedMapOf<Int, Evidence>()
    private val visited = mutableSetOf<Int>()

    fun observe(tracks: List<TrackedDetection>, assignedTree: Int?, timeMs: Long = 0) {
        if (assignedTree != null) visited += assignedTree
        tracks.forEach { track ->
            require(track.detection.classId in 0..2)
            val evidence = identities.getOrPut(track.id) { Evidence() }
            if (evidence.observations == 0) evidence.firstMs = timeMs
            evidence.lastMs = timeMs
            evidence.observations++
            evidence.votes[track.detection.classId]++
            evidence.classes[track.detection.classId] += track.detection.score
            if (assignedTree != null) evidence.trees[assignedTree] = (evidence.trees[assignedTree] ?: 0) + 1
        }
    }

    data class Counts(val total: FruitCounts, val perTree: Map<Int, FruitCounts>, val unassigned: FruitCounts, val visitedTrees: Set<Int>)

    private fun winner(evidence: Evidence): Int = (0..2).sortedWith(
        compareByDescending<Int> { evidence.votes[it] }.thenByDescending { evidence.classes[it] }.thenBy { it }
    ).first()

    fun audit(): List<TrackAudit> = identities.map { (id, evidence) ->
        TrackAudit(id, evidence.firstMs, evidence.lastMs, winner(evidence), evidence.votes.toList(), evidence.classes.toList())
    }

    fun finish(): Counts {
        var total = FruitCounts.Zero; var unassigned = FruitCounts.Zero
        val trees = visited.associateWith { FruitCounts.Zero }.toMutableMap()
        identities.values.forEach { evidence ->
            val classId = winner(evidence)
            val count = when (classId) { 0 -> FruitCounts(1, 0, 0); 1 -> FruitCounts(0, 1, 0); else -> FruitCounts(0, 0, 1) }
            total += count
            val ordered = evidence.trees.entries.sortedByDescending { it.value }
            val winner = ordered.firstOrNull()
            val assigned = winner?.takeIf { it.value > evidence.observations / 2.0 }?.key
            if (assigned == null) unassigned += count else trees[assigned] = trees.getValue(assigned) + count
        }
        return Counts(total, trees.toMap(), unassigned, visited.toSet())
    }
}

