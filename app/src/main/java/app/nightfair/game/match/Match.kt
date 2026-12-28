package app.nightfair.game.match

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.math.abs

/**
 * The caramel stall: match three.
 *
 * What makes it fairer than the usual kind: the next sweet of every column is shown in the window above the board,
 * so a move can be planned instead of hoped for; refills come from a fixed queue per column, so undo is honest
 * (the same move gives the same result); every level is won by a simple bot often enough before it ships (tests).
 */
object MatchRules {
    val schedule = Schedule(listOf(
        Mechanic("collect", 1, "Заказ", "Orders", "Соберите сладости из заказа. В окошке над полем видно, что упадёт в каждый столбец.", "Collect the sweets of the order. The window above the board shows what falls into each column next."),
        Mechanic("line", 4, "Скалка", "Rolling pin", "Четыре в ряд дают конфету со скалкой: скалка прокатится по всему ряду или столбцу.", "Four in a row make a striped sweet: it sweeps its whole row or column."),
        Mechanic("bomb", 9, "Хлопушка", "Cracker", "Уголок или «Т» из пяти дают хлопушку: она взрывает всё вокруг себя.", "An L or T of five makes a cracker: it blasts everything around it."),
        Mechanic("glaze", 14, "Глазурь", "Glaze", "Под некоторыми клетками застыла глазурь. Соберите ряд на этой клетке, и глазурь сойдёт.", "Some cells sit on glaze. Match on a cell to melt its glaze."),
        Mechanic("rainbow", 22, "Радужный леденец", "Rainbow drop", "Пять в линию дают радужный леденец. Поменяйте его с любой сладостью, и он заберёт все такие с поля.", "Five in a line make a rainbow drop. Swap it with any sweet to take every one of that kind."),
        Mechanic("crate", 32, "Ящики", "Crates", "Ящики не двигаются. Соберите ряд рядом с ящиком, и он разломается.", "Crates don't move. Match next to a crate to break it."),
        Mechanic("lock", 48, "Сахарное стекло", "Sugar glass", "Сладость под стеклом нельзя двигать, но её можно собрать в ряд: стекло треснет.", "A sweet under glass can't be moved, but it can be matched: the glass cracks."),
        Mechanic("bag", 66, "Кульки", "Paper bags", "Кульки с орехами нужно опустить на самый низ: уберите всё под ними.", "Bring the paper bags of nuts down to the bottom row: clear what's under them."),
        Mechanic("glaze2", 90, "Двойная глазурь", "Double glaze", "Тёмная глазурь толще: её нужно растопить дважды.", "Dark glaze is thicker: melt it twice."),
        Mechanic("choc", 118, "Шоколад", "Chocolate", "Шоколад растекается, если за ход его не тронуть. Собирайте ряды рядом с ним.", "Chocolate spreads if a move doesn't touch it. Match next to it."),
        Mechanic("shape", 150, "Фигурные подносы", "Shaped trays", "Подносы бывают разной формы, а сладости падают сквозь пустоты.", "Trays come in shapes; sweets fall through the gaps."),
        Mechanic("crate2", 190, "Окованные ящики", "Iron crates", "Окованный ящик выдерживает два удара.", "An iron-bound crate takes two hits."),
        Mechanic("mix", 240, "Ярмарочная смесь", "Fair mix", "Дальше правила смешиваются: в одном заказе может быть всё сразу.", "From here the rules mix: one order may hold all of them."),
    ))
}

enum class Kind { PLAIN, LINE_H, LINE_V, BOMB, RAINBOW, BAG }

data class Piece(val id: Int, val color: Int, val kind: Kind)

sealed class Goal {
    data class Collect(val color: Int, val n: Int) : Goal()
    data class Glaze(val n: Int) : Goal()
    data class Crates(val n: Int) : Goal()
    data class Choc(val n: Int) : Goal()
    data class Bags(val n: Int) : Goal()
}

