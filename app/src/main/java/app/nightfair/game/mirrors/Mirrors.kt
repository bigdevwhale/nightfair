package app.nightfair.game.mirrors

import app.nightfair.game.Curve
import app.nightfair.game.Mechanic
import app.nightfair.game.Schedule
import kotlin.random.Random

/**
 * The hall of mirrors: push mirrors and crates so the moonbeam reaches every crystal.
 *
 * A level is built backwards: first a hall where the beam already lights every crystal, then the pet walks
 * around *pulling* things out of place. Every pull is a push played in reverse, so each level can be solved,
 * and the number of steps it took is the par for three stars.
 */
object MirrorRules {
    val schedule = Schedule(listOf(
        Mechanic("beam", 1, "Лунный луч", "Moonbeam", "Толкайте зеркало, чтобы лунный луч дошёл до кристалла. Нажмите на клетку, и питомец дойдёт туда сам.", "Push the mirror so the moonbeam reaches the crystal. Tap a cell and your pet walks there."),
        Mechanic("turns", 5, "Ломаный луч", "Bent beam", "Зеркал больше: луч должен повернуть несколько раз.", "More mirrors: the beam has to turn several times."),
        Mechanic("crate", 12, "Ящики", "Crates", "Ящик загораживает луч. Отодвиньте его с дороги.", "A crate blocks the beam. Push it out of the way."),
        Mechanic("two", 20, "Два кристалла", "Two crystals", "Луч проходит сквозь кристалл, так что один луч может зажечь несколько.", "The beam passes through a crystal, so one beam can light several."),
        Mechanic("turn", 34, "Поворотные зеркала", "Swivel mirrors", "Зеркало на круглой подставке можно повернуть: встаньте рядом и нажмите на него.", "A mirror on a round stand can be turned: stand next to it and tap it."),
        Mechanic("moons", 52, "Две луны", "Two moons", "Два фонаря – два луча. Нужно, чтобы оба дошли до своих кристаллов.", "Two lanterns, two beams. Both have to reach their crystals."),
        Mechanic("decoy", 78, "Лишние зеркала", "Spare mirrors", "Не все зеркала нужны. Лишние лучше убрать в сторону.", "Not every mirror is needed. Keep the spare ones out of the way."),
        Mechanic("hall", 110, "Большой зал", "Grand hall", "Залы становятся просторнее, а путь луча длиннее.", "The halls grow and the beam's path gets longer."),
        Mechanic("maze", 150, "Закоулки", "Back corridors", "Больше стен и узких проходов.", "More walls and narrow passages."),
        Mechanic("mix", 200, "Ярмарочная смесь", "Fair mix", "Дальше всё вперемешку.", "From here everything mixes."),
    ))
}

enum class Obj { CRATE, MIRROR_S, MIRROR_B } // S = "/", B = "\"

data class Thing(val id: Int, val obj: Obj, val swivel: Boolean = false)

data class Lamp(val cell: Int, val dx: Int, val dy: Int)

