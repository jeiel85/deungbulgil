package com.jeiel85.deungbulgil

import com.jeiel85.deungbulgil.core.Lamps
import com.jeiel85.deungbulgil.core.Yard
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    private val yards = (1..150).map { Yard(it) }
    private fun solved(y: Yard) = Lamps(y, y.solution.joinToString(","))

    @Test fun `the planned lanterns light every yard without shining on each other`() = yards.forEach { y ->
        val l = solved(y)
        assertTrue("yard ${y.number}", l.done); assertTrue(l.clashing.isEmpty()); assertTrue(y.solution.size >= 2 && y.solution.none { it in y.walls })
        assertTrue("yard ${y.number}", y.walls.size in y.w * y.h / 8..y.w * y.h / 4); assertTrue(y.clues.keys.all { it in y.walls })
    }

    @Test fun `a yard is the same every time, later ones are bigger and only they have clues`() {
        for (n in listOf(1, 8, 30)) { assertEquals(Yard(n).solution, Yard(n).solution); assertEquals(Yard(n).walls, Yard(n).walls); assertEquals(Yard(n).clues, Yard(n).clues) }
        assertEquals(25, yards[0].w * yards[0].h); assertEquals(56, yards.last().w * yards.last().h)
        assertTrue(yards.zipWithNext().all { (a, b) -> a.w * a.h <= b.w * b.h })
        assertTrue(yards.take(3).all { it.clues.isEmpty() }); assertTrue(yards.drop(3).count { it.clues.isNotEmpty() } > 140)
    }

    @Test fun `a lantern lights its row and column up to the walls`() {
        val y = yards[2]; val l = Lamps(y); val c = y.solution.first()
        assertTrue(l.toggle(c)); val on = l.lit
        for (i in 0 until y.w * y.h) {
            val row = i / y.w == c / y.w && (minOf(i, c)..maxOf(i, c)).none { it in y.walls }
            val column = i % y.w == c % y.w && (minOf(i, c)..maxOf(i, c) step y.w).none { it in y.walls }
            assertEquals("cell $i", row || column, on[i])
        }
        assertFalse(l.toggle(y.walls.first())); assertFalse(l.toggle(-1)); assertFalse(l.toggle(y.w * y.h))
        assertTrue(l.toggle(c)); assertTrue(l.cells.isEmpty()); assertTrue(l.lit.none { it })
    }

    @Test fun `lanterns that see each other clash and the yard is not done`() = yards.take(40).forEach { y ->
        val l = solved(y); val a = y.solution.first()
        val b = y.seen(a).first { it != a }
        // The yard is done, so nothing can be changed any more.
        assertFalse(l.toggle(b))
        val m = Lamps(y, (y.solution + b).joinToString(","))
        assertEquals(setOf(a, b), m.clashing.intersect(setOf(a, b))); assertFalse(m.done)
    }

    @Test fun `a clue that is not met keeps the yard open`() {
        val y = yards.first { y -> y.clues.any { (wall, n) -> n == 0 && y.around(wall).any { it !in y.walls } } }
        val wall = y.clues.entries.first { (wall, n) -> n == 0 && y.around(wall).any { it !in y.walls } }.key
        val extra = y.around(wall).first { it !in y.walls }
        val l = Lamps(y, (y.solution + extra).joinToString(","))
        assertEquals(1, l.beside(wall)); assertFalse(l.done)
    }

    @Test fun `help finishes any yard from any lanterns`() = yards.take(90).forEach { y ->
        val random = Random(y.number); val l = Lamps(y)
        repeat(random.nextInt(12)) { l.toggle(random.nextInt(y.w * y.h)) }
        var asked = 0
        while (!l.done) { assertTrue(l.hint()); asked++; assertTrue("yard ${y.number}", asked <= y.w * y.h) }
        assertFalse(l.hint()); assertTrue(l.lit.withIndex().all { (i, on) -> on || i in y.walls })
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val y = yards[10]; val l = Lamps(y); val free = (0 until y.w * y.h).filter { it !in y.walls }
        l.toggle(free[0]); l.toggle(free[5]); assertEquals(l.cells, Lamps(y, l.log).cells)
        for (bad in listOf("", "x", "999", "${free[0]},${free[0]}", "${y.walls.first()}", "${free[0]},,${free[1]}", "-1")) assertTrue(bad, Lamps(y, bad).cells.isEmpty())
    }
}
