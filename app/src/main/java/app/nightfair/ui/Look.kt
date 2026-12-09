package app.nightfair.ui

import app.nightfair.R
import app.nightfair.data.Tent

/**
 * How things look, so the games don't get stale: every tent has four backdrops and the pieces come in sets.
 * The backdrop turns every 20 shows and the piece set every 30, and both shift when the fair moves to a new town,
 * so a player who sticks to one tent still sees it change every few days.
 */
object Look {
    private val BACKS = mapOf(
        Tent.CARAMEL to listOf(R.drawable.bg_caramel_0, R.drawable.bg_caramel_1, R.drawable.bg_caramel_2, R.drawable.bg_caramel_3),
        Tent.GALLERY to listOf(R.drawable.bg_gallery_0, R.drawable.bg_gallery_1, R.drawable.bg_gallery_2, R.drawable.bg_gallery_3),
        Tent.BALLOONS to listOf(R.drawable.bg_balloons_0, R.drawable.bg_balloons_1, R.drawable.bg_balloons_2, R.drawable.bg_balloons_3),
        Tent.MIRRORS to listOf(R.drawable.bg_mirrors_0, R.drawable.bg_mirrors_1, R.drawable.bg_mirrors_2, R.drawable.bg_mirrors_3),
        Tent.WAGONS to listOf(R.drawable.bg_wagons_0, R.drawable.bg_wagons_1, R.drawable.bg_wagons_2, R.drawable.bg_wagons_3),
        Tent.GARLANDS to listOf(R.drawable.bg_garlands_0, R.drawable.bg_garlands_1, R.drawable.bg_garlands_2, R.drawable.bg_garlands_3),
        Tent.FLAGS to listOf(R.drawable.bg_flags_0, R.drawable.bg_flags_1, R.drawable.bg_flags_2, R.drawable.bg_flags_3),
    )

    fun backdrop(t: Tent, town: Int, level: Int): Int {
        val list = BACKS[t] ?: return R.drawable.bg_night
        return list[(town + (level - 1) / 20) % list.size]
    }

    private fun set(town: Int, level: Int, n: Int) = (town + (level - 1) / 30) % n

    private val SWEET_SETS = listOf(
        listOf(R.drawable.sweet_0, R.drawable.sweet_1, R.drawable.sweet_2, R.drawable.sweet_3, R.drawable.sweet_4, R.drawable.sweet_5, R.drawable.sweet_6, R.drawable.sweet_7),
        listOf(R.drawable.sweetb_0, R.drawable.sweetb_1, R.drawable.sweetb_2, R.drawable.sweetb_3, R.drawable.sweetb_4, R.drawable.sweetb_5, R.drawable.sweetb_6, R.drawable.sweetb_7),
        listOf(R.drawable.sweetc_0, R.drawable.sweetc_1, R.drawable.sweetc_2, R.drawable.sweetc_3, R.drawable.sweetc_4, R.drawable.sweetc_5, R.drawable.sweetc_6, R.drawable.sweetc_7),
    )

    /** Six sweets, then the crate and the chocolate. */
    fun sweets(town: Int, level: Int) = SWEET_SETS[set(town, level, SWEET_SETS.size)]

    private val LANTERN_SETS = listOf(
        listOf(R.drawable.lantern_0, R.drawable.lantern_1, R.drawable.lantern_2, R.drawable.lantern_3, R.drawable.lantern_4, R.drawable.lantern_5, R.drawable.lantern_6, R.drawable.lantern_7),
        listOf(R.drawable.lanternb_0, R.drawable.lanternb_1, R.drawable.lanternb_2, R.drawable.lanternb_3, R.drawable.lanternb_4, R.drawable.lanternb_5, R.drawable.lanternb_6, R.drawable.lanternb_7),
        listOf(R.drawable.lanternc_0, R.drawable.lanternc_1, R.drawable.lanternc_2, R.drawable.lanternc_3, R.drawable.lanternc_4, R.drawable.lanternc_5, R.drawable.lanternc_6, R.drawable.lanternc_7),
    )

    /** Six lanterns, then the stone and the ice. */
    fun lanterns(town: Int, level: Int) = LANTERN_SETS[set(town, level, LANTERN_SETS.size)]

    /** A hall of mirrors: its floor, its walls and its crates. */
    data class Hall(val floor: Int, val wall: Int, val crate: Int)

    private val HALLS = listOf(
        Hall(R.drawable.mirror_0, R.drawable.mirror_1, R.drawable.mirror_2),
        Hall(R.drawable.hallb_0, R.drawable.hallb_1, R.drawable.hallb_2),
        Hall(R.drawable.hallc_0, R.drawable.hallc_1, R.drawable.hallc_2),
        Hall(R.drawable.hallb_3, R.drawable.mirror_1, R.drawable.hallb_2),
        Hall(R.drawable.hallc_3, R.drawable.hallc_1, R.drawable.mirror_2),
    )

    fun hall(town: Int, level: Int) = HALLS[set(town, level, HALLS.size)]

    /** The wagon's colours: body, floor and crate woods. */
    data class Wagon(val body: Long, val floor: Long, val woods: List<Long>)

    private val WAGONS = listOf(
        Wagon(0xFF3B2A22, 0xFF5A4334, listOf(0xFFA9784A, 0xFF8C6A4A, 0xFFB98F5E, 0xFF7E5F43)),
        Wagon(0xFF2E3A4A, 0xFF4A5566, listOf(0xFFB0473A, 0xFFD4A256, 0xFF7A9A6A, 0xFF5E7FA0)),
        Wagon(0xFF4A2E3E, 0xFF5E4452, listOf(0xFFE2CFA6, 0xFFB98F5E, 0xFF8E6A86, 0xFF6E8A7E)),
        Wagon(0xFF2F3B33, 0xFF4B5A4E, listOf(0xFFC9A15A, 0xFF9C6B45, 0xFF7E8E6A, 0xFFB5876A)),
    )

    fun wagon(town: Int, level: Int) = WAGONS[set(town, level, WAGONS.size)]

    private val TOWNS = listOf(R.drawable.bg_night, R.drawable.bg_town_1, R.drawable.bg_town_2, R.drawable.bg_town_3, R.drawable.bg_town_4, R.drawable.bg_town_5, R.drawable.bg_town_6)

    /** The fair square in this town: by day the first town has its morning picture, the others stay lit. */
    fun square(town: Int, day: Boolean) = if (town == 0 && day) R.drawable.bg_day else TOWNS[town % TOWNS.size]
}