data class MirrorLevel(
    val number: Int,
    val w: Int, val h: Int,
    val walls: Set<Int>,
    val lamps: List<Lamp>,
    val crystals: Set<Int>,
    val things: Map<Int, Thing>,
    val solved: Map<Int, Thing>,
    val player: Int,
    val par: Int,
    val intro: Mechanic?,
) {
    companion object {
        fun of(number: Int): MirrorLevel {
            // past the last chosen hall the late ones come round again, hundreds of levels later
            val from = if (number <= Halls.COUNT) number else Halls.COUNT - 399 + (number - Halls.COUNT - 1) % 400
            val hall = candidate(from, Halls.salt(from)) ?: error("no hall for $number")
            return hall.copy(number = number, par = Halls.par(from), intro = MirrorRules.schedule.introAt(number))
        }

        /** The hall that one seed gives for a level, or null when the seed does not work out. */
        fun candidate(number: Int, salt: Int): MirrorLevel? {
            val s = MirrorRules.schedule
            return build(number, Curve.of(number, s), s, Curve.rng("mirrors", number, salt))
        }

        private fun build(number: Int, d: Double, s: Schedule, r: Random): MirrorLevel? {
            val grand = s.uses("hall", number, r, 0.5)
            val w = if (grand) 8 + r.nextInt(2) else Curve.lerpI(6, 8, d) + r.nextInt(2)
            val h = if (grand) 9 + r.nextInt(2) else Curve.lerpI(6, 9, d) + r.nextInt(2)
            val walls = mutableSetOf<Int>()
            for (y in 0 until h) for (x in 0 until w) if (x == 0 || y == 0 || x == w - 1 || y == h - 1) walls += y * w + x
            val inner = if (s.uses("maze", number, r, 0.5)) Curve.lerpI(3, 9, d) else Curve.lerpI(0, 4, d)
            repeat(inner) {
                val x = 2 + r.nextInt(maxOf(1, w - 4)); val y = 2 + r.nextInt(maxOf(1, h - 4))
                walls += y * w + x
                if (r.nextBoolean() && x + 1 < w - 1) walls += y * w + x + 1
            }
            fun floor(i: Int) = i in 0 until w * h && i !in walls
            if (!connected(w, h, walls)) return null

            val lamps = mutableListOf<Lamp>()
            val crystals = mutableSetOf<Int>()
            val fixed = mutableSetOf<Int>() // lamps and crystals: they never move
            val path = mutableSetOf<Int>()   // cells the beams cross in the solved hall
            val solved = mutableMapOf<Int, Thing>()
            var id = 1
            val nBeams = if (s.uses("moons", number, r, 0.35)) 2 else 1
            val turns = when { number < 5 -> 1; else -> Curve.lerpI(1, 4, d) + (if (r.nextDouble() < 0.3) 1 else 0) }
            val nCrystals = if (s.uses("two", number, r, 0.45)) 2 else 1
            repeat(nBeams) { beam ->
                // a lamp on a floor cell next to a wall, shining into the room
                val starts = (0 until w * h).filter { floor(it) && it !in fixed && it !in path && it !in solved }.flatMap { c ->
                    listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).filter { (dx, dy) -> !floor(c - dx - dy * w) && floor(c + dx + dy * w) }.map { c to it }
                }
                if (starts.isEmpty()) return null
                val (c0, dir) = starts[r.nextInt(starts.size)]
                var (dx, dy) = dir
                lamps += Lamp(c0, dx, dy); fixed += c0
                var x = c0 % w; var y = c0 / w
                val beamCells = mutableListOf<Int>()
                for (t in 0..turns) {
                    val len = 2 + r.nextInt(3)
                    var k = 0
                    while (k < len) {
                        val nx = x + dx; val ny = y + dy
                        val ni = ny * w + nx
                        if (!floor(ni) || ni in fixed || ni in solved || ni in path) break
                        x = nx; y = ny; beamCells += ni; path += ni; k++
                    }
                    if (k == 0) return null
                    if (t < turns) {
                        // the last cell walked gets a mirror that turns the beam
                        val here = y * w + x
                        path -= here; beamCells.removeAt(beamCells.size - 1)
                        val left = r.nextBoolean()
                        val (ndx, ndy) = if (left) dy to -dx else -dy to dx
                        // "/" sends (dx,dy) to (-dy,-dx); "\" sends it to (dy,dx)
                        val obj = if (-dy == ndx && -dx == ndy) Obj.MIRROR_S else Obj.MIRROR_B
                        solved[here] = Thing(id++, obj, swivel = s.uses("turn", number, r, 0.35))
                        dx = ndx; dy = ndy
                    }
                }
                // crystals along the last stretch (and one more earlier when there are two)
                val last = beamCells.takeLast(3)
                if (last.isEmpty()) return null
                val tip = last.last()
                path -= tip; crystals += tip; fixed += tip
                if (nCrystals == 2 && beam == 0) {
                    val mid = beamCells.dropLast(1).filter { it !in solved }.let { if (it.size > 2) it[it.size / 2] else null } ?: return null
                    path -= mid; crystals += mid; fixed += mid
                }
            }
            // crates and spare mirrors, off the beam in the solved hall
            val offPath = (0 until w * h).filter { floor(it) && it !in fixed && it !in path && it !in solved && !corner(it, w, ::floor) }.shuffled(r)
            val nCrates = if (s.uses("crate", number, r, 0.6)) Curve.lerpI(1, 3, d) else 0
            val nDecoy = if (s.uses("decoy", number, r, 0.4)) 1 + (if (d > 0.6) 1 else 0) else 0
            var k = 0
            repeat(nCrates) { if (k < offPath.size) solved[offPath[k++]] = Thing(id++, Obj.CRATE) }
            repeat(nDecoy) { if (k < offPath.size) solved[offPath[k++]] = Thing(id++, if (r.nextBoolean()) Obj.MIRROR_S else Obj.MIRROR_B) }

            val hall = MirrorLevel(number, w, h, walls, lamps, crystals, solved, solved, -1, 0, s.introAt(number))
            // the player starts somewhere free in the solved hall
            val freeCells = (0 until w * h).filter { floor(it) && it !in fixed && it !in solved }
            if (freeCells.isEmpty()) return null
            var player = freeCells[r.nextInt(freeCells.size)]
            val game = MirrorGame(hall.copy(player = player))
            if (!game.won()) return null

            // scramble by pulling
            val pulls = Curve.lerpI(3, 22, d) + solved.size
            var steps = 0
            var done = 0
            var guard = 0
            val moved = mutableSetOf<Int>()
            while (done < pulls && guard++ < pulls * 30) {
                val reach = game.reachable()
                val options = mutableListOf<Triple<Int, Int, Int>>() // stand, dx, dy: pull the thing at stand+d to stand, walking to stand-d
                for (p in reach.keys) for ((ddx, ddy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val o = p + ddx + ddy * w
                    val back = p - ddx - ddy * w
                    if (game.things[o] != null && game.free(back)) options += Triple(p, ddx, ddy)
                }
                if (options.isEmpty()) break
                // prefer pulling things that haven't moved yet, so every mirror leaves its place
                val pick = options.filter { game.things[it.first + it.second + it.third * w]!!.id !in moved }.ifEmpty { options }
                val (p, ddx, ddy) = pick[r.nextInt(pick.size)]
                steps += reach[p]!!
                val o = p + ddx + ddy * w
                val t = game.things.remove(o)!!
                game.things[p] = t
                game.player = p - ddx - ddy * w
                steps += 1
                moved += t.id
                // keep pulling the same way now and then: long slides make better puzzles
                if (r.nextDouble() < 0.4) {
                    val o2 = p; val p2 = game.player; val back2 = p2 - ddx - ddy * w
                    if (game.free(back2)) { val t2 = game.things.remove(o2)!!; game.things[p2] = t2; game.player = back2; steps += 1 }
                }
                // a swivel mirror next to the player may get turned the wrong way: played forward, the player
                // stands right there at that moment and can turn it back
                for (nb in listOf(game.player - 1, game.player + 1, game.player - w, game.player + w)) {
                    val t3 = game.things[nb] ?: continue
                    if (t3.swivel && r.nextDouble() < 0.5) { game.things[nb] = t3.copy(obj = if (t3.obj == Obj.MIRROR_S) Obj.MIRROR_B else Obj.MIRROR_S); steps += 1 }
                }
                done++
            }
            if (game.won()) return null
            if (moved.size < minOf(2, solved.count { it.value.obj != Obj.CRATE })) return null
            player = game.player
            return hall.copy(things = game.things.toMap(), player = player, par = maxOf(steps, 3))
        }

        /** A cell in a corner (two walls at right angles) would trap anything pushed into it. */
        private fun corner(i: Int, w: Int, floor: (Int) -> Boolean): Boolean {
            val l = !floor(i - 1); val rr = !floor(i + 1); val u = !floor(i - w); val dn = !floor(i + w)
            return (l || rr) && (u || dn)
        }

        private fun connected(w: Int, h: Int, walls: Set<Int>): Boolean {
            val floor = (0 until w * h).filter { it !in walls }
            if (floor.isEmpty()) return false
            val seen = mutableSetOf(floor[0]); val q = ArrayDeque(listOf(floor[0]))
            while (q.isNotEmpty()) {
                val c = q.removeFirst()
                for (n in listOf(c - 1, c + 1, c - w, c + w)) if (n !in walls && n in 0 until w * h && seen.add(n)) q += n
            }
            return seen.size == floor.size
        }
    }
}

