package app.nightfair.ui.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.garlands.GarlandGame
import app.nightfair.game.garlands.GarlandLevel
import app.nightfair.game.garlands.Side
import app.nightfair.ui.Art
import app.nightfair.ui.C
import app.nightfair.ui.FxLayer
import app.nightfair.ui.LocalClock
import app.nightfair.ui.Shake
import app.nightfair.ui.image
import app.nightfair.ui.innerShade
import app.nightfair.ui.picture
import app.nightfair.ui.rememberBuzz
import app.nightfair.ui.rememberFx
import app.nightfair.ui.shake
import app.nightfair.ui.woodFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

val BULBS = listOf(R.drawable.bulb_1, R.drawable.bulb_2, R.drawable.bulb_3, R.drawable.bulb_4, R.drawable.bulb_5, R.drawable.bulb_6)
val DYNAMO = R.drawable.bulb_0
val JUNCTION = R.drawable.bulb_7

/** The colours of the dynamos (amber, teal, plum) and the bulb picture of each. */
val CURRENT = listOf(Color(0xFFFFC870), Color(0xFF8FD3CC), Color(0xFFD9A3D0))
private val TEAM_BULB = listOf(0, 2, 4)
private val TAGS = listOf(Color(0xFFD4A256), Color(0xFF5E8A86), Color(0xFFA3412F), Color(0xFF8AA272), Color(0xFF8E5A86), Color(0xFFE8DCC0))

/** The bulb picture of a cell: its dynamo's colour, or a merry mix when there is only one dynamo. */
fun bulbOf(level: GarlandLevel, cell: Int): Int {
    val team = level.bulbs[cell] ?: 0
    return if (level.dynamos.size > 1) TEAM_BULB[team] else (cell * 7 + level.number) % 6
}

