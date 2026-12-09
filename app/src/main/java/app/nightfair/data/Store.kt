package app.nightfair.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

private val Context.store by preferencesDataStore("nightfair")

fun today() = LocalDate.now().toEpochDay()

data class PetState(val charges: Int = 2, val xp: Int = 0, val petted: Long = 0) {
    /** Friendship 1…10, from feeding, petting and help. */
    val bond get() = (1 + xp / 12).coerceAtMost(10)
    val max get() = if (bond >= 5) 4 else 3
}

enum class WishKind { WIN, STARS, FEED, HELP, ANY }

data class Wish(val guest: Int, val kind: WishKind, val tent: String?, val n: Int, val done: Int = 0, val claimed: Boolean = false) {
    val complete get() = done >= n
    val reward get() = when (kind) { WishKind.STARS -> 25; WishKind.ANY -> 20 + n * 2; WishKind.WIN -> 15 + n * 3; else -> 15 }
    fun text(): String {
        val t = tent?.let { Tent.of(it)?.title } ?: ""
        return when (kind) {
            WishKind.WIN -> L("Сыграйте $n ${plural(n, "номер", "номера", "номеров")} – «$t»", "Win $n ${if (n == 1) "show" else "shows"} at the $t")
            WishKind.STARS -> L("Три звезды – «$t»", "Three stars at the $t")
            WishKind.FEED -> L("Покормите питомцев $n ${plural(n, "раз", "раза", "раз")}", "Feed your pets $n times")
            WishKind.HELP -> L("Попросите питомца помочь", "Ask a pet for help")
            WishKind.ANY -> L("Сыграйте $n ${plural(n, "номер", "номера", "номеров")} где угодно", "Win $n shows anywhere")
        }
    }
}

fun plural(n: Int, one: String, few: String, many: String): String {
    val a = n % 100; val b = n % 10
    return when { a in 11..14 -> many; b == 1 -> one; b in 2..4 -> few; else -> many }
}

data class Settings(val haptics: Boolean = true, val sound: Boolean = true)

/**
 * Everything the fair remembers. [stars] holds, per tent, one digit (1–3) per finished level, in order:
 * its length is how far the tent has got.
 */
data class Profile(
    val stars: Map<String, String> = emptyMap(),
    val tickets: Int = 0,
    val sweets: Int = 10,
    val pets: Map<Int, PetState> = mapOf(10 to PetState()),
    val helpers: Map<String, Int> = Tent.entries.filter { it.playable }.associate { it.id to 10 },
    val town: Int = 0,
    val wishesDay: Long = 0,
    val wishes: List<Wish> = emptyList(),
    val stamps: Map<Int, Int> = emptyMap(),
    val days: List<Long> = emptyList(),
    val moonDay: Long = 0,
    val moonDone: List<String> = emptyList(),
    val moonNights: Int = 0,
    val seen: Set<String> = emptySet(),
    val greeted: Boolean = false,
    val last: String = "",
    val wins: Int = 0,
) {
    fun reached(t: Tent) = stars[t.id]?.length ?: 0
    fun next(t: Tent) = reached(t) + 1
    fun starsOf(t: Tent) = stars[t.id]?.sumOf { it - '0' } ?: 0
    fun starAt(t: Tent, level: Int) = stars[t.id]?.getOrNull(level - 1)?.let { it - '0' } ?: 0
    val totalStars get() = stars.values.sumOf { s -> s.sumOf { it - '0' } }
    val nextTown get() = Road.town(town + 1)
    val canTravel get() = totalStars >= nextTown.stars
    fun open(t: Tent, all: Boolean = false) = t.playable && (all || town >= t.town)
    /** How brightly the lantern over the gate burns: the days played out of the last seven. */
    val lantern get() = days.count { it > today() - 7 }
}

/** The rules of the fair's economy, kept apart from storage so they can be tested. */
object Book {
    fun ticketsFor(stars: Int, first: Boolean) = if (first) 3 + stars * 2 else stars