data class MatchLevel(
    val number: Int,
    val w: Int, val h: Int,
    val holes: Set<Int>,
    val colors: Int,
    val moves: Int,
    val goals: List<Goal>,
    val glaze: Map<Int, Int>,
    val crates: Map<Int, Int>,
    val choc: Set<Int>,
    val locks: Set<Int>,
    val bags: Int,
    val seed: Long,
    val intro: Mechanic?,
) {
    companion object {
        fun of(number: Int): MatchLevel {
            val s = MatchRules.schedule
            val d = Curve.of(number, s)
            val r = Curve.rng("caramel", number)
            val w = 8
            var h = 8
            val holes = mutableSetOf<Int>()
            if (s.uses("shape", number, r, 0.5)) {
                h = 9
                SHAPES[r.nextInt(SHAPES.size)].forEach { (x, y) -> holes += y * w + x; holes += y * w + (w - 1 - x) }
            }
            val colors = when {
                number < 6 -> 4
                d < 0.45 -> 5
                else -> if (r.nextDouble() < 0.5) 5 else 6
            }.let { if (s.introAt(number) != null) minOf(it, 5) else it }
            val cells = (0 until w * h).filter { it !in holes }

            val glaze = mutableMapOf<Int, Int>()
            val crates = mutableMapOf<Int, Int>()
            val choc = mutableSetOf<Int>()
            val locks = mutableSetOf<Int>()
            var bags = 0
            val goals = mutableListOf<Goal>()
            // the main task of this order: the newest rule if it has just come, otherwise any open one
            val kinds = buildList {
                if (s.uses("glaze", number, r)) add("glaze")
                if (s.uses("crate", number, r)) add("crate")
                if (s.uses("bag", number, r, 0.35)) add("bag")
                if (s.uses("choc", number, r, 0.3)) add("choc")
            }.let { k -> if (s.has("mix", number)) k.shuffled(r).take(2) else k.shuffled(r).take(1) }
                .let { k -> s.introAt(number)?.id?.let { i -> listOfNotNull(map(i)) + k.filter { it != map(i) } }?.take(2) ?: k }

            fun sym(x: Int, y: Int) = listOf(y * w + x, y * w + (w - 1 - x))
            for (k in kinds) when (k) {
                "glaze" -> {
                    val n = Curve.lerpI(8, 26, d).coerceAtMost(cells.size - 8) / 2
                    val thick = s.uses("glaze2", number, r, 0.5)
                    val pat = PATTERNS[r.nextInt(PATTERNS.size)]
                    pat.take(n).forEach { (x, y) -> sym(x, y).forEach { c -> if (c in cells) glaze[c] = if (thick && (x + y) % 2 == 0) 2 else 1 } }
                    goals += Goal.Glaze(glaze.values.sum())
                }
                "crate" -> {
                    val rows = Curve.lerpI(1, 3, d).coerceAtLeast(1)
                    val iron = s.uses("crate2", number, r, 0.5)
                    for (row in 0 until rows) {
                        val y = h - 1 - row - (if (r.nextBoolean()) 0 else 1)
                        for (x in 0 until w / 2) if (r.nextDouble() < 0.6 + 0.2 * d) sym(x, y).forEach { c -> if (c in cells) crates[c] = if (iron && x % 2 == 1) 2 else 1 }
                    }
                    goals += Goal.Crates(crates.size)
                }
                "bag" -> { bags = Curve.lerpI(2, 5, d); goals += Goal.Bags(bags) }
                "choc" -> {
                    val y0 = h - 2
                    for (x in 2 until w - 2) if (r.nextDouble() < 0.7) { choc += y0 * w + x; if (d > 0.5) choc += (y0 + 1) * w + x }
                    choc.removeAll(holes)
                    goals += Goal.Choc(-1) // clear all of it, however far it spreads
                }
            }
            if (goals.isEmpty() || (goals.size == 1 && r.nextDouble() < 0.35)) {
                val picks = (0 until colors).shuffled(r).take(if (d < 0.3) 2 else 3)
                picks.forEach { goals += Goal.Collect(it, Curve.lerpI(10, 30, d) + r.nextInt(6)) }
            }
            if (s.uses("lock", number, r, 0.4)) {
                val n = Curve.lerpI(4, 14, d) / 2
                cells.filter { it !in crates && it !in choc && (it / w) in 2 until h - 1 && (it % w) < w / 2 }.shuffled(r).take(n)
                    .forEach { c -> sym(c % w, c / w).forEach { if (it in cells && it !in crates && it !in choc) locks += it } }
            }

            val effort = goals.sumOf { g ->
                when (g) {
                    is Goal.Collect -> g.n / 3.2
                    is Goal.Glaze -> g.n * 0.42
                    is Goal.Crates -> crates.values.sum() * 0.55
                    is Goal.Bags -> g.n * 3.5
                    is Goal.Choc -> choc.size * 0.9 + 6
                }
            } + locks.size * 0.3
            val slack = Curve.lerp(1.65, 1.08, d)
            val moves = (effort * slack + 6 + (if (colors == 6) 4 else 0)).toInt().coerceIn(12, 45)
            return MatchLevel(number, w, h, holes, colors, moves, goals, glaze, crates, choc, locks, bags,
                number * 31L + 17, s.introAt(number))
        }

        private fun map(id: String) = when (id) { "glaze", "glaze2" -> "glaze"; "crate", "crate2" -> "crate"; "bag" -> "bag"; "choc" -> "choc"; else -> null }

        /** Halves of holes (x < 4) mirrored to the right: a 8×9 tray loses its corners or gets a hole in the middle. */
        private val SHAPES = listOf(
            listOf(0 to 0, 0 to 1, 1 to 0),
            listOf(0 to 0, 0 to 8, 3 to 4),
            listOf(0 to 3, 0 to 4, 0 to 5),
            listOf(3 to 0, 3 to 1, 0 to 8),
            listOf(0 to 0, 1 to 0, 0 to 8, 1 to 8),
            listOf(3 to 3, 3 to 5),
        )

        /** Glaze layouts, left halves listed from the most central outward, mirrored to the right. */
        private val PATTERNS = listOf(
            (0..3).flatMap { x -> (2..6).map { y -> (3 - x) to y } },
            (0..8).flatMap { y -> listOf(3 to y, 2 to y) } + (0..8).flatMap { y -> listOf(1 to y, 0 to y) },
            (0..3).flatMap { x -> listOf(x to 7, x to 6, x to 5) } + (0..3).flatMap { x -> listOf(x to 4, x to 3) },
            (0..8).map { y -> (y % 4) to y } + (0..8).map { y -> ((y + 2) % 4) to y },
        )
    }
}

