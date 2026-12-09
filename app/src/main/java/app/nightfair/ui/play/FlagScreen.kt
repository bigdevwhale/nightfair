package app.nightfair.ui.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.flags.FlagGame
import app.nightfair.game.flags.FlagLevel
import app.nightfair.ui.Art
import app.nightfair.ui.C
import app.nightfair.ui.Display
import app.nightfair.ui.FxLayer
import app.nightfair.ui.LocalClock
import app.nightfair.ui.body
import app.nightfair.ui.image
import app.nightfair.ui.innerShade
import app.nightfair.ui.picture
import app.nightfair.ui.rememberBuzz
import app.nightfair.ui.rememberFx
import app.nightfair.ui.textureBrush
import app.nightfair.ui.woodFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

val SPOOLS = listOf(R.drawable.spool_0, R.drawable.spool_1, R.drawable.spool_2, R.drawable.spool_3, R.drawable.spool_4, R.drawable.spool_5, R.drawable.spool_6, R.drawable.spool_7)

/** The yarn of each spool, as the thread is drawn. */
val YARN = listOf(Color(0xFFB0403A), Color(0xFFD69A2E), Color(0xFF4F8A86), Color(0xFF86964F), Color(0xFF8A4466), Color(0xFFEFDCB4), Color(0xFF34507A), Color(0xFFC85A26))

