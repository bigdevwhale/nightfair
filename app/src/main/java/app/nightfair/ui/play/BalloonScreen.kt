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
import app.nightfair.game.balloons.BalloonGame
import app.nightfair.game.balloons.BalloonLevel
import app.nightfair.game.balloons.Dir
import app.nightfair.game.balloons.Tile
import app.nightfair.ui.C
import app.nightfair.ui.woodFrame
import app.nightfair.ui.picture
import app.nightfair.ui.innerShade
import app.nightfair.ui.shake
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

val BALLOONS = listOf(R.drawable.balloon_0, R.drawable.balloon_1, R.drawable.balloon_2, R.drawable.balloon_3, R.drawable.balloon_4, R.drawable.balloon_5,
    R.drawable.balloon_6, R.drawable.balloon_7, R.drawable.balloon_8, R.drawable.balloon_9, R.drawable.balloon_10, R.drawable.balloon_11)

@Composable
fun BalloonScreen(level: BalloonLevel, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending) {
    val game = remember(level) { BalloonGame(level) }
    fun board() = (0 until level.n * level.n).mapNotNull { i -> game.tiles[i]?.let { it.id to (i to it) } }.toMap()
    var view by remember(level) { mutableStateOf(board()) }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var helperOn by remember { mutableStateOf(false) }
    val undo = remember(level) { mutableStateListOf<BalloonGame.Saved>() }
    val scope = rememberCoroutineScope()
    val fx = app.nightfair.ui.rememberFx()
    val buzz = app.nightfair.ui.rememberBuzz()
    val shake = remember { app.nightfair.ui.Shake() }
    val painters = BALLOONS.map { painterResource(it) }
    var cellPx by remember { mutableStateOf(1f) }
    // which balloons have just been made by a merge, and which one just arrived
    var fresh by remember { mutableStateOf(emptySet<Int>()) }

    fun centre(i: Int) = Offset((i % level.n + 0.5f) * cellPx, (i / level.n + 0.5f) * cellPx)

    fun go(d: Dir) {
        if (busy || helperOn) return
        val before = game.save()
        val old = view
        val slide = game.move(d)
        if (slide == null) {
            buzz.tick()
            scope.launch { shake.nudge(d.dx.toFloat(), d.dy.toFloat()) }
            return
        }
        undo += before
        busy = true
        scope.launch {
            // first everything slides, then merges and the new balloon appear
            val slid = old.mapNotNull { (id, ct) -> slide.moves[id]?.let { id to (it to ct.second) } }.toMap()
            view = slid
            delay(140)
            val made = slide.merged.values.toSet()
            fresh = made + listOfNotNull(slide.born?.second?.id)
            view = board(); tick++
            for (id in made) view[id]?.let { (i, t) ->
                val c = centre(i)
                fx.ring(c, C.glow, cellPx * 0.7f, 0.4f)
                fx.burst(c, C.cream, cellPx * 0.4f, 6)
                if (t.tier == level.target) { fx.stars(c, cellPx * 0.7f, 10); fx.say(c, L("Готово!", "Done!")); buzz.thud() }
            }
            if (made.isNotEmpty()) buzz.tick()
            // a pin pops whatever stopped on it: the balloon flies off
            for (cell in slide.popped) slid.values.firstOrNull { it.first == cell }?.let { (_, t) ->
                val c = centre(cell)
                fx.burst(c, C.brick, cellPx * 0.5f, 10, paper = true)
                fx.ghost(c, painters[(t.tier - 1).coerceIn(0, 11)], cellPx * 0.9f, 0.9f, vx = cellPx * 0.4f, vy = -cellPx * 4f, spin = 2f)
                buzz.thud()
            }
            slide.gust?.let { repeat(4) { k -> val y = cellPx * (0.5f + k * level.n / 4f); fx.streak(Offset(-cellPx, y), Offset(cellPx * (level.n + 1), y + cellPx * 0.3f), C.cream, cellPx * 0.08f, 0.6f) } }
            delay(170)
            busy = false
            if (game.won()) { delay(250); fx.confetti(cellPx * level.n, cellPx * 0.5f, 45); delay(550); ending.end(true, game.stars()) } else if (game.lost()) { delay(250); ending.end(false, 0) }
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.movesLeft}", movesLabel = L("ходов", "moves"),
        goal = {
            tick
            GoalCount(BALLOONS[level.target - 1], level.count - game.made)
            Box(Modifier.size(1.dp))
        },
        canUndo = undo.isNotEmpty() && !busy,
        onUndo = { undo.removeLastOrNull()?.let { game.restore(it); view = board(); tick++ } },
        onRestart = null,
        helper = helper, helperOn = helperOn,
        onHelper = { helperOn = !helperOn },
        hint = if (helperOn) L("Нажмите на шарик, который отпустить", "Tap the balloon to let go") else null,
    ) {
        BoxWithConstraints {
            val n = level.n
            val cell: Dp = minOf(maxWidth, maxHeight) / n
            val px = with(LocalDensity.current) { cell.toPx() }
            cellPx = px
            Box(
                Modifier.size(cell * n).shake(shake)
                    .pointerInput(level) {
                        var acc = Offset.Zero
                        detectDragGestures(onDragStart = { acc = Offset.Zero }, onDrag = { ch, d -> ch.consume(); acc += d },
                            onDragEnd = {
                                if (abs(acc.x) < 30 && abs(acc.y) < 30) return@detectDragGestures
                                go(if (abs(acc.x) > abs(acc.y)) (if (acc.x > 0) Dir.RIGHT else Dir.LEFT) else (if (acc.y > 0) Dir.DOWN else Dir.UP))
                            })
                    }
                    .pointerInput(level) {
                        detectTapGestures { o ->
                            if (!helperOn || busy) return@detectTapGestures
                            val i = (o.y / px).toInt() * n + (o.x / px).toInt()
                            val s = game.save()
                            val t = game.tiles.getOrNull(i)
                            if (t != null && onHelp() && game.release(i)) {
                                undo += s; view = board(); tick++
                                fx.ghost(centre(i), painters[(t.tier - 1).coerceIn(0, 11)], px * 0.9f, 1.1f, vx = px * 0.3f, vy = -px * 3.2f, spin = 1.5f)
                                fx.stars(centre(i), px * 0.5f, 6)
                            }
                            helperOn = false
                        }
                    }
            ) {
                // a wooden rack of pigeonholes, one for every balloon
                val walnut = app.nightfair.ui.image(app.nightfair.ui.Art.WALNUT)
                val cubby = app.nightfair.ui.image(app.nightfair.ui.Art.CUBBY)
                Canvas(Modifier.size(cell * n)) {
                    woodFrame(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), px * 0.14f, walnut, px * 0.04f)
                    for (i in 0 until n * n) {
                        val o = Offset((i % n) * px, (i / n) * px)
                        picture(cubby, androidx.compose.ui.geometry.Rect(o, Size(px, px)))
                        if (i in level.sand) sack(o, px)
                        if (i in level.pins) pin(o, px)
                    }
                }
                for ((id, ct) in view) key(id) {
                    val (i, t) = ct
                    val tx = (i % n).toFloat(); val ty = (i / n).toFloat()
                    val ax = remember { Animatable(tx) }; val ay = remember { Animatable(ty) }
                    val isNew = id in fresh
                    val sc = remember { Animatable(if (isNew) 0f else 1f) }
                    LaunchedEffect(tx, ty) { launch { ax.animateTo(tx, tween(140, easing = FastOutSlowInEasing)) }; ay.animateTo(ty, tween(140, easing = FastOutSlowInEasing)) }
                    LaunchedEffect(Unit) { if (isNew) sc.animateTo(1f, androidx.compose.animation.core.spring(0.42f, 420f)) }
                    val clock = app.nightfair.ui.LocalClock.current
                    Box(Modifier.offset(cell * ax.value, cell * ay.value).size(cell).graphicsLayer {
                        val tm = clock.value
                        scaleX = sc.value; scaleY = sc.value
                        if (!t.frost) {
                            // balloons float: a slow bob and a sway on the string
                            translationY = kotlin.math.sin(tm * 1.7f + id * 1.3f) * size.height * 0.025f
                            rotationZ = kotlin.math.sin(tm * 1.1f + id * 2.1f) * 4f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.95f)
                        }
                    }) {
                        BalloonTile(t, i in level.clouds, game.frostHp.getOrElse(i) { 0 }, cell)
                    }
                }
                app.nightfair.ui.FxLayer(fx, Modifier.size(cell * n))
            }
        }
    }
}