/** What the screen draws after each step of a move: where every sweet is and what has just been cleared. */
data class Frame(
    val pieces: Map<Int, Pair<Int, Piece>>, // piece id -> (cell, piece)
    val spawnRow: Map<Int, Int>,            // new pieces: the row (negative) they fall from
    val popped: List<Pair<Int, Piece>>,     // cells cleared in this step
    val blasts: List<Pair<Int, Kind>>,      // specials that fired
    val glaze: IntArray, val crates: IntArray, val choc: BooleanArray, val locks: BooleanArray,
)

class MatchGame(val level: MatchLevel) {
    val w = level.w
    val h = level.h
    val size = w * h
    val hole = BooleanArray(size) { it in level.holes }

    var pieces = arrayOfNulls<Piece>(size)
    var glaze = IntArray(size) { level.glaze[it] ?: 0 }
    var crates = IntArray(size) { level.crates[it] ?: 0 }
    var choc = BooleanArray(size) { it in level.choc }
    var locks = BooleanArray(size) { it in level.locks }
    var drawn = IntArray(w)
    var nextId = 1
    var movesLeft = level.moves
    var bagsSpawned = 0
    var bagsDone = 0
    var collected = IntArray(6)
    var glazeLeft = glaze.sum()
    var cratesLeft = crates.count { it > 0 }
    var moveNo = 0
    var frames = mutableListOf<Frame>()