class MirrorGame(val level: MirrorLevel) {
    val w = level.w
    val h = level.h
    var things = level.things.toMutableMap()
    var player = level.player
    var moves = 0
    private val history = ArrayDeque<Triple<Map<Int, Thing>, Int, Int>>()

    fun wall(i: Int) = i !in 0 until w * h || i in level.walls
    fun fixed(i: Int) = level.lamps.any { it.cell == i } || i in level.crystals
    fun free(i: Int) = !wall(i) && !fixed(i) && things[i] == null

    /** The cells each beam crosses, in order, with the crystals they light. */
    fun beams(): List<List<Int>> = level.lamps.map { lamp ->
        val out = mutableListOf<Int>()
        var x = lamp.cell % w; var y = lamp.cell / w
        var dx = lamp.dx; var dy = lamp.dy
        var guard = 0
        while (guard++ < w * h * 4) {
            x += dx; y += dy
            val i = y * w + x
            if (x !in 0 until w || y !in 0 until h || i in level.walls) break
            if (level.lamps.any { it.cell == i }) break
            out += i
            val t = things[i]
            if (t != null) {
                when (t.obj) {
                    Obj.CRATE -> break
                    Obj.MIRROR_S -> { val nd = -dy to -dx; dx = nd.first; dy = nd.second }
                    Obj.MIRROR_B -> { val nd = dy to dx; dx = nd.first; dy = nd.second }
                }
            }
        }
        out
    }