@Composable
private fun BalloonTile(t: Tile, cloud: Boolean, frost: Int, cell: Dp) {
    if (!cloud) Image(painterResource(BALLOONS[(t.tier - 1).coerceIn(0, 11)]), null, Modifier.offset(cell * 0.05f, cell * 0.04f).size(cell * 0.9f))
    if (t.frost) Canvas(Modifier.size(cell)) {
        drawRoundRect(Color(0x88DDEEFF), Offset(size.width * 0.06f, size.width * 0.06f), Size(size.width * 0.88f, size.width * 0.88f), CornerRadius(size.width * 0.14f))
        repeat(frost) { k -> drawCircle(Color.White, size.width * 0.05f, Offset(size.width * (0.2f + k * 0.14f), size.width * 0.18f)) }
    }
    if (cloud) Canvas(Modifier.size(cell)) {
        val s = size.width
        listOf(Offset(0.35f, 0.55f) to 0.24f, Offset(0.6f, 0.5f) to 0.28f, Offset(0.5f, 0.38f) to 0.22f, Offset(0.72f, 0.62f) to 0.18f).forEach { (c, r) ->
            drawCircle(Color(0xEEE8E4DA), r * s, Offset(c.x * s, c.y * s))
        }
        drawCircle(C.ink2, s * 0.05f, Offset(s * 0.5f, s * 0.52f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.sack(o: Offset, s: Float) {
    val p = Path().apply {
        moveTo(o.x + s * 0.3f, o.y + s * 0.3f); quadraticTo(o.x + s * 0.12f, o.y + s * 0.85f, o.x + s * 0.5f, o.y + s * 0.86f)
        quadraticTo(o.x + s * 0.88f, o.y + s * 0.85f, o.x + s * 0.7f, o.y + s * 0.3f); close()
    }
    drawPath(p, Color(0xFF9C7A50)); drawPath(p, Color(0xFF5C4630), style = Stroke(s * 0.03f))
    drawLine(Color(0xFF5C4630), Offset(o.x + s * 0.34f, o.y + s * 0.3f), Offset(o.x + s * 0.66f, o.y + s * 0.3f), s * 0.05f)
    drawLine(Color(0xFF5C4630), Offset(o.x + s * 0.5f, o.y + s * 0.3f), Offset(o.x + s * 0.5f, o.y + s * 0.16f), s * 0.04f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.pin(o: Offset, s: Float) {
    drawLine(Color(0xFFB8B8C0), Offset(o.x + s * 0.5f, o.y + s * 0.35f), Offset(o.x + s * 0.5f, o.y + s * 0.75f), s * 0.04f)
    drawCircle(C.brick, s * 0.09f, Offset(o.x + s * 0.5f, o.y + s * 0.32f))
}