    init { fill() }

    // ---- the fixed queues -------------------------------------------------------------

    private fun hash(a: Long): Long {
        var z = a + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    private fun queued(col: Int, k: Int): Int = ((hash(level.seed * 1_000_003 + col * 104_729L + k) ushr 1) % level.colors).toInt()

    /** The sweet that will fall into this column next, for the window above the board. */
    fun preview(col: Int): Int = queued(col, drawn[col])

    private fun draw(col: Int): Piece {
        val c = queued(col, drawn[col]); drawn[col]++
        return Piece(nextId++, c, Kind.PLAIN)
    }

    fun slot(i: Int) = !hole[i] && crates[i] == 0 && !choc[i]

    private fun fill() {
        // the opening board: from the queues, with no ready-made matches and at least one move
        var tries = 0
        do {
            for (i in 0 until size) pieces[i] = null
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (!slot(i)) continue
                var p = draw(x)
                var guard = 0
                while (makesRun(i, p.color) && guard++ < 10) p = draw(x)
                pieces[i] = p
            }
            tries++
        } while (findMove() == null && tries < 20)
        if (level.bags > 0) spawnBagsTop()
    }

    private fun makesRun(i: Int, c: Int): Boolean {
        val x = i % w; val y = i / w
        fun col(j: Int) = pieces.getOrNull(j)?.takeIf { it.kind != Kind.BAG && it.kind != Kind.RAINBOW }?.color
        if (x >= 2 && col(i - 1) == c && col(i - 2) == c) return true
        if (y >= 2 && col(i - w) == c && col(i - 2 * w) == c) return true
        return false
    }

    private fun spawnBagsTop() {
        // at most two bags on the tray at once; they come in the top row
        val onBoard = pieces.count { it?.kind == Kind.BAG }
        if (bagsSpawned >= level.bags || onBoard >= 2) return
        val cols = (0 until w).filter { slot(it) && pieces[it]?.kind == Kind.PLAIN && !locks[it] }
        if (cols.isEmpty()) return
        val c = cols[((hash(level.seed + bagsSpawned * 977L) ushr 1) % cols.size).toInt()]
        pieces[c] = Piece(nextId++, -1, Kind.BAG); bagsSpawned++
    }

    // ---- moves ----------------------------------------------------------------------

    fun movable(i: Int) = pieces[i] != null && !locks[i]

    fun adjacent(a: Int, b: Int) = (abs(a % w - b % w) + abs(a / w - b / w)) == 1

    /** Whether swapping these two does something. */
    fun valid(a: Int, b: Int): Boolean {
        if (!adjacent(a, b) || !movable(a) || !movable(b)) return false
        val pa = pieces[a]!!; val pb = pieces[b]!!
        if (pa.kind == Kind.RAINBOW && pb.kind != Kind.BAG || pb.kind == Kind.RAINBOW && pa.kind != Kind.BAG) return true
        if (special(pa) && special(pb)) return true
        pieces[a] = pb; pieces[b] = pa
        val ok = runAt(a) || runAt(b)
        pieces[a] = pa; pieces[b] = pb
        return ok
    }

    private fun special(p: Piece) = p.kind == Kind.LINE_H || p.kind == Kind.LINE_V || p.kind == Kind.BOMB || p.kind == Kind.RAINBOW

    private fun colorOf(i: Int): Int? = pieces[i]?.takeIf { it.kind != Kind.BAG && it.kind != Kind.RAINBOW }?.color

    private fun runAt(i: Int): Boolean {
        val c = colorOf(i) ?: return false
        val x = i % w; val y = i / w
        var n = 1; var k = x - 1
        while (k >= 0 && colorOf(y * w + k) == c) { n++; k-- }
        k = x + 1
        while (k < w && colorOf(y * w + k) == c) { n++; k++ }
        if (n >= 3) return true
        n = 1; k = y - 1
        while (k >= 0 && colorOf(k * w + x) == c) { n++; k-- }
        k = y + 1
        while (k < h && colorOf(k * w + x) == c) { n++; k++ }
        return n >= 3
    }

