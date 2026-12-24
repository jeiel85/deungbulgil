package com.jeiel85.deungbulgil.core

import kotlin.random.Random

/** Yard [number]: walls, and lanterns to place so that every free cell is lit. The number seeds it, so it is the same for everyone. */
class Yard(val number: Int) {
    val w: Int
    val h: Int
    val walls: Set<Int>
    /** For some walls, how many lanterns stand right beside them. */
    val clues: Map<Int, Int>
    /** One way to light it all. */
    val solution: Set<Int>
    val free get() = w * h - walls.size

    init {
        val size = SIZES[((number - 1) / 3).coerceAtMost(SIZES.lastIndex)]
        w = size.first; h = size.second
        val random = Random(number * 7919L + 5)
        val stones = HashSet<Int>()
        do { stones.clear(); for (i in 0 until w * h) if (random.nextFloat() < .2f) stones += i } while (stones.size !in w * h / 8..w * h / 4)
        // Any unlit cell is seen by no lantern, so a lantern put there never shines on another one.
        val lamps = LinkedHashSet<Int>(); val lit = BooleanArray(w * h)
        for (c in (0 until w * h).filter { it !in stones }.shuffled(random)) if (!lit[c]) { lamps += c; for (s in seen(c, stones)) lit[s] = true }
        walls = stones; solution = lamps
        // The first yards teach placing and lighting only.
        clues = stones.sorted().filter { number > 3 && random.nextFloat() < .55f }.associateWith { wall -> around(wall).count { it in lamps } }
    }

    fun around(i: Int) = buildList { if (i % w > 0) add(i - 1); if (i % w < w - 1) add(i + 1); if (i >= w) add(i - w); if (i < w * (h - 1)) add(i + w) }
    /** The cells a lantern on [from] lights: its own, and each way until a wall. */
    fun seen(from: Int) = seen(from, walls)
    private fun seen(from: Int, stones: Set<Int>) = buildList {
        add(from)
        for ((dx, dy) in WAYS) { var x = from % w + dx; var y = from / w + dy; while (x in 0 until w && y in 0 until h && x + y * w !in stones) { add(x + y * w); x += dx; y += dy } }
    }

    private companion object { val SIZES = listOf(5 to 5, 5 to 6, 6 to 6, 6 to 7, 6 to 8, 7 to 8); val WAYS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1) }
}
