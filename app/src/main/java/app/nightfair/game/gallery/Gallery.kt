package app.nightfair.game.gallery

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The shooting gallery: a bubble shooter with paper lanterns.
 *
 * The board is a hex grid hung from the ceiling; a shot flies, bounces off the side walls and sticks.
 * Three or more of one colour burn out; whatever no longer hangs from the ceiling falls.
 * The task is to bring down the lanterns with a prize star. The aim line shows the whole first bounce, so
 * shots are skill, not luck; the next lantern is always one of the colours still on the board.
 */
object GalleryRules {
    val schedule = Schedule(listOf(
        Mechanic("stars", 1, "Призы", "Prizes", "Собейте фонарики со звёздочкой. Три одного цвета гаснут, а всё, что больше не висит, падает.", "Bring down the lanterns with a star. Three of a colour burn out; whatever no longer hangs falls."),
        Mechanic("bounce", 4, "Рикошет", "Bank shots", "Стреляйте в стенку: фонарик отскочит. Линия прицела показывает отскок.", "Shoot at a wall and the lantern bounces. The aim line shows the bounce."),
        Mechanic("swap", 8, "Запасной", "The spare", "Нажмите на запасной фонарик, чтобы поменять его с текущим.", "Tap the spare lantern to swap it with the loaded one."),
        Mechanic("stone", 16, "Камни", "Stones", "Камень не гаснет. Его можно только уронить, срезав то, на чём он висит.", "A stone never burns. It only falls when what holds it is gone."),
        Mechanic("ice", 28, "Ледяные фонари", "Ice lanterns", "Ледяной фонарь трескается, когда рядом гаснут фонарики. Со второго раза он рассыпается.", "An ice lantern cracks when lanterns burn next to it; the second time it shatters."),
        Mechanic("bomb", 42, "Хлопушка", "Cracker", "Погасите разом шесть или больше, и следующим выстрелом будет хлопушка.", "Burn six or more at once and the next shot is a cracker."),
        Mechanic("wind", 58, "Ветер", "Wind", "Ветер опускает потолок: через несколько выстрелов сверху появляется новый ряд.", "The wind lowers the ceiling: every few shots a new row comes in from the top."),
        Mechanic("rainbow", 78, "Радужный", "Rainbow", "Уроните сразу пять или больше, и получите радужный фонарик: он становится того цвета, в который попал.", "Drop five or more at once to get a rainbow lantern: it takes the colour of what it hits."),
        Mechanic("chameleon", 100, "Хамелеоны", "Chameleons", "Фонарик-хамелеон меняет цвет после каждого выстрела.", "A chameleon lantern changes colour after every shot."),
        Mechanic("clear", 130, "Чистый тир", "Clean sweep", "Иногда нужно погасить все фонарики до одного.", "Sometimes every last lantern has to go."),
        Mechanic("gale", 170, "Шквал", "Gale", "Ветер дует чаще: потолок опускается быстрее.", "The wind blows more often: the ceiling comes down faster."),
        Mechanic("mix", 220, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))

    const val COLS = 9
    const val MAX_ROWS = 13
}

enum class BKind { LANTERN, STONE, ICE, CHAMELEON, BOMB, RAINBOW }

data class Ball(val id: Int, val color: Int, val kind: BKind = BKind.LANTERN, val star: Boolean = false, val hp: Int = 0)

data class GalleryLevel(
    val number: Int,
    val colors: Int,
    val rows: List<List<Ball?>>,
    val shots: Int,
    val clearAll: Boolean,
    val windEvery: Int,
    val seed: Long,
    val intro: Mechanic?,
) {
    companion object {
        fun of(number: Int): GalleryLevel {
            val s = GalleryRules.schedule
            val d = Curve.of(number, s)
            val r = Curve.rng("gallery", number)
            val colors = when { number < 8 -> 3; d < 0.35 -> 4; d < 0.7 -> 5; else -> 5 + (if (r.nextDouble() < 0.4) 1 else 0) }
            val nRows = Curve.lerpI(4, 10, d) + r.nextInt(2)
            var id = 1
            // colour clusters: each cell copies a neighbour above or left most of the time
            val grid = Array(nRows) { row -> IntArray(GalleryRules.COLS) { -1 } }
            for (row in 0 until nRows) for (c in 0 until cols(row)) {
                val near = buildList {
                    if (c > 0) add(grid[row][c - 1])
                    if (row > 0) { add(grid[row - 1][c]); if (c + 1 < cols(row - 1)) add(grid[row - 1][c + 1]) }
                }.filter { it >= 0 }
                grid[row][c] = if (near.isNotEmpty() && r.nextDouble() < Curve.lerp(0.62, 0.42, d)) near[r.nextInt(near.size)] else r.nextInt(colors)
            }
            val clearAll = s.uses("clear", number, r, 0.25)
            val stoneOn = s.uses("stone", number, r, 0.5)
            val iceOn = s.uses("ice", number, r, 0.45)
            val chamOn = s.uses("chameleon", number, r, 0.35)
            val rows = (0 until nRows).map { row ->
                (0 until GalleryRules.COLS).map { c ->
                    if (c >= cols(row)) null else {
                        val roll = r.nextDouble()
                        when {
                            stoneOn && row > 0 && roll < Curve.lerp(0.04, 0.10, d) -> Ball(id++, -1, BKind.STONE)
                            iceOn && roll in 0.12..(0.12 + Curve.lerp(0.04, 0.09, d)) -> Ball(id++, -1, BKind.ICE, hp = 2)
                            chamOn && roll in 0.3..0.34 -> Ball(id++, grid[row][c], BKind.CHAMELEON)
                            else -> Ball(id++, grid[row][c])
                        }
                    }
                }
            }.toMutableList()
            // prize stars in the top rows (the hardest to reach)
            val starRows = (0 until minOf(3, nRows))
            val nStars = if (clearAll) 0 else Curve.lerpI(2, 6, d)
            val spots = starRows.flatMap { row -> (0 until cols(row)).map { row to it } }.filter { (row, c) -> rows[row][c]?.kind == BKind.LANTERN }.shuffled(r).take(nStars)
            val rowsM = rows.map { it.toMutableList() }
            for ((row, c) in spots) rowsM[row][c] = rowsM[row][c]!!.copy(star = true)
            val balls = rowsM.sumOf { row -> row.count { it != null } }
            val per = Curve.lerp(2.4, 4.2, d) + (if (clearAll) -0.4 else 0.0)
            val shots = (balls / per + 4).toInt().coerceIn(10, 40)
            val wind = when { s.uses("gale", number, r, 0.4) -> 4; s.uses("wind", number, r, 0.4) -> 7; else -> 0 }
            return GalleryLevel(number, colors, rowsM, shots, clearAll, wind, number * 53L + 7, s.introAt(number))
        }

        /** Even rows hold nine lanterns, odd rows eight (they sit half a lantern to the right). */
        fun cols(row: Int) = if (row % 2 == 0) GalleryRules.COLS else GalleryRules.COLS - 1
    }
}

/** A finished shot: the flight path (in lantern diameters) and what happened. */
data class Shot(val path: List<Pair<Float, Float>>, val at: Pair<Int, Int>?, val popped: List<Pair<Int, Int>>, val dropped: List<Pair<Int, Int>>, val cracked: List<Pair<Int, Int>>)

class GalleryGame(val level: GalleryLevel) {
    /** rows[r][c]; row 0 hangs from the ceiling. [shift] is 1 when the ceiling has come down an odd number of rows. */
    var rows: MutableList<MutableList<Ball?>> = level.rows.map { it.toMutableList() }.toMutableList()
    var shift = 0
    var shotsLeft = level.shots
    var shotNo = 0
    var nextId = 10_000
    var loaded: Ball
    var spare: Ball
    var starsLeft = rows.sumOf { r -> r.count { it?.star == true } }
    var bonus: BKind? = null
    var lastBig = 0
    var windIn = level.windEvery

