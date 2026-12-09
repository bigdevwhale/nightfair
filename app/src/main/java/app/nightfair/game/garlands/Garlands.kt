package app.nightfair.game.garlands

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.random.Random

/**
 * The electrician's booth: turn pieces of wire until the current from the dynamo reaches every bulb.
 *
 * A level is a random tree of wires grown from the dynamo (or several, one per colour) over the board; its leaves
 * are the bulbs. Then every piece is turned at random. The turns needed to set it right are the par.
 */
object GarlandRules {
    val schedule = Schedule(listOf(
        Mechanic("wire", 1, "Гирлянда", "Garland", "Нажимайте на провода, чтобы поворачивать их. Ток от динамо должен дойти до каждой лампочки.", "Tap the wires to turn them. The current from the dynamo has to reach every bulb."),
        Mechanic("nail", 6, "Прибитые провода", "Nailed wires", "Провод, прибитый гвоздиком, уже стоит как надо, и его не повернуть.", "A wire with a nail is already right and won't turn."),
        Mechanic("holes", 14, "Дырявый пол", "Gaps in the floor", "В полу будки бывают дыры: провода их обходят.", "The booth floor has gaps: the wires go round them."),
        Mechanic("pair", 26, "Сцепки", "Linked pieces", "Две детали с одинаковыми бирками сцеплены и поворачиваются вместе.", "Two pieces with the same tag are linked and turn together."),
        Mechanic("wrap", 40, "Через край", "Round the edge", "Провод, ушедший за край будки, выходит с другой стороны.", "A wire that leaves one edge comes back in on the other."),
        Mechanic("two", 58, "Два динамо", "Two dynamos", "Каждое динамо зажигает лампочки своего цвета. Не соединяйте их провода: будет замыкание.", "Each dynamo lights the bulbs of its colour. Don't join their wires, or they short."),
        Mechanic("fog", 80, "Тёмный угол", "Dark corner", "Провода видно, только когда до них почти дошёл ток.", "You only see a wire once the current is close."),
        Mechanic("big", 105, "Большая будка", "Big booth", "Будки становятся больше, а гирлянды длиннее.", "The booths grow and the garlands get longer."),
        Mechanic("three", 140, "Три динамо", "Three dynamos", "Три цвета, три динамо, и ни одного замыкания.", "Three colours, three dynamos, and not a single short."),
        Mechanic("mix", 190, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))
}

/** Sides of a cell as bits. */
object Side {
    const val N = 1; const val E = 2; const val S = 4; const val W = 8
    val ALL = listOf(N, E, S, W)
    fun dx(s: Int) = when (s) { E -> 1; W -> -1; else -> 0 }
    fun dy(s: Int) = when (s) { S -> 1; N -> -1; else -> 0 }
    fun opposite(s: Int) = when (s) { N -> S; S -> N; E -> W; else -> E }
    /** A mask turned clockwise [k] quarter turns. */
    fun turn(m: Int, k: Int): Int { var x = m; repeat(((k % 4) + 4) % 4) { x = ((x shl 1) or (x ushr 3)) and 15 }; return x }
}

data class GarlandLevel(
    val number: Int,
    val w: Int, val h: Int,
    /** The solved wiring of every cell (0 = a gap in the floor). */
    val solved: IntArray,
    /** The wiring as the level starts. */
    val start: IntArray,
    /** The dynamos: cell and colour. */
    val dynamos: Map<Int, Int>,
    /** The bulbs: cell and colour. */
    val bulbs: Map<Int, Int>,
    val nailed: Set<Int>,
    /** Linked pieces: each cell to its partner. */
    val links: Map<Int, Int>,
    val wrap: Boolean,
    val fog: Boolean,
    val par: Int,
    val taps: Int,
    val intro: Mechanic?,
) {
    val size get() = w * h

    companion object {
        fun of(number: Int): GarlandLevel {
            val s = GarlandRules.schedule
            val d = Curve.of(number, s)
            for (salt in 0 until 200) build(number, d, s, Curve.rng("garlands", number, salt))?.let { return it }
            error("no garland for $number")
        }

        private fun build(number: Int, d: Double, s: Schedule, r: Random): GarlandLevel? {
            val big = s.uses("big", number, r, 0.45)
            var w = Curve.lerpI(4, 6, d) + (if (big) 1 else 0)
            var h = Curve.lerpI(4, 7, d) + (if (big) 1 else 0)
            if (number <= 2) { w = 3; h = 4 }
            val holes = s.uses("holes", number, r, 0.4)
            val wrap = s.uses("wrap", number, r, 0.3)
            val colours = when {
                s.uses("three", number, r, 0.3) && w * h >= 30 -> 3
                s.uses("two", number, r, 0.4) -> 2
                else -> 1
            }
            val gaps = if (holes) (0 until w * h).shuffled(r).take(Curve.lerpI(2, 5, d)).toSet() else emptySet()
            val cells = (0 until w * h).filter { it !in gaps }
            fun neighbours(i: Int): List<Pair<Int, Int>> = Side.ALL.mapNotNull { sd ->
                var x = i % w + Side.dx(sd); var y = i / w + Side.dy(sd)
                if (wrap) { x = (x + w) % w; y = (y + h) % h } else if (x !in 0 until w || y !in 0 until h) return@mapNotNull null
                val j = y * w + x
                if (j in gaps || j == i) null else sd to j
            }
            // grow the trees together from their dynamos, one cell at a time
            val owner = IntArray(w * h) { -1 }
            val mask = IntArray(w * h)
            val roots = cells.shuffled(r).take(colours)
            if (roots.size < colours) return null
            roots.forEachIndexed { k, c -> owner[c] = k }
            val frontier = mutableListOf<Triple<Int, Int, Int>>() // from, side, to
            fun open(c: Int) { for ((sd, j) in neighbours(c)) if (owner[j] < 0) frontier += Triple(c, sd, j) }
            roots.forEach { open(it) }
            while (frontier.isNotEmpty()) {
                val (a, sd, b) = frontier.removeAt(r.nextInt(frontier.size))
                if (owner[b] >= 0) continue
                // a piece takes at most three wires (no crosses), so the board reads easily
                if (Integer.bitCount(mask[a]) >= 3) continue
                owner[b] = owner[a]
                mask[a] = mask[a] or sd; mask[b] = mask[b] or Side.opposite(sd)
                open(b)
            }
            if (cells.any { owner[it] < 0 }) return null
            val bulbs = cells.filter { it !in roots && Integer.bitCount(mask[it]) == 1 }.associateWith { owner[it] }
            if (bulbs.size < 2 || roots.any { root -> bulbs.values.none { it == roots.indexOf(root) } }) return null
            if (roots.any { Integer.bitCount(mask[it]) == 0 }) return null
            val nailed = if (s.uses("nail", number, r, 0.4)) cells.filter { it !in roots }.shuffled(r).take(Curve.lerpI(1, 4, d)).toSet() else emptySet()
            val links = mutableMapOf<Int, Int>()
            if (s.uses("pair", number, r, 0.35)) {
                for (c in cells.shuffled(r)) {
                    if (links.size >= Curve.lerpI(2, 6, d)) break
                    if (c in links || c in nailed || c in roots) continue
                    val partner = neighbours(c).map { it.second }.firstOrNull { it !in links && it !in nailed && it !in roots } ?: continue
                    links[c] = partner; links[partner] = c
                }
            }
            val fog = s.uses("fog", number, r, 0.3)
            // turn everything at random, linked pieces together
            val start = mask.copyOf()
            val done = mutableSetOf<Int>()
            var par = 0
            for (c in cells) {
                if (c in nailed || c in done) continue
                val k = r.nextInt(4)
                val group = listOfNotNull(c, links[c])
                group.forEach { start[it] = Side.turn(mask[it], k); done += it }
                par += (0..3).first { t -> group.all { Side.turn(start[it], t) == mask[it] } }
            }
            if (par < cells.size / 3) return null
            val taps = (par * Curve.lerp(1.9, 1.3, d)).toInt() + 4
            return GarlandLevel(number, w, h, mask, start, roots.withIndex().associate { (k, c) -> c to k }, bulbs, nailed, links, wrap, fog, par, taps, s.introAt(number))
        }
    }
}

class GarlandGame(val level: GarlandLevel) {
    val w = level.w
    val h = level.h
    var wires = level.start.copyOf()
    var tapsLeft = level.taps
    var turnsDone = 0

