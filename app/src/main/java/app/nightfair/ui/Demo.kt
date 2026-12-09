package app.nightfair.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import app.nightfair.R
import app.nightfair.data.Tent
import app.nightfair.ui.play.BALLOONS
import app.nightfair.ui.play.SWEETS
import app.nightfair.ui.play.TINTS
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * A little looping show of each game on its tent page: a finger shows the move, the board answers.
 * Everything is a pure function of the clock, drawn with the game's own pictures.
 */

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun ease(x: Float) = x * x * (3 - 2 * x)
private fun bump(x: Float) = if (x <= 0f || x >= 1f) 0f else sin(x * PI.toFloat())

/** How long each show lasts before it starts again (seconds). */
private val PERIOD = mapOf(Tent.CARAMEL to 3.4f, Tent.GALLERY to 3.1f, Tent.BALLOONS to 3.2f, Tent.MIRRORS to 3.5f, Tent.WAGONS to 3.4f,
    Tent.GARLANDS to 3.2f, Tent.FLAGS to 3.4f)

@Composable
fun GameDemo(t: Tent, modifier: Modifier, backdrop: Int? = null) {
    val clock = LocalClock.current
    val period = PERIOD[t] ?: return
    val pics = when (t) {
        Tent.CARAMEL -> SWEETS.map { image(it) } + image(Art.MOULD) + image(Art.MOULD2)
        Tent.GALLERY -> listOf(R.drawable.lantern_0, R.drawable.lantern_1, R.drawable.lantern_2, R.drawable.lantern_3).map { image(it) } + image(Art.VELVET) + image(Art.PLANKS)
        Tent.BALLOONS -> BALLOONS.take(3).map { image(it) } + image(Art.CUBBY)
        Tent.MIRRORS -> listOf(Look.hall(0, 1).floor, R.drawable.mirror_3, R.drawable.mirror_4, R.drawable.mirror_5, R.drawable.mirror_6, R.drawable.pet_10).map { image(it) }
        Tent.GARLANDS -> listOf(image(Art.PLANKS), image(app.nightfair.ui.play.DYNAMO)) + app.nightfair.ui.play.BULBS.map { image(it) }
        Tent.FLAGS -> listOf(image(R.drawable.linen)) + app.nightfair.ui.play.SPOOLS.take(4).map { image(it) }
        else -> listOf(image(Art.PINE), image(Art.PLANKS), image(Art.STRAW))
    }
    val walnut = image(Art.WALNUT)
    val back = backdrop?.let { image(it) }
    Canvas(modifier) {
        val time = clock.value % period
        val r = Rect(0f, 0f, size.width, size.height)
        woodFrame(r, d(9), walnut, d(4))
        drawRect(Color(0xFF141A2E))
        if (back != null) {
            // the tent's own backdrop, cropped to the window and dimmed under the board
            val k = maxOf(size.width / back.width, size.height / back.height)
            val sw = (size.width / k).toInt(); val sh = (size.height / k).toInt()
            drawImage(back, androidx.compose.ui.unit.IntOffset((back.width - sw) / 2, (back.height - sh) / 2), androidx.compose.ui.unit.IntSize(sw, sh),
                dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), alpha = 0.75f)
            drawRect(Color(0x660B0F1C))
        }
        // fade in at the start of each loop and out at its end
        val a = seg(time, 0f, 0.2f) * (1f - seg(time, period - 0.3f, period))
        clipRect {
            when (t) {
                Tent.CARAMEL -> caramel(time, a, pics)
                Tent.GALLERY -> gallery(time, a, pics)
                Tent.BALLOONS -> balloons(time, a, pics)
                Tent.MIRRORS -> mirrors(time, a, pics)
                Tent.GARLANDS -> garlands(time, a, pics)
                Tent.FLAGS -> flags(time, a, pics)
                else -> wagons(time, a, pics)
            }
        }
        innerShade(r, d(14))
    }
}

private fun DrawScope.d(v: Int) = v * density

/** The finger: a soft white dot with a ring. */
private fun DrawScope.finger(at: Offset, alpha: Float) {
    if (alpha <= 0f) return
    drawCircle(Color.White.copy(alpha = 0.28f * alpha), d(15), at)
    drawCircle(Color.White.copy(alpha = 0.8f * alpha), d(15), at, style = Stroke(d(2)))
}

