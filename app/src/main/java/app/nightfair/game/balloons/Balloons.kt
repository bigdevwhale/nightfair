package app.nightfair.game.balloons

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule

/**
 * The balloon stand: slide and merge, 2048-style, but every level is an order with a move budget
 * ("two big striped balloons"), and new tricks come with the towns. New balloons appear by a fixed sequence,
 * so an undone move plays out the same way again.
 */
object BalloonRules {
    val schedule = Schedule(listOf(
        Mechanic("merge", 1, "Связки", "Bunches", "Смахните поле: одинаковые шары сливаются в шар побольше. Соберите шар из заказа.", "Swipe the board: equal balloons merge into a bigger one. Make the balloon of the order."),
        Mechanic("sand", 10, "Мешки с песком", "Sandbags", "Мешки с песком лежат на месте и мешают шарам.", "Sandbags stay put and get in the way."),
        Mechanic("pair", 22, "Двойной заказ", "Double orders", "Иногда нужно собрать два шара одного вида.", "Sometimes the order is for two of a kind."),
        Mechanic("frost", 36, "Заиндевевшие", "Frosted", "Заиндевевший шар стоит на месте, пока рядом с ним не сольются два шара.", "A frosted balloon stays put until two balloons merge next to it."),
        Mechanic("big", 54, "Большой прилавок", "Big stand", "Прилавок пять на пять: места больше, но и заказы больше.", "A five by five stand: more room, bigger orders."),
        Mechanic("wind", 76, "Порыв ветра", "Gusts", "Каждые несколько ходов ветер сдвигает один ряд вправо.", "Every few moves the wind pushes one row to the right."),
        Mechanic("pin", 100, "Булавки", "Pins", "Шар, остановившийся на булавке, лопается. Иногда это даже кстати.", "A balloon that stops on a pin pops. Sometimes that helps."),
        Mechanic("cloud", 130, "Облака", "Clouds", "В облаке не видно, какой шар внутри. Выведите его наружу.", "Inside a cloud you can't see the balloon. Bring it out."),
        Mechanic("double", 165, "Щедрый продавец", "Generous seller", "Иногда продавец подкидывает сразу шар побольше.", "Now and then the seller hands you a bigger balloon."),
        Mechanic("mix", 210, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))
    /** The highest tier there is a picture for. */
    const val TOP = 12
}

data class Tile(val id: Int, val tier: Int, val frost: Boolean = false)

data class BalloonLevel(
    val number: Int,
    val n: Int,
    val target: Int,
    val count: Int,
    val moves: Int,
    val sand: Set<Int>,
    val pins: Set<Int>,
    val clouds: Set<Int>,
    val frost: Map<Int, Int>,
    val windEvery: Int,
    val bigSpawns: Boolean,
    val seed: Long,
    val intro: Mechanic?,
) {
    companion object {
        fun of(number: Int): BalloonLevel {
            val s = BalloonRules.schedule
            val d = Curve.of(number, s)
            val r = Curve.rng("balloons", number)
            val big = s.uses("big", number, r, 0.4)
            val n = if (big) 5 else 4
            val cells = (0 until n * n).toList()
            var target = Curve.lerpI(4, 7, d) + (if (big) 1 else 0)
            if (number <= 3) target = 3 + number / 2
            val count = if (s.uses("pair", number, r, 0.35)) 2 else 1
            if (count == 2) target--
            val sand = if (s.uses("sand", number, r, 0.45)) cells.shuffled(r).take(Curve.lerpI(1, if (big) 4 else 3, d)).toSet() else emptySet()
            val free = cells - sand
            val pins = if (s.uses("pin", number, r, 0.3)) free.shuffled(r).take(if (big) 2 else 1).toSet() else emptySet()
            val clouds = if (s.uses("cloud", number, r, 0.3)) (free - pins).shuffled(r).take(Curve.lerpI(2, 5, d)).toSet() else emptySet()
            val frost = if (s.uses("frost", number, r, 0.4)) (free - pins).shuffled(r).take(Curve.lerpI(1, 3, d)).associateWith { 1 + r.nextInt(2) } else emptyMap()
            val wind = if (s.uses("wind", number, r, 0.35)) Curve.lerpI(9, 5, d) else 0
            val bigSpawns = s.uses("double", number, r, 0.5)
            // units of the smallest balloon needed, each move brings ~1.1 of them
            val need = (1 shl (target - 1)) * count
            val slack = Curve.lerp(1.9, 1.25, d) + sand.size * 0.05 + pins.size * 0.1
            val moves = ((need / 1.1) * slack + 6).toInt().coerceAtLeast(10)
            return BalloonLevel(number, n, target, count, moves, sand, pins, clouds, frost, wind, bigSpawns, number * 97L + 3, s.introAt(number))
        }
    }
}

enum class Dir(val dx: Int, val dy: Int) { LEFT(-1, 0), RIGHT(1, 0), UP(0, -1), DOWN(0, 1) }

/** One move as the screen draws it: where every balloon slid to, which merged, which popped, which appeared. */
data class Slide(val moves: Map<Int, Int>, val merged: Map<Int, Int>, val popped: List<Int>, val born: Pair<Int, Tile>?, val gust: Int?)

class BalloonGame(val level: BalloonLevel) {
    val n = level.n
    var tiles = arrayOfNulls<Tile>(n * n)
    var movesLeft = level.moves
    var moveNo = 0
    var nextId = 1
    var made = 0
    var gustIn = level.windEvery
    var frostHp = IntArray(n * n)