    fun target(i: Int, side: Int): Int? {
        var x = i % w + Side.dx(side); var y = i / w + Side.dy(side)
        if (level.wrap) { x = (x + w) % w; y = (y + h) % h } else if (x !in 0 until w || y !in 0 until h) return null
        return y * w + x
    }

    /** The cells the current reaches from each dynamo, and the dynamos that are shorted (joined to another). */
    data class Power(val reach: Map<Int, Int>, val shorted: Set<Int>, val lit: Set<Int>)

    fun power(): Power {
        val comp = IntArray(w * h) { -1 }
        val reach = mutableMapOf<Int, Int>()
        val shorted = mutableSetOf<Int>()
        for ((root, colour) in level.dynamos) {
            if (comp[root] >= 0) { shorted += colour; shorted += comp[root]; continue }
            val q = ArrayDeque(listOf(root)); comp[root] = colour
            val seen = mutableListOf(root)
            while (q.isNotEmpty()) {
                val c = q.removeFirst()
                for (sd in Side.ALL) {
                    if (wires[c] and sd == 0) continue
                    val j = target(c, sd) ?: continue
                    if (wires[j] and Side.opposite(sd) == 0) continue
                    if (comp[j] >= 0) { if (comp[j] != colour) { shorted += colour; shorted += comp[j] }; continue }
                    comp[j] = colour; seen += j; q += j
                }
            }
            seen.forEach { reach[it] = colour }
        }
        val live = reach.filterValues { it !in shorted }
        val lit = level.bulbs.filter { (c, colour) -> live[c] == colour }.keys
        return Power(live, shorted, lit)
    }