private fun DrawScope.pic(img: ImageBitmap, c: Offset, s: Float, alpha: Float = 1f, tint: Color? = null) =
    picture(img, Rect(c.x - s / 2, c.y - s / 2, c.x + s / 2, c.y + s / 2), alpha, tint)

private fun DrawScope.sparks(c: Offset, f: Float, unit: Float, color: Color, alpha: Float) {
    if (f <= 0f || f >= 1f) return
    for (k in 0 until 7) {
        val ang = k * 0.9f + c.x * 0.01f
        val dist = unit * (0.2f + 0.7f * f)
        drawCircle((if (k % 2 == 0) C.glow else color).copy(alpha = (1 - f) * alpha), unit * 0.07f * (1 - f * 0.5f), c + Offset(cos(ang) * dist, sin(ang) * dist))
    }
}

private fun DrawScope.twinkle(c: Offset, f: Float, unit: Float, alpha: Float) {
    if (f <= 0f || f >= 1f) return
    for (k in 0 until 6) {
        val ang = k * 1.047f + 0.4f
        val dist = unit * (0.3f + 0.6f * f)
        star(c + Offset(cos(ang) * dist, sin(ang) * dist), unit * 0.12f * (1 - f * 0.6f), C.glow.copy(alpha = (1 - f) * alpha), null)
    }
}

// ---- match three: swap two sweets, a row of four pops, the column drops -------------------------------------------

private val CARAMEL_GRID = listOf(
    listOf(3, 2, 0, 4, 2),
    listOf(0, 4, 3, 2, 0),
    listOf(1, 1, 4, 1, 2),
    listOf(2, 3, 1, 0, 4),
)
private val CARAMEL_NEW = listOf(4, 0, 2, 3)

private fun DrawScope.caramel(t: Float, a: Float, pics: List<ImageBitmap>) {
    val cell = minOf(size.width / 5.6f, size.height / 4.5f)
    val ox = (size.width - cell * 5) / 2; val oy = (size.height - cell * 4) / 2
    fun at(c: Float, r: Float) = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
    val mould = pics[6]; val mould2 = pics[7]
    for (r in 0 until 4) for (c in 0 until 5) picture(if ((r + c) % 2 == 0) mould else mould2, Rect(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell), a)
    val sw = ease(seg(t, 0.7f, 1.05f))
    val pop = seg(t, 1.1f, 1.32f)
    val fall = ease(seg(t, 1.4f, 1.85f))
    clipRect(ox, oy, ox + cell * 5, oy + cell * 4) {
        for (r in 0 until 4) for (c in 0 until 5) {
            var v = CARAMEL_GRID[r][c]
            var x = c.toFloat(); var y = r.toFloat()
            var s = 1f
            when {
                c == 2 && r == 2 -> { y = 2f + sw; if (t >= 1.05f) { v = 1 } }
                c == 2 && r == 3 -> { y = 3f - sw; if (t >= 1.05f) { v = 4 } }
            }
            if (t >= 1.05f && (c == 2 && (r == 2 || r == 3))) { y = r.toFloat() }
            val popped = r == 2 && c < 4 && t >= 1.05f
            if (popped) { if (t >= 1.32f) continue; s = 1f + 0.25f * pop - 1.25f * pop * pop }
            if (r < 2 && c < 4) y += fall
            pic(pics[v], at(x, y), cell * 0.84f * s.coerceAtLeast(0f), a)
        }
        for (c in 0 until 4) if (t >= 1.4f) pic(pics[CARAMEL_NEW[c]], at(c.toFloat(), -1f + fall), cell * 0.84f, a)
    }
    for (c in 0 until 4) sparks(at(c.toFloat(), 2f), seg(t, 1.12f, 1.6f), cell, TINTS[1], a)
    if (t in 1.12f..1.7f) drawLine(C.glow.copy(alpha = 0.5f * (1 - seg(t, 1.12f, 1.7f)) * a), at(-0.4f, 2f), at(3.4f, 2f), cell * 0.4f * (1 - seg(t, 1.12f, 1.7f)), StrokeCap.Round, blendMode = BlendMode.Screen)
    // the finger: lands on the sweet below and pushes it up
    val fa = seg(t, 0.35f, 0.6f) * (1 - seg(t, 1.05f, 1.25f)) * a
    finger(at(2f, 3f - sw), fa)
}