    fun finish(p: Profile, t: Tent, level: Int, stars: Int, helped: Boolean, moon: Boolean): Pair<Profile, Reward> {
        val s = p.stars[t.id] ?: ""
        val first = level == s.length + 1
        val old = s.getOrNull(level - 1)?.let { it - '0' } ?: 0
        val ns = if (first) s + stars else if (level <= s.length && stars > old) s.substring(0, level - 1) + stars + s.substring(level) else s
        var tickets = if (moon) 12 + stars * 3 else ticketsFor(stars, first)
        val sweets = if (t == Tent.CARAMEL) (if (first) 4 + stars * 2 else stars) else 0
        val day = today()
        var q = p.copy(stars = p.stars + (t.id to ns), tickets = p.tickets + tickets, sweets = p.sweets + sweets,
            days = (p.days + day).distinct().sorted().takeLast(120), last = t.id, wins = p.wins + 1)
        q = progressWishes(q) { w ->
            when (w.kind) {
                WishKind.WIN -> if (w.tent == t.id) 1 else 0
                WishKind.STARS -> if (w.tent == t.id && stars == 3) 1 else 0
                WishKind.ANY -> 1
                WishKind.HELP -> if (helped) 1 else 0
                else -> 0
            }
        }
        var rabbit = false
        if (moon) {
            val done = if (q.moonDay == day) q.moonDone else emptyList()
            val all = (done + t.id).distinct()
            q = q.copy(moonDay = day, moonDone = all)
            if (all.size == MOON_TENTS.size) {
                q = q.copy(moonNights = q.moonNights + 1)
                if (1 !in q.pets) { q = q.copy(pets = q.pets + (1 to PetState())); rabbit = true } else { q = q.copy(tickets = q.tickets + 60); tickets += 60 }
            }
        }
        return q to Reward(tickets, sweets, first, rabbit)
    }

    val MOON_TENTS = listOf(Tent.CARAMEL, Tent.GALLERY, Tent.BALLOONS, Tent.MIRRORS, Tent.WAGONS)

    /** The level a tent plays on the Great Night: a bit ahead of where the tent has got, the same for the whole night. */
    fun moonLevel(p: Profile, t: Tent) = p.next(t) + 12 + (p.moonDay % 7).toInt()

    data class Reward(val tickets: Int, val sweets: Int, val first: Boolean, val rabbit: Boolean)

    fun progressWishes(p: Profile, by: (Wish) -> Int): Profile =
        p.copy(wishes = p.wishes.map { w -> if (w.claimed || p.wishesDay != today()) w else w.copy(done = (w.done + by(w)).coerceAtMost(w.n)) })

    /** Three wishes a day from the guests of this town. */
    fun freshWishes(p: Profile, all: Boolean = false): Profile {
        val day = today()
        if (p.wishesDay == day) return p
        val r = Random(day * 31 + p.town)
        val town = Road.town(p.town)
        val tents = Tent.entries.filter { p.open(it, all) }
        val guests = town.guests.shuffled(r)
        val kinds = listOf(WishKind.WIN, WishKind.STARS, WishKind.ANY, WishKind.FEED, WishKind.HELP)
        val picked = mutableListOf<Wish>()
        val usedTents = mutableSetOf<String>()
        for (k in 0 until 3) {
            val kind = when (k) { 0 -> WishKind.WIN; 1 -> listOf(WishKind.STARS, WishKind.WIN)[r.nextInt(2)]; else -> kinds[2 + r.nextInt(3)] }
            val tent = tents.filter { it.id !in usedTents }.ifEmpty { tents }.random(r)
            usedTents += tent.id
            val n = when (kind) { WishKind.WIN -> 2 + r.nextInt(2); WishKind.ANY -> 4 + r.nextInt(3); WishKind.FEED -> 2; else -> 1 }
            picked += Wish(guests[k % guests.size], kind, if (kind == WishKind.WIN || kind == WishKind.STARS) tent.id else null, n)
        }
        return p.copy(wishesDay = day, wishes = picked)
    }

    fun claim(p: Profile, i: Int): Profile {
        val w = p.wishes.getOrNull(i) ?: return p
        if (!w.complete || w.claimed) return p
        return p.copy(wishes = p.wishes.mapIndexed { k, x -> if (k == i) x.copy(claimed = true) else x }, tickets = p.tickets + w.reward,
            stamps = p.stamps + (w.guest to (p.stamps[w.guest] ?: 0) + 1))
    }

    const val FEED_COST = 5

    fun feed(p: Profile, pet: Int): Profile? {
        val s = p.pets[pet] ?: return null
        if (p.sweets < FEED_COST) return null
        val q = p.copy(sweets = p.sweets - FEED_COST, pets = p.pets + (pet to s.copy(charges = (s.charges + 1).coerceAtMost(s.max), xp = s.xp + 3)))
        return progressWishes(q) { if (it.kind == WishKind.FEED) 1 else 0 }
    }

    fun pat(p: Profile, pet: Int): Profile? {
        val s = p.pets[pet] ?: return null
        if (s.petted == today()) return null
        return p.copy(pets = p.pets + (pet to s.copy(charges = (s.charges + 1).coerceAtMost(s.max), xp = s.xp + 1, petted = today())))
    }

    /** A pet helps in a tent: one charge, and friendship (twice as much in its favourite tent). */
    fun help(p: Profile, t: Tent): Profile? {
        val id = p.helpers[t.id] ?: return null
        val s = p.pets[id] ?: return null
        if (s.charges <= 0) return null
        val gain = if (PETS[id].fav == t) 4 else 2
        return p.copy(pets = p.pets + (id to s.copy(charges = s.charges - 1, xp = s.xp + gain)))
    }