    fun findMove(): Pair<Int, Int>? {
        for (i in 0 until size) {
            if (i % w < w - 1 && valid(i, i + 1)) return i to i + 1
            if (i / w < h - 1 && valid(i, i + w)) return i to i + w
        }
        return null
    }

    /** Plays a swap; returns false (and changes nothing) if it does nothing. The steps to draw are in [frames]. */
    fun swap(a: Int, b: Int): Boolean {
        if (movesLeft <= 0 || !valid(a, b)) return false
        frames = mutableListOf()
        moveNo++
        movesLeft--
        val pa = pieces[a]!!; val pb = pieces[b]!!
        pieces[a] = pb; pieces[b] = pa
        snap()
        val touchedChoc = chocCount()
        // combos of two specials, or the rainbow drop
        if (pa.kind == Kind.RAINBOW || pb.kind == Kind.RAINBOW || (special(pa) && special(pb))) {
            combo(b, pa, a, pb)
            settle()
        }
        cascade(setOf(a, b))
        spreadChocolate(touchedChoc)
        if (findMove() == null && !won()) shuffle()
        return true
    }

    /** The pet's help: this one sweet (or crate, or chocolate) is gone, as if cleared by a match. */
    fun pop(i: Int): Boolean {
        if (hole[i]) return false
        frames = mutableListOf()
        val clear = mutableSetOf<Int>()
        when {
            crates[i] > 0 -> { crates[i]--; if (crates[i] == 0) cratesLeft-- }
            choc[i] -> choc[i] = false
            pieces[i] != null && pieces[i]!!.kind != Kind.BAG -> clear += i
            else -> return false
        }
        if (clear.isNotEmpty()) clearCells(clear, emptySet(), mutableListOf())
        settle()
        cascade(emptySet())
        if (findMove() == null && !won()) shuffle()
        return true
    }

    private fun chocCount() = choc.count { it }

    private fun combo(at: Int, p: Piece, other: Int, q: Piece) {
        val blasts = mutableListOf<Pair<Int, Kind>>()
        val clear = mutableSetOf<Int>()
        when {
            p.kind == Kind.RAINBOW && q.kind == Kind.RAINBOW -> { for (i in 0 until size) if (pieces[i] != null && pieces[i]!!.kind != Kind.BAG) clear += i }
            p.kind == Kind.RAINBOW || q.kind == Kind.RAINBOW -> {
                val (rb, other2) = if (p.kind == Kind.RAINBOW) at to q else other to p
                val color = other2.color
                clear += rb
                for (i in 0 until size) {
                    val pc = pieces[i] ?: continue
                    if (pc.kind != Kind.BAG && pc.kind != Kind.RAINBOW && pc.color == color) {
                        // a sweet with a pin swapped with the rainbow gives a pin to every sweet of its colour
                        if (other2.kind == Kind.LINE_H || other2.kind == Kind.LINE_V) pieces[i] = pc.copy(kind = if (i % 2 == 0) Kind.LINE_H else Kind.LINE_V)
                        else if (other2.kind == Kind.BOMB) pieces[i] = pc.copy(kind = Kind.BOMB)
                        clear += i
                    }
                }
                blasts += rb to Kind.RAINBOW
            }
            else -> {
                val kinds = setOf(p.kind, q.kind)
                val x = at % w; val y = at / w
                when {
                    kinds == setOf(Kind.BOMB) -> area(x, y, 2, clear)
                    Kind.BOMB in kinds -> { for (d in -1..1) { line(true, y + d, clear); line(false, x + d, clear) } }
                    else -> { line(true, y, clear); line(false, x, clear) }
                }
                if (kinds == setOf(Kind.BOMB)) blasts += at to Kind.BOMB
                else {
                    val wide = if (Kind.BOMB in kinds) 1 else 0
                    if (wide > 0) blasts += at to Kind.BOMB
                    for (d in -wide..wide) { if (y + d in 0 until h) blasts += (y + d) * w + x to Kind.LINE_H; if (x + d in 0 until w) blasts += y * w + x + d to Kind.LINE_V }
                }
                clear += at; clear += other
                pieces[at] = pieces[at]?.copy(kind = Kind.PLAIN); pieces[other] = pieces[other]?.copy(kind = Kind.PLAIN)
            }
        }
        clearCells(clear, emptySet(), blasts)
    }