// ---- the gallery: aim off the wall, three reds burst, the one hanging under them falls --------------------------

private val GALLERY_ROWS = listOf(listOf(1, 1, 2, 3, 3, 2, 1), listOf(2, 3, 0, 0, 1, 2), listOf(3, 1, -1, 2, -1, -1, -1))

private fun DrawScope.gallery(t: Float, a: Float, pics: List<ImageBitmap>) {
    val d = minOf(size.width / 7.4f, size.height / 4.6f)
    val ox = (size.width - d * 7) / 2; val oy = d * 0.15f
    picture(pics[4], Rect(0f, 0f, size.width, size.height - d * 1.2f), a * 0.9f)
    picture(pics[5], Rect(0f, size.height - d * 1.2f, size.width, size.height), a * 0.6f)
    fun at(r: Int, c: Int) = Offset(ox + d * (c + 0.5f + (r % 2) * 0.5f), oy + d * (0.5f + r * 0.87f))
    val sway = { r: Int, c: Int -> Offset(sin(t * 1.6f + r + c * 1.3f) * d * 0.03f, 0f) }
    val pop = seg(t, 1.15f, 1.35f)
    val drop = seg(t, 1.2f, 1.95f)
    for ((r, row) in GALLERY_ROWS.withIndex()) for ((c, v) in row.withIndex()) {
        if (v < 0) continue
        val reds = r == 1 && (c == 2 || c == 3)
        if (reds && t >= 1.35f) continue
        if (r == 2 && c == 3 && t >= 1.2f) {
            // cut loose: it tumbles down
            val p = at(r, c) + Offset(d * 0.3f * drop, drop * drop * size.height)
            rotate(drop * 200f, p) { pic(pics[v], p, d * 0.96f, a * (1 - drop)) }
            continue
        }
        val s = if (reds && t >= 1.15f) 1f + 0.3f * pop else 1f
        pic(pics[v], at(r, c) + sway(r, c), d * 0.96f * s, a * (if (reds && t >= 1.15f) 1 - pop else 1f))
    }
    val launcher = Offset(size.width / 2, size.height - d * 0.7f)
    val target = at(2, 2)
    val wallX = ox + d * 0.5f
    val mirrored = Offset(2 * wallX - target.x, target.y)
    val k = (launcher.x - wallX) / (launcher.x - mirrored.x)
    val wall = Offset(wallX, launcher.y + k * (mirrored.y - launcher.y))
    // the aim line, then the flight
    val aim = seg(t, 0.25f, 0.45f) * (1 - seg(t, 0.65f, 0.75f)) * a
    if (aim > 0f) {
        val fx = PathEffect.dashPathEffect(floatArrayOf(d * 0.05f, d * 0.25f), -t * d * 2)
        drawLine(C.glow.copy(alpha = 0.8f * aim), launcher, wall, d * 0.07f, StrokeCap.Round, pathEffect = fx)
        drawLine(C.glow.copy(alpha = 0.8f * aim), wall, target, d * 0.07f, StrokeCap.Round, pathEffect = fx)
    }
    val fly = seg(t, 0.7f, 1.15f)
    val l1 = (wall - launcher).getDistance(); val l2 = (target - wall).getDistance()
    val dist = fly * (l1 + l2)
    val shot = if (dist < l1) launcher + (wall - launcher) * (dist / l1) else wall + (target - wall) * ((dist - l1) / l2)
    when {
        t < 0.7f -> pic(pics[0], launcher, d * 0.96f, a)
        t < 1.15f -> { pic(pics[0], shot, d * 0.96f, a); drawCircle(C.glow.copy(alpha = 0.3f * a), d * 0.4f, shot - (shot - launcher) * 0.04f) }
        t < 1.35f -> pic(pics[0], target, d * 0.96f * (1 + 0.3f * pop), a * (1 - pop))
    }
    if (t >= 1.3f) pic(pics[2], launcher, d * 0.96f * ease(seg(t, 1.3f, 1.55f)), a)
    drawCircle(Color(0x66F4EAD6), d * 0.62f, launcher, style = Stroke(d * 0.04f))
    for (p in listOf(at(1, 2), at(1, 3), target)) sparks(p, seg(t, 1.15f, 1.6f), d, TINTS[0], a)
    // the finger drags out the aim below the launcher
    val fa = seg(t, 0.1f, 0.25f) * (1 - seg(t, 0.62f, 0.75f)) * a
    finger(launcher + Offset(d * 0.9f, d * 0.2f) + (wall - launcher) * (0.12f * seg(t, 0.25f, 0.45f)), fa)
}