    fun lit(): Set<Int> = beams().flatten().filter { it in level.crystals }.toSet()
    fun won() = lit().containsAll(level.crystals)

    /** Where the player can walk without pushing anything, with the number of steps. */
    fun reachable(): Map<Int, Int> {
        val dist = mutableMapOf(player to 0)
        val q = ArrayDeque(listOf(player))
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            for (n in listOf(c - 1, c + 1, c - w, c + w)) {
                if (kotlin.math.abs(n % w - c % w) + kotlin.math.abs(n / w - c / w) != 1) continue
                if (free(n) && n !in dist) { dist[n] = dist[c]!! + 1; q += n }
            }
        }
        return dist
    }

    fun pathTo(target: Int): List<Int>? {
        val prev = mutableMapOf<Int, Int>()
        val q = ArrayDeque(listOf(player)); val seen = mutableSetOf(player)
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (c == target) {
                val out = mutableListOf<Int>(); var k = c
                while (k != player) { out += k; k = prev[k]!! }
                return out.reversed()
            }
            for (n in listOf(c - 1, c + 1, c - w, c + w)) {
                if (kotlin.math.abs(n % w - c % w) + kotlin.math.abs(n / w - c / w) != 1) continue
                if (free(n) && seen.add(n)) { prev[n] = c; q += n }
            }
        }
        return null
    }

    /** One step; pushes what is in the way if the cell behind it is free. Returns whether the player moved. */
    fun step(dx: Int, dy: Int): Boolean {
        val to = player + dx + dy * w
        if ((player % w) + dx !in 0 until w) return false
        val t = things[to]
        if (t != null) {
            val beyond = to + dx + dy * w
            if (!free(beyond) || (to % w) + dx !in 0 until w) return false
            remember()
            things.remove(to); things[beyond] = t
            player = to; moves++
            return true
        }
        if (!free(to)) return false
        remember()
        player = to; moves++
        return true
    }

    /** Turns a swivel mirror next to the player. */
    fun turn(cell: Int): Boolean {
        val t = things[cell] ?: return false
        if (!t.swivel || kotlin.math.abs(cell % w - player % w) + kotlin.math.abs(cell / w - player / w) != 1) return false
        remember()
        things[cell] = t.copy(obj = if (t.obj == Obj.MIRROR_S) Obj.MIRROR_B else Obj.MIRROR_S)
        moves++
        return true
    }

    private fun remember() { history.addLast(Triple(things.toMap(), player, moves)); if (history.size > 500) history.removeFirst() }

    fun canUndo() = history.isNotEmpty()
    fun undo() { val (t, p, m) = history.removeLastOrNull() ?: return; things = t.toMutableMap(); player = p; moves = m }
    fun restart() { history.clear(); things = level.things.toMutableMap(); player = level.player; moves = 0 }

    fun stars(): Int = when { moves <= level.par -> 3; moves <= level.par * 1.6 + 4 -> 2; else -> 1 }
}
