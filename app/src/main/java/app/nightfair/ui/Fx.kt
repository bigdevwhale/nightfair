package app.nightfair.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * One clock for all the small idle motions (bobbing balloons, swaying lanterns, shimmering beams).
 * Read it only inside drawing or graphicsLayer blocks, so a tick redraws without recomposing.
 */
val LocalClock = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

@Composable
fun WithClock(content: @Composable () -> Unit) {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t.floatValue = (it - start) / 1e9f }
    }
    CompositionLocalProvider(LocalClock provides t, content = content)
}

/** A gentle up-and-down float, different for every [seed]. */
fun Modifier.bob(seed: Int, amp: Float = 4f, speed: Float = 1.6f, tilt: Float = 0f): Modifier = composed {
    val clock = LocalClock.current
    val d = LocalDensity.current.density
    graphicsLayer {
        val t = clock.value
        translationY = sin(t * speed + seed * 1.7f) * amp * d
        if (tilt != 0f) rotationZ = sin(t * speed * 0.7f + seed * 2.3f) * tilt
    }
}

/** Bounces once whenever [key] changes: for counters, goals and buttons. */
fun Modifier.bump(key: Any?, by: Float = 0.35f): Modifier = composed {
    val s = remember { Animatable(1f) }
    val first = remember { mutableIntStateOf(0) }
    LaunchedEffect(key) {
        if (first.intValue++ == 0) return@LaunchedEffect
        s.snapTo(1f + by)
        s.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** A short side-to-side shake (a wrong move) or a nudge in one direction (a move that went nowhere). */
class Shake {
    val x = Animatable(0f)
    val y = Animatable(0f)
    suspend fun no() { for (v in listOf(10f, -8f, 6f, -3f, 0f)) x.animateTo(v, tween(45)) }
    suspend fun nudge(dx: Float, dy: Float) = kotlinx.coroutines.coroutineScope {
        launch { x.animateTo(dx * 9f, tween(70)); x.animateTo(0f, spring(0.35f, Spring.StiffnessMedium)) }
        launch { y.animateTo(dy * 9f, tween(70)); y.animateTo(0f, spring(0.35f, Spring.StiffnessMedium)) }
        Unit
    }
}

fun Modifier.shake(s: Shake): Modifier = composed {
    val d = LocalDensity.current.density
    graphicsLayer { translationX = s.x.value * d; translationY = s.y.value * d }
}

/** What a particle looks like. */
enum class Bit { DOT, PAPER, STAR, RING, STREAK, GHOST, MOTE, PIN }

class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    val born: Long, val life: Float, val color: Color, val size: Float, val bit: Bit,
    val gravity: Float = 0f, val spin: Float = 0f, val drag: Float = 0f,
    val painter: Painter? = null, val to: Offset = Offset.Zero,
)

internal class Floater(val id: Int, val x: Float, val y: Float, val text: String, val color: Color, val big: Boolean)

/**
 * Sparks, paper confetti, rings, light streaks, ghosts of popped pieces and floating words.
 * Positions are in pixels of the [FxLayer] that draws them.
 */
class Fx {
    internal val parts = ArrayList<Particle>()
    internal val version = mutableIntStateOf(0)
    internal val floaters = mutableStateListOf<Floater>()
    private var floaterId = 0
    private val rnd = Random(System.nanoTime())

    private fun add(p: Particle) { parts += p }
    private fun go() { version.intValue++ }

    /** A handful of sparks and bits of paper flying out of a point. */
    fun burst(at: Offset, color: Color, unit: Float, n: Int = 10, paper: Boolean = false, speed: Float = 1f) {
        val now = System.nanoTime()
        repeat(n) { k ->
            val a = (k.toFloat() / n) * 2 * PI.toFloat() + rnd.nextFloat() * 0.6f
            val v = unit * (2.2f + rnd.nextFloat() * 2.6f) * speed
            val tint = if (k % 3 == 0) C.glow else color
            add(Particle(at.x, at.y, cos(a) * v, sin(a) * v - unit * 1.2f, now, 0.45f + rnd.nextFloat() * 0.35f, tint,
                unit * (0.06f + rnd.nextFloat() * 0.06f), if (paper && k % 2 == 0) Bit.PAPER else Bit.DOT,
                gravity = unit * 9f, spin = rnd.nextFloat() * 14f - 7f, drag = 2.2f))
        }
        go()
    }

    /** A widening ring of light. */
    fun ring(at: Offset, color: Color, radius: Float, life: Float = 0.45f) {
        add(Particle(at.x, at.y, 0f, 0f, System.nanoTime(), life, color, radius, Bit.RING)); go()
    }

    /** A flash of light along a line (a gust among the balloons, a beam reaching a crystal). */
    fun streak(from: Offset, to: Offset, color: Color, width: Float, life: Float = 0.4f) {
        add(Particle(from.x, from.y, 0f, 0f, System.nanoTime(), life, color, width, Bit.STREAK, to = to)); go()
    }

    /** The picture of something that has just gone: it swells a little and fades, or drifts off with [vy]. */
    fun ghost(at: Offset, painter: Painter, size: Float, life: Float = 0.3f, vx: Float = 0f, vy: Float = 0f, spin: Float = 0f, gravity: Float = 0f) {
        add(Particle(at.x, at.y, vx, vy, System.nanoTime(), life, Color.White, size, Bit.GHOST, gravity = gravity, spin = spin, painter = painter)); go()
    }

    /** A rolling pin that rolls evenly from one point to another, [size] long, leaving a dusting of sugar behind. */
    fun pin(painter: Painter, from: Offset, to: Offset, size: Float, life: Float) {
        add(Particle(from.x, from.y, 0f, 0f, System.nanoTime(), life, C.cream, size, Bit.PIN, painter = painter, to = to)); go()
    }

    /** Twinkling stars around a point. */
    fun stars(at: Offset, unit: Float, n: Int = 6) {
        val now = System.nanoTime()
        repeat(n) {
            val a = rnd.nextFloat() * 2 * PI.toFloat(); val v = unit * (1f + rnd.nextFloat() * 2f)
            add(Particle(at.x, at.y, cos(a) * v, sin(a) * v, now, 0.6f + rnd.nextFloat() * 0.4f, if (it % 2 == 0) C.glow else C.gold, unit * (0.1f + rnd.nextFloat() * 0.08f), Bit.STAR, drag = 2.5f, spin = rnd.nextFloat() * 6f - 3f))
        }
        go()
    }

    /** Paper confetti raining over a width. */
    fun confetti(width: Float, unit: Float, n: Int = 70) {
        val now = System.nanoTime()
        val cols = listOf(C.brick, C.ochre, C.teal, C.cream, C.gold, C.plum, Color(0xFF7A9A6A))
        repeat(n) {
            add(Particle(rnd.nextFloat() * width, -unit * (1f + rnd.nextFloat() * 6f), rnd.nextFloat() * unit * 2 - unit, unit * (3f + rnd.nextFloat() * 4f),
                now, 2.2f + rnd.nextFloat() * 1.2f, cols[it % cols.size], unit * (0.14f + rnd.nextFloat() * 0.1f), Bit.PAPER,
                gravity = unit * 2.5f, spin = rnd.nextFloat() * 10f - 5f, drag = 0.6f))
        }
        go()
    }

    /** Slow motes of light drifting about (the fair at night). */
    fun mote(width: Float, height: Float, unit: Float) {
        add(Particle(rnd.nextFloat() * width, height * (0.35f + rnd.nextFloat() * 0.6f), rnd.nextFloat() * unit - unit / 2, -unit * (0.3f + rnd.nextFloat() * 0.6f),
            System.nanoTime(), 4f + rnd.nextFloat() * 3f, C.glow, unit * (0.05f + rnd.nextFloat() * 0.05f), Bit.MOTE, spin = rnd.nextFloat() * 6f))
        go()
    }

    /** A word that rises and fades: «Сладко!» */
    fun say(at: Offset, text: String, color: Color = C.glow, big: Boolean = false) {
        floaters += Floater(floaterId++, at.x, at.y, text, color, big)
    }
}

/** A rolling pin [length] long around a point; [upright] when it rolls sideways. Drawn a little stouter than the picture. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.rollingPin(painter: Painter, at: Offset, length: Float, upright: Boolean, alpha: Float = 1f) {
    val thick = length * 0.25f
    rotate(if (upright) 90f else 0f, at) {
        translate(at.x - length / 2, at.y - thick / 2) { with(painter) { draw(Size(length, thick), alpha = alpha) } }
    }
}

@Composable
fun rememberFx() = remember { Fx() }

/** Draws an [Fx]. Put it over the board, the same size; it does not take touches. */
@Composable
fun FxLayer(fx: Fx, modifier: Modifier = Modifier.fillMaxSize()) {
    val frame = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(fx.version.intValue) {
        var last = System.nanoTime()
        while (fx.parts.isNotEmpty()) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
                val it = fx.parts.iterator()
                while (it.hasNext()) {
                    val p = it.next()
                    if ((now - p.born) / 1e9f > p.life) { it.remove(); continue }
                    p.vy += p.gravity * dt
                    val k = 1f - p.drag * dt
                    p.vx *= k; p.vy *= k
                    p.x += p.vx * dt; p.y += p.vy * dt
                }
                frame.floatValue = now / 1e9f
            }
        }
        frame.floatValue = -1f
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            frame.floatValue
            val now = System.nanoTime()
            for (p in fx.parts) {
                val age = (now - p.born) / 1e9f
                val f = (age / p.life).coerceIn(0f, 1f)
                val a = 1f - f
                when (p.bit) {
                    Bit.DOT -> drawCircle(p.color.copy(alpha = a), p.size * (1f - f * 0.4f), Offset(p.x, p.y))
                    Bit.MOTE -> {
                        val tw = 0.5f + 0.5f * sin(age * 3f + p.spin)
                        val fade = (minOf(f * 5f, 1f) * minOf((1f - f) * 3f, 1f)) * tw
                        drawCircle(p.color.copy(alpha = 0.25f * fade), p.size * 3.5f, Offset(p.x, p.y), blendMode = BlendMode.Screen)
                        drawCircle(p.color.copy(alpha = 0.9f * fade), p.size, Offset(p.x, p.y))
                    }
                    Bit.PAPER -> rotate(age * p.spin * 57f, Offset(p.x, p.y)) {
                        val flutter = cos(age * p.spin * 2f)
                        drawRect(p.color.copy(alpha = minOf(1f, a * 2.5f)), Offset(p.x - p.size / 2, p.y - p.size * 0.3f * flutter), Size(p.size, p.size * 0.6f * maxOf(0.15f, kotlin.math.abs(flutter))))
                    }
                    Bit.STAR -> rotate(age * p.spin * 57f, Offset(p.x, p.y)) { star(Offset(p.x, p.y), p.size * (1f - f * 0.5f), p.color.copy(alpha = a), null) }
                    Bit.RING -> {
                        val r = p.size * (0.3f + 0.9f * (1 - (1 - f) * (1 - f)))
                        drawCircle(p.color.copy(alpha = a * 0.9f), r, Offset(p.x, p.y), style = Stroke(p.size * 0.12f * a + 1f))
                    }
                    Bit.STREAK -> {
                        drawLine(p.color.copy(alpha = a * 0.45f), Offset(p.x, p.y), p.to, p.size * (1.6f - f), StrokeCap.Round, blendMode = BlendMode.Screen)
                        drawLine(Color.White.copy(alpha = a), Offset(p.x, p.y), p.to, p.size * 0.35f * (1f - f), StrokeCap.Round)
                    }
                    Bit.PIN -> {} // over everything else, below
                    Bit.GHOST -> p.painter?.let { pt ->
                        val s = p.size * (1f + 0.35f * f)
                        rotate(age * p.spin * 57f, Offset(p.x, p.y)) {
                            translate(p.x - s / 2, p.y - s / 2) { with(pt) { draw(Size(s, s), alpha = a) } }
                        }
                    }
                }
            }
            for (p in fx.parts) if (p.bit == Bit.PIN) p.painter?.let { pt ->
                val f = ((now - p.born) / 1e9f / p.life).coerceIn(0f, 1f)
                val from = Offset(p.x, p.y); val way = p.to - from; val c = from + way * f
                // the pin sets off from outside the tray; the sugar starts at its edge
                val edge = from + way * (p.size * 0.37f / way.getDistance())
                if ((c - from).getDistance() > (edge - from).getDistance())
                    drawLine(p.color.copy(alpha = 0.12f * minOf(1f, (1f - f) * 3f)), edge, c, p.size * 0.62f, StrokeCap.Butt)
                rollingPin(pt, c, p.size, upright = way.x != 0f, alpha = minOf(1f, f * 9f, (1f - f) * 7f))
            }
        }
        for (fl in fx.floaters) key(fl.id) { FloatingWord(fl) { fx.floaters.remove(fl) } }
    }
}