    init {
        loaded = draw(); spare = draw()
    }

    fun cols(row: Int) = if ((row + shift) % 2 == 0) GalleryRules.COLS else GalleryRules.COLS - 1

    /** The centre of a cell, in lantern diameters, with the ceiling at y = 0. */
    fun centre(row: Int, c: Int): Pair<Float, Float> {
        val x = c + if ((row + shift) % 2 == 0) 0.5f else 1f
        val y = 0.5f + row * ROW_H
        return x to y
    }

    private fun hash(a: Long): Long {
        var z = a + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    private fun present(): List<Int> = rows.flatten().filterNotNull().filter { it.kind == BKind.LANTERN || it.kind == BKind.CHAMELEON }.map { it.color }.distinct().sorted()

    private fun draw(): Ball {
        val cs = present().ifEmpty { (0 until level.colors).toList() }
        val c = cs[((hash(level.seed * 7_919 + shotNo * 31L + nextId) ushr 1) % cs.size).toInt()]
        return Ball(nextId++, c)
    }

    fun swapSpare() { val t = loaded; loaded = spare; spare = t }

    fun at(row: Int, c: Int): Ball? = rows.getOrNull(row)?.getOrNull(c)

    fun neighbours(row: Int, c: Int): List<Pair<Int, Int>> {
        val even = (row + shift) % 2 == 0
        val l = if (even) listOf(row - 1 to c - 1, row - 1 to c, row + 1 to c - 1, row + 1 to c) else listOf(row - 1 to c, row - 1 to c + 1, row + 1 to c, row + 1 to c + 1)
        return (l + listOf(row to c - 1, row to c + 1)).filter { (r, k) -> r >= 0 && k >= 0 && k < cols(r) }
    }

    private fun ensureRow(row: Int) { while (rows.size <= row) rows += MutableList(GalleryRules.COLS) { null } }

    /**
     * Flies a lantern at [angle] (radians, 0 = right, -π/2 = straight up) from the launcher at the bottom middle,
     * [height] lantern diameters below the ceiling. Returns the path and the cell it sticks to, without changing the board.
     */
    fun trace(angle: Double, height: Float): Pair<List<Pair<Float, Float>>, Pair<Int, Int>?> {
        val width = GalleryRules.COLS.toFloat()
        var x = width / 2; var y = height
        var dx = cos(angle).toFloat(); var dy = sin(angle).toFloat()
        if (dy > -0.08f) dy = -0.08f
        val n = hypot(dx, dy); dx /= n; dy /= n
        val path = mutableListOf(x to y)
        val step = 0.12f
        var guard = 0
        while (guard++ < 4000) {
            x += dx * step; y += dy * step
            if (x < 0.5f) { x = 1f - x; dx = -dx; path += x to y }
            if (x > width - 0.5f) { x = 2 * (width - 0.5f) - x; dx = -dx; path += x to y }
            if (y <= 0.5f) { path += x to 0.5f; return land(path, snap(x, 0.5f)) }
            // touching a lantern?
            val row0 = ((y - 0.5f) / ROW_H).toInt()
            for (r in maxOf(0, row0 - 1)..row0 + 1) for (c in 0 until cols(r)) {
                if (at(r, c) == null) continue
                val (cx, cy) = centre(r, c)
                // lanterns are about one cell across: they stop the moment they touch
                if (hypot(cx - x, cy - y) < 0.94f) { path += x to y; return land(path, snap(x, y)) }
            }
        }
        return path to null
    }

    /** The flight ends in the middle of the cell it sticks to, so the lantern settles into place. */
    private fun land(path: MutableList<Pair<Float, Float>>, at: Pair<Int, Int>?): Pair<List<Pair<Float, Float>>, Pair<Int, Int>?> {
        if (at != null) path += centre(at.first, at.second)
        return path to at
    }

    /** The free cell nearest to where the flying lantern stopped. */
    private fun snap(x: Float, y: Float): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var bd = Float.MAX_VALUE
        val row0 = ((y - 0.5f) / ROW_H).toInt()
        for (r in maxOf(0, row0 - 1)..row0 + 1) for (c in 0 until cols(r)) {
            if (at(r, c) != null) continue
            val supported = r == 0 || neighbours(r, c).any { (a, b) -> at(a, b) != null }
            if (!supported) continue
            val (cx, cy) = centre(r, c)
            val dd = hypot(cx - x, cy - y)
            if (dd < bd) { bd = dd; best = r to c }
        }
        return best
    }

