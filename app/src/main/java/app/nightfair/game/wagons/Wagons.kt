package app.nightfair.game.wagons

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.random.Random

/**
 * The wagons: pack the fair's cargo into a wagon so nothing is left over and no gap rattles.
 *
 * The wagon's floor is cut into crates first and the crates are handed out mixed up, so every wagon has a way
 * to pack it. Stars go for packing without much shuffling: each crate put in counts.
 * Moving to the next town is a bigger packing job of its own.
 */
object WagonRules {
    val schedule = Schedule(listOf(
        Mechanic("pack", 1, "Погрузка", "Packing", "Перетащите ящики в фургон так, чтобы не осталось пустых мест.", "Drag the crates into the wagon so no gap is left."),
        Mechanic("cargo", 8, "Чужой груз", "Fixed cargo", "Часть груза уже стоит на месте, его не сдвинуть.", "Some cargo is already in place and can't be moved."),
        Mechanic("rotate", 16, "Поворот", "Turning", "Нажмите на ящик внизу, чтобы повернуть его.", "Tap a crate in the tray to turn it."),
        Mechanic("shape", 30, "Старые фургоны", "Old wagons", "У старых фургонов кривой пол: углы и ниши.", "Old wagons have crooked floors: corners and niches."),
        Mechanic("big", 48, "Большие ящики", "Big crates", "Ящики покрупнее и позаковыристее.", "Bigger, trickier crates."),
        Mechanic("spare", 70, "Лишний ящик", "One too many", "Один ящик лишний: он поедет в другом фургоне.", "One crate is extra: it goes in another wagon."),
        Mechanic("upright", 92, "Этой стороной вверх", "This side up", "Ящики с красной стрелкой нельзя поворачивать.", "Crates with a red arrow can't be turned."),
        Mechanic("flip", 120, "Зеркальные", "Mirror crates", "Некоторые ящики надо ещё и перевернуть: долгое нажатие переворачивает.", "Some crates also need flipping: a long press flips one."),
        Mechanic("heavy", 155, "Тяжёлое вниз", "Heavy goes low", "Тяжёлые ящики (с гирькой) должны стоять на полу фургона.", "Heavy crates (with a weight) must stand on the wagon floor."),
        Mechanic("mix", 200, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))
}

/** A crate: its cells relative to its corner, as it lies now. */
data class Crate(val id: Int, val cells: List<Pair<Int, Int>>, val upright: Boolean = false, val heavy: Boolean = false, val spare: Boolean = false, val wood: Int = 0) {
    val width get() = cells.maxOf { it.first } + 1
    val height get() = cells.maxOf { it.second } + 1
    fun rotated() = copy(cells = norm(cells.map { (x, y) -> -y to x }))
    fun flipped() = copy(cells = norm(cells.map { (x, y) -> -x to y }))
    companion object {
        fun norm(c: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
            val mx = c.minOf { it.first }; val my = c.minOf { it.second }
            return c.map { (x, y) -> x - mx to y - my }.sortedWith(compareBy({ it.second }, { it.first }))
        }
    }
}

data class WagonLevel(
    val number: Int,
    val w: Int, val h: Int,
    val outside: Set<Int>,
    val cargo: Set<Int>,
    val crates: List<Crate>,
    val solution: Map<Int, Pair<Int, Int>>, // crate id -> where its (solution-orientation) corner goes
    val solutionShape: Map<Int, Crate>,
    val travel: Boolean,
    val intro: Mechanic?,
) {
    val room get() = w * h - outside.size - cargo.size

    companion object {
        fun of(number: Int, travel: Boolean = false, town: Int = 0): WagonLevel {
            val s = WagonRules.schedule
            val d = if (travel) (0.45 + town * 0.05).coerceAtMost(0.95) else Curve.of(number, s)
            for (salt in 0 until 200) {
                val r = if (travel) Random(9_000L + town * 131 + salt) else Curve.rng("wagons", number, salt)
                build(number, d, s, r, travel, town)?.let { return it }
            }
            error("no wagon $number")
        }

        private fun build(number: Int, d: Double, s: Schedule, r: Random, travel: Boolean, town: Int): WagonLevel? {
            val lvl = if (travel) maxOf(number, 60 + town * 25) else number
            var w = Curve.lerpI(3, 7, d) + r.nextInt(2)
            var h = Curve.lerpI(3, 6, d) + r.nextInt(2)
            if (travel) { w = 7 + r.nextInt(2); h = 6 + r.nextInt(2) }
            if (lvl <= 2) { w = 3; h = 3 }
            val outside = mutableSetOf<Int>()
            if (s.uses("shape", lvl, r, 0.6) || travel) {
                // knock off corners and a niche or two
                val bites = Curve.lerpI(1, 4, d)
                repeat(bites) {
                    val corner = r.nextInt(4)
                    val bx = 1 + r.nextInt(maxOf(1, w / 3)); val by = 1 + r.nextInt(maxOf(1, h / 3))
                    for (y in 0 until by) for (x in 0 until bx) {
                        val xx = if (corner % 2 == 0) x else w - 1 - x
                        val yy = if (corner < 2) y else h - 1 - y
                        if (yy != h - 1 || corner < 2) outside += yy * w + xx // the floor row stays whole
                    }
                }
            }
            val cargo = mutableSetOf<Int>()
            if (s.uses("cargo", lvl, r, 0.5)) {
                val n = Curve.lerpI(1, 4, d)
                (0 until w * h).filter { it !in outside }.shuffled(r).take(n).forEach { cargo += it }
            }
            val free = (0 until w * h).filter { it !in outside && it !in cargo }.toMutableSet()
            if (free.size < 4 || !connected(free, w)) return null
            // cut the free floor into crates
            val maxSize = if (s.uses("big", lvl, r, 0.6)) 6 else if (d < 0.2) 3 else 4
            val minSize = 2
            val owner = mutableMapOf<Int, Int>()
            var nextPiece = 0
            val pieces = mutableMapOf<Int, MutableList<Int>>()
            fun nb(c: Int) = listOf(c - 1, c + 1, c - w, c + w).filter { it in free && (kotlin.math.abs(it % w - c % w) + kotlin.math.abs(it / w - c / w)) == 1 }
            while (owner.size < free.size) {
                val open = free.filter { it !in owner }
                // start where there's least room, so no lone cells are left behind
                val start = open.minBy { c -> nb(c).count { it !in owner } * 10 + r.nextInt(10) }
                val target = minSize + r.nextInt(maxSize - minSize + 1)
                val cells = mutableListOf(start); owner[start] = nextPiece
                while (cells.size < target) {
                    val grow = cells.flatMap { nb(it) }.filter { it !in owner }.distinct()
                    if (grow.isEmpty()) break
                    val c = grow[r.nextInt(grow.size)]
                    cells += c; owner[c] = nextPiece
                }
                pieces[nextPiece] = cells
                nextPiece++
            }
            // single cells join a neighbour
            for ((k, cells) in pieces.toMap()) if (cells.size == 1) {
                val c = cells[0]
                val into = nb(c).map { owner[it]!! }.filter { it != k }.minByOrNull { pieces[it]!!.size } ?: return null
                pieces[into]!! += c; owner[c] = into; pieces.remove(k)
            }
            if (pieces.values.any { it.size > 7 }) return null
            val canRotate = s.has("rotate", lvl) || travel
            val crates = mutableListOf<Crate>()
            val solution = mutableMapOf<Int, Pair<Int, Int>>()
            val solutionShape = mutableMapOf<Int, Crate>()
            var id = 1
            val heavyOn = s.uses("heavy", lvl, r, 0.4)
            for (cells in pieces.values) {
                val xy = cells.map { it % w to it / w }
                val mx = xy.minOf { it.first }; val my = xy.minOf { it.second }
                val shape = Crate(id, Crate.norm(xy), wood = r.nextInt(4),
                    upright = s.uses("upright", lvl, r, 0.3) && r.nextDouble() < 0.3,
                    heavy = heavyOn && xy.any { it.second == h - 1 } && r.nextDouble() < 0.35)
                solution[id] = mx to my
                solutionShape[id] = shape
                var shown = shape
                if (canRotate && !shape.upright) repeat(r.nextInt(4)) { shown = shown.rotated() }
                if (s.uses("flip", lvl, r, 0.3) && !shape.upright && r.nextDouble() < 0.35) shown = shown.flipped()
                crates += shown
                id++
            }
            if (s.uses("spare", lvl, r, 0.4) || (travel && town > 2)) {
                val size = 2 + r.nextInt(3)
                val cells = mutableListOf(0 to 0)
                while (cells.size < size) { val (x, y) = cells[r.nextInt(cells.size)]; val n = listOf(x + 1 to y, x to y + 1)[r.nextInt(2)]; if (n !in cells) cells += n }
                crates += Crate(id++, Crate.norm(cells), spare = true, wood = r.nextInt(4))
            }
            if (crates.size < 2) return null
            return WagonLevel(number, w, h, outside, cargo, crates.shuffled(r), solution, solutionShape, travel, if (travel) null else s.introAt(number))
        }

        private fun connected(cells: Set<Int>, w: Int): Boolean {
            val first = cells.first(); val seen = mutableSetOf(first); val q = ArrayDeque(listOf(first))
            while (q.isNotEmpty()) {
                val c = q.removeFirst()
                for (n in listOf(c - 1, c + 1, c - w, c + w)) if (n in cells && kotlin.math.abs(n % w - c % w) + kotlin.math.abs(n / w - c / w) == 1 && seen.add(n)) q += n
            }
            return seen.size == cells.size
        }
    }
}

class WagonGame(val level: WagonLevel) {
    val w = level.w
    val h = level.h
    /** The crates as they lie now (turned or flipped), by id. */
    var shapes = level.crates.associateBy { it.id }.toMutableMap()
    /** Placed crates: id -> corner. */
    var placed = mutableMapOf<Int, Pair<Int, Int>>()
    var placements = 0
    var hints = 0
    private val history = ArrayDeque<Pair<Map<Int, Crate>, Map<Int, Pair<Int, Int>>>>()

