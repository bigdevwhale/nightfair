package app.nightfair.ui.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import app.nightfair.data.L
import app.nightfair.game.wagons.Crate
import app.nightfair.game.wagons.WagonGame
import app.nightfair.game.wagons.WagonLevel
import app.nightfair.ui.C
import app.nightfair.ui.woodFrame
import app.nightfair.ui.picture
import app.nightfair.ui.innerShade
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt


@Composable
fun WagonScreen(level: WagonLevel, look: app.nightfair.ui.Look.Wagon, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending) {
    val game = remember(level) { WagonGame(level) }
    var tick by remember { mutableIntStateOf(0) }
    var drag by remember { mutableStateOf<Triple<Int, Offset, Offset>?>(null) } // id, finger, grab offset
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fx = app.nightfair.ui.rememberFx()
    val buzz = app.nightfair.ui.rememberBuzz()
    val clock = app.nightfair.ui.LocalClock.current
    // when each crate landed, turned or flipped (clock seconds), and a crate flying back to the tray
    val landed = remember(level) { mutableMapOf<Int, Float>() }
    val turned = remember(level) { mutableMapOf<Int, Pair<Float, Boolean>>() }
    var back by remember { mutableStateOf<Triple<Int, Offset, Float>?>(null) }
    val roll = remember { androidx.compose.animation.core.Animatable(0f) }
    var wagonBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }

    fun check() {
        tick++
        if (game.won() && !done) {
            done = true
            scope.launch {
                delay(350)
                fx.say(wagonBox.center, L("Упаковано!", "Packed!"), big = true); buzz.thud()
                delay(450)
                // the wagon rolls off to the next town
                roll.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.EaseIn))
                ending.end(true, game.stars())
            }
        }
    }

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.level.crates.count { !it.spare } - game.placed.size}", movesLabel = L("ящиков", "crates"),
        goal = {
            tick
            GoalCount(null, level.room - game.occupied().size) { Canvas(Modifier.size(24.dp)) { drawRect(Color(0xFF3A3040)); drawRect(C.ochre, style = Stroke(2f)) } }
        },
        canUndo = game.canUndo() && !done,
        onUndo = { game.undo(); tick++ },
        onRestart = null,
        helper = helper, helperOn = false,
        onHelper = { if (!done && onHelp()) { game.hint(); check() } },
        hint = L("Нажмите на ящик внизу, чтобы повернуть", "Tap a crate below to turn it").takeIf { game.placements == 0 && level.number in 16..18 },
    ) {
        BoxWithConstraints {
            val density = LocalDensity.current
            val mw = maxWidth; val mh = maxHeight
            val W = with(density) { maxWidth.toPx() }; val H = with(density) { maxHeight.toPx() }
            // the wagon takes the top ~58%, the tray of crates the rest
            val cell = minOf(W / (level.w + 1), H * 0.54f / (level.h + 1f))
            val gx = (W - cell * level.w) / 2; val gy = cell * 0.3f
            val trayTop = gy + cell * (level.h + 0.75f) + 12f
            val t = cell * 0.5f
            tick
            // where each crate waiting in the tray sits
            val slots = remember(tick, W) {
                val out = mutableMapOf<Int, Rect>()
                var x = 8f; var y = trayTop; var rowH = 0f
                for (c in level.crates) {
                    if (c.id in game.placed) continue
                    val s = game.shapes[c.id]!!
                    val w = s.width * t; val h = s.height * t
                    if (x + w > W - 8f) { x = 8f; y += rowH + t * 0.4f; rowH = 0f }
                    out[c.id] = Rect(Offset(x, y), Size(w, h))
                    x += w + t * 0.5f; rowH = maxOf(rowH, h)
                }
                out
            }
            // the touch handlers live longer than one layout of the tray: they must read the current one
            val slotsNow = androidx.compose.runtime.rememberUpdatedState(slots)
            fun crateAt(o: Offset): Int? {
                val slots = slotsNow.value
                slots.entries.firstOrNull { (id, r) -> r.contains(o) && game.shapes[id]!!.cells.any { (cx, cy) -> Rect(Offset(r.left + cx * t, r.top + cy * t), Size(t, t)).inflate(t * 0.2f).contains(o) } }?.let { return it.key }
                val gxCell = ((o.x - gx) / cell).toInt(); val gyCell = ((o.y - gy) / cell).toInt()
                if (o.x < gx || o.y < gy) return null
                return game.occupied()[gyCell * level.w + gxCell]
            }
            Box(Modifier.size(mw, mh)
                .pointerInput(level) {
                    detectTapGestures(
                        onTap = { o -> if (!done) crateAt(o)?.let { id -> if (id !in game.placed) { if (game.rotate(id)) { turned[id] = clock.value to false; buzz.tick() }; tick++ } } },
                        onLongPress = { o -> if (!done) crateAt(o)?.let { id -> if (id !in game.placed) { if (game.flip(id)) { turned[id] = clock.value to true; buzz.thud() }; tick++ } } },
                    )
                }
                .pointerInput(level, W) {
                    detectDragGestures(
                        onDragStart = { o ->
                            if (done) return@detectDragGestures
                            val id = crateAt(o) ?: return@detectDragGestures
                            val corner = game.placed[id]?.let { (x, y) -> Offset(gx + x * cell, gy + y * cell) }
                            val grab = if (corner != null) o - corner else {
                                // from the tray: hold the crate by the same spot, at full size
                                val r = slotsNow.value[id]!!; (o - r.topLeft) * (cell / t)
                            }
                            if (id in game.placed) game.lift(id)
                            drag = Triple(id, o, grab); tick++
                        },
                        onDrag = { ch, d -> ch.consume(); drag = drag?.let { Triple(it.first, it.second + d, it.third) } },
                        onDragEnd = {
                            drag?.let { (id, f, grab) ->
                                val tl = f - grab
                                val x = ((tl.x - gx) / cell).roundToInt(); val y = ((tl.y - gy) / cell).roundToInt()
                                if (game.place(id, x, y)) {
                                    landed[id] = clock.value; buzz.thud()
                                    // a puff of dust under the crate
                                    val sh = game.shapes[id]!!
                                    for ((cx, cy) in sh.cells) if ((cx to cy + 1) !in sh.cells) fx.burst(Offset(gx + (x + cx + 0.5f) * cell, gy + (y + cy + 1) * cell), Color(0xFFB8A07A), cell * 0.35f, 4, speed = 0.6f)
                                } else back = Triple(id, tl, clock.value)
                            }
                            drag = null; check()
                        },
                        onDragCancel = { drag = null; tick++ },
                    )
                }
            ) {
                wagonBox = androidx.compose.ui.geometry.Rect(gx, gy, gx + cell * level.w, gy + cell * level.h)
                val walnut = app.nightfair.ui.image(app.nightfair.ui.Art.WALNUT)
                val planks = app.nightfair.ui.image(app.nightfair.ui.Art.PLANKS)
                val pine = app.nightfair.ui.image(app.nightfair.ui.Art.PINE)
                val straw = app.nightfair.ui.image(app.nightfair.ui.Art.STRAW)
                Canvas(Modifier.size(mw, mh)) {
                    val tm = clock.value
                    // the crates wait on straw in the yard
                    val yard = trayTop - t * 0.5f
                    picture(straw, androidx.compose.ui.geometry.Rect(-40f, yard, size.width + 40f, size.height))
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC141A2E), Color(0x33141A2E), Color(0xEE141A2E)), yard, size.height), Offset(-40f, yard), Size(size.width + 80f, size.height - yard))
                    val shift = roll.value * roll.value * W * 1.3f
                    // the wheels under the floor, with spokes; they turn as the wagon rolls
                    val wr = cell * 0.5f
                    for (k in listOf(0.22f, 0.78f)) {
                        val c = Offset(gx + cell * level.w * k + shift, gy + cell * (level.h + 0.15f))
                        wheel(c, wr, shift / wr * 57.3f)
                    }
                    translate(shift, 0f) {
                    // the wagon: its walls, floor planks and the cargo already aboard
                    woodFrame(androidx.compose.ui.geometry.Rect(gx, gy, gx + cell * level.w, gy + cell * level.h), cell * 0.26f, walnut, cell * 0.06f)
                    // a painted strip of the wagon's own colour along the frame
                    drawRoundRect(Color(look.body).copy(alpha = 0.55f), Offset(gx - cell * 0.2f, gy - cell * 0.2f), Size(cell * (level.w + 0.4f), cell * (level.h + 0.4f)), CornerRadius(cell * 0.22f), style = Stroke(cell * 0.06f))
                    for (y in 0 until level.h) for (x in 0 until level.w) {
                        val i = y * level.w + x
                        val o = Offset(gx + x * cell, gy + y * cell)
                        when {
                            i in level.outside -> drawRect(C.night, o, Size(cell, cell))
                            i in level.cargo -> { picture(planks, androidx.compose.ui.geometry.Rect(o, Size(cell, cell)), tint = Color(0xFF6A5A60)); drawRect(Color(0x88241A22), o, Size(cell, cell)); drawLine(Color(0xFF2B2230), o, o + Offset(cell, cell), 3f); drawLine(Color(0xFF2B2230), o + Offset(cell, 0f), o + Offset(0f, cell), 3f) }
                            else -> { drawRect(app.nightfair.ui.textureBrush(planks, cell * 2.5f, Offset(gx, gy)), o, Size(cell, cell)); drawRect(Color(look.floor).copy(alpha = 0.18f), o, Size(cell, cell)); drawRect(Color(0x22000000), o, Size(cell, cell), style = Stroke(1f)) }
                        }
                    }
                    for ((id, at) in game.placed) {
                        val sh = game.shapes[id]!!
                        val o = Offset(gx + at.first * cell, gy + at.second * cell)
                        // a crate that has just landed squashes and settles
                        val k = landed[id]?.let { ((tm - it) / 0.35f).coerceIn(0f, 1f) } ?: 1f
                        val sq = (1f - k) * kotlin.math.cos(k * 9f) * 0.08f
                        val pivot = Offset(o.x + sh.width * cell / 2, o.y + sh.height * cell)
                        scale(1f + sq, 1f - sq, pivot) { crate(sh, o, cell, look.woods, pine) }
                    }
                    }
                    for ((id, r) in slots) if (drag?.first != id && back?.first != id) {
                        val sh = game.shapes[id]!!
                        val tr = turned[id]?.let { (at, flip) -> (((tm - at) / 0.3f).coerceIn(0f, 1f)) to flip }
                        val c = r.center
                        if (tr != null && tr.first < 1f) {
                            val e = 1f - (1f - tr.first) * (1f - tr.first)
                            if (tr.second) scale(-1f + 2f * e, 1f, c) { crate(sh, r.topLeft, t, look.woods, pine) }
                            else rotate(-90f * (1f - e), c) { crate(sh, r.topLeft, t, look.woods, pine) }
                        } else crate(sh, r.topLeft, t, look.woods, pine)
                    }
                    // a crate that did not fit flies back to its place in the tray
                    back?.let { (id, from, at) ->
                        val k = ((tm - at) / 0.28f).coerceIn(0f, 1f)
                        val e = 1f - (1f - k) * (1f - k)
                        val to = slots[id]?.topLeft ?: from
                        val sz = cell + (t - cell) * e
                        crate(game.shapes[id]!!, from + (to - from) * e, sz, look.woods, pine)
                        if (k >= 1f) back = null
                    }
                    drag?.let { (id, f, grab) ->
                        val tl = f - grab
                        val x = ((tl.x - gx) / cell).roundToInt(); val y = ((tl.y - gy) / cell).roundToInt()
                        val pulse = 0.25f + 0.12f * kotlin.math.sin(tm * 9f)
                        if (game.fits(id, x, y)) for ((cx, cy) in game.shapes[id]!!.cells) drawRect(C.glow.copy(alpha = pulse), Offset(gx + (x + cx) * cell, gy + (y + cy) * cell), Size(cell, cell))
                        scale(1.05f, 1.05f, f) { crate(game.shapes[id]!!, tl, cell, look.woods, pine, lifted = true) }
                    }
                }
                app.nightfair.ui.FxLayer(fx, Modifier.size(mw, mh))
            }
        }
    }
}