@Composable
fun GarlandScreen(level: GarlandLevel, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending, prefill: (GarlandGame) -> Unit = {}) {
    val game = remember(level) { GarlandGame(level).also(prefill) }
    var tick by remember { mutableIntStateOf(0) }
    var helperOn by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    val undo = remember(level) { mutableStateListOf<GarlandGame.Saved>() }
    val scope = rememberCoroutineScope()
    val fx = rememberFx()
    val buzz = rememberBuzz()
    val shake = remember { Shake() }
    val turns = remember(level) { mutableMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    var cellPx by remember { mutableStateOf(1f) }
    val power = remember(tick) { game.power() }
    var lastLit by remember(level) { mutableStateOf(game.power().lit) }
    var lastShort by remember(level) { mutableStateOf(emptySet<Int>()) }
    var winAt by remember { mutableStateOf(-1f) }
    val clock = LocalClock.current

    fun centre(i: Int) = Offset((i % level.w + 0.5f) * cellPx, (i / level.w + 0.5f) * cellPx)

    fun after() {
        tick++
        val p = game.power()
        for (b in p.lit - lastLit) { fx.ring(centre(b), CURRENT[level.bulbs[b] ?: 0], cellPx * 0.6f, 0.5f); fx.stars(centre(b), cellPx * 0.45f, 5) }
        if ((p.lit - lastLit).isNotEmpty()) buzz.tick()
        if ((p.shorted - lastShort).isNotEmpty()) {
            for ((c, team) in level.dynamos) if (team in p.shorted) { fx.burst(centre(c), C.glow, cellPx * 0.6f, 14, speed = 1.6f); fx.say(centre(c), L("Замыкание!", "Short!"), C.brick) }
            buzz.thud(); scope.launch { shake.no() }
        }
        lastLit = p.lit; lastShort = p.shorted
        if (game.won() && !over) {
            over = true
            winAt = clock.value
            scope.launch {
                delay(300); buzz.thud()
                fx.say(Offset(cellPx * level.w / 2, cellPx * level.h / 2), L("Светло!", "Lights!"), big = true)
                fx.confetti(cellPx * level.w, cellPx * 0.5f, 50)
                delay(1100); ending.end(true, game.stars())
            }
        } else if (game.lost() && !over) {
            over = true
            scope.launch { delay(500); ending.end(false, 0) }
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.tapsLeft}".also { tick }, movesLabel = L("поворотов", "turns"),
        goal = {
            tick
            GoalCount(BULBS[bulbOf(level, level.bulbs.keys.first())], level.bulbs.size - power.lit.size)
            if (level.dynamos.size > 1) GoalCount(DYNAMO, level.dynamos.size)
        },
        canUndo = undo.isNotEmpty() && !over,
        onUndo = { undo.removeLastOrNull()?.let { game.restore(it); tick++; lastLit = game.power().lit; lastShort = game.power().shorted } },
        onRestart = null,
        helper = helper, helperOn = helperOn,
        onHelper = { helperOn = !helperOn },
        hint = if (helperOn) L("Нажмите на провод, который поправить", "Tap the wire to set right") else null,
    ) {
        BoxWithConstraints {
            val cell: Dp = minOf(maxWidth / level.w, maxHeight / level.h)
            val px = with(LocalDensity.current) { cell.toPx() }
            cellPx = px
            val planks = image(Art.PLANKS)
            val walnut = image(Art.WALNUT)
            val bulbs = BULBS.map { image(it) }
            val dynamo = image(DYNAMO)
            val junction = image(JUNCTION)
            Box(
                Modifier.size(cell * level.w, cell * level.h).shake(shake).pointerInput(level) {
                    detectTapGestures { o ->
                        if (over) return@detectTapGestures
                        val i = (o.y / cellPx).toInt() * level.w + (o.x / cellPx).toInt()
                        if (i !in 0 until level.size) return@detectTapGestures
                        val s = game.save()
                        if (helperOn) {
                            if (game.fix(i) && onHelp()) {
                                undo += s
                                fx.stars(centre(i), cellPx * 0.5f, 7)
                                after()
                            } else game.restore(s)
                            helperOn = false
                            return@detectTapGestures
                        }
                        if (!game.canTurn(i)) { buzz.tick(); if (i in level.nailed) fx.ring(centre(i), C.cream, cellPx * 0.3f, 0.3f); return@detectTapGestures }
                        val turned = game.turn(i)
                        if (turned.isEmpty()) return@detectTapGestures
                        undo += s
                        for (c in turned) {
                            val a = turns.getOrPut(c) { Animatable(0f) }
                            scope.launch { a.snapTo(a.value - 90f); a.animateTo(0f, spring(0.55f, 600f)) }
                        }
                        after()
                    }
                }
            ) {
                // the booth floor, with gaps where boards are missing; wrapped booths have dashed edges
                Canvas(Modifier.size(cell * level.w, cell * level.h)) {
                    val r = Rect(0f, 0f, size.width, size.height)
                    woodFrame(r, px * 0.16f, walnut, px * 0.05f)
                    for (i in 0 until level.size) {
                        val o = Offset((i % level.w) * px, (i / level.w) * px)
                        if (level.solved[i] == 0) {
                            drawRect(Color(0xFF07090F), o, Size(px, px))
                            drawRect(Color(0x55000000), o + Offset(px * 0.08f, px * 0.08f), Size(px * 0.84f, px * 0.84f), style = Stroke(px * 0.06f))
                        } else picture(planks, Rect(o, Size(px + 0.5f, px + 0.5f)), 1f, Color(0xFF8E8278))
                    }
                    innerShade(r, px * 0.4f)
                    if (level.wrap) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(px * 0.12f, px * 0.1f))
                        drawRect(C.glow.copy(alpha = 0.45f), Offset.Zero, size, style = Stroke(px * 0.04f, pathEffect = dash))
                    }
                }
                for (i in 0 until level.size) {
                    if (level.solved[i] == 0) continue
                    val a = turns.getOrPut(i) { Animatable(0f) }
                    Canvas(Modifier.offset(cell * (i % level.w), cell * (i / level.w)).size(cell)) {
                        tick
                        val team = power.reach[i]
                        val m = game.wires[i]
                        val hidden = level.fog && team == null && Side.ALL.none { sd -> game.target(i, sd)?.let { power.reach[it] != null } == true }
                        if (hidden && i !in level.dynamos && i !in level.bulbs) { fogCell(i); return@Canvas }
                        rotate(a.value) { wires(m, team, clock.value, i) }
                        if (Integer.bitCount(m) >= 3 && i !in level.dynamos) picture(junction, Rect(size.width * 0.28f, size.height * 0.28f, size.width * 0.72f, size.height * 0.72f))
                        level.bulbs[i]?.let { b ->
                            val lit = i in power.lit
                            // the bulb hangs from its wire: its cap points the way the wire goes
                            val turn = when (m) { Side.E -> 90f; Side.S -> 180f; Side.W -> 270f; else -> 0f } + a.value
                            if (lit) {
                                val k = 0.85f + 0.15f * sin(clock.value * 3f + i)
                                val flash = if (winAt >= 0) (1f + 0.6f * sin((clock.value - winAt) * 14f + i)).coerceAtLeast(0.6f) else 1f
                                drawCircle(CURRENT[if (level.dynamos.size > 1) b else 0].copy(alpha = 0.45f * k * flash), size.width * 0.55f, center, blendMode = BlendMode.Screen)
                            }
                            rotate(turn) { picture(bulbs[bulbOf(level, i)], Rect(size.width * 0.16f, size.height * 0.12f, size.width * 0.84f, size.height * 0.88f), if (lit) 1f else 0.9f, if (lit) null else Color(0xFF6E6A70)) }
                        }
                        level.dynamos[i]?.let { t ->
                            if (level.dynamos.size > 1) drawCircle(CURRENT[t].copy(alpha = if (t in power.shorted) 0.3f else 0.8f), size.width * 0.44f, center, style = Stroke(size.width * 0.07f))
                            val wob = if (t in power.shorted) sin(clock.value * 40f) * 4f else 0f
                            rotate(wob) { picture(dynamo, Rect(size.width * 0.1f, size.height * 0.1f, size.width * 0.9f, size.height * 0.9f)) }
                        }
                        if (i in level.nailed) nail()
                        level.links[i]?.let { partner -> tag(TAGS[minOf(i, partner) % TAGS.size]) }
                    }
                }
                FxLayer(fx, Modifier.size(cell * level.w, cell * level.h))
            }
        }
    }
}