    fun inside(x: Int, y: Int) = x in 0 until w && y in 0 until h && (y * w + x) !in level.outside

    fun occupied(): Map<Int, Int> {
        val m = mutableMapOf<Int, Int>()
        for ((id, at) in placed) for ((cx, cy) in shapes[id]!!.cells) m[(at.second + cy) * w + at.first + cx] = id
        return m
    }

    fun fits(id: Int, x: Int, y: Int): Boolean {
        val occ = occupied()
        return shapes[id]!!.cells.all { (cx, cy) ->
            val gx = x + cx; val gy = y + cy
            inside(gx, gy) && (gy * w + gx) !in level.cargo && (occ[gy * w + gx] ?: id) == id
        }
    }

    fun place(id: Int, x: Int, y: Int): Boolean {
        if (!fits(id, x, y)) return false
        remember()
        placed[id] = x to y
        placements++
        return true
    }

    fun lift(id: Int) { if (id in placed) { remember(); placed.remove(id) } }

    fun rotate(id: Int): Boolean {
        val c = shapes[id]!!
        if (c.upright || id in placed) return false
        remember(); shapes[id] = c.rotated(); return true
    }

    fun flip(id: Int): Boolean {
        val c = shapes[id]!!
        if (c.upright || id in placed || !WagonRules.schedule.has("flip", level.number)) return false
        remember(); shapes[id] = c.flipped(); return true
    }