/** A wooden cart wheel: rim, spokes and hub. */
private fun DrawScope.wheel(c: Offset, r: Float, turn: Float) {
    val wood = Color(0xFF6B4B33); val dark = Color(0xFF3A2A1E)
    drawCircle(dark, r, c, style = Stroke(r * 0.22f))
    drawCircle(wood, r * 0.92f, c, style = Stroke(r * 0.12f))
    rotate(turn, c) { for (k in 0 until 8) { val a = k * PI.toFloat() / 4; drawLine(wood, c, c + Offset(cos(a) * r * 0.86f, sin(a) * r * 0.86f), r * 0.09f) } }
    drawCircle(dark, r * 0.2f, c); drawCircle(Color(0xFFB08A5A), r * 0.09f, c)
}

private fun DrawScope.crate(c: Crate, at: Offset, s: Float, woods: List<Long>, pine: androidx.compose.ui.graphics.ImageBitmap, lifted: Boolean = false) {
    val wood = Color(woods[c.wood % woods.size])
    val set = c.cells.toSet()
    if (lifted) for ((x, y) in c.cells) drawRect(Color(0x55000000), at + Offset(x * s + s * 0.12f, y * s + s * 0.16f), Size(s, s))
    for ((x, y) in c.cells) {
        val o = at + Offset(x * s, y * s)
        // painted pine boards, stained the crate's colour
        picture(pine, androidx.compose.ui.geometry.Rect(o, Size(s + 0.5f, s + 0.5f)), tint = androidx.compose.ui.graphics.lerp(Color.White, wood, 0.6f))
    }
    val line = Color(0xFF3A2A1E); val wd = maxOf(2f, s * 0.07f)
    for ((x, y) in c.cells) {
        val o = at + Offset(x * s, y * s)
        if ((x to y - 1) !in set) drawLine(line, o, o + Offset(s, 0f), wd)
        if ((x to y + 1) !in set) drawLine(line, o + Offset(0f, s), o + Offset(s, s), wd)
        if ((x - 1 to y) !in set) drawLine(line, o, o + Offset(0f, s), wd)
        if ((x + 1 to y) !in set) drawLine(line, o + Offset(s, 0f), o + Offset(s, s), wd)
    }
    val (fx, fy) = c.cells.first()
    val m = at + Offset(fx * s + s / 2, fy * s + s / 2)
    if (c.upright) drawPath(Path().apply { moveTo(m.x, m.y - s * 0.3f); lineTo(m.x + s * 0.2f, m.y); lineTo(m.x + s * 0.07f, m.y); lineTo(m.x + s * 0.07f, m.y + s * 0.3f); lineTo(m.x - s * 0.07f, m.y + s * 0.3f); lineTo(m.x - s * 0.07f, m.y); lineTo(m.x - s * 0.2f, m.y); close() }, C.brick)
    if (c.heavy) { drawRect(Color(0xFF3A3A40), m + Offset(-s * 0.2f, -s * 0.05f), Size(s * 0.4f, s * 0.28f)); drawCircle(Color(0xFF3A3A40), s * 0.09f, m + Offset(0f, -s * 0.12f), style = Stroke(s * 0.05f)) }
}
