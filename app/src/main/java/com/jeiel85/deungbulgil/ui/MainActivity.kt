package com.jeiel85.deungbulgil.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.deungbulgil.core.Lamps
import com.jeiel85.deungbulgil.core.Yard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("yard", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val lamps = remember(number) { Lamps(Yard(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) NIGHTS[1] else lamps.yard.night
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (lamps.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(lamps, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("yard", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("어두운 곳이 하나도 남지 않았어요.", "하나씩 밝히면 돼요.", "서로 눈부시지 않게, 딱 좋은 자리예요.", "오늘 밤은 환하게 쉬어요.", "작은 불빛이 멀리까지 닿았어요.")

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)

@Composable
private fun Play(lamps: Lamps, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val y = lamps.yard; val night = y.night
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var glow by remember { mutableFloatStateOf(if (lamps.done) 1f else 0f) }
    var finished by remember { mutableStateOf(lamps.done) }
    val target = remember(version) { brightness(y, lamps.cells) }
    val clashing = remember(version) { lamps.clashing }
    val bright = remember { brightness(y, lamps.cells) }
    val flies = remember { ArrayList<Fly>() }

    fun changed(placed: Boolean) {
        version++; save(lamps.log)
        if (placed) { sound.place(lamps.cells.size); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } else sound.tok(.2f)
        if (lamps.clashing.isNotEmpty() && placed) sound.tok(.4f)
        if (lamps.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar + gap, w - gap, h - 210 * px)
        // A split screen can be lower than the bars; the yard is then small, never of no size.
        val c = minOf(area.width / y.w, area.height / y.h, 110 * px).coerceAtLeast(6 * px)
        val origin = area.center - Offset(y.w * c / 2, y.h * c / 2)
        fun cellAt(p: Offset): Int? { val cx = floor((p.x - origin.x) / c).toInt(); val cy = floor((p.y - origin.y) / c).toInt(); return if (cx in 0 until y.w && cy in 0 until y.h) cx + cy * y.w else null }

        val goal by rememberUpdatedState(target)
        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                for (i in bright.indices) bright[i] += (goal[i] - bright[i]) * (dt * 7f).coerceAtMost(1f)
                glow += ((if (finished) 1f else 0f) - glow) * (dt * 1.6f).coerceAtMost(1f)
                flies.removeAll { f -> f.at += f.speed * dt; f.life -= dt * .14f; f.life <= 0 }
                if (finished && flies.size < 26 && Random.nextFloat() < dt * 5) flies += Fly(Offset(Random.nextFloat() * w, h * (.25f + Random.nextFloat() * .6f)), Offset((Random.nextFloat() - .5f) * 30 * px, -(8 + Random.nextFloat() * 22) * px), 1f, (1.6f + Random.nextFloat() * 2) * px, Random.nextFloat() * 6f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${y.number}번째 마당, 모두 밝혔어요"; else -> "등불 ${lamps.cells.size}개. 어두운 칸 ${lamps.lit.withIndex().count { (i, on) -> !on && i !in y.walls }}곳, 서로 비추는 등불 ${clashing.size}개" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                down.consume(); var far = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) far = true
                    change.consume()
                    if (!change.pressed) break
                }
                if (!far) cellAt(down.position)?.let { if (lamps.toggle(it)) changed(it in lamps.cells) }
            }
        }) {
            time; version
            yard(y, origin, c, lamps.cells, bright, clashing, time, glow)
            for (f in flies) { val a = (f.life * 3).coerceAtMost(1f) * (.5f + .5f * sin(time * 4f + f.beat)); drawCircle(WARM.copy(alpha = .25f * a), f.size * 3.2f, f.at); drawCircle(Color(0xFFFFF3C9).copy(alpha = a), f.size, f.at) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${y.number}번째 마당", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = night.ink)
            Text(night.name, Modifier.weight(1f).padding(start = 10.dp), color = night.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", night.ink, setSound)
            Tool(Icons.Outlined.GridView, "밝힌 마당 보기", night.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when { clashing.isNotEmpty() -> "등불끼리 마주 보면 눈이 부셔요"; y.number < 4 -> "톡 눌러 등불을 놓고, 모든 칸을 밝혀 주세요"; y.number < 8 -> "돌의 점은 바로 곁에 놓을 등불 수예요"; else -> "" },
                Modifier.weight(1f).padding(start = 4.dp), color = night.ink,
            )
            Tool(Icons.Outlined.Refresh, "등불 모두 거두기", night.ink) { if (lamps.cells.isNotEmpty()) { lamps.clear(); changed(false) } }
            Tool(Icons.Outlined.Lightbulb, "한 번 도와주기", night.ink) { val before = lamps.cells.size; if (lamps.hint()) changed(lamps.cells.size > before) }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("등불 ${lamps.cells.size}개로\n마당이 환해졌어요", color = night.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[y.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = night.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(night.ink, night.ground)) { Text("다음 마당으로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Night, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 밝힌 마당이\n없어요" else "환해진 마당\n${done}곳", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Yard, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Yard(i).let { it to portrait(it) } } }
            val light = card?.first?.night ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 마당" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Night) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