// ---- balloons: swipe right, two merge; swipe down, two bigger ones merge -----------------------------------------

private fun DrawScope.balloons(t: Float, a: Float, pics: List<ImageBitmap>) {
    val cell = minOf(size.width, size.height) / 3.3f
    val ox = (size.width - cell * 3) / 2; val oy = (size.height - cell * 3) / 2
    fun at(c: Float, r: Float) = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
    for (r in 0 until 3) for (c in 0 until 3) picture(pics[3], Rect(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell), a)
    val s1 = ease(seg(t, 0.65f, 0.95f))
    val s2 = ease(seg(t, 1.65f, 1.95f))
    fun balloon(tier: Int, p: Offset, s: Float, seed: Int) {
        val bob = Offset(0f, sin(t * 2f + seed) * cell * 0.025f)
        val sz = cell * 0.9f * s
        rotate(sin(t * 1.3f + seed * 2f) * 4f, p + Offset(0f, sz * 0.45f)) { pic(pics[tier - 1], p + bob, sz, a) }
    }
    // the first swipe: the left one slides over and merges; the lower one slides along
    if (t < 0.95f) { balloon(1, at(2f * s1, 1f), 1f, 1); balloon(1, at(2f, 1f), 1f, 2) }
    else if (t < 1.95f) balloon(2, at(2f, 1f + s2), 1f + 0.3f * bump(seg(t, 0.95f, 1.3f)), 3)
    if (t < 1.95f) balloon(2, at(1f + s1, 2f), 1f, 4)
    else balloon(3, at(2f, 2f), 1f + 0.3f * bump(seg(t, 1.95f, 2.3f)), 5)
    // a new small one arrives, then rides the second swipe down
    if (t >= 1.0f) balloon(1, at(0f, 2f * s2), ease(seg(t, 1.0f, 1.3f)).coerceAtLeast(0.01f), 6)
    if (t in 0.95f..1.5f) drawCircle(C.glow.copy(alpha = (1 - seg(t, 0.95f, 1.5f)) * 0.8f * a), cell * (0.3f + 0.4f * seg(t, 0.95f, 1.5f)), at(2f, 1f), style = Stroke(cell * 0.05f))
    twinkle(at(2f, 2f), seg(t, 1.95f, 2.6f), cell, a)
    // the finger: a swipe right, then a swipe down
    finger(at(-0.2f + 2.4f * ease(seg(t, 0.5f, 0.95f)), 0.5f), seg(t, 0.35f, 0.5f) * (1 - seg(t, 0.95f, 1.1f)) * a)
    finger(at(1.5f, 0.1f + 1.8f * ease(seg(t, 1.5f, 1.95f))), seg(t, 1.35f, 1.5f) * (1 - seg(t, 1.95f, 2.1f)) * a)
}

// ---- hall of mirrors: the mouse pushes a mirror into the light, the beam turns and lights the crystal ------------

