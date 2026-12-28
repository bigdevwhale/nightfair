package app.nightfair

import app.nightfair.game.Curve
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.mirrors.MirrorRules
import app.nightfair.game.mirrors.Obj
import org.junit.Test
import java.io.File

/** What a hall must ask of the player at its level. Used to choose the halls and to check the chosen ones. */
object HallRules {
    /** The fewest pushes and turns a hall may be solved in: two at first, about eleven far on, fewer on breathers. */
    fun least(n: Int): Int = when {
        n <= 2 -> 1
        n < 5 -> 2
        else -> Curve.lerpI(3, 11, Curve.of(n, MirrorRules.schedule))
    }

    /** How many of [least]'s pushes are missing or to spare, and how many things stand there for nothing. 0 is right. */
    fun miss(l: MirrorLevel, way: HallWay): Int {
        val n = l.number
        val lo = least(n)
        var bad = maxOf(0, lo - way.pushes) * 3 + maxOf(0, way.pushes - lo - 2)
        val things = l.things.values
        // the light has to turn at least twice once bent beams are in
        if (n >= 5 && way.lit.size < 2) bad += 3
        // a crate that is never in the way is only furniture
        if (things.any { it.obj == Obj.CRATE } && things.none { it.obj == Obj.CRATE && it.id in way.moved }) bad += 3
        val idle = things.count { it.id !in way.moved && it.id !in way.lit }
        bad += 2 * maxOf(0, idle - if (MirrorRules.schedule.has("decoy", n)) 1 else 0)
        when (MirrorRules.schedule.introAt(n)?.id) {
            "crate" -> if (things.none { it.obj == Obj.CRATE }) bad += 9
            "turn" -> if (things.none { it.swivel && it.id in way.moved }) bad += 9
            "moons" -> if (l.lamps.size < 2) bad += 9
            "decoy" -> if (idle == 0) bad += 3
        }
        return bad
    }

    /** Steps for three stars: the way with the fewest pushes, with a little room to wander. */
    fun par(way: HallWay) = way.steps + way.steps / 4 + 2
}

/** Chooses the halls and writes game/mirrors/Halls.kt: `./gradlew :app:testDebugUnitTest -Phalls --tests '*MakeHalls*'`. Not a test. */
class MakeHalls {
    @Test fun make() {
        val count = 1000
        val picks = (1..count).toList().parallelStream().map { n ->
            var best: Triple<Int, HallWay, Int>? = null
            for (salt in 0 until 6000) {
                val l = MirrorLevel.candidate(n, salt) ?: continue
                val way = HallSolver(l).solve(20_000) ?: continue
                val miss = HallRules.miss(l, way)
                if (best == null || miss < best!!.third) best = Triple(salt, way, miss)
                if (miss == 0) break
            }
            best!!
        }.toList()
        val report = StringBuilder()
        for ((i, p) in picks.withIndex()) report.appendLine("${i + 1} salt=${p.first} pushes=${p.second.pushes} least=${HallRules.least(i + 1)} steps=${p.second.steps} miss=${p.third}")
        File("build/halls.txt").writeText(report.toString())
        val rows = picks.map { it.first.toString(36) + "." + HallRules.par(it.second).toString(36) }.chunked(20).joinToString("\n") { "        " + it.joinToString(" ") }
        File("src/main/java/app/nightfair/game/mirrors/Halls.kt").writeText("""package app.nightfair.game.mirrors

/**
 * The halls chosen for each level: the seed that builds the hall and the steps for three stars, both in base 36.
 * Seeds are chosen on a computer with a solver, so that no hall falls to a push or two by accident.
 * Written by the MakeHalls test; do not edit. Any change to the generator in Mirrors.kt needs a new table.
 */
internal object Halls {
    const val COUNT = $count
    private val rows by lazy { TABLE.trim().split(Regex("\\s+")) }
    fun salt(n: Int) = rows[n - 1].substringBefore('.').toInt(36)
    fun par(n: Int) = rows[n - 1].substringAfter('.').toInt(36)

    private const val TABLE = ${"\"\"\""}
$rows
    ${"\"\"\""}
}
""")
    }
}
