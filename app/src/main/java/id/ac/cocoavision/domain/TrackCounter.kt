package id.ac.cocoavision.domain

class TrackCounter {
    private data class Evidence(val classes: DoubleArray = DoubleArray(3), val trees: MutableMap<Int, Int> = mutableMapOf(), var observations: Int = 0)
    private val identities = linkedMapOf<Int, Evidence>()
    private val visited = mutableSetOf<Int>()

    fun observe(tracks: List<TrackedDetection>, assignedTree: Int?) {
        if (assignedTree != null) visited += assignedTree
        tracks.forEach { track ->
            require(track.detection.classId in 0..2)
            val evidence = identities.getOrPut(track.id) { Evidence() }
            evidence.observations++
            evidence.classes[track.detection.classId] += track.detection.score
            if (assignedTree != null) evidence.trees[assignedTree] = (evidence.trees[assignedTree] ?: 0) + 1
        }
    }

    data class Counts(val total: FruitCounts, val perTree: Map<Int, FruitCounts>, val unassigned: FruitCounts, val visitedTrees: Set<Int>)

    fun finish(): Counts {
        var total = FruitCounts.Zero; var unassigned = FruitCounts.Zero
        val trees = visited.associateWith { FruitCounts.Zero }.toMutableMap()
        identities.values.forEach { evidence ->
            val classId = evidence.classes.indices.maxBy { evidence.classes[it] }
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