    fun won() = power().lit.size == level.bulbs.size && power().shorted.isEmpty()
    fun lost() = !won() && tapsLeft <= 0

    fun canTurn(i: Int) = i in 0 until w * h && level.solved[i] != 0 && i !in level.nailed && wires[i] != 0

    /** Turns a piece (and its linked partner) a quarter clockwise; returns the cells that turned. */
    fun turn(i: Int): List<Int> {
        if (!canTurn(i) || tapsLeft <= 0 || won()) return emptyList()
        val group = listOfNotNull(i, level.links[i])
        group.forEach { wires[it] = Side.turn(wires[it], 1) }
        tapsLeft--; turnsDone++
        return group
    }

    /** The pet's help: one piece (with its partner) set right. */
    fun fix(i: Int): Boolean {
        if (!canTurn(i)) return false
        val group = listOfNotNull(i, level.links[i])
        if (group.all { wires[it] == level.solved[it] }) return false
        group.forEach { wires[it] = level.solved[it] }
        return true
    }

    fun stars(): Int {
        val over = level.taps - tapsLeft - level.par
        return when { over <= level.par / 5 + 1 -> 3; over <= level.par / 2 + 2 -> 2; else -> 1 }
    }

    data class Saved(val wires: IntArray, val taps: Int, val turns: Int)
    fun save() = Saved(wires.copyOf(), tapsLeft, turnsDone)
    fun restore(s: Saved) { wires = s.wires.copyOf(); tapsLeft = s.taps; turnsDone = s.turns }
}
