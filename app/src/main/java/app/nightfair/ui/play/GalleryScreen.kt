package app.nightfair.ui.play

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.gallery.BKind
import app.nightfair.game.gallery.Ball
import app.nightfair.game.gallery.GalleryGame
import app.nightfair.game.gallery.GalleryLevel
import app.nightfair.game.gallery.GalleryRules
import app.nightfair.ui.C
import app.nightfair.ui.woodFrame
import app.nightfair.ui.picture
import app.nightfair.ui.innerShade
import app.nightfair.ui.star
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot


@Composable
fun GalleryScreen(level: GalleryLevel, skin: List<Int>, backdrop: Int, title: String, number: String, helper: Helper?, onHelp: () -> Boolean, onBack: () -> Unit, ending: Ending) {
    val game = remember(level) { GalleryGame(level) }
    var tick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var aim by remember { mutableStateOf<Double?>(null) }
    val undo = remember(level) { mutableStateListOf<GalleryGame.Saved>() }
    var flying by remember { mutableStateOf<Pair<List<Pair<Float, Float>>, Ball>?>(null) }
    val fly = remember { Animatable(0f) }
    var falling by remember { mutableStateOf<List<Triple<Float, Float, Ball>>>(emptyList()) }
    val fall = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val fx = app.nightfair.ui.rememberFx()
    val buzz = app.nightfair.ui.rememberBuzz()
    val reload = remember { Animatable(1f) }
    val paints = skin.take(6).map { painterResource(it) }
    val stone = painterResource(skin[6])
    val ice = painterResource(skin[7])
    val height = GalleryRules.MAX_ROWS * GalleryGame.ROW_H + 2.4f

    GameFrame(
        backdrop = backdrop, title = title, number = number, onBack = onBack,
        moves = "${game.shotsLeft}", movesLabel = L("выстрелов", "shots"),
        goal = {
            tick
            if (level.clearAll) GoalCount(null, game.rows.sumOf { r -> r.count { it != null && it.kind != BKind.STONE } }) { Image(paints[0], null, Modifier.size(26.dp)) }
            else GoalCount(null, game.starsLeft) { Canvas(Modifier.size(26.dp)) { star(center, size.minDimension / 2, C.ochre, Color(0x66000000)) } }
        },
        canUndo = undo.isNotEmpty() && !busy,
        onUndo = { undo.removeLastOrNull()?.let { game.restore(it); tick++ } },
        onRestart = null,
        helper = helper, helperOn = false,
        onHelper = { if (!busy && onHelp()) { game.giveBomb(); tick++ } },
    ) {
        BoxWithConstraints {
            val d: Dp = minOf(maxWidth / GalleryRules.COLS, maxHeight / height)
            val px = with(LocalDensity.current) { d.toPx() }
            val origin = GalleryRules.COLS / 2f to height - 0.9f
            fun angleTo(o: Offset): Double {
                val dx = o.x / px - origin.first; val dy = o.y / px - origin.second
                return atan2(dy.toDouble(), dx.toDouble()).coerceIn(-Math.PI + 0.12, -0.12)
            }
            Box(Modifier.size(d * GalleryRules.COLS, d * height).pointerInput(level) {
                detectDragGestures(
                    // touch points the aim; then sliding the finger turns it gently, so small corrections are easy
                    onDragStart = { o -> if (!busy) aim = angleTo(o) },
                    onDrag = { ch, delta -> ch.consume(); if (!busy) aim = aim?.let { (it + delta.x * 0.0032).coerceIn(-Math.PI + 0.12, -0.12) } },
                    onDragCancel = { aim = null },
                    onDragEnd = {
                        val a = aim ?: return@detectDragGestures
                        aim = null
                        if (busy) return@detectDragGestures
                        val before = game.save()
                        val ball = game.loaded
                        val prevRows = game.rows.map { it.toList() }
                        val prevShift = game.shift
                        // fly first: the lantern only joins the others once it gets there
                        val (path, at) = game.trace(a, origin.second)
                        if (at == null || game.shotsLeft <= 0) return@detectDragGestures
                        busy = true
                        scope.launch {
                            flying = path to ball
                            fly.snapTo(0f)
                            val len = path.zipWithNext().sumOf { (p, q) -> hypot(q.first - p.first, q.second - p.second).toDouble() }.toFloat()
                            fly.animateTo(1f, tween((len * 30).toInt().coerceIn(160, 800), easing = LinearEasing))
                            val shot = game.fire(a, origin.second)
                            flying = null
                            if (shot == null) { busy = false; tick++; return@launch }
                            undo += before
                            // where each lantern hung before the shot
                            fun spot(r: Int, c: Int): Triple<Float, Float, Ball>? {
                                val b = prevRows.getOrNull(r)?.getOrNull(c) ?: if (shot.at == (r to c)) ball else null
                                return b?.let { val x = c + if ((r + prevShift) % 2 == 0) 0.5f else 1f; Triple(x, 0.5f + r * GalleryGame.ROW_H, it) }
                            }
                            shot.at?.let { (r, c) -> spot(r, c)?.let { (x, y, _) -> fx.ring(Offset(x * px, y * px), C.cream, px * 0.8f, 0.3f) } }
                            // popped ones burst into paper; the ones cut loose fall
                            val popped = shot.popped.mapNotNull { (r, c) -> spot(r, c) }
                            for ((x, y, b) in popped) {
                                val o = Offset(x * px, y * px)
                                if (b.kind == BKind.LANTERN || b.kind == BKind.CHAMELEON) fx.ghost(o, paints[b.color.coerceIn(0, 5)], px * 0.96f, 0.25f)
                                fx.burst(o, TINTS[b.color.coerceIn(0, 5)], px * 0.45f, 7, paper = true)
                                if (b.star) fx.stars(o, px * 0.6f, 8)
                            }
                            for ((r, c) in shot.cracked) spot(r, c)?.let { (x, y, _) -> fx.burst(Offset(x * px, y * px), C.cream, px * 0.35f, 6) }
                            if (popped.isNotEmpty()) buzz.tick()
                            falling = shot.dropped.mapNotNull { (r, c) -> spot(r, c) }
                            val n = popped.size + falling.size
                            if (n >= 6) { val (x, y, _) = (popped + falling).first(); fx.say(Offset(x * px, y * px + px), if (n >= 10) L("Блестяще!", "Brilliant!") else L("Ловко!", "Neat!"), big = n >= 10); buzz.thud() }
                            tick++
                            launch { reload.snapTo(0f); reload.animateTo(1f, androidx.compose.animation.core.spring(0.6f, 300f)) }
                            fall.snapTo(0f)
                            if (falling.isNotEmpty()) fall.animateTo(1f, tween(650, easing = androidx.compose.animation.core.EaseIn))
                            falling = emptyList()
                            busy = false
                            if (game.won()) { fx.confetti(px * GalleryRules.COLS, px * 0.5f, 50); kotlinx.coroutines.delay(600); ending.end(true, game.stars()) } else if (game.lost()) ending.end(false, 0)
                        }
                    },
                )
            }) {
                tick
                val clock = app.nightfair.ui.LocalClock.current
                val velvet = app.nightfair.ui.image(app.nightfair.ui.Art.VELVET)
                val walnut = app.nightfair.ui.image(app.nightfair.ui.Art.WALNUT)
                val planks = app.nightfair.ui.image(app.nightfair.ui.Art.PLANKS)
                val rope = app.nightfair.ui.image(app.nightfair.ui.Art.ROPE)
                Canvas(Modifier.size(d * GalleryRules.COLS, d * height)) {
                    val tm = clock.value
                    val death = (0.5f + GalleryRules.MAX_ROWS * GalleryGame.ROW_H) * px
                    // the booth: velvet back wall in a walnut frame, a plank counter below the rope
                    val wall = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)
                    woodFrame(wall, px * 0.3f, walnut, px * 0.1f)
                    picture(velvet, androidx.compose.ui.geometry.Rect(0f, 0f, size.width, death))
                    innerShade(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, death), px * 1.2f)
                    drawRect(app.nightfair.ui.textureBrush(planks, px * 2.4f), Offset(0f, death), Size(size.width, size.height - death))
                    drawRect(Color(0x66000000), Offset(0f, death), Size(size.width, size.height - death))
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent), death, death + px * 0.6f), Offset(0f, death), Size(size.width, px * 0.6f))
                    // the rope with pennants that the lanterns must not reach
                    picture(rope, androidx.compose.ui.geometry.Rect(-px * 0.2f, death - px * 0.25f, size.width + px * 0.2f, death + px * 0.55f))
                    for (r in game.rows.indices) for (c in 0 until game.cols(r)) {
                        val b = game.at(r, c) ?: continue
                        val (x, y) = game.centre(r, c)
                        // hanging lanterns sway on their strings
                        val sway = if (b.kind == BKind.STONE) 0f else kotlin.math.sin(tm * 1.4f + r * 0.7f + c * 1.1f) * px * 0.025f
                        lantern(b, Offset(x * px + sway, y * px + kotlin.math.cos(tm * 1.1f + c) * px * 0.012f), px, paints, stone, ice)
                    }
                    // aim line: the whole flight up to where it sticks
                    aim?.let { a ->
                        val (path, _) = game.trace(a, origin.second)
                        var run = 0f
                        for ((p, q) in path.zipWithNext()) {
                            drawLine(C.glow.copy(alpha = 0.7f), Offset(p.first * px, p.second * px), Offset(q.first * px, q.second * px), 2.5f.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 16f), run - tm * 60f))
                            run += hypot(q.first - p.first, q.second - p.second) * px
                        }
                        // a soft ring where it will stick
                        path.lastOrNull()?.let { e -> drawCircle(C.glow.copy(alpha = 0.35f + 0.2f * kotlin.math.sin(tm * 8f)), px * 0.48f, Offset(e.first * px, e.second * px), style = Stroke(2.dp.toPx())) }
                    }
                    flying?.let { (path, b) ->
                        // a fading trail of light behind the flying lantern
                        for (k in 8 downTo 1) at(path, (fly.value - k * 0.018f).coerceAtLeast(0f))?.let { (x, y) ->
                            drawCircle(C.glow.copy(alpha = 0.32f * (1 - k / 9f)), px * 0.4f * (1 - k / 12f), Offset(x * px, y * px))
                        }
                        at(path, fly.value)?.let { (x, y) -> lantern(b, Offset(x * px, y * px), px, paints, stone, ice) }
                    }
                    for ((k, fl) in falling.withIndex()) {
                        val (x, y, b) = fl
                        val f = fall.value
                        // cut loose: they tumble and drop out of sight
                        val side = ((k * 37) % 7 - 3) * px * 0.12f * f
                        rotate((if (k % 2 == 0) 1 else -1) * f * 160f, Offset(x * px + side, y * px + f * f * px * 9)) {
                            lantern(b, Offset(x * px + side, y * px + f * f * px * 9), px * (1 - f * 0.25f), paints, stone, ice, alpha = (1.3f - f).coerceIn(0f, 1f))
                        }
                    }
                    // the launcher, the loaded lantern and the spare
                    val lo = Offset(origin.first * px, origin.second * px)
                    drawCircle(C.glow.copy(alpha = 0.12f + 0.08f * kotlin.math.sin(tm * 3f)), px * 0.8f, lo)
                    drawCircle(Color(0x66F4EAD6), px * 0.62f, lo, style = Stroke(2.dp.toPx()))
                    val sp = lo + Offset(-px * 2.1f, px * 0.3f)
                    val rl = reload.value
                    // the spare rolls into the launcher, and a new spare grows in its place
                    if (flying == null) lantern(game.loaded, sp + (lo - sp) * rl, px * (0.7f + 0.3f * rl), paints, stone, ice)
                    val ss = rl.coerceIn(0f, 1f)
                    if (ss > 0.05f) lantern(game.spare, sp, px * 0.7f * ss, paints, stone, ice)
                }
                // tap the spare to swap it
                Box(Modifier.offset(d * (origin.first - 2.6f), d * (origin.second - 0.3f)).size(d * 1.1f).app(!busy) {
                    game.swapSpare(); tick++; buzz.tick()
                    scope.launch { reload.snapTo(0.2f); reload.animateTo(1f, androidx.compose.animation.core.spring(0.55f, 380f)) }
                })
                app.nightfair.ui.FxLayer(fx, Modifier.size(d * GalleryRules.COLS, d * height))
            }
        }
    }
}

