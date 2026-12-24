package com.jeiel85.deungbulgil.core

/** The lanterns placed in one yard so far. [log] is an earlier [Lamps.log]. */
class Lamps(val yard: Yard, log: String = "") {
    private val placed = LinkedHashSet<Int>()

    init {
        val old = log.split(',').map { it.toIntOrNull() }
        // A log is used only when every entry is a place where a lantern can stand in this yard.
        if (old.size == old.toSet().size && old.all { it != null && it in 0 until yard.w * yard.h && it !in yard.walls }) old.forEach { placed += it!! }
    }

    val cells: Set<Int> get() = placed
    val log get() = placed.joinToString(",")
    /** The lanterns that shine on another lantern. */
    val clashing get() = placed.filterTo(HashSet()) { lamp -> yard.seen(lamp).any { it != lamp && it in placed } }
    val lit get() = BooleanArray(yard.w * yard.h).also { for (lamp in placed) for (c in yard.seen(lamp)) it[c] = true }
    fun beside(wall: Int) = yard.around(wall).count { it in placed }
    val done get() = clashing.isEmpty() && yard.clues.all { (wall, n) -> beside(wall) == n } && lit.let { on -> (0 until yard.w * yard.h).all { on[it] || it in yard.walls } }

    /** Puts a lantern on [cell] or takes it away; false when nothing can stand there or the yard is done. */
    fun toggle(cell: Int): Boolean {
        if (done || cell !in 0 until yard.w * yard.h || cell in yard.walls) return false
        if (!placed.remove(cell)) placed += cell
        return true
    }

    fun clear() = placed.clear()

    /** One step toward the planned way: a lantern that is not part of it goes, or a missing one comes. False when done. */
    fun hint(): Boolean {
        if (done) return false
        val wrong = placed.firstOrNull { it !in yard.solution }
        if (wrong != null) placed -= wrong else placed += yard.solution.first { it !in placed }
        return true
    }
}