private fun DrawScope.mirrors(t: Float, a: Float, pics: List<ImageBitmap>) {
    val cell = minOf(size.width / 5.4f, size.height / 4.3f)
    val ox = (size.width - cell * 5) / 2; val oy = (size.height - cell * 4) / 2
    fun at(c: Float, r: Float) = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
    for (r in 0 until 4) for (c in 0 until 5) picture(pics[0], Rect(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell), a * 0.6f)
    val push = ease(seg(t, 0.9f, 1.3f))
    val lit = t >= 1.3f
    // the beam: straight down until the mirror is in place, then turned to the crystal
    val lamp = at(1f, 0f)
    val wob = 1f + 0.15f * sin(t * 9f)
    fun beam(p: Offset, q: Offset) {
        drawLine(Color(0x66CFE3FF).copy(alpha = 0.4f * a), p, q, cell * 0.28f * wob, StrokeCap.Round, blendMode = BlendMode.Screen)
        drawLine(Color(0xFFEAF3FF).copy(alpha = a), p, q, cell * 0.08f, StrokeCap.Round)
    }
    if (!lit) beam(lamp, Offset(lamp.x, oy + cell * 4)) else { beam(lamp, at(1f, 2f)); beam(at(1f, 2f), at(0f, 2f)) }
    drawCircle(Color(0x44FFE7B0).copy(alpha = 0.4f * a), cell * 0.7f, lamp, blendMode = BlendMode.Screen)
    pic(pics[2], lamp, cell, a)
    if (lit) drawCircle(Color(0x66CFE3FF).copy(alpha = 0.5f * a), cell * (0.6f + 0.1f * sin(t * 5f)), at(0f, 2f), blendMode = BlendMode.Screen)
    pic(if (lit) pics[4] else pics[3], at(0f, 2f), cell, a)
    pic(pics[1], at(2f - push, 2f), cell, a)
    // the mouse hops as it pushes, facing left
    val hop = bump(push) * cell * 0.15f
    val m = at(3f - push, 2f) - Offset(0f, hop)
    scale(-1f, 1f, m) { pic(pics[5], m, cell * 0.9f, a) }
    twinkle(at(0f, 2f), seg(t, 1.3f, 1.95f), cell, a)
    finger(at(3.3f - 1.0f * ease(seg(t, 0.65f, 1.0f)), 2.45f), seg(t, 0.45f, 0.65f) * (1 - seg(t, 1.0f, 1.2f)) * a)
}

// ---- wagons: one crate drops in, another turns first, the wagon is full --------------------------------------------

private val CRATE_B = listOf(0 to 0, 1 to 0, 1 to 1)                 // lands at (2, 0)
private val CRATE_C = listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1, 3 to 1) // lands at (0, 1)

private fun DrawScope.crate(cells: List<Pair<Int, Int>>, o: Offset, s: Float, wood: Color, pine: ImageBitmap, a: Float) {
    val set = cells.toSet()
    for ((x, y) in cells) picture(pine, Rect(o.x + x * s, o.y + y * s, o.x + (x + 1) * s + 0.5f, o.y + (y + 1) * s + 0.5f), a, lerp(Color.White, wood, 0.6f))
    val line = Color(0xFF3A2A1E).copy(alpha = a); val w = maxOf(2f, s * 0.07f)
    for ((x, y) in cells) {
        val p = Offset(o.x + x * s, o.y + y * s)
        if ((x to y - 1) !in set) drawLine(line, p, p + Offset(s, 0f), w)
        if ((x to y + 1) !in set) drawLine(line, p + Offset(0f, s), p + Offset(s, s), w)
        if ((x - 1 to y) !in set) drawLine(line, p, p + Offset(0f, s), w)
        if ((x + 1 to y) !in set) drawLine(line, p + Offset(s, 0f), p + Offset(s, s), w)
    }
}