/** The wires of a cell: a dark cable from the middle to every connected side, glowing when the current runs in it. */
private fun DrawScope.wires(m: Int, team: Int?, t: Float, seed: Int) {
    val c = center
    val s = size.width
    val ends = Side.ALL.filter { m and it != 0 }.map { sd -> c + Offset(Side.dx(sd) * s / 2, Side.dy(sd) * s / 2) }
    for (e in ends) {
        drawLine(Color(0x66000000), c + Offset(0f, s * 0.03f), e + Offset(0f, s * 0.03f), s * 0.18f, StrokeCap.Round)
        drawLine(Color(0xFF2C2622), c, e, s * 0.15f, StrokeCap.Round)
        drawLine(Color(0xFF5A4A3E), c - Offset(s * 0.02f, s * 0.02f), e - Offset(s * 0.02f, s * 0.02f), s * 0.04f, StrokeCap.Round)
    }
    if (ends.size >= 2) drawCircle(Color(0xFF2C2622), s * 0.1f, c)
    if (team != null) {
        val col = CURRENT[team]
        for (e in ends) {
            drawLine(col.copy(alpha = 0.35f), c, e, s * 0.32f, StrokeCap.Round, blendMode = BlendMode.Screen)
            drawLine(col, c, e, s * 0.06f, StrokeCap.Round)
            // a spark running out along the wire
            val f = ((t * 1.3f + seed * 0.37f) % 1f)
            drawCircle(Color.White.copy(alpha = 0.9f * sin(f * 3.14f)), s * 0.045f, c + (e - c) * f)
        }
    }
}

private fun DrawScope.fogCell(seed: Int) {
    val s = size.width
    drawRect(Color(0xF0101420))
    for (k in 0 until 4) drawCircle(Color(0x22FFFFFF), s * (0.18f + 0.05f * k), Offset(s * (0.25f + 0.17f * k), s * (0.5f + 0.12f * sin(seed + k * 1.7f))))
}

private fun DrawScope.nail() {
    val o = Offset(size.width * 0.16f, size.height * 0.16f)
    drawCircle(Color(0xFF3A3A40), size.width * 0.075f, o + Offset(0f, size.width * 0.015f))
    drawCircle(Color(0xFFB8B8C0), size.width * 0.065f, o)
    drawCircle(Color.White.copy(alpha = 0.7f), size.width * 0.022f, o - Offset(size.width * 0.02f, size.width * 0.02f))
}

private fun DrawScope.tag(col: Color) {
    val o = Offset(size.width * 0.82f, size.height * 0.82f)
    drawCircle(Color(0xFF6B4E2A), size.width * 0.12f, o)
    drawCircle(Color(0xFFD4A256), size.width * 0.1f, o)
    drawCircle(col, size.width * 0.055f, o)
}
