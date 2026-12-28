package app.nightfair.ui.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.match.Frame
import app.nightfair.game.match.Goal
import app.nightfair.game.match.Kind
import app.nightfair.game.match.MatchGame
import app.nightfair.game.match.MatchLevel
import app.nightfair.game.match.Piece
import app.nightfair.ui.C
import app.nightfair.ui.woodFrame
import app.nightfair.ui.picture
import app.nightfair.ui.rollingPin
import app.nightfair.ui.innerShade
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

val SWEETS = listOf(R.drawable.sweet_0, R.drawable.sweet_1, R.drawable.sweet_2, R.drawable.sweet_3, R.drawable.sweet_4, R.drawable.sweet_5)

@Composable
fun MatchScreen(level: MatchLevel, sweets: List<Int>, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending) {
    val game = remember(level) { MatchGame(level) }
    var shown by remember(level) { mutableStateOf(game.current()) }
    var busy by remember { mutableStateOf(false) }
    val undo = remember(level) { mutableStateListOf<MatchGame.Saved>() }
    var helperOn by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()
    val fx = app.nightfair.ui.rememberFx()
    val buzz = app.nightfair.ui.rememberBuzz()
    val painters = sweets.map { painterResource(it) }
    val pin = painterResource(R.drawable.pin_0)
    // sweets a rolling pin has already gone over in the step being shown
    val crushed = remember(level) { mutableStateListOf<Int>() }
    var cellPx by remember { mutableStateOf(1f) }
    var topPx by remember { mutableStateOf(0f) }
    // a swap that makes no line: both sweets go halfway and come back
    var wrong by remember { mutableStateOf(-1 to -1) }
    val wob = remember { Animatable(0f) }
    // after a while without a move, two sweets that would make a line wiggle
    var lastMove by remember(level) { mutableStateOf(System.nanoTime()) }
    var hintPair by remember(level) { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(level, tick, busy) {
        hintPair = null
        if (busy) return@LaunchedEffect
        delay(6000)
        if (!busy && !game.won() && !game.lost()) hintPair = game.findMove()
    }

    fun centre(i: Int) = Offset((i % level.w + 0.5f) * cellPx, topPx + (i / level.w + 0.5f) * cellPx)

    fun play() {
        busy = true; hintPair = null; lastMove = System.nanoTime()
        scope.launch {
            var cascade = 0
            for (f in game.frames) {
                if (f.popped.isNotEmpty()) {
                    cascade++
                    fun crush(i: Int, p: Piece) {
                        val c = centre(i)
                        if (p.kind == Kind.PLAIN || p.kind == Kind.BAG) painters.getOrNull(p.color.coerceIn(0, 5))?.let { if (p.kind == Kind.PLAIN) fx.ghost(c, it, cellPx * 0.84f, 0.26f) }
                        fx.burst(c, TINTS[p.color.coerceIn(0, 5)], cellPx * 0.5f, 7, paper = true)
                    }
                    // one pin for a row or a column, however many sweets sent it
                    val rows = f.blasts.filter { it.second == Kind.LINE_H }.map { it.first / level.w }.toSet()
                    val cols = f.blasts.filter { it.second == Kind.LINE_V }.map { it.first % level.w }.toSet()
                    for ((i, k) in f.blasts) {
                        val c = centre(i)
                        when (k) {
                            Kind.BOMB -> { fx.ring(c, C.glow, cellPx * 2.2f, 0.5f); fx.ring(c, C.brick, cellPx * 1.4f, 0.4f) }
                            Kind.RAINBOW -> { fx.ring(c, C.cream, cellPx * 3.5f, 0.7f); fx.stars(c, cellPx * 0.6f, 12) }
                            else -> {}
                        }
                    }
                    if (f.blasts.isNotEmpty()) buzz.thud() else buzz.tick()
                    if (rows.isEmpty() && cols.isEmpty()) for ((i, p) in f.popped) crush(i, p)
                    else {
                        // the pins set off from the left and from the top, and every sweet cracks when one reaches it
                        for (y in rows) { val c = centre(y * level.w).y; fx.pin(pin, Offset(-cellPx * 0.5f, c), Offset(cellPx * (level.w + 0.5f), c), cellPx * 1.35f, (level.w + 1) * ROLL) }
                        for (x in cols) { val c = centre(x).x; fx.pin(pin, Offset(c, topPx - cellPx * 0.5f), Offset(c, topPx + cellPx * (level.h + 0.5f)), cellPx * 1.35f, (level.h + 1) * ROLL) }
                        val left = f.popped.map { (i, p) ->
                            val x = i % level.w; val y = i / level.w
                            Triple(minOf(if (y in rows) x + 0.8f else 99f, if (x in cols) y + 0.8f else 99f).let { if (it > 98f) 0f else it }, i, p)
                        }.sortedBy { it.first }.toMutableList()
                        val t0 = System.nanoTime()
                        while (left.isNotEmpty()) {
                            val at = (System.nanoTime() - t0) / 1e9f / ROLL
                            while (left.isNotEmpty() && left[0].first <= at) { val (_, i, p) = left.removeAt(0); crushed += p.id; crush(i, p) }
                            if (left.isNotEmpty()) delay(12)
                        }
                    }
                    if (cascade >= 2) {
                        val words = listOf(L("Сладко!", "Sweet!"), L("Ещё!", "More!"), L("Чудеса!", "Wonders!"), L("Праздник!", "Festival!"))
                        val mid = f.popped.map { centre(it.first) }.let { ps -> Offset(ps.sumOf { it.x.toDouble() }.toFloat() / ps.size, ps.sumOf { it.y.toDouble() }.toFloat() / ps.size) }
                        fx.say(mid, words[(cascade - 2).coerceAtMost(words.size - 1)], big = cascade >= 4)
                    }
                }
                shown = f
                crushed.clear()
                delay(if (f.popped.isNotEmpty()) 210 else 170)
            }
            shown = game.current(); tick++
            busy = false
            if (game.won()) { delay(350); fx.confetti(cellPx * level.w, cellPx * 0.6f, 50); delay(500); ending.end(true, game.stars()) }
            else if (game.lost()) { delay(350); ending.end(false, 0) }
        }
    }

    fun trySwap(a: Int, b: Int) {
        if (busy || b !in 0 until game.size || !game.adjacent(a, b)) return
        val s = game.save()
        if (game.swap(a, b)) { undo += s; selected = -1; buzz.tick(); play() }
        else {
            selected = -1; wrong = a to b
            scope.launch { buzz.thud(); wob.animateTo(1f, tween(110)); wob.animateTo(0f, androidx.compose.animation.core.spring(0.45f, 500f)); wrong = -1 to -1 }
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.movesLeft}", movesLabel = L("ходов", "moves"),
        goal = {
            tick
            for (g in level.goals) when (g) {
                is Goal.Collect -> GoalCount(sweets[g.color], game.left(g))
                is Goal.Glaze -> GoalCount(null, game.left(g)) {
                    // a mould cell under its caramel glaze, as on the board
                    val mould = app.nightfair.ui.image(app.nightfair.ui.Art.MOULD)
                    Canvas(Modifier.size(26.dp)) {
                        picture(mould, androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                        drawRoundRect(GLAZE.copy(alpha = 0.75f), Offset(size.width * 0.08f, size.height * 0.08f), Size(size.width * 0.84f, size.height * 0.84f), CornerRadius(size.width * 0.2f))
                        drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(size.width * 0.18f, size.height * 0.16f), Size(size.width * 0.4f, size.height * 0.14f), CornerRadius(size.width * 0.1f))
                    }
                }
                is Goal.Crates -> GoalCount(sweets[6], game.left(g))
                is Goal.Choc -> GoalCount(sweets[7], game.left(g))
                is Goal.Bags -> GoalCount(null, game.left(g)) { Canvas(Modifier.size(24.dp)) { bag(size.minDimension) } }
            }
        },
        canUndo = undo.isNotEmpty() && !busy,
        onUndo = { undo.removeLastOrNull()?.let { game.restore(it); shown = game.current(); tick++ } },
        onRestart = null,
        helper = helper, helperOn = helperOn,
        onHelper = { helperOn = !helperOn },
        hint = if (helperOn) L("Нажмите на сладость, ящик или шоколад", "Tap a sweet, crate or chocolate") else null,
    ) {
        BoxWithConstraints {
            val cell: Dp = minOf(maxWidth / level.w, maxHeight / (level.h + 0.9f))
            val px = with(LocalDensity.current) { cell.toPx() }
            val top = cell * 0.9f
            cellPx = px; topPx = with(LocalDensity.current) { top.toPx() }
            val clock = app.nightfair.ui.LocalClock.current
            Box(Modifier.size(cell * level.w, top + cell * level.h)
                .pointerInput(level) {
                    detectTapGestures { o ->
                        if (busy) return@detectTapGestures
                        val x = (o.x / px).toInt(); val y = ((o.y - top.toPx()) / px).toInt()
                        if (x !in 0 until level.w || y !in 0 until level.h) return@detectTapGestures
                        val i = y * level.w + x
                        if (helperOn) {
                            val s = game.save()
                            if (onHelp() && game.pop(i)) { undo += s; helperOn = false; play() }
                            return@detectTapGestures
                        }
                        selected = when {
                            selected < 0 -> i
                            selected == i -> -1
                            game.adjacent(selected, i) -> { trySwap(selected, i); -1 }
                            else -> i
                        }
                    }
                }
                .pointerInput(level) {
                    var start = -1; var acc = Offset.Zero
                    detectDragGestures(
                        onDragStart = { o -> acc = Offset.Zero; val x = (o.x / px).toInt(); val y = ((o.y - top.toPx()) / px).toInt(); start = if (x in 0 until level.w && y in 0 until level.h) y * level.w + x else -1 },
                        onDrag = { ch, d ->
                            ch.consume(); acc += d
                            if (start >= 0 && !helperOn && (abs(acc.x) > px * 0.35f || abs(acc.y) > px * 0.35f)) {
                                val to = if (abs(acc.x) > abs(acc.y)) start + (if (acc.x > 0) 1 else -1) else start + (if (acc.y > 0) level.w else -level.w)
                                trySwap(start, to); start = -1
                            }
                        },
                    )
                }
            ) {
                // the window: the next sweet of every column, waiting on a little walnut shelf
                val walnut = app.nightfair.ui.image(app.nightfair.ui.Art.WALNUT)
                val mould = app.nightfair.ui.image(app.nightfair.ui.Art.MOULD)
                val mould2 = app.nightfair.ui.image(app.nightfair.ui.Art.MOULD2)
                Canvas(Modifier.size(cell * level.w, top)) {
                    drawRoundRect(Color(0xAA0E1222), Offset(0f, size.height * 0.06f), Size(size.width, size.height * 0.74f), CornerRadius(10f))
                    drawRoundRect(app.nightfair.ui.textureBrush(walnut, px * 1.6f), Offset(-px * 0.08f, size.height * 0.74f), Size(size.width + px * 0.16f, size.height * 0.14f), CornerRadius(4f))
                    drawRect(Color(0x55000000), Offset(0f, size.height * 0.88f), Size(size.width, size.height * 0.05f))
                }
                for (x in 0 until level.w) {
                    tick
                    key(x, game.preview(x)) {
                        // the next sweet slides into the window from above
                        val drop = remember { Animatable(-0.6f) }
                        LaunchedEffect(Unit) { drop.animateTo(0f, androidx.compose.animation.core.spring(0.5f, 400f)) }
                        Image(painterResource(sweets[game.preview(x)]), null, Modifier.offset(cell * x + cell * 0.2f, top * 0.15f).size(cell * 0.6f)
                            .graphicsLayer { translationY = drop.value * size.height; alpha = 0.75f * (1f + drop.value).coerceIn(0f, 1f) })
                    }
                }
                // the tray, glaze, chocolate and crates
                Canvas(Modifier.offset(0.dp, top).size(cell * level.w, cell * level.h)) {
                    // a confectioner's tray: a walnut frame and a tinned mould for every sweet
                    woodFrame(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), px * 0.32f, walnut, px * 0.08f)
                    drawRect(Color(0xFF1A140F))
                    for (i in 0 until game.size) {
                        if (game.hole[i]) continue
                        val o = Offset((i % level.w) * px, (i / level.w) * px)
                        picture(if ((i % level.w + i / level.w) % 2 == 0) mould else mould2, androidx.compose.ui.geometry.Rect(o, Size(px, px)))
                        val gz = shown.glaze[i]
                        if (gz > 0) drawRoundRect(if (gz > 1) GLAZE2 else GLAZE, o + Offset(px * 0.05f, px * 0.05f), Size(px * 0.9f, px * 0.9f), CornerRadius(px * 0.16f))
                        if (i == selected) drawRoundRect(C.glow, o + Offset(2f, 2f), Size(px - 4, px - 4), CornerRadius(px * 0.14f), style = Stroke(3.dp.toPx()))
                    }
                }
                for (i in 0 until game.size) {
                    val x = cell * (i % level.w); val y = top + cell * (i / level.w)
                    if (shown.crates[i] > 0) Box(Modifier.offset(x, y).size(cell)) {
                        Image(painterResource(sweets[6]), null, Modifier.size(cell))
                        if (shown.crates[i] > 1) Canvas(Modifier.size(cell)) { val s = size.width; drawLine(Color(0xFF3A3A40), Offset(s * 0.12f, s * 0.5f), Offset(s * 0.88f, s * 0.5f), s * 0.09f); drawLine(Color(0xFF3A3A40), Offset(s * 0.5f, s * 0.12f), Offset(s * 0.5f, s * 0.88f), s * 0.09f) }
                    }
                    if (shown.choc[i]) Image(painterResource(sweets[7]), null, Modifier.offset(x, y).size(cell))
                }
                // the sweets, each sliding to its place
                for ((id, cp) in shown.pieces) key(id) {
                    val (i, p) = cp
                    val tx = (i % level.w).toFloat(); val ty = (i / level.w).toFloat()
                    val from = shown.spawnRow[id]?.toFloat()
                    val ax = remember { Animatable(tx) }
                    val ay = remember { Animatable(from ?: ty) }
                    // a landing squashes the sweet a little
                    val squash = remember { Animatable(0f) }
                    LaunchedEffect(tx, ty) {
                        launch { ax.animateTo(tx, tween(150, easing = FastOutSlowInEasing)) }
                        val fell = ty > ay.value + 0.01f
                        ay.animateTo(ty, if (fell) tween(((ty - ay.value) * 55 + 120).toInt().coerceAtMost(330), easing = androidx.compose.animation.core.EaseIn) else tween(150, easing = FastOutSlowInEasing))
                        if (fell) { squash.snapTo(1f); squash.animateTo(0f, androidx.compose.animation.core.spring(0.35f, 700f)) }
                    }
                    val (wa, wb) = wrong
                    val pushX = when (i) { wa -> (wb % level.w - wa % level.w) * 0.42f * wob.value; wb -> (wa % level.w - wb % level.w) * 0.42f * wob.value; else -> 0f }
                    val pushY = when (i) { wa -> (wb / level.w - wa / level.w) * 0.42f * wob.value; wb -> (wa / level.w - wb / level.w) * 0.42f * wob.value; else -> 0f }
                    val hinted = hintPair?.let { (a, b) -> i == a || i == b } == true
                    val picked = i == selected
                    if (ay.value > -0.6f && id !in crushed) Box(Modifier.offset(cell * (ax.value + pushX), top + cell * (ay.value + pushY)).size(cell).graphicsLayer {
                        val t = clock.value
                        val sq = squash.value
                        scaleX = 1f + sq * 0.14f; scaleY = 1f - sq * 0.16f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        if (picked) { val k = 1.08f + 0.05f * kotlin.math.sin(t * 8f); scaleX = k; scaleY = k }
                        if (hinted) rotationZ = kotlin.math.sin(t * 14f) * 9f * (0.5f + 0.5f * kotlin.math.sin(t * 2.5f)).coerceAtLeast(0f)
                        if (p.kind != Kind.PLAIN && !picked) { val k = 1f + 0.04f * kotlin.math.sin(t * 4f + id); scaleX *= k; scaleY *= k }
                    }) { SweetPiece(p, cell, sweets) }
                }
                // sugar glass
                Canvas(Modifier.offset(0.dp, top).size(cell * level.w, cell * level.h)) {
                    for (i in 0 until game.size) if (shown.locks[i]) {
                        val o = Offset((i % level.w) * px, (i / level.w) * px)
                        drawRoundRect(Color(0x66E6F2FF), o + Offset(px * 0.04f, px * 0.04f), Size(px * 0.92f, px * 0.92f), CornerRadius(px * 0.14f))
                        drawRoundRect(Color(0xCCFFFFFF), o + Offset(px * 0.04f, px * 0.04f), Size(px * 0.92f, px * 0.92f), CornerRadius(px * 0.14f), style = Stroke(2.dp.toPx()))
                        drawLine(Color(0xAAFFFFFF), o + Offset(px * 0.2f, px * 0.3f), o + Offset(px * 0.4f, px * 0.15f), 2.dp.toPx())
                    }
                }
                // sparks, light and words over everything
                app.nightfair.ui.FxLayer(fx, Modifier.size(cell * level.w, top + cell * level.h))
            }
        }
    }
}