private fun DrawScope.wagons(t: Float, a: Float, pics: List<ImageBitmap>) {
    val pine = pics[0]; val planks = pics[1]
    picture(pics[2], Rect(0f, 0f, size.width, size.height), a * 0.45f)
    val cell = minOf(size.height * 0.7f / 3, size.width * 0.5f / 4)
    val gx = size.width * 0.1f; val gy = (size.height - cell * 3) / 2 - cell * 0.15f
    // the floor
    drawRect(Color(0xFF2A1E16).copy(alpha = a), Offset(gx - cell * 0.15f, gy - cell * 0.15f), Size(cell * 4.3f, cell * 3.3f))
    for (y in 0 until 3) for (x in 0 until 4) picture(planks, Rect(gx + x * cell, gy + y * cell, gx + (x + 1) * cell, gy + (y + 1) * cell), a)
    for (k in listOf(0.22f, 0.78f)) {
        val c = Offset(gx + cell * 4 * k, gy + cell * 3.25f)
        drawCircle(Color(0xFF3A2A1E).copy(alpha = a), cell * 0.4f, c, style = Stroke(cell * 0.1f))
        for (j in 0 until 6) { val an = j * PI.toFloat() / 3; drawLine(Color(0xFF6B4B33).copy(alpha = a), c, c + Offset(cos(an), sin(an)) * cell * 0.36f, cell * 0.06f) }
    }
    // the first crate is already aboard
    crate(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), Offset(gx, gy), cell, Color(0xFF5E7FA0), pine, a)
    val ts = cell * 0.62f
    val trayX = gx + cell * 4.7f
    // crate B: dragged from the tray into the wagon
    val mb = ease(seg(t, 0.5f, 0.95f))
    val fromB = Offset(trayX, gy); val toB = Offset(gx + 2 * cell, gy)
    val sb = ts + (cell - ts) * mb
    val squashB = bump(seg(t, 0.95f, 1.15f)) * 0.06f
    scale(1f + squashB, 1f - squashB, toB + Offset(cell, cell * 2)) { crate(CRATE_B, fromB + (toB - fromB) * mb, sb, Color(0xFFB0473A), pine, a) }
    // crate C: tapped to turn, then dragged in
    val turn = ease(seg(t, 1.15f, 1.4f))
    val mc = ease(seg(t, 1.5f, 2.0f))
    val fromC = Offset(trayX, gy + cell * 1.55f); val toC = Offset(gx, gy + cell)
    val sc = ts + (cell - ts) * mc
    val oc = fromC + (toC - fromC) * mc
    rotate(-90f * (1 - turn), oc + Offset(sc * 2, sc)) { crate(CRATE_C, oc, sc, Color(0xFF7A9A6A), pine, a) }
    // full: the floor glows
    val full = seg(t, 2.05f, 2.6f)
    if (t >= 2.05f) drawRect(C.glow.copy(alpha = 0.3f * bump(full) * a), Offset(gx, gy), Size(cell * 4, cell * 3), blendMode = BlendMode.Screen)
    twinkle(Offset(gx + cell * 2, gy + cell * 1.5f), full, cell * 1.6f, a)
    // the finger carries each crate
    finger(fromB + Offset(ts, ts * 0.6f) + (toB + Offset(cell, cell * 0.6f) - fromB - Offset(ts, ts * 0.6f)) * mb, seg(t, 0.35f, 0.5f) * (1 - seg(t, 0.95f, 1.05f)) * a)
    finger(oc + Offset(sc * 2, sc), seg(t, 1.05f, 1.15f) * (1 - seg(t, 2.0f, 2.1f)) * a)
}

// ---- garlands: two taps turn a wire into place, the current runs and the bulbs light ------------------------------

private fun DrawScope.garlands(t: Float, a: Float, pics: List<ImageBitmap>) {
    val cell = minOf(size.width / 5.4f, size.height / 3.4f)
    val ox = (size.width - cell * 5) / 2; val oy = (size.height - cell * 3) / 2
    fun at(c: Int, r: Int) = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
    for (r in 0 until 3) for (c in 0 until 5) picture(pics[0], Rect(ox + c * cell, oy + r * cell, ox + (c + 1) * cell, oy + (r + 1) * cell), a, Color(0xFF8E8278))
    val turn1 = ease(seg(t, 0.6f, 0.8f)); val turn2 = ease(seg(t, 1.1f, 1.3f))
    val on1 = t >= 0.8f; val on2 = t >= 1.3f
    val hot = Color(0xFFFFC870)
    fun wire(p: Offset, q: Offset, live: Boolean) {
        drawLine(Color(0xFF2C2622).copy(alpha = a), p, q, cell * 0.15f, StrokeCap.Round)
        if (live) { drawLine(hot.copy(alpha = 0.35f * a), p, q, cell * 0.3f, StrokeCap.Round, blendMode = BlendMode.Screen); drawLine(hot.copy(alpha = a), p, q, cell * 0.06f, StrokeCap.Round) }
    }
    fun half(c: Int, r: Int, dx: Int, dy: Int) = at(c, r) + Offset(dx * cell / 2, dy * cell / 2)
    // dynamo at (0,1) feeds right into (1,1), a straight piece that has to turn from upright to across
    wire(at(0, 1), half(0, 1, 1, 0), true)
    rotate(90f * (1 - turn1), at(1, 1)) { wire(half(1, 1, -1, 0), half(1, 1, 1, 0), on1) }
    // a T at (2,1) feeds up and down to bulbs, and right to a corner that needs a turn
    wire(half(2, 1, -1, 0), at(2, 1), on1); wire(at(2, 1), half(2, 1, 0, -1), on1); wire(at(2, 1), half(2, 1, 0, 1), on1); wire(at(2, 1), half(2, 1, 1, 0), on1)
    wire(half(2, 0, 0, 1), at(2, 0), on1); wire(half(2, 2, 0, -1), at(2, 2), on1)
    rotate(-90f * (1 - turn2), at(3, 1)) { wire(half(3, 1, -1, 0), at(3, 1), on2); wire(at(3, 1), half(3, 1, 0, -1), on2) }
    wire(half(3, 0, 0, 1), at(3, 0), on2)
    pic(pics[1], at(0, 1), cell * 0.85f, a)
    for ((k, b) in listOf(at(2, 0) to 0, at(2, 2) to 1, at(3, 0) to 2).withIndex()) {
        val (p, img) = b
        val lit = if (k < 2) on1 else on2
        if (lit) drawCircle(hot.copy(alpha = 0.4f * a), cell * 0.55f, p, blendMode = BlendMode.Screen)
        rotate(if (k == 1) 180f else 0f, p) { pic(pics[2 + img * 2], p, cell * 0.72f, a, if (lit) null else Color(0xFF6E6A70)) }
    }
    twinkle(at(2, 0), seg(t, 0.8f, 1.3f), cell, a); twinkle(at(3, 0), seg(t, 1.3f, 1.9f), cell, a)
    finger(at(1, 1), seg(t, 0.35f, 0.55f) * (1 - seg(t, 0.8f, 0.9f)) * a)
    finger(at(3, 1), seg(t, 0.9f, 1.05f) * (1 - seg(t, 1.3f, 1.4f)) * a)
}

