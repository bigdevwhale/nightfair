package app.nightfair

import app.nightfair.game.balloons.BalloonGame
import app.nightfair.game.balloons.BalloonLevel
import app.nightfair.game.balloons.Dir
import app.nightfair.game.gallery.GalleryGame
import app.nightfair.game.gallery.GalleryLevel
import app.nightfair.game.match.MatchGame
import app.nightfair.game.match.MatchLevel
import app.nightfair.game.mirrors.MirrorGame
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.wagons.WagonGame
import app.nightfair.game.wagons.WagonLevel
import app.nightfair.game.flags.FlagGame
import app.nightfair.game.flags.FlagLevel
import app.nightfair.game.garlands.GarlandGame
import app.nightfair.game.garlands.GarlandLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/**
 * Every tent must build hundreds of levels, and simple bots must be able to win them often enough:
 * a person plays better than these bots, so a level a bot wins now and then is fair.
 */
class LevelsTest {
    private val range = 1..400

    @Test fun wagonsAlwaysPack() {
        for (n in range) {
            val l = WagonLevel.of(n)
            val g = WagonGame(l)
            for ((id, at) in l.solution) { g.shapes[id] = l.solutionShape[id]!!; assertTrue("wagon $n crate $id", g.place(id, at.first, at.second)) }
            assertTrue("wagon $n full", g.full())
        }
        for (t in 1..12) { val l = WagonLevel.of(1000 + t, travel = true, town = t); val g = WagonGame(l)
            for ((id, at) in l.solution) { g.shapes[id] = l.solutionShape[id]!!; g.place(id, at.first, at.second) }
            assertTrue("travel $t", g.full()) }
    }

    @Test fun mirrorsStartUnsolved() {
        for (n in range) {
            val l = MirrorLevel.of(n)
            val g = MirrorGame(l)
            assertFalse("hall $n starts lit", g.won())
            // the solved hall lights everything
            val s = MirrorGame(l.copy(things = l.solved))
            assertTrue("hall $n solved", s.won())
        }
    }

    /** Every hall in the table can be solved, is not solved by accident, and its three stars can be reached. */
    @Test fun hallsAreWorthSolving() {
        (1..1000).toList().parallelStream().forEach { n ->
            val l = MirrorLevel.of(n)
            val way = HallSolver(l).solve(20_000)
            assertTrue("hall $n has a way", way != null)
            assertTrue("hall $n: ${way!!.pushes} pushes, wants ${HallRules.least(n)}", HallRules.miss(l, way) == 0)
            assertTrue("hall $n par", l.par == HallRules.par(way))
            // the same way walked in the game itself
            val g = MirrorGame(l)
            fun go(to: Int) = assertTrue("hall $n step", g.step(to % l.w - g.player % l.w, to / l.w - g.player / l.w))
            for ((k, m) in way.moves.withIndex()) {
                assertFalse("hall $n lit too early", g.won())
                g.pathTo(way.stands[k])!!.forEach { go(it) }
                if (m.first == m.second) assertTrue("hall $n turn", g.turn(m.first)) else go(m.first)
            }
            assertTrue("hall $n won in play", g.won() && g.moves == way.steps && g.stars() == 3)
        }
        // after the last one the late halls come round again under their own numbers
        for (n in listOf(1001, 1400, 1401, 5000)) assertTrue("hall $n", MirrorLevel.of(n).let { it.number == n && !MirrorGame(it).won() })
    }

    @Test fun matchBotWins() {
        val wins = mutableListOf<Boolean>()
        for (n in range step 3) {
            val g = MatchGame(MatchLevel.of(n))
            var guard = 0
            while (!g.won() && !g.lost() && guard++ < 200) {
                val m = bestMatch(g) ?: break
                g.swap(m.first, m.second)
            }
            wins += g.won()
        }
        val rate = wins.count { it } * 100 / wins.size
        println("match bot wins $rate% (${wins.size} levels)")
        assertTrue("match too hard: $rate%", rate >= 35)
    }

    private fun bestMatch(g: MatchGame): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var bestScore = -1
        val save = g.save()
        for (i in 0 until g.size) for (j in listOf(i + 1, i + g.w)) {
            if (j >= g.size || (j == i + 1 && i % g.w == g.w - 1)) continue
            if (!g.valid(i, j)) continue
            val before = g.level.goals.sumOf { g.left(it) }
            g.swap(i, j)
            val score = (before - g.level.goals.sumOf { g.left(it) }) * 10 + g.frames.size
            g.restore(save)
            if (score > bestScore) { bestScore = score; best = i to j }
        }
        return best
    }

    @Test fun balloonBotWins() {
        val wins = mutableListOf<Boolean>()
        for (n in range step 3) {
            val g = BalloonGame(BalloonLevel.of(n))
            var guard = 0
            while (!g.won() && !g.lost() && guard++ < 2000) {
                // corner strategy: prefer down and left, right if stuck, up last
                val ok = listOf(Dir.DOWN, Dir.LEFT, Dir.RIGHT, Dir.UP).firstOrNull { g.move(it) != null }
                if (ok == null) break
            }
            wins += g.won()
        }
        val rate = wins.count { it } * 100 / wins.size
        println("balloon bot wins $rate% (${wins.size} levels)")
        assertTrue("balloons too hard: $rate%", rate >= 35)
    }

    @Test fun galleryBotWins() {
        val wins = mutableListOf<Boolean>()
        for (n in range step 3) {
            val g = GalleryGame(GalleryLevel.of(n))
            var guard = 0
            while (!g.won() && !g.lost() && guard++ < 200) {
                var best = -PI / 2; var bestScore = -1
                val save = g.save()
                for (k in 0 until 90) {
                    val a = -PI + 0.15 + k * (PI - 0.3) / 89
                    val shot = g.fire(a, 15f) ?: continue
                    val score = shot.popped.size * 2 + shot.dropped.size * 3 + (if (g.won()) 100 else 0)
                    g.restore(save)
                    if (score > bestScore) { bestScore = score; best = a }
                }
                if (g.fire(best, 15f) == null) break
            }
            wins += g.won()
        }
        val rate = wins.count { it } * 100 / wins.size
        println("gallery bot wins $rate% (${wins.size} levels)")
        assertTrue("gallery too hard: $rate%", rate >= 35)
    }

    @Test fun garlandsLight() {
        val sizes = mutableMapOf<String, Int>()
        for (n in range) {
            val l = GarlandLevel.of(n)
            assertFalse("garland $n starts lit", GarlandGame(l).won())
            val g = GarlandGame(l); g.wires = l.solved.copyOf()
            assertTrue("garland $n solved lights all", g.won())
            assertTrue("garland $n taps", l.taps > l.par)
            sizes.merge("${l.w}x${l.h}/${l.dynamos.size}", 1, Int::plus)
        }
        println("garlands $sizes")
    }

    @Test fun flagsWeave() {
        val sizes = mutableMapOf<String, Int>()
        for (n in range) {
            val l = FlagLevel.of(n)
            val g = FlagGame(l)
            assertFalse("flag $n starts woven", g.won())
            for ((c, path) in l.solution.withIndex()) { assertTrue(g.begin(path[0]) == c); for (cell in path.drop(1)) assertTrue("flag $n step", g.extend(c, cell)); g.end() }
            assertTrue("flag $n solved", g.won())
            assertTrue("flag $n stars", g.stars() == 3)
            sizes.merge("${l.n}/${l.colours}", 1, Int::plus)
        }
        println("flags $sizes")
    }

}