@Composable
fun FlagScreen(level: FlagLevel, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending, prefill: (FlagGame) -> Unit = {}) {
    val game = remember(level) { FlagGame(level).also(prefill) }
    var tick by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf<Int?>(null) }
    val undo = remember(level) { mutableStateListOf<FlagGame.Saved>() }
    val scope = rememberCoroutineScope()
    val fx = rememberFx()
    val buzz = rememberBuzz()
    var cellPx by remember { mutableStateOf(1f) }
    var joined by remember(level) { mutableStateOf(emptySet<Int>()) }
    var winAt by remember { mutableStateOf(-1f) }
    val clock = LocalClock.current
    val n = level.n

    fun centre(i: Int) = Offset((i % n + 0.5f) * cellPx, (i / n + 0.5f) * cellPx)

    fun check() {
        tick++
        val now = level.spools.indices.filter { game.connected(it) }.toSet()
        for (c in now - joined) {
            val (a, b) = level.spools[c]
            for (p in listOf(a, b)) { fx.ring(centre(p), YARN[c], cellPx * 0.6f, 0.45f); fx.burst(centre(p), YARN[c], cellPx * 0.35f, 6) }
            buzz.tick()
        }
        joined = now
        if (game.won() && !over) {
            over = true
            winAt = clock.value
            scope.launch {
                buzz.thud()
                fx.say(Offset(cellPx * n / 2, cellPx * n / 2), L("Флаг готов!", "The flag is done!"), big = true)
                fx.confetti(cellPx * n, cellPx * 0.45f, 50)
                delay(1300); ending.end(true, game.stars())
            }
        } else if (now.size == level.colours && game.woven().size + level.knots.size < n * n) {
            // every thread is pulled but the cloth has holes: show them
            val holes = (0 until n * n).filter { it !in game.woven() && it !in level.knots }
            holes.take(4).forEach { fx.ring(centre(it), C.brick, cellPx * 0.4f, 0.5f) }
            fx.say(centre(holes.first()), L("Дырка!", "A hole!"), C.cream)
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = null, movesLabel = "",
        goal = {
            tick
            GoalCount(SPOOLS[0], level.colours - joined.size)
            val woven = (game.woven().size + level.knots.size) * 100 / (n * n)
            Text("$woven%", style = body.copy(color = C.ink, fontFamily = Display, fontSize = 18.sp))
        },
        canUndo = undo.isNotEmpty() && !over,
        onUndo = { undo.removeLastOrNull()?.let { game.restore(it); check() } },
        onRestart = if (!over) ({ undo += game.save(); for (k in game.threads.indices) game.threads[k] = mutableListOf(); check() }) else null,
        hint = run {
            tick
            val holes = n * n - game.woven().size - level.knots.size
            if (joined.size == level.colours && holes > 0 && !over) L("Все нити протянуты, но пустых клеток: $holes. Проведите нити так, чтобы заткать всё полотно.", "Every thread is pulled, but $holes cells are empty. Route the threads to weave the whole cloth.")
            else null
        },
        helper = helper, helperOn = false,
        onHelper = {
            if (!over) {
                val s = game.save()
                val c = game.weave()
                if (c != null && onHelp()) { undo += s; level.solution[c].forEach { fx.stars(centre(it), cellPx * 0.3f, 2) }; check() } else game.restore(s)
            }
        },
    ) {
        BoxWithConstraints {
            val cell: Dp = minOf(maxWidth, maxHeight) / n
            val px = with(LocalDensity.current) { cell.toPx() }
            cellPx = px
            val linen = image(R.drawable.linen)
            val walnut = image(Art.WALNUT)
            val spools = SPOOLS.map { image(it) }
            Box(Modifier.size(cell * n).pointerInput(level) {
                var before: FlagGame.Saved? = null
                var changed = false
                fun cellAt(o: Offset): Int? {
                    val x = (o.x / cellPx).toInt(); val y = (o.y / cellPx).toInt()
                    return if (o.x < 0 || o.y < 0 || x >= n || y >= n) null else y * n + x
                }
                // the thread starts right where the finger comes down (not after it has slid on), and follows it cell by cell
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (over) return@awaitEachGesture
                    val start = cellAt(down.position) ?: return@awaitEachGesture
                    before = game.save()
                    val c = game.begin(start) ?: return@awaitEachGesture
                    drawing = c; changed = before?.threads != game.save().threads
                    buzz.tick(); tick++
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        val to = cellAt(ch.position) ?: continue
                        var guard = 0
                        while (guard++ < 2 * n) {
                            val head = game.threads[c].lastOrNull() ?: break
                            if (head == to) break
                            val dx = to % n - head % n; val dy = to / n - head / n
                            val step = if (abs(dx) >= abs(dy)) head + Integer.signum(dx) else head + Integer.signum(dy) * n
                            val alt = if (abs(dx) >= abs(dy)) (if (dy != 0) head + Integer.signum(dy) * n else null) else (if (dx != 0) head + Integer.signum(dx) else null)
                            if (game.extend(c, step) || (alt != null && game.extend(c, alt))) { changed = true; tick++ } else break
                        }
                    }
                    if (changed) { before?.let { undo += it }; game.end() }
                    drawing = null
                    check()
                }
            }) {
                Canvas(Modifier.size(cell * n)) {
                    tick
                    val r = Rect(0f, 0f, size.width, size.height)
                    woodFrame(r, px * 0.18f, walnut, px * 0.05f)
                    drawRect(textureBrush(linen, px * 2.2f), size = size)
                    // the loom's warp: faint lines between cells
                    for (k in 1 until n) {
                        drawLine(Color(0x22000000), Offset(k * px, 0f), Offset(k * px, size.height), 1.5f)
                        drawLine(Color(0x22000000), Offset(0f, k * px), Offset(size.width, k * px), 1.5f)
                    }
                    // woven cells take the colour of their thread: the flag shows through as it fills
                    for ((c, t) in game.threads.withIndex()) for (i in t) {
                        val o = Offset((i % n) * px, (i / n) * px)
                        drawRect(YARN[c].copy(alpha = 0.42f), o, Size(px + 0.5f, px + 0.5f))
                    }
                    if (winAt >= 0) drawRect(C.glow.copy(alpha = (0.35f * (1f - (clock.value - winAt) / 1.2f)).coerceIn(0f, 0.35f)), blendMode = BlendMode.Screen)
                    if (joined.size == level.colours && !over) {
                        val woven = game.woven()
                        val k = 0.5f + 0.5f * sin(clock.value * 5f)
                        for (i in 0 until n * n) if (i !in woven && i !in level.knots)
                            drawRect(C.brick.copy(alpha = 0.25f + 0.35f * k), Offset((i % n) * px + px * 0.08f, (i / n) * px + px * 0.08f), Size(px * 0.84f, px * 0.84f), style = Stroke(px * 0.06f))
                    }
                    for (k in level.knots) knot(Offset((k % n + 0.5f) * px, (k / n + 0.5f) * px), px)
                    for ((g, across) in level.guides) guide(Offset((g % n + 0.5f) * px, (g / n + 0.5f) * px), px, across, g in game.faults())
                    for ((c, t) in game.threads.withIndex()) thread(t.map { Offset((it % n + 0.5f) * px, (it / n + 0.5f) * px) }, YARN[c], px, c == drawing)
                    for ((b, c) in level.beads) bead(Offset((b % n + 0.5f) * px, (b / n + 0.5f) * px), px, YARN[c], b in game.faults())
                    innerShade(r, px * 0.35f)
                    for ((c, pair) in level.spools.withIndex()) for (p in listOf(pair.first, pair.second)) {
                        val o = Offset((p % n + 0.5f) * px, (p / n + 0.5f) * px)
                        val on = c in joined
                        val hop = if (on) 0f else sin(clock.value * 2.2f + p) * px * 0.02f
                        if (on) drawCircle(YARN[c].copy(alpha = 0.35f), px * 0.5f, o, blendMode = BlendMode.Screen)
                        spool(spools[c], o + Offset(0f, hop), px)
                    }
                }
                FxLayer(fx, Modifier.size(cell * n))
            }
        }
    }
}