    private fun line(row: Boolean, k: Int, into: MutableSet<Int>) {
        if (row) { if (k in 0 until h) for (x in 0 until w) into += k * w + x }
        else { if (k in 0 until w) for (y in 0 until h) into += y * w + k }
    }

    private fun area(x0: Int, y0: Int, r: Int, into: MutableSet<Int>) {
        for (y in y0 - r..y0 + r) for (x in x0 - r..x0 + r) if (x in 0 until w && y in 0 until h) into += y * w + x
    }

    private data class Run(val cells: List<Int>, val horizontal: Boolean)

    private fun runs(): List<Run> {
        val out = mutableListOf<Run>()
        for (y in 0 until h) {
            var x = 0
            while (x < w) {
                val c = colorOf(y * w + x)
                var e = x + 1
                if (c != null) while (e < w && colorOf(y * w + e) == c) e++
                if (c != null && e - x >= 3) out += Run((x until e).map { y * w + it }, true)
                x = e
            }
        }
        for (x in 0 until w) {
            var y = 0
            while (y < h) {
                val c = colorOf(y * w + x)
                var e = y + 1
                if (c != null) while (e < h && colorOf(e * w + x) == c) e++
                if (c != null && e - y >= 3) out += Run((y until e).map { it * w + x }, false)
                y = e
            }
        }
        return out
    }

    private fun cascade(swapped: Set<Int>) {
        var first = swapped
        var guard = 0
        while (guard++ < 60) {
            val rs = runs()
            if (rs.isEmpty()) {
                if (!collectBags()) break
                settle(); continue
            }
            // runs that share a cell make one group (L and T shapes)
            val groups = mutableListOf<MutableList<Run>>()
            for (r in rs) {
                val g = groups.firstOrNull { gr -> gr.any { o -> o.cells.any { it in r.cells } } }
                if (g != null) g += r else groups += mutableListOf(r)
            }
            val clear = mutableSetOf<Int>()
            val make = mutableMapOf<Int, Piece>()
            for (g in groups) {
                val cells = g.flatMap { it.cells }.toSet()
                clear += cells
                val longest = g.maxOf { it.cells.size }
                val at = cells.firstOrNull { it in first } ?: g.maxBy { it.cells.size }.cells.let { it[it.size / 2] }
                val color = colorOf(at) ?: continue
                val kind = when {
                    longest >= 5 -> Kind.RAINBOW
                    g.size >= 2 -> Kind.BOMB
                    longest == 4 -> if (g[0].horizontal) Kind.LINE_V else Kind.LINE_H
                    else -> null
                }
                val allowed = when (kind) {
                    Kind.RAINBOW -> MatchRules.schedule.has("rainbow", level.number)
                    Kind.BOMB -> MatchRules.schedule.has("bomb", level.number)
                    Kind.LINE_H, Kind.LINE_V -> MatchRules.schedule.has("line", level.number)
                    else -> false
                }
                if (kind != null && allowed) make[at] = Piece(nextId++, if (kind == Kind.RAINBOW) -1 else color, kind)
            }
            clearCells(clear, make.keys, mutableListOf())
            for ((i, p) in make) pieces[i] = p
            snap()
            settle()
            first = emptySet()
        }
    }