    /** The pet's help: one crate goes where it belongs, and whatever was in the way comes back out. */
    fun hint(): Int? {
        val id = level.solution.keys.firstOrNull { k -> placed[k] != level.solution[k] || shapes[k]!!.cells != level.solutionShape[k]!!.cells } ?: return null
        remember()
        shapes[id] = level.solutionShape[id]!!
        placed.remove(id)
        val (sx, sy) = level.solution[id]!!
        val target = shapes[id]!!.cells.map { (cx, cy) -> (sy + cy) * w + sx + cx }.toSet()
        val occ = occupied()
        target.mapNotNull { occ[it] }.toSet().forEach { placed.remove(it) }
        placed[id] = sx to sy
        hints++
        return id
    }

    fun full(): Boolean {
        val occ = occupied()
        return (0 until w * h).all { it in level.outside || it in level.cargo || it in occ }
    }

    fun heavyOk() = placed.all { (id, at) -> val c = shapes[id]!!; !c.heavy || c.cells.any { at.second + it.second == h - 1 } }

    fun won() = full() && heavyOk()

    fun stars(): Int {
        val need = level.crates.count { !it.spare }
        val extra = placements - need + hints * 2
        return when { extra <= 1 -> 3; extra <= need / 2 + 2 -> 2; else -> 1 }
    }

    private fun remember() { history.addLast(shapes.toMap() to placed.toMap()); if (history.size > 300) history.removeFirst() }
    fun canUndo() = history.isNotEmpty()
    fun undo() { val (s, p) = history.removeLastOrNull() ?: return; shapes = s.toMutableMap(); placed = p.toMutableMap() }
}