// ---- flags: a thread pulled from spool to spool, then another, and the cloth is woven ------------------------------

private fun DrawScope.flags(t: Float, a: Float, pics: List<ImageBitmap>) {
    val n = 4
    val cell = minOf(size.width, size.height) / 4.4f
    val ox = (size.width - cell * n) / 2; val oy = (size.height - cell * n) / 2
    fun at(i: Int) = Offset(ox + (i % n + 0.5f) * cell, oy + (i / n + 0.5f) * cell)
    picture(pics[0], Rect(ox, oy, ox + cell * n, oy + cell * n), a)
    val yarn = listOf(Color(0xFFB0403A), Color(0xFFD69A2E), Color(0xFF4F8A86), Color(0xFF86964F))
    val threads = listOf(listOf(0, 1, 2, 3, 7), listOf(4, 5, 6, 10, 9), listOf(8, 12, 13, 14, 15, 11))
    val times = listOf(0.4f to 0.9f, 1.1f to 1.6f, -1f to -1f)
    for ((k, th) in threads.withIndex()) {
        val (t0, t1) = times.getOrElse(k) { -1f to -1f }
        val f = if (t0 < 0) 1f else seg(t, t0, t1)
        val len = 1 + ((th.size - 1) * f)
        val whole = len.toInt().coerceAtMost(th.size)
        if (whole >= 1) {
            for (i in th.take(whole)) drawRect(yarn[k].copy(alpha = 0.4f * a), Offset(ox + (i % n) * cell, oy + (i / n) * cell), Size(cell, cell))
            val pts = th.take(whole).map { at(it) }.toMutableList()
            if (whole < th.size) pts += at(th[whole - 1]) + (at(th[whole]) - at(th[whole - 1])) * (len - whole)
            for ((p, q) in pts.zipWithNext()) drawLine(yarn[k].copy(alpha = a), p, q, cell * 0.3f, StrokeCap.Round)
            if (k < 2 && t in t0..t1 + 0.1f) finger(pts.last(), seg(t, t0 - 0.15f, t0) * (1 - seg(t, t1, t1 + 0.1f)) * a)
        }
    }
    for ((k, th) in threads.withIndex()) for (e in listOf(th.first(), th.last())) {
        val p = at(e); val h = cell * 0.8f
        val img = pics[1 + k]; val w = h * img.width / img.height
        picture(img, Rect(p.x - w / 2, p.y - h / 2, p.x + w / 2, p.y + h / 2), a)
    }
    val done = seg(t, 1.7f, 2.4f)
    if (t >= 1.7f) drawRect(C.glow.copy(alpha = 0.3f * bump(done) * a), Offset(ox, oy), Size(cell * n, cell * n), blendMode = BlendMode.Screen)
    twinkle(Offset(ox + cell * 2, oy + cell * 2), done, cell * 2, a)
}
