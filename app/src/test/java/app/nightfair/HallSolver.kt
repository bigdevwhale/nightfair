package app.nightfair

import app.nightfair.game.mirrors.MirrorGame
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.mirrors.Obj
import app.nightfair.game.mirrors.Thing

/** The way out of a hall with the fewest pushes and turns, and what it takes. */
class HallWay(
    val pushes: Int,
    /** Steps the pet takes on this way, walking included. */
    val steps: Int,
    /** Ids of the things pushed or turned. */
    val moved: Set<Int>,
    /** Ids of the mirrors the light bounces off at the end. */
    val lit: Set<Int>,
    /** Every push or turn in order: the cell of the thing before it and after it (the same cell for a turn). */
    val moves: List<Pair<Int, Int>>,
    /** Where the pet stands for each of [moves]. */
    val stands: List<Int>,
)

/**
 * Searches a hall breadth-first by pushes. A state is where everything stands plus the part of the floor the pet can
 * walk to; mirrors of one kind are interchangeable. Null when there is no way within [cap] states.
 */
class HallSolver(private val l: MirrorLevel) {
    private val w = l.w
    private val n = l.w * l.h
    private val things = l.things.entries.sortedBy { it.value.id }.map { it.key to it.value }
    private val still = BooleanArray(n) { it in l.walls || it in l.crystals || l.lamps.any { p -> p.cell == it } }
    private val dirs = intArrayOf(1, -1, w, -w)
    private val dist = IntArray(n)
    private val queue = IntArray(n)
    private val at = IntArray(n)

    /** pos*8 + kind: 0 crate, 1 "/", 2 "\", 3 swivel "/", 4 swivel "\" */
    private class Node(val s: IntArray, val player: Int, val prev: Node?, val pushes: Int, val steps: Int)

    private fun code(c: Int, t: Thing) = c * 8 + when (t.obj) { Obj.CRATE -> 0; Obj.MIRROR_S -> if (t.swivel) 3 else 1; Obj.MIRROR_B -> if (t.swivel) 4 else 2 }

    private fun place(s: IntArray) { at.fill(-1); for (k in s.indices) at[s[k] / 8] = k }

    private fun walk(from: Int): Int {
        dist.fill(-1); dist[from] = 0; queue[0] = from
        var a = 0; var b = 1; var least = from
        while (a < b) {
            val c = queue[a++]; if (c < least) least = c
            for (d in dirs) { val m = c + d; if (!still[m] && at[m] < 0 && dist[m] < 0) { dist[m] = dist[c] + 1; queue[b++] = m } }
        }
        return least
    }

    private fun won(s: IntArray, hit: MutableSet<Int>? = null): Boolean {
        val lit = HashSet<Int>()
        for (lamp in l.lamps) {
            var c = lamp.cell; var dx = lamp.dx; var dy = lamp.dy; var guard = 0
            while (guard++ < n * 4) {
                c += dx + dy * w
                if (c in l.walls || l.lamps.any { it.cell == c }) break
                if (c in l.crystals) lit += c
                val k = at[c]; if (k < 0) continue
                val kind = s[k] % 8
                if (kind == 0) break
                hit?.add(things[k].second.id)
                if (kind == 1 || kind == 3) { val t = -dy; dy = -dx; dx = t } else { val t = dy; dy = dx; dx = t }
            }
        }
        return lit.size == l.crystals.size
    }

    private fun key(s: IntArray, least: Int): String {
        val c = CharArray(s.size + 1); val o = s.sortedArray()
        for (i in o.indices) c[i] = o[i].toChar()
        c[s.size] = least.toChar()
        return String(c)
    }

    fun solve(cap: Int): HallWay? {
        val s0 = IntArray(things.size) { code(things[it].first, things[it].second) }
        val q = ArrayDeque<Node>(); val seen = HashSet<String>()
        place(s0); q += Node(s0, l.player, null, 0, 0); seen += key(s0, walk(l.player))
        while (q.isNotEmpty()) {
            val node = q.removeFirst()
            place(node.s)
            if (won(node.s)) return way(node)
            if (seen.size > cap) return null
            walk(node.player)
            val reach = dist.copyOf()
            for (k in node.s.indices) for (d in dirs) {
                val c = node.s[k] / 8; val kind = node.s[k] % 8
                val stand = c - d
                if (still[stand] || reach[stand] < 0) continue
                val beyond = c + d
                if (!still[beyond] && at[beyond] < 0) add(node, k, beyond * 8 + kind, c, reach[stand], q, seen)
                if (kind >= 3) add(node, k, c * 8 + (7 - kind), stand, reach[stand], q, seen)
            }
        }
        return null
    }

    private fun add(node: Node, k: Int, code: Int, player: Int, walked: Int, q: ArrayDeque<Node>, seen: HashSet<String>) {
        val s = node.s.copyOf(); s[k] = code
        place(s)
        if (seen.add(key(s, walk(player)))) q += Node(s, player, node, node.pushes + 1, node.steps + walked + 1)
        place(node.s)
    }

    private fun way(end: Node): HallWay {
        val hit = mutableSetOf<Int>(); place(end.s); won(end.s, hit)
        val moved = mutableSetOf<Int>()
        val moves = mutableListOf<Pair<Int, Int>>(); val stands = mutableListOf<Int>()
        var a: Node = end
        while (a.prev != null) { val b = a.prev!!; for (k in a.s.indices) if (a.s[k] != b.s[k]) { moved += things[k].second.id; moves += b.s[k] / 8 to a.s[k] / 8; stands += if (b.s[k] / 8 == a.s[k] / 8) a.player else 2 * (b.s[k] / 8) - a.s[k] / 8 }; a = b }
        return HallWay(end.pushes, end.steps, moved, hit, moves.reversed(), stands.reversed())
    }
}