    /** Fires the loaded lantern. */
    fun fire(angle: Double, height: Float): Shot? {
        if (shotsLeft <= 0) return null
        val (path, at) = trace(angle, height)
        if (at == null) return null
        shotsLeft--; shotNo++
        val (r, c) = at
        ensureRow(r)
        var ball = loaded
        val popped = mutableListOf<Pair<Int, Int>>()
        val cracked = mutableListOf<Pair<Int, Int>>()
        when (ball.kind) {
            BKind.BOMB -> {
                rows[r][c] = ball
                val area = (neighbours(r, c) + neighbours(r, c).flatMap { (a, b) -> neighbours(a, b) } + (r to c)).distinct()
                for ((a, b) in area) if (at(a, b) != null) { popped += a to b }
            }
            else -> {
                if (ball.kind == BKind.RAINBOW) {
                    val near = neighbours(r, c).mapNotNull { (a, b) -> at(a, b) }.firstOrNull { it.kind == BKind.LANTERN || it.kind == BKind.CHAMELEON }
                    ball = Ball(ball.id, near?.color ?: 0)
                }
                rows[r][c] = ball
                val group = flood(r, c)
                if (group.size >= 3) popped += group
            }
        }
        for ((a, b) in popped) {
            for ((na, nb) in neighbours(a, b)) {
                val n = at(na, nb) ?: continue
                if (n.kind == BKind.ICE && (na to nb) !in popped && (na to nb) !in cracked) cracked += na to nb
            }
        }
        for ((a, b) in popped) { if (at(a, b)?.star == true) starsLeft--; rows[a][b] = null }
        for ((a, b) in cracked) { val ice = rows[a][b]!!; rows[a][b] = if (ice.hp <= 1) null else ice.copy(hp = ice.hp - 1) }
        val dropped = drop()
        // the next shot
        bonus = when {
            popped.size >= 6 && GalleryRules.schedule.has("bomb", level.number) -> BKind.BOMB
            dropped.size >= 5 && GalleryRules.schedule.has("rainbow", level.number) -> BKind.RAINBOW
            else -> null
        }
        lastBig = popped.size + dropped.size
        // chameleons shift colour
        for (row in rows) for (k in row.indices) row[k]?.let { b -> if (b.kind == BKind.CHAMELEON) row[k] = b.copy(color = (b.color + 1) % level.colors) }
        // wind
        if (level.windEvery > 0 && --windIn <= 0) { windIn = level.windEvery; lower() }
        loaded = spare.let { if (it.kind == BKind.LANTERN && it.color !in present() && present().isNotEmpty()) draw() else it }
        spare = draw()
        bonus?.let { loaded = Ball(nextId++, -1, it) }
        while (rows.isNotEmpty() && rows.last().all { it == null }) rows.removeAt(rows.size - 1)
        return Shot(path, at, popped, dropped, cracked)
    }