/** Seconds a rolling pin takes to cross one cell. */
private const val ROLL = 0.055f
private val GLAZE = Color(0xFFC98A3E)
/** A colour for the sparks of each sweet. */
val TINTS = listOf(Color(0xFFC0503E), Color(0xFFD9A84E), Color(0xFF8FB07A), Color(0xFF7D9CC0), Color(0xFFA07AA8), Color(0xFFF1E6CC))
private val GLAZE2 = Color(0xFF8A5424)

/** A paper bag of nuts, drawn. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.bag(s: Float, o: Offset = Offset.Zero) {
    val p = Path().apply {
        moveTo(o.x + s * 0.22f, o.y + s * 0.3f); lineTo(o.x + s * 0.78f, o.y + s * 0.3f); lineTo(o.x + s * 0.86f, o.y + s * 0.9f); lineTo(o.x + s * 0.14f, o.y + s * 0.9f); close()
    }
    drawPath(p, Color(0xFFB98B5A))
    drawPath(p, Color(0xFF6E4E2E), style = Stroke(s * 0.04f))
    drawLine(Color(0xFF6E4E2E), Offset(o.x + s * 0.3f, o.y + s * 0.3f), Offset(o.x + s * 0.5f, o.y + s * 0.12f), s * 0.04f)
    drawLine(Color(0xFF6E4E2E), Offset(o.x + s * 0.7f, o.y + s * 0.3f), Offset(o.x + s * 0.5f, o.y + s * 0.12f), s * 0.04f)
    drawCircle(Color(0xFF8A5A2E), s * 0.08f, Offset(o.x + s * 0.4f, o.y + s * 0.6f))
    drawCircle(Color(0xFF8A5A2E), s * 0.08f, Offset(o.x + s * 0.6f, o.y + s * 0.66f))
}

@Composable
fun SweetPiece(p: Piece, cell: Dp, sweets: List<Int> = SWEETS) {
    when (p.kind) {
        Kind.BAG -> Canvas(Modifier.size(cell)) { bag(size.minDimension) }
        Kind.RAINBOW -> Canvas(Modifier.size(cell)) {
            val r = size.minDimension * 0.36f
            val cols = listOf(Color(0xFFB0473A), Color(0xFFD4A256), Color(0xFF7A9A6A), Color(0xFF5E7FA0), Color(0xFF7A4E78), Color(0xFFE9DCC0))
            cols.forEachIndexed { k, c -> drawArc(c, k * 60f, 60f, true, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r)) }
            drawCircle(Color(0xFFF4EAD6), r * 0.35f, center)
            drawCircle(Color(0x66000000), r, center, style = Stroke(2f))
        }
        else -> Box(Modifier.size(cell)) {
            Image(painterResource(sweets[p.color.coerceIn(0, 5)]), null, Modifier.offset(cell * 0.08f, cell * 0.08f).size(cell * 0.84f))
            val pin = painterResource(R.drawable.pin_0)
            if (p.kind != Kind.PLAIN) Canvas(Modifier.size(cell)) {
                val s = size.width
                when (p.kind) {
                    Kind.LINE_H, Kind.LINE_V -> {
                        val row = p.kind == Kind.LINE_H
                        // the pin lies across its way, and two marks show which way it rolls
                        for (k in intArrayOf(-1, 1)) {
                            val tip = 0.44f * k; val back = 0.33f * k
                            val v = Path().apply {
                                fun at(a: Float, b: Float) = if (row) Offset(s * (0.5f + a), s * (0.5f + b)) else Offset(s * (0.5f + b), s * (0.5f + a))
                                at(back, -0.12f).let { moveTo(it.x, it.y) }; at(tip, 0f).let { lineTo(it.x, it.y) }; at(back, 0.12f).let { lineTo(it.x, it.y) }
                            }
                            drawPath(v, Color(0xCC3A2418), style = Stroke(s * 0.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                            drawPath(v, Color(0xFFF4EAD6), style = Stroke(s * 0.05f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                        }
                        rollingPin(pin, center, s * 0.76f, upright = row)
                    }
                    Kind.BOMB -> { drawCircle(Color(0xEEFFD98E), s * 0.44f, center, style = Stroke(s * 0.07f)); drawCircle(Color(0x99A3412F), s * 0.36f, center, style = Stroke(s * 0.03f)) }
                    else -> {}
                }
            }
        }
    }
}

/** Little golden sparks flying out of cleared cells for a moment. */
@Composable
fun Sparks(pops: MutableList<Pair<Long, Pair<Int, Piece>>>, w: Int, px: Float, topPx: Float) {
    var now by remember { mutableStateOf(System.nanoTime()) }
    LaunchedEffect(pops.size) {
        while (pops.isNotEmpty()) {
            now = System.nanoTime()
            pops.removeAll { (t, _) -> now - t > 450_000_000L }
            delay(16)
        }
    }
    Canvas(Modifier.size(1.dp).graphicsLayer { }) {
        for ((t, cp) in pops.toList()) {
            val f = ((now - t) / 450_000_000f).coerceIn(0f, 1f)
            val i = cp.first
            val c = Offset((i % w + 0.5f) * px, topPx + (i / w + 0.5f) * px)
            for (k in 0 until 6) {
                val a = k * 1.047f + i
                val d = px * (0.15f + 0.45f * f)
                drawCircle(C.glow.copy(alpha = 1 - f), px * 0.07f * (1 - f * 0.5f), c + Offset(kotlin.math.cos(a) * d, kotlin.math.sin(a) * d))
            }
        }
    }
}

@Suppress("unused") private fun unused(f: Frame) = f
