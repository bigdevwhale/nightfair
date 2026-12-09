package app.nightfair.game

import kotlin.math.exp
import kotlin.random.Random

/**
 * How hard a level is, shared by every tent so they all age at the same pace.
 *
 * Levels are generated from (tent, number), so a tent never runs out. What keeps months of play fresh is the
 * [Schedule] of each game: a new rule arrives at levels that spread further apart (6, 15, 30 … 360), each one
 * first shown on an easy level, then mixed in with the others.
 *
 * The difficulty climbs quickly over the first ~100 levels and then slowly, with a saw-tooth inside every ten:
 * a hard level is always followed by a breather, so a run of losses never piles up.
 */
object Curve {
    private val SAW = doubleArrayOf(-0.10, -0.04, 0.02, 0.07, -0.06, 0.01, 0.06, -0.12, 0.04, 0.12)

    /** 0 (the gentlest) … 1 (the hardest) for a level counted from 1. */
    fun of(level: Int, schedule: Schedule? = null): Double {
        val base = 0.08 + 0.80 * (1 - exp(-(level - 1) / 140.0))
        var d = base + SAW[(level - 1) % 10]
        // the level that brings a new rule teaches it: it is easy
        if (schedule != null && schedule.introAt(level) != null) d = base * 0.45
        return d.coerceIn(0.0, 1.0)
    }

    /** The random source of one level: the same tent and number always build the same level. */
    fun rng(tent: String, level: Int, salt: Int = 0): Random = Random(tent.hashCode() * 1_000_003L + level * 7919L + salt)

    /** A value between [lo] and [hi] by difficulty. */
    fun lerp(lo: Double, hi: Double, d: Double) = lo + (hi - lo) * d
    fun lerpI(lo: Int, hi: Int, d: Double) = (lo + (hi - lo) * d).toInt()
}

/** A rule of a game and the level that first brings it. */
data class Mechanic(val id: String, val at: Int, val ru: String, val en: String, val hintRu: String, val hintEn: String)

/** The order in which a game's rules arrive. */
class Schedule(val list: List<Mechanic>) {
    fun has(id: String, level: Int) = list.first { it.id == id }.at <= level
    fun introAt(level: Int) = list.firstOrNull { it.at == level && level > 1 }
    fun open(level: Int) = list.filter { it.at <= level }
    fun next(level: Int) = list.firstOrNull { it.at > level }

    /** Whether a rule that is already open shows up in this level: often right after it arrives, then now and then. */
    fun uses(id: String, level: Int, rng: Random, chance: Double = 0.45): Boolean {
        val m = list.first { it.id == id }
        if (m.at > level) return false
        if (m.at == level) return true
        if (level - m.at < 8) return rng.nextDouble() < 0.8
        return rng.nextDouble() < chance
    }
}