@Composable
private fun Modifier.app(enabled: Boolean, f: () -> Unit) = this.then(Modifier.pointerInput(enabled) { detectTapGestures { if (enabled) f() } })

private fun at(path: List<Pair<Float, Float>>, t: Float): Pair<Float, Float>? {
    if (path.size < 2) return path.firstOrNull()
    val segs = path.zipWithNext()
    val lens = segs.map { (p, q) -> hypot(q.first - p.first, q.second - p.second) }
    var left = lens.sum() * t
    for ((k, s) in segs.withIndex()) {
        if (left <= lens[k] || k == segs.size - 1) { val f = if (lens[k] == 0f) 1f else (left / lens[k]).coerceIn(0f, 1f); return s.first.first + (s.second.first - s.first.first) * f to s.first.second + (s.second.second - s.first.second) * f }
        left -= lens[k]
    }
    return path.last()
}

private fun DrawScope.lantern(b: Ball, c: Offset, d: Float, paints: List<Painter>, stone: Painter, ice: Painter, alpha: Float = 1f) {
    val s = d * 0.96f
    val tl = c - Offset(s / 2, s / 2)
    fun paint(p: Painter) = translate(tl.x, tl.y) { with(p) { draw(Size(s, s), alpha = alpha) } }
    when (b.kind) {
        BKind.STONE -> paint(stone)
        BKind.ICE -> { paint(ice); if (b.hp <= 1) { drawLine(Color(0xCC2B3550), c + Offset(-s * 0.2f, -s * 0.25f), c + Offset(s * 0.05f, s * 0.05f), 2f); drawLine(Color(0xCC2B3550), c + Offset(s * 0.05f, s * 0.05f), c + Offset(s * 0.25f, -s * 0.1f), 2f) } }
        BKind.BOMB -> { drawCircle(Color(0xFF8E2F24).copy(alpha = alpha), s * 0.42f, c); drawCircle(Color(0xFFFFD98E).copy(alpha = alpha), s * 0.44f, c, style = Stroke(s * 0.08f)); drawLine(Color(0xFF3A2A1E), c + Offset(0f, -s * 0.42f), c + Offset(s * 0.12f, -s * 0.58f), s * 0.06f); drawCircle(Color(0xFFFFD98E), s * 0.07f, c + Offset(s * 0.14f, -s * 0.6f)) }
        BKind.RAINBOW -> {
            val cols = listOf(Color(0xFFB0473A), Color(0xFFD4A256), Color(0xFF7A9A6A), Color(0xFF5E7FA0), Color(0xFF7A4E78), Color(0xFFE9DCC0))
            cols.forEachIndexed { k, col -> drawArc(col.copy(alpha = alpha), k * 60f, 60f, true, tl, Size(s, s)) }
        }
        else -> {
            paint(paints[b.color.coerceIn(0, 5)])
            if (b.kind == BKind.CHAMELEON) drawCircle(Color(0xCCF4EAD6), s * 0.47f, c, style = Stroke(s * 0.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.1f, s * 0.08f))))
            if (b.star) star(c, s * 0.26f, C.gold.copy(alpha = alpha), Color(0x99000000))
        }
    }
}