private fun DrawScope.spool(img: ImageBitmap, c: Offset, px: Float) {
    val h = px * 0.86f; val w = h * img.width / img.height
    picture(img, Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2))
}

/** A thread: a soft shadow, the yarn, and a twist of lighter fibre along it. */
private fun DrawScope.thread(points: List<Offset>, col: Color, px: Float, live: Boolean) {
    if (points.size < 2) return
    val path = Path().apply { moveTo(points[0].x, points[0].y); for (p in points.drop(1)) lineTo(p.x, p.y) }
    drawPath(path, Color(0x55000000), style = Stroke(px * 0.36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, col, style = Stroke(px * 0.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color.White.copy(alpha = 0.3f), style = Stroke(px * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(px * 0.1f, px * 0.12f))))
    if (live) drawCircle(col, px * 0.22f, points.last())
}

private fun DrawScope.knot(c: Offset, px: Float) {
    drawCircle(Color(0x44000000), px * 0.3f, c + Offset(0f, px * 0.03f))
    for (k in 0 until 5) drawCircle(Color(0xFF6B5A48), px * 0.13f, c + Offset(sin(k * 1.26f) * px * 0.12f, kotlin.math.cos(k * 1.26f) * px * 0.12f))
    drawCircle(Color(0xFF4A3C30), px * 0.12f, c)
}

private fun DrawScope.guide(c: Offset, px: Float, across: Boolean, bad: Boolean) {
    val col = if (bad) C.brick else Color(0xAA3A2A1E)
    val a = px * 0.34f; val b = px * 0.1f
    for (s in listOf(-1f, 1f)) {
        val tip = if (across) c + Offset(s * a, 0f) else c + Offset(0f, s * a)
        val back = if (across) Offset(-s * b, 0f) else Offset(0f, -s * b)
        val side = if (across) Offset(0f, b) else Offset(b, 0f)
        drawLine(col, tip, tip + back + side, px * 0.05f, StrokeCap.Round)
        drawLine(col, tip, tip + back - side, px * 0.05f, StrokeCap.Round)
    }
}

private fun DrawScope.bead(c: Offset, px: Float, col: Color, bad: Boolean) {
    drawCircle(Color(0x66000000), px * 0.2f, c + Offset(0f, px * 0.03f))
    drawCircle(if (bad) C.brick else Color(0xFF2B2230), px * 0.2f, c)
    drawCircle(col, px * 0.16f, c)
    drawCircle(Color.White.copy(alpha = 0.6f), px * 0.05f, c - Offset(px * 0.06f, px * 0.06f))
}