    private fun flood(r: Int, c: Int): List<Pair<Int, Int>> {
        val color = at(r, c)!!.color
        val seen = mutableSetOf(r to c)
        val q = ArrayDeque(listOf(r to c))
        while (q.isNotEmpty()) {
            val (a, b) = q.removeFirst()
            for (n in neighbours(a, b)) {
                val o = at(n.first, n.second) ?: continue
                if (n in seen) continue
                if ((o.kind == BKind.LANTERN || o.kind == BKind.CHAMELEON) && o.color == color) { seen += n; q += n }
            }
        }
        return seen.toList()
    }

    /** Whatever no longer hangs from the ceiling falls. */
    private fun drop(): List<Pair<Int, Int>> {
        val held = mutableSetOf<Pair<Int, Int>>()
        val q = ArrayDeque<Pair<Int, Int>>()
        if (rows.isNotEmpty()) for (c in 0 until cols(0)) if (at(0, c) != null) { held += 0 to c; q += 0 to c }
        while (q.isNotEmpty()) {
            val (a, b) = q.removeFirst()
            for (n in neighbours(a, b)) if (at(n.first, n.second) != null && held.add(n)) q += n
        }
        val out = mutableListOf<Pair<Int, Int>>()
        for (r in rows.indices) for (c in 0 until cols(r)) if (at(r, c) != null && (r to c) !in held) {
            if (at(r, c)!!.star) starsLeft--
            out += r to c; rows[r][c] = null
        }
        return out
    }

    /** The wind brings in a new top row and everything moves down one. */
    private fun lower() {
        val r = kotlin.random.Random(level.seed + shotNo)
        shift = 1 - shift
        val n = cols(0)
        val colorsLeft = present().ifEmpty { (0 until level.colors).toList() }
        val row = MutableList<Ball?>(GalleryRules.COLS) { k -> if (k < n) Ball(nextId++, colorsLeft[r.nextInt(colorsLeft.size)]) else null }
        rows.add(0, row)
    }

    fun won() = if (level.clearAll) rows.all { r -> r.all { it == null || it.kind == BKind.STONE } } else starsLeft <= 0
    fun deepest() = rows.indexOfLast { r -> r.any { it != null } }
    fun lost() = !won() && (shotsLeft <= 0 || deepest() >= GalleryRules.MAX_ROWS)

    fun stars(): Int {
        val f = shotsLeft.toDouble() / level.shots
        return when { f >= 0.3 -> 3; f >= 0.12 -> 2; else -> 1 }
    }

    /** The pet's help: the next lantern is a cracker. */
    fun giveBomb() { loaded = Ball(nextId++, -1, BKind.BOMB) }

    data class Saved(val rows: List<List<Ball?>>, val shift: Int, val shots: Int, val shotNo: Int, val nextId: Int, val loaded: Ball, val spare: Ball,
                     val starsLeft: Int, val windIn: Int)

    fun save() = Saved(rows.map { it.toList() }, shift, shotsLeft, shotNo, nextId, loaded, spare, starsLeft, windIn)
    fun restore(s: Saved) {
        rows = s.rows.map { it.toMutableList() }.toMutableList(); shift = s.shift; shotsLeft = s.shots; shotNo = s.shotNo; nextId = s.nextId
        loaded = s.loaded; spare = s.spare; starsLeft = s.starsLeft; windIn = s.windIn
    }

    companion object {
        val ROW_H = (sqrt(3.0) / 2).toFloat()
    }
}

@Suppress("unused")
private fun near(a: Float, b: Float) = abs(a - b) < 1e-3
