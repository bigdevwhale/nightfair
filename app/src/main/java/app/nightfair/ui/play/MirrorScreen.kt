package app.nightfair.ui.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.mirrors.MirrorGame
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.mirrors.Obj
import app.nightfair.game.mirrors.Thing
import app.nightfair.ui.C
import app.nightfair.ui.woodFrame
import app.nightfair.ui.picture
import app.nightfair.ui.innerShade
import app.nightfair.ui.small
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MirrorScreen(level: MirrorLevel, hall: app.nightfair.ui.Look.Hall, backdrop: Int, title: String, number: String, pet: Int, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending) {
    val game = remember(level) { MirrorGame(level) }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var ghosts by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fx = app.nightfair.ui.rememberFx()
    val buzz = app.nightfair.ui.rememberBuzz()
    val bonk = remember { app.nightfair.ui.Shake() }
    var cellPx by remember { mutableStateOf(1f) }
    var faceLeft by remember { mutableStateOf(false) }
    var litBefore by remember(level) { mutableStateOf(game.lit().toSet()) }
    fun centre(i: Int) = Offset((i % level.w + 0.5f) * cellPx, (i / level.w + 0.5f) * cellPx)

    fun after() {
        tick++
        // crystals that the light has just reached flare up
        val lit = game.lit().toSet()
        for (c in lit - litBefore) { fx.ring(centre(c), Color(0xFFCFE3FF), cellPx * 1.1f, 0.55f); fx.stars(centre(c), cellPx * 0.6f, 8); buzz.thud() }
        litBefore = lit
        if (game.won()) {
            busy = true
            scope.launch {
                delay(250)
                for (c in level.crystals) fx.burst(centre(c), Color(0xFFCFE3FF), cellPx * 0.5f, 10)
                fx.say(centre(level.crystals.first()), L("Светло!", "Lit!"), big = true)
                fx.confetti(cellPx * level.w, cellPx * 0.45f, 45)
                delay(900); ending.end(true, game.stars())
            }
        }
    }

    fun step(dx: Int, dy: Int): Boolean {
        if (dx != 0) faceLeft = dx < 0
        val pushing = game.things[game.player + dx + dy * level.w] != null
        val ok = game.step(dx, dy)
        if (!ok) scope.launch { buzz.tick(); bonk.nudge(dx.toFloat(), dy.toFloat()) }
        else if (pushing) buzz.tick()
        return ok
    }

    fun walk(path: List<Int>) {
        busy = true
        scope.launch {
            for (c in path) {
                val dx = c % level.w - game.player % level.w; val dy = c / level.w - game.player / level.w
                if (!step(dx, dy)) break
                tick++; delay(115)
            }
            busy = false
            after()
        }
    }

    fun tapCell(c: Int) {
        if (busy) return
        val p = game.player
        val adj = abs(c % level.w - p % level.w) + abs(c / level.w - p / level.w) == 1
        val t = game.things[c]
        when {
            adj && t != null && t.swivel -> { if (game.turn(c)) buzz.tick(); after() }
            adj -> { step(c % level.w - p % level.w, c / level.w - p / level.w); after() }
            else -> game.pathTo(c)?.let { walk(it) } ?: scope.launch { bonk.no() }
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.moves}", movesLabel = L("шагов", "steps"),
        goal = {
            tick
            GoalCount(R.drawable.mirror_6, level.crystals.size - game.lit().size)
            Text(L("★★★ до ${level.par}", "★★★ by ${level.par}"), style = small.copy(color = C.ink2, fontSize = 14.sp))
        },
        canUndo = game.canUndo() && !busy,
        onUndo = { game.undo(); tick++ },
        onRestart = { game.restart(); tick++ },
        helper = helper, helperOn = ghosts,
        onHelper = { if (!ghosts && onHelp()) { ghosts = true; scope.launch { delay(4500); ghosts = false } } },
        hint = if (ghosts) L("Полупрозрачные зеркала показывают, где им стоять", "The faint mirrors show where they belong") else null,
    ) {
        BoxWithConstraints {
            val cell: Dp = minOf(maxWidth / level.w, maxHeight / level.h)
            val px = with(LocalDensity.current) { cell.toPx() }
            cellPx = px
            val clock = app.nightfair.ui.LocalClock.current
            Box(
                Modifier.size(cell * level.w, cell * level.h)
                    .pointerInput(level) { detectTapGestures { o -> tapCell((o.y / px).toInt() * level.w + (o.x / px).toInt()) } }
                    .pointerInput(level) {
                        var acc = Offset.Zero
                        detectDragGestures(onDragStart = { acc = Offset.Zero }, onDrag = { ch, d -> ch.consume(); acc += d }, onDragEnd = {
                            if (busy || (abs(acc.x) < 30 && abs(acc.y) < 30)) return@detectDragGestures
                            val (dx, dy) = if (abs(acc.x) > abs(acc.y)) (if (acc.x > 0) 1 else -1) to 0 else 0 to (if (acc.y > 0) 1 else -1)
                            step(dx, dy); after()
                        })
                    }
            ) {
                tick
                val walnut = app.nightfair.ui.image(app.nightfair.ui.Art.WALNUT)
                Canvas(Modifier.size(cell * level.w, cell * level.h)) { woodFrame(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), px * 0.22f, walnut, px * 0.05f) }
                // floor and curtains
                for (i in 0 until level.w * level.h) {
                    val x = cell * (i % level.w); val y = cell * (i / level.w)
                    Image(painterResource(if (i in level.walls) hall.wall else hall.floor), null,
                        Modifier.offset(x, y).size(cell).alpha(if (i in level.walls) 1f else 0.55f))
                }
                val lit = game.lit()
                // halos: the lamps glow, and so do the crystals the light reaches
                Canvas(Modifier.size(cell * level.w, cell * level.h)) {
                    val tm = clock.value
                    for ((k, l) in level.lamps.withIndex()) {
                        val o = Offset((l.cell % level.w + 0.5f) * px, (l.cell / level.w + 0.5f) * px)
                        drawCircle(Color(0x44FFE7B0), px * (0.75f + 0.08f * kotlin.math.sin(tm * 3f + k)), o, blendMode = BlendMode.Screen)
                    }
                    for (c in lit) {
                        val o = Offset((c % level.w + 0.5f) * px, (c / level.w + 0.5f) * px)
                        drawCircle(Color(0x55CFE3FF), px * (0.7f + 0.12f * kotlin.math.sin(tm * 4f + c)), o, blendMode = BlendMode.Screen)
                    }
                }
                for (l in level.lamps) Box(Modifier.offset(cell * (l.cell % level.w), cell * (l.cell / level.w)).size(cell)) {
                    Image(painterResource(R.drawable.mirror_4), null, Modifier.size(cell))
                }
                for (c in level.crystals) Image(painterResource(if (c in lit) R.drawable.mirror_6 else R.drawable.mirror_5), null,
                    Modifier.offset(cell * (c % level.w), cell * (c / level.w)).size(cell).graphicsLayer {
                        if (c in lit) { val k = 1f + 0.05f * kotlin.math.sin(clock.value * 4f + c); scaleX = k; scaleY = k }
                    })
                // the beams
                Canvas(Modifier.size(cell * level.w, cell * level.h)) {
                    val tm = clock.value
                    val wob = 1f + 0.12f * kotlin.math.sin(tm * 7f)
                    for ((k, b) in game.beams().withIndex()) {
                        val lamp = level.lamps[k]
                        var prev = Offset((lamp.cell % level.w + 0.5f) * px, (lamp.cell / level.w + 0.5f) * px)
                        for (c in b) {
                            var end = Offset((c % level.w + 0.5f) * px, (c / level.w + 0.5f) * px)
                            if (game.things[c]?.obj == Obj.CRATE) end = prev + (end - prev) * 0.55f
                            drawLine(Color(0x55CFE3FF), prev, end, px * 0.28f * wob, StrokeCap.Round, blendMode = BlendMode.Screen)
                            drawLine(Color(0xFFEAF3FF), prev, end, px * 0.08f, StrokeCap.Round)
                            // sparks running along the light
                            for (j in 0 until 2) {
                                val f = ((tm * 1.6f + j * 0.5f + k * 0.3f) % 1f)
                                drawCircle(Color.White.copy(alpha = 0.85f * kotlin.math.sin(f * 3.14f)), px * 0.07f, prev + (end - prev) * f)
                            }
                            prev = end
                        }
                    }
                }
                if (ghosts) for ((c, t) in level.solved) if (t.obj != Obj.CRATE) Box(Modifier.offset(cell * (c % level.w), cell * (c / level.w)).size(cell).alpha(0.45f)) { MirrorThing(t, cell, hall.crate) }
                for ((c, t) in game.things) key(t.id) {
                    val tx = (c % level.w).toFloat(); val ty = (c / level.w).toFloat()
                    val ax = remember { Animatable(tx) }; val ay = remember { Animatable(ty) }
                    LaunchedEffect(tx, ty) { launch { ax.animateTo(tx, tween(120)) }; ay.animateTo(ty, tween(120)) }
                    Box(Modifier.offset(cell * ax.value, cell * ay.value).size(cell)) { MirrorThing(t, cell, hall.crate) }
                }
                // the pet that does the pushing
                val px0 = (game.player % level.w).toFloat(); val py0 = (game.player / level.w).toFloat()
                val ax = remember { Animatable(px0) }; val ay = remember { Animatable(py0) }
                LaunchedEffect(px0, py0) { launch { ax.animateTo(px0, tween(110)) }; ay.animateTo(py0, tween(110)) }
                // a hop on every step, a turn towards where it goes, and a gentle breath while it waits
                val hop = kotlin.math.sin(maxOf(abs(ax.value - px0), abs(ay.value - py0)).coerceIn(0f, 1f) * 3.14f)
                Image(painterResource(PET_ART_OF(pet)), null, Modifier.offset(cell * ax.value + cell * 0.05f, cell * ay.value).size(cell * 0.9f)
                    .graphicsLayer {
                        translationY = -hop * size.height * 0.16f + bonk.y.value * density
                        translationX = bonk.x.value * density
                        val breath = 1f + 0.03f * kotlin.math.sin(clock.value * 2.4f)
                        scaleX = (if (faceLeft) -1f else 1f) * breath; scaleY = 2f - breath
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    })
                app.nightfair.ui.FxLayer(fx, Modifier.size(cell * level.w, cell * level.h))
            }
        }
    }
}

@Composable
private fun MirrorThing(t: Thing, cell: Dp, crate: Int) {
    when (t.obj) {
        Obj.CRATE -> Image(painterResource(crate), null, Modifier.offset(cell * 0.06f, cell * 0.06f).size(cell * 0.88f))
        else -> Box(Modifier.size(cell)) {
            if (t.swivel) Canvas(Modifier.size(cell)) { drawCircle(C.ochre, size.width * 0.42f, style = Stroke(size.width * 0.05f)) }
            // a swivel mirror flips over like a card when it is turned
            val flip = remember { Animatable(if (t.obj == Obj.MIRROR_B) -1f else 1f) }
            LaunchedEffect(t.obj) { flip.animateTo(if (t.obj == Obj.MIRROR_B) -1f else 1f, androidx.compose.animation.core.spring(0.5f, 380f)) }
            Image(painterResource(R.drawable.mirror_3), null, Modifier.size(cell).graphicsLayer { scaleX = flip.value })
        }
    }
}

@Suppress("FunctionName")
fun PET_ART_OF(id: Int) = app.nightfair.data.PETS.getOrNull(id)?.art ?: R.drawable.pet_10