    /** Clears cells, fires specials among them, and hurts crates, glass and chocolate next to them. */
    private fun clearCells(start: Set<Int>, @Suppress("UNUSED_PARAMETER") keep: Set<Int>, blasts: MutableList<Pair<Int, Kind>>) {
        val todo = ArrayDeque(start)
        val done = mutableSetOf<Int>()
        val popped = mutableListOf<Pair<Int, Piece>>()
        val hit = mutableSetOf<Int>()
        while (todo.isNotEmpty()) {
            val i = todo.removeFirst()
            if (!done.add(i) || hole[i]) continue
            if (crates[i] > 0 || choc[i]) { hit += i; continue }
            val p = pieces[i] ?: continue
            if (p.kind == Kind.BAG) continue
            if (locks[i]) { locks[i] = false; if (i !in start) continue }
            if (glaze[i] > 0) { glaze[i]--; glazeLeft-- }
            if (p.color in 0..5) collected[p.color]++
            popped += i to p
            pieces[i] = null
            for (n in neighbours(i)) hit += n
            val x = i % w; val y = i / w
            val more = mutableSetOf<Int>()
            when (p.kind) {
                Kind.LINE_H -> line(true, y, more)
                Kind.LINE_V -> line(false, x, more)
                Kind.BOMB -> area(x, y, 1, more)
                Kind.RAINBOW -> {
                    // fired by a blast, it takes the most common colour
                    val c = (0 until level.colors).maxByOrNull { k -> pieces.count { it?.color == k && it.kind == Kind.PLAIN } } ?: 0
                    for (j in 0 until size) if (pieces[j]?.color == c && pieces[j]?.kind == Kind.PLAIN) more += j
                }
                else -> {}
            }
            if (p.kind != Kind.PLAIN) { blasts += i to p.kind; more.forEach { j -> if (crates[j] > 0 || choc[j]) hit += j; todo += j } }
        }
        for (i in hit) {
            if (crates[i] > 0) { crates[i]--; if (crates[i] == 0) { cratesLeft--; if (glaze[i] > 0) { glaze[i]--; glazeLeft-- } } }
            else if (choc[i]) choc[i] = false
        }
        lastPopped = popped
        lastBlasts = blasts
    }

    private var lastPopped: List<Pair<Int, Piece>> = emptyList()
    private var lastBlasts: List<Pair<Int, Kind>> = emptyList()

    private fun neighbours(i: Int) = buildList {
        val x = i % w; val y = i / w
        if (x > 0) add(i - 1); if (x < w - 1) add(i + 1); if (y > 0) add(i - w); if (y < h - 1) add(i + w)
    }

    /** Sweets fall past crates, chocolate, glass and gaps to the lowest free place of their column; new ones come from the queue. */
    private fun settle() {
        val spawn = mutableMapOf<Int, Int>()
        for (x in 0 until w) {
            val slots = (h - 1 downTo 0).map { it * w + x }.filter { slot(it) && !locks[it] }
            val stack = slots.mapNotNull { pieces[it] }
            for (s in slots) pieces[s] = null
            var k = 0
            for (p in stack) pieces[slots[k++]] = p
            var fresh = 0
            while (k < slots.size) {
                val p = draw(x)
                pieces[slots[k]] = p
                spawn[p.id] = -1 - fresh
                fresh++; k++
            }
        }
        spawnBagsTop()
        snap(spawn)
    }

    /** Bags that reached the bottom of their column leave the tray. */
    private fun collectBags(): Boolean {
        var any = false
        for (x in 0 until w) {
            val bottom = (h - 1 downTo 0).map { it * w + x }.firstOrNull { slot(it) && !locks[it] } ?: continue
            if (pieces[bottom]?.kind == Kind.BAG) { lastPopped = listOf(bottom to pieces[bottom]!!); pieces[bottom] = null; bagsDone++; any = true }
        }
        if (any) { lastBlasts = emptyList(); snap() }
        return any
    }