@Composable
private fun FloatingWord(f: Floater, done: () -> Unit) {
    val t = remember { Animatable(0f) }
    val pop = remember { Animatable(0.3f) }
    val w = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.coroutineScope {
            launch { pop.animateTo(1f, spring(0.4f, Spring.StiffnessMediumLow)) }
            t.animateTo(1f, tween(if (f.big) 1300 else 950))
        }
        done()
    }
    val d = LocalDensity.current.density
    Text(
        f.text,
        style = title.copy(fontSize = if (f.big) 34.sp else 24.sp, color = f.color, shadow = Shadow(Color(0xCC000000), Offset(0f, 3f), 8f)),
        maxLines = 1,
        modifier = Modifier
            .onSizeChanged { w.intValue = it.width }
            .offset { IntOffset((f.x - w.intValue / 2f).roundToInt(), (f.y - 20 * d - t.value * 46 * d).roundToInt()) }
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = (1f - t.value * t.value).coerceIn(0f, 1f) },
    )
}

/** Little taps of the phone for game events. */
class Buzz(private val h: androidx.compose.ui.hapticfeedback.HapticFeedback) {
    fun tick() { if (Haptics.on) h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
    fun thud() { if (Haptics.on) h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
}

@Composable
fun rememberBuzz(): Buzz {
    val h = androidx.compose.ui.platform.LocalHapticFeedback.current
    return remember(h) { Buzz(h) }
}