    init {
        for ((i, hp) in level.frost) { tiles[i] = Tile(nextId++, 1 + (i % 3), frost = true); frostHp[i] = hp }
        spawn(); spawn()
    }

    private fun hash(a: Long): Long {
        var z = a + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun blocked(i: Int) = i in level.sand

    private fun spawn(): Pair<Int, Tile>? {
        val empty = (0 until n * n).filter { tiles[it] == null && !blocked(it) && it !in level.pins }
        if (empty.isEmpty()) return null
        val h = hash(level.seed * 1_000_003 + moveNo * 7_919L + nextId)
        val i = empty[((h ushr 1) % empty.size).toInt()]
        val roll = ((h ushr 20) % 100).toInt()
        val tier = when { level.bigSpawns && roll < 6 -> 3; roll < 11 -> 2; else -> 1 }
        val t = Tile(nextId++, tier)
        tiles[i] = t
        return i to t
    }

    /** Slides everything one way; returns null if nothing would move. */
    fun move(dir: Dir): Slide? {
        if (movesLeft <= 0 || won()) return null
        val before = tiles.copyOf()
        val moves = mutableMapOf<Int, Int>()
        val merged = mutableMapOf<Int, Int>()
        val mergedAt = mutableListOf<Int>()
        val lines = (0 until n).map { k ->
            (0 until n).map { j ->
                when (dir) {
                    Dir.LEFT -> k * n + j
                    Dir.RIGHT -> k * n + (n - 1 - j)
                    Dir.UP -> j * n + k
                    Dir.DOWN -> (n - 1 - j) * n + k
                }
            }
        }
        for (line in lines) {
            // a line breaks into runs between sandbags; frosted balloons stay put and break runs too
            var seg = mutableListOf<Int>()
            fun flush() {
                var w = 0
                var last: Int? = null
                val movable = seg.filter { tiles[it] != null }
                val out = arrayOfNulls<Tile>(seg.size)
                for (i in movable) {
                    val t = tiles[i]!!
                    if (last != null && out[last]!!.tier == t.tier && t.tier < BalloonRules.TOP && out[last]!!.id !in merged.values) {
                        val up = Tile(nextId++, t.tier + 1)
                        merged[out[last]!!.id] = up.id
                        merged[t.id] = up.id
                        moves[t.id] = seg[last]
                        out[last] = up
                        mergedAt += seg[last]
                        if (up.tier == level.target) made++
                        last = null
                    } else {
                        out[w] = t
                        moves[t.id] = seg[w]
                        last = w; w++
                    }
                }
                for (k in seg.indices) tiles[seg[k]] = out[k]
                seg = mutableListOf()
            }
            for (i in line) {
                if (blocked(i) || tiles[i]?.frost == true) { flush(); continue }
                seg += i
            }
            flush()
        }
        if ((0 until n * n).all { before[it]?.id == tiles[it]?.id }) { tiles = before; return null }
        movesLeft--; moveNo++
        // frost thaws next to a merge
        for (m in mergedAt) for (nb in around(m)) tiles[nb]?.let { t -> if (t.frost && --frostHp[nb] <= 0) tiles[nb] = t.copy(frost = false) }
        // pins pop what stopped on them
        val popped = level.pins.filter { tiles[it] != null }.onEach { tiles[it] = null }
        var gust: Int? = null
        if (level.windEvery > 0 && --gustIn <= 0) { gustIn = level.windEvery; gust = gust() }
        val born = spawn()
        return Slide(moves, merged, popped, born, gust)
    }

    private fun around(i: Int) = buildList {
        val x = i % n; val y = i / n
        if (x > 0) add(i - 1); if (x < n - 1) add(i + 1); if (y > 0) add(i - n); if (y < n - 1) add(i + n)
    }

    /** The wind pushes the fullest row one step right, where there is room. */
    private fun gust(): Int {
        val row = (0 until n).maxBy { y -> (0 until n).count { tiles[y * n + it] != null } * 10 + (moveNo + y) % n }
        for (x in n - 2 downTo 0) {
            val i = row * n + x
            val t = tiles[i] ?: continue
            if (t.frost) continue
            if (tiles[i + 1] == null && !blocked(i + 1)) { tiles[i + 1] = t; tiles[i] = null }
        }
        return row
    }

    fun canMove() = Dir.entries.any { d -> val s = save(); val ok = move(d) != null; restore(s); ok }

    fun won() = made >= level.count
    fun lost() = !won() && (movesLeft <= 0 || !canMove())

    fun stars(): Int {
        val f = movesLeft.toDouble() / level.moves
        return when { f >= 0.3 -> 3; f >= 0.12 -> 2; else -> 1 }
    }

    /** The pet's help: one balloon flies away. */
    fun release(i: Int): Boolean { if (tiles[i] == null) return false; tiles[i] = null; return true }

    data class Saved(val tiles: Array<Tile?>, val moves: Int, val moveNo: Int, val nextId: Int, val made: Int, val gustIn: Int, val frostHp: IntArray)
    fun save() = Saved(tiles.copyOf(), movesLeft, moveNo, nextId, made, gustIn, frostHp.copyOf())
    fun restore(s: Saved) { tiles = s.tiles.copyOf(); movesLeft = s.moves; moveNo = s.moveNo; nextId = s.nextId; made = s.made; gustIn = s.gustIn; frostHp = s.frostHp.copyOf() }
}
