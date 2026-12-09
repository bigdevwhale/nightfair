package app.nightfair.game.flags

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.random.Random

/**
 * The flag weaver's tent: pull a thread between the two spools of each colour. Threads may not cross,
 * and when every thread is pulled the whole cloth must be woven.
 *
 * A level is one long random thread that snakes through the whole loom, cut into pieces: each piece is a colour
 * and its ends are the spools, so there is always a way to weave it.
 */
object FlagRules {
    val schedule = Schedule(listOf(
        Mechanic("thread", 1, "Нити", "Threads", "Протяните нить от катушки к катушке того же цвета. Нити не перекрещиваются, а ткань должна быть заткана вся.", "Pull a thread from spool to spool of the same colour. Threads can't cross, and the whole cloth must be woven."),
        Mechanic("knot", 8, "Узелки", "Knots", "Через узелок на полотне нить не пройдёт.", "A thread can't pass through a knot in the cloth."),
        Mechanic("guide", 18, "Направляющие", "Guides", "Через клетку со стрелками нить проходит только прямо, в их сторону.", "A thread crosses a cell with arrows only straight, the way they point."),
        Mechanic("long", 30, "Длинные нити", "Long threads", "Катушек меньше, и нити становятся длиннее.", "Fewer spools, so the threads get longer."),
        Mechanic("bead", 44, "Бусины", "Beads", "Бусину нужно нанизать на нить её цвета.", "A bead has to be strung on the thread of its colour."),
        Mechanic("big", 62, "Большой станок", "Big loom", "Станок становится шире, а флаги больше.", "The loom gets wider and the flags bigger."),
        Mechanic("huge", 120, "Знамя", "The banner", "Самое большое полотно ярмарки.", "The biggest cloth of the fair."),
        Mechanic("mix", 160, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))
    const val COLOURS = 8
}

data class FlagLevel(
    val number: Int,
    val n: Int,
    /** Each colour's two spools. */
    val spools: List<Pair<Int, Int>>,
    /** The woven solution, colour by colour, spool to spool. */
    val solution: List<List<Int>>,
    val knots: Set<Int>,
    /** Guides: cell to true when the thread must run across (left-right), false when up-down. */
    val guides: Map<Int, Boolean>,
    /** Beads: cell to the colour that must pass through. */
    val beads: Map<Int, Int>,
    val intro: Mechanic?,
) {
    val colours get() = spools.size

    companion object {
        fun of(number: Int): FlagLevel {
            val s = FlagRules.schedule
            val d = Curve.of(number, s)
            for (salt in 0 until 300) build(number, d, s, Curve.rng("flags", number, salt))?.let { return it }
            error("no flag for $number")
        }

        private fun build(number: Int, d: Double, s: Schedule, r: Random): FlagLevel? {
            var n = Curve.lerpI(5, 7, d)
            if (s.uses("big", number, r, 0.45)) n = 8
            if (s.uses("huge", number, r, 0.3)) n = 9
            if (number <= 3) n = 5
            val longer = s.uses("long", number, r, 0.45)
            val path = snake(n, r)
            // cut it into threads: knots are short bits taken out between threads
            val knotsWanted = if (s.uses("knot", number, r, 0.4)) Curve.lerpI(1, 4, d) else 0
            val per = (if (longer) Curve.lerp(9.0, 13.0, d) else Curve.lerp(5.0, 8.5, d)) * (n / 7.0).coerceAtLeast(0.75)
            val threads = mutableListOf<List<Int>>()
            val knots = mutableSetOf<Int>()
            var i = 0
            while (i < path.size) {
                if (knots.size < knotsWanted && threads.isNotEmpty() && r.nextDouble() < 0.35) { knots += path[i]; i++; continue }
                val len = (per * (0.6 + r.nextDouble() * 0.8)).toInt().coerceAtLeast(3)
                var end = minOf(i + len, path.size)
                if (path.size - end < 3) end = path.size
                threads += path.subList(i, end).toList()
                i = end
            }
            if (threads.size > FlagRules.COLOURS || threads.size < 3) return null
            if (threads.any { it.size < 3 }) return null
            // spools side by side make a thread that can be pulled short, which leaves a hole: avoid
            if (threads.any { t -> adjacent(t.first(), t.last(), n) }) return null
            val guides = mutableMapOf<Int, Boolean>()
            if (s.uses("guide", number, r, 0.4)) {
                val straight = threads.flatMap { t -> (1 until t.size - 1).mapNotNull { k ->
                    val a = t[k - 1]; val b = t[k + 1]
                    when { a / n == b / n -> t[k] to true; a % n == b % n -> t[k] to false; else -> null }
                } }
                straight.shuffled(r).take(Curve.lerpI(2, 5, d)).forEach { guides[it.first] = it.second }
            }
            val beads = mutableMapOf<Int, Int>()
            if (s.uses("bead", number, r, 0.4)) {
                threads.withIndex().shuffled(r).take(Curve.lerpI(2, 4, d)).forEach { (c, t) ->
                    val mid = t.subList(1, t.size - 1).filter { it !in guides }
                    if (mid.isNotEmpty()) beads[mid[r.nextInt(mid.size)]] = c
                }
            }
            val order = threads.indices.shuffled(r)
            val sol = order.map { threads[it] }
            val beadCol = beads.mapValues { (_, c) -> order.indexOf(c) }
            return FlagLevel(number, n, sol.map { it.first() to it.last() }, sol, knots, guides, beadCol, s.introAt(number))
        }

        fun adjacent(a: Int, b: Int, n: Int) = (a / n == b / n && kotlin.math.abs(a - b) == 1) || (a % n == b % n && kotlin.math.abs(a - b) == n)

        /** A path through every cell of an n x n loom: a zigzag, then many random "backbite" moves to tangle it. */
        private fun snake(n: Int, r: Random): List<Int> {
            val path = ArrayList<Int>()
            for (y in 0 until n) for (x in 0 until n) path += y * n + (if (y % 2 == 0) x else n - 1 - x)
            val pos = IntArray(n * n)
            fun index() { for ((k, c) in path.withIndex()) pos[c] = k }
            index()
            repeat(n * n * 40) {
                val fromHead = r.nextBoolean()
                if (!fromHead) path.reverse()
                // the head is path[0]; pick a neighbour of it that isn't next to it in the path
                val h = path[0]
                val nb = listOf(h - n, h + n, if (h % n > 0) h - 1 else -1, if (h % n < n - 1) h + 1 else -1).filter { it in 0 until n * n }
                index()
                val c = nb[r.nextInt(nb.size)]
                val k = pos[c]
                if (k > 1) path.subList(0, k).reverse()
                if (!fromHead) path.reverse()
            }
            return path
        }
    }
}

class FlagGame(val level: FlagLevel) {
    val n = level.n
    /** The thread of each colour, from the spool it was started at. */
    val threads: MutableList<MutableList<Int>> = MutableList(level.colours) { mutableListOf() }
    var strokes = 0