    fun buy(p: Profile, pet: Int): Profile? {
        val price = PETS[pet].price
        if (pet in p.pets || p.tickets < price) return null
        return p.copy(tickets = p.tickets - price, pets = p.pets + (pet to PetState()))
    }

    /** The pets on sale on this town's prize shelf (and the ones left over from towns behind). */
    fun shelf(p: Profile): List<Int> = (0..minOf(p.town, Road.towns.size - 1)).flatMap { Road.towns[it].shelf }.filter { it !in p.pets }

    fun travel(p: Profile): Profile = if (p.canTravel) p.copy(town = p.town + 1, wishesDay = 0) else p
}

class Store(private val ctx: Context) {
    private val PROFILE = stringPreferencesKey("profile")
    private val SETTINGS = stringPreferencesKey("settings")

    val profile: Flow<Profile> = ctx.store.data.map { p -> p[PROFILE]?.let(::profileOf) ?: Profile() }
    val settings: Flow<Settings> = ctx.store.data.map { p -> p[SETTINGS]?.let(::settingsOf) ?: Settings() }

    suspend fun update(f: (Profile) -> Profile) { ctx.store.edit { it[PROFILE] = json(f(it[PROFILE]?.let(::profileOf) ?: Profile())) } }
    suspend fun setSettings(f: (Settings) -> Settings) {
        ctx.store.edit { val s = f(it[SETTINGS]?.let(::settingsOf) ?: Settings()); it[SETTINGS] = JSONObject().put("haptics", s.haptics).put("sound", s.sound).toString() }
    }

    private fun settingsOf(j: String) = JSONObject(j).let { Settings(it.optBoolean("haptics", true), it.optBoolean("sound", true)) }

    companion object {
        fun profileOf(s: String): Profile = JSONObject(s).run {
            fun <T> arr(k: String, f: (JSONArray, Int) -> T) = optJSONArray(k)?.let { a -> (0 until a.length()).map { f(a, it) } } ?: emptyList()
            Profile(
                stars = optJSONObject("stars")?.let { o -> o.keys().asSequence().associateWith { o.getString(it) } } ?: emptyMap(),
                tickets = optInt("tickets"), sweets = optInt("sweets", 10),
                pets = optJSONObject("pets")?.let { o -> o.keys().asSequence().associate { k -> val v = o.getJSONObject(k); k.toInt() to PetState(v.optInt("c"), v.optInt("x"), v.optLong("p")) } } ?: mapOf(10 to PetState()),
                helpers = optJSONObject("helpers")?.let { o -> o.keys().asSequence().associateWith { o.getInt(it) } } ?: Profile().helpers,
                town = optInt("town"),
                wishesDay = optLong("wishesDay"),
                wishes = arr("wishes") { a, i -> a.getJSONObject(i).let { w -> Wish(w.getInt("g"), WishKind.valueOf(w.getString("k")), w.optString("t").ifEmpty { null }, w.getInt("n"), w.optInt("d"), w.optBoolean("c")) } },
                stamps = optJSONObject("stamps")?.let { o -> o.keys().asSequence().associate { it.toInt() to o.getInt(it) } } ?: emptyMap(),
                days = arr("days") { a, i -> a.getLong(i) },
                moonDay = optLong("moonDay"), moonDone = arr("moonDone") { a, i -> a.getString(i) }, moonNights = optInt("moonNights"),
                seen = arr("seen") { a, i -> a.getString(i) }.toSet(),
                greeted = optBoolean("greeted"), last = optString("last"), wins = optInt("wins"),
            )
        }

        fun json(p: Profile): String = JSONObject()
            .put("stars", JSONObject(p.stars)).put("tickets", p.tickets).put("sweets", p.sweets)
            .put("pets", JSONObject().apply { p.pets.forEach { (k, v) -> put(k.toString(), JSONObject().put("c", v.charges).put("x", v.xp).put("p", v.petted)) } })
            .put("helpers", JSONObject(p.helpers)).put("town", p.town)
            .put("wishesDay", p.wishesDay)
            .put("wishes", JSONArray(p.wishes.map { w -> JSONObject().put("g", w.guest).put("k", w.kind.name).put("t", w.tent ?: "").put("n", w.n).put("d", w.done).put("c", w.claimed) }))
            .put("stamps", JSONObject().apply { p.stamps.forEach { (k, v) -> put(k.toString(), v) } })
            .put("days", JSONArray(p.days)).put("moonDay", p.moonDay).put("moonDone", JSONArray(p.moonDone)).put("moonNights", p.moonNights)
            .put("seen", JSONArray(p.seen.toList())).put("greeted", p.greeted).put("last", p.last).put("wins", p.wins)
            .toString()
    }
}
