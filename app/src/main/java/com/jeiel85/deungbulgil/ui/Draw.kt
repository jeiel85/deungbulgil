package com.jeiel85.deungbulgil.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.deungbulgil.core.Yard
import kotlin.math.abs
import kotlin.math.sin

/** The night a yard lies in. */
class Night(val name: String, ground: Long, tile: Long, wall: Long, ink: Long) {
    val ground = Color(ground); val tile = Color(tile); val wall = Color(wall); val ink = Color(ink)
}
val NIGHTS = listOf(
    Night("초저녁", 0xFF2A294B, 0xFF39385F, 0xFF6F6D93, 0xFFF1ECFA),
    Night("한밤", 0xFF131A2C, 0xFF1E2840, 0xFF50607F, 0xFFE6ECF7),
    Night("비 갠 밤", 0xFF142C2B, 0xFF1F3D3B, 0xFF56807A, 0xFFE4F2EE),
    Night("새벽", 0xFF382A38, 0xFF4A394A, 0xFF8C7488, 0xFFF7EBF1),
)
val Yard.night get() = NIGHTS[(number - 1) % NIGHTS.size]
val WARM = Color(0xFFFFC76B)
private val LIT = Color(0xFFF0BC6A)
private val WRONG = Color(0xFFEF7B6E)

/** How bright each cell is under [lamps]: brightest at a lantern, fading a little along its beams. */
fun brightness(y: Yard, lamps: Set<Int>) = FloatArray(y.w * y.h).also { b ->
    for (lamp in lamps) for (c in y.seen(lamp)) b[c] = maxOf(b[c], (1f - .07f * (abs(c % y.w - lamp % y.w) + abs(c / y.w - lamp / y.w))).coerceAtLeast(.5f))
}

private fun DrawScope.lantern(at: Offset, c: Float, time: Float, clash: Boolean) {
    val flick = .85f + .15f * sin(time * 5f + at.x); val p = if (clash) at + Offset(sin(time * 28f) * c * .02f, 0f) else at
    drawCircle(Brush.radialGradient(listOf((if (clash) WRONG else WARM).copy(alpha = .5f * flick), Color.Transparent), p, c * .72f), c * .72f, p)
    val paper = if (clash) listOf(Color(0xFFFFD2C8), Color(0xFFE2604F)) else listOf(Color(0xFFFFF0C4), Color(0xFFF3A63B))
    drawOval(Brush.verticalGradient(paper, p.y - c * .3f, p.y + c * .3f), p - Offset(c * .23f, c * .29f), Size(c * .46f, c * .58f))
    for (x in listOf(-.1f, .1f)) drawArc(Color(0xFF8A5A22).copy(alpha = .35f), 90f, if (x < 0) 180f else -180f, false, p - Offset(c * (.1f - x), c * .29f), Size(c * .2f, c * .58f), style = Stroke(c * .012f))
    drawCircle(Color.White.copy(alpha = .75f * flick), c * .07f, p + Offset(0f, c * .03f))
    val cap = Color(0xFF4A3426)
    for (dy in listOf(-.33f, .27f)) drawRoundRect(cap, p + Offset(-c * .12f, c * dy), Size(c * .24f, c * .06f), CornerRadius(c * .02f))
    drawLine(cap, p + Offset(0f, c * -.33f), p + Offset(0f, c * -.42f), c * .02f)
}

/** The yard: tiles lit by [bright], walls with their clue pips, and the lanterns. */
fun DrawScope.yard(y: Yard, origin: Offset, c: Float, lamps: Set<Int>, bright: FloatArray, clashing: Set<Int>, time: Float, glow: Float) {
    val night = y.night
    fun corner(i: Int) = origin + Offset(i % y.w * c, i / y.w * c)
    for (i in 0 until y.w * y.h) {
        val at = corner(i) + Offset(c * .04f, c * .04f); val size = Size(c * .92f, c * .92f); val round = CornerRadius(c * .14f)
        if (i !in y.walls) { drawRoundRect(lerp(night.tile, LIT, bright[i] * (.72f + .12f * glow)), at, size, round); continue }
        drawRoundRect(lerp(night.wall, Color.Black, .35f), at + Offset(0f, c * .05f), size, round); drawRoundRect(night.wall, at, Size(size.width, size.height - c * .05f), round)
        drawRoundRect(Color.White.copy(alpha = .12f), at + Offset(c * .08f, c * .07f), Size(size.width - c * .16f, c * .1f), CornerRadius(c * .05f))
        val clue = y.clues[i] ?: continue
        val have = y.around(i).count { it in lamps }; val ink = if (have == clue) WARM else if (have > clue) WRONG else night.ink.copy(alpha = .85f)
        val mid = corner(i) + Offset(c * .5f, c * .47f); val d = c * .15f
        // Pips like on a die; none at all is an empty ring.
        val pips = when (clue) { 0 -> emptyList(); 1 -> listOf(Offset.Zero); 2 -> listOf(Offset(-d, 0f), Offset(d, 0f)); 3 -> listOf(Offset(0f, -d), Offset(-d, d * .8f), Offset(d, d * .8f)); else -> listOf(Offset(-d, -d), Offset(d, -d), Offset(-d, d), Offset(d, d)) }
        if (clue == 0) drawCircle(ink, c * .13f, mid, style = Stroke(c * .04f)) else for (p in pips) drawCircle(ink, c * .075f, mid + p)
    }
    for (lamp in lamps) lantern(corner(lamp) + Offset(c * .5f, c * .52f), c, time, lamp in clashing)
}

/** A lit yard as a picture, for the album. */
fun portrait(y: Yard, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val c = side * .86f / maxOf(y.w, y.h)
        yard(y, center - Offset(y.w * c / 2, y.h * c / 2), c, y.solution, brightness(y, y.solution), emptySet(), 0f, 1f)
    }
}