    private val spoolAt = level.spools.withIndex().flatMap { (c, p) -> listOf(p.first to c, p.second to c) }.toMap()
    fun spool(i: Int) = spoolAt[i]

    fun owner(i: Int): Int? = threads.indices.firstOrNull { i in threads[it] }

    fun connected(c: Int): Boolean {
        val t = threads[c]
        val (a, b) = level.spools[c]
        return t.size >= 2 && ((t.first() == a && t.last() == b) || (t.first() == b && t.last() == a))
    }

    /** Starts a stroke at a cell: a spool restarts its thread, a thread cell cuts it back to there. Returns the colour drawn. */
    fun begin(i: Int): Int? {
        if (won()) return null
        spool(i)?.let { c -> threads[c] = mutableListOf(i); return c }
        val c = owner(i) ?: return null
        val t = threads[c]
        val k = t.indexOf(i)
        threads[c] = t.subList(0, k + 1).toMutableList()
        return c
    }

    /** Extends colour [c]'s thread into the neighbouring cell [i]; returns whether it moved. */
    fun extend(c: Int, i: Int): Boolean {
        val t = threads[c]
        if (t.isEmpty() || i !in 0 until n * n) return false
        val head = t.last()
        if (!FlagLevel.adjacent(head, i, n)) return false
        if (i in level.knots) return false
        // stepping back undoes the last step
        if (t.size >= 2 && t[t.size - 2] == i) { t.removeAt(t.size - 1); return true }
        if (connected(c)) return false
        val sp = spool(i)
        if (sp != null && sp != c) return false
        if (sp == c && i == t.first()) return false
        // crossing its own thread cuts the loop off
        val own = t.indexOf(i)
        if (own >= 0) { while (t.size > own + 1) t.removeAt(t.size - 1); return true }
        // crossing another thread cuts that one where we pass
        owner(i)?.let { o -> val ot = threads[o]; val k = ot.indexOf(i); threads[o] = ot.subList(0, k).toMutableList() }
        t += i
        return true
    }

    fun end() { strokes++ }

    fun woven(): Set<Int> = threads.flatMapTo(mutableSetOf()) { it }

    /** Whether a thread obeys the guides and beads. */
    fun faults(): Set<Int> {
        val bad = mutableSetOf<Int>()
        for ((c, t) in threads.withIndex()) for (k in t.indices) {
            val cell = t[k]
            level.guides[cell]?.let { across ->
                val a = t.getOrNull(k - 1); val b = t.getOrNull(k + 1)
                if (a != null && b != null) { if ((a / n == b / n) != across || (a % n == b % n) == across) bad += cell }
                else if (a != null && (a / n == cell / n) != across) bad += cell
            }
            level.beads[cell]?.let { if (it != c) bad += cell }
        }
        return bad
    }

    fun won(): Boolean {
        if (!threads.indices.all { connected(it) }) return false
        if (woven().size + level.knots.size != n * n) return false
        if (level.beads.any { (cell, c) -> cell !in threads[c] }) return false
        return faults().isEmpty()
    }

    /** The pet's help: one unfinished thread laid the right way, pushing others aside. */
    fun weave(): Int? {
        val c = threads.indices.filter { threads[it] != level.solution[it] && threads[it] != level.solution[it].reversed() }.randomOrNull() ?: return null
        val path = level.solution[c]
        for (o in threads.indices) if (o != c) { val ot = threads[o]; val k = ot.indexOfFirst { it in path }; if (k >= 0) threads[o] = ot.subList(0, k).toMutableList() }
        threads[c] = path.toMutableList()
        return c
    }

    fun stars(): Int = when { strokes <= level.colours + 1 -> 3; strokes <= level.colours * 2 + 2 -> 2; else -> 1 }

    data class Saved(val threads: List<List<Int>>, val strokes: Int)
    fun save() = Saved(threads.map { it.toList() }, strokes)
    fun restore(s: Saved) { for (k in threads.indices) threads[k] = s.threads[k].toMutableList(); strokes = s.strokes }
}