    private fun spreadChocolate(before: Int) {
        if (before == 0) return
        if (chocCount() < before) return
        val cand = (0 until size).filter { choc[it] }.flatMap { neighbours(it) }
            .filter { slot(it) && pieces[it]?.kind == Kind.PLAIN && !locks[it] }.distinct().sorted()
        if (cand.isEmpty()) return
        val i = cand[((hash(level.seed + moveNo * 131L) ushr 1) % cand.size).toInt()]
        pieces[i] = null; choc[i] = true
        lastPopped = emptyList(); lastBlasts = emptyList()
        snap()
    }

    private fun shuffle() {
        val idx = (0 until size).filter { pieces[it]?.kind == Kind.PLAIN && !locks[it] }
        var t = 0
        do {
            val ps = idx.map { pieces[it]!! }.sortedBy { hash(it.id * 7L + t) }
            idx.forEachIndexed { k, i -> pieces[i] = ps[k] }
            t++
        } while ((runs().isNotEmpty() || findMove() == null) && t < 50)
        lastPopped = emptyList(); lastBlasts = emptyList()
        snap()
    }

    private fun snap(spawn: Map<Int, Int> = emptyMap()) {
        val m = mutableMapOf<Int, Pair<Int, Piece>>()
        for (i in 0 until size) pieces[i]?.let { m[it.id] = i to it }
        frames += Frame(m, spawn, lastPopped, lastBlasts, glaze.copyOf(), crates.copyOf(), choc.copyOf(), locks.copyOf())
        lastPopped = emptyList(); lastBlasts = emptyList()
    }

    fun current(): Frame {
        val m = mutableMapOf<Int, Pair<Int, Piece>>()
        for (i in 0 until size) pieces[i]?.let { m[it.id] = i to it }
        return Frame(m, emptyMap(), emptyList(), emptyList(), glaze.copyOf(), crates.copyOf(), choc.copyOf(), locks.copyOf())
    }

    // ---- goals ------------------------------------------------------------------------

    fun left(g: Goal): Int = when (g) {
        is Goal.Collect -> (g.n - collected[g.color]).coerceAtLeast(0)
        is Goal.Glaze -> glazeLeft.coerceAtLeast(0)
        is Goal.Crates -> crates.count { it > 0 }
        is Goal.Choc -> chocCount()
        is Goal.Bags -> (g.n - bagsDone).coerceAtLeast(0)
    }

    fun won() = level.goals.all { left(it) == 0 }
    fun lost() = !won() && movesLeft <= 0

    /** One to three stars by the moves left. */
    fun stars(): Int {
        val f = movesLeft.toDouble() / level.moves
        return when { f >= 0.3 -> 3; f >= 0.12 -> 2; else -> 1 }
    }

    // ---- undo -------------------------------------------------------------------------

    data class Saved(val pieces: Array<Piece?>, val glaze: IntArray, val crates: IntArray, val choc: BooleanArray, val locks: BooleanArray,
                     val drawn: IntArray, val nextId: Int, val moves: Int, val bagsSpawned: Int, val bagsDone: Int,
                     val collected: IntArray, val glazeLeft: Int, val cratesLeft: Int, val moveNo: Int)

    fun save() = Saved(pieces.copyOf(), glaze.copyOf(), crates.copyOf(), choc.copyOf(), locks.copyOf(), drawn.copyOf(), nextId, movesLeft,
        bagsSpawned, bagsDone, collected.copyOf(), glazeLeft, cratesLeft, moveNo)

    fun restore(s: Saved) {
        pieces = s.pieces.copyOf(); glaze = s.glaze.copyOf(); crates = s.crates.copyOf(); choc = s.choc.copyOf(); locks = s.locks.copyOf()
        drawn = s.drawn.copyOf(); nextId = s.nextId; movesLeft = s.moves; bagsSpawned = s.bagsSpawned; bagsDone = s.bagsDone
        collected = s.collected.copyOf(); glazeLeft = s.glazeLeft; cratesLeft = s.cratesLeft; moveNo = s.moveNo
    }
}
