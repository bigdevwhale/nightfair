package app.nightfair.data

import app.nightfair.R
import app.nightfair.game.Schedule
import app.nightfair.game.balloons.BalloonRules
import app.nightfair.game.gallery.GalleryRules
import app.nightfair.game.match.MatchRules
import app.nightfair.game.mirrors.MirrorRules
import app.nightfair.game.wagons.WagonRules
import java.time.LocalDate
import kotlin.math.floor

object Lang { var ru = true }

/** Picks the Russian or English text by the app language. */
fun L(ru: String, en: String) = if (Lang.ru) ru else en

/**
 * The tents. The first five are games; the other three stand under tarps for now ("still on the road").
 * [town] is the town where a tent opens.
 */
enum class Tent(val id: String, val art: Int, val town: Int, val ru: String, val en: String, val helpRu: String, val helpEn: String) {
    CARAMEL("caramel", R.drawable.tent_0, 0, "Карамельная лавка", "Caramel stall", "растопит одну сладость", "melts one sweet"),
    GALLERY("gallery", R.drawable.tent_1, 0, "Тир", "Shooting gallery", "зарядит хлопушку", "loads a cracker"),
    BALLOONS("balloons", R.drawable.tent_2, 0, "Воздушные шары", "Balloon stand", "отпустит один шарик", "lets one balloon go"),
    MIRRORS("mirrors", R.drawable.tent_3, 1, "Кривые зеркала", "Hall of mirrors", "покажет, где стоять зеркалам", "shows where the mirrors belong"),
    WAGONS("wagons", R.drawable.tent_4, 0, "Фургоны", "Wagons", "уложит один ящик", "packs one crate"),
    GARLANDS("garlands", R.drawable.tent_5, 2, "Гирлянды", "Garlands", "повернёт один провод как надо", "sets one wire right"),
    FLAGS("flags", R.drawable.tent_7, 4, "Флаги", "Flags", "протянет одну нить", "pulls one thread");

    val title get() = L(ru, en)
    val help get() = L(helpRu, helpEn)
    val playable get() = town < 99
    val schedule: Schedule? get() = when (this) {
        CARAMEL -> MatchRules.schedule; GALLERY -> GalleryRules.schedule; BALLOONS -> BalloonRules.schedule
        MIRRORS -> MirrorRules.schedule; WAGONS -> WagonRules.schedule
        GARLANDS -> app.nightfair.game.garlands.GarlandRules.schedule
        FLAGS -> app.nightfair.game.flags.FlagRules.schedule
    }

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } }
}

/** A town on the fair's road. [stars] are needed (all tents together) before the fair can pack up and come here. */
/** A town on the road; [ruGen] is its Russian name in the genitive, for «до Звонницы». */
data class Town(val ru: String, val en: String, val stars: Int, val guests: List<Int>, val shelf: List<Int>, val ruGen: String = ru) {
    val title get() = L(ru, en)
}

object Road {
    val towns = listOf(
        Town("Сонный Брод", "Sleepy Ford", 0, listOf(6, 4, 1), listOf(0, 4), ruGen = "Сонного Брода"),
        Town("Часовая Слобода", "Clockmakers' Row", 45, listOf(0, 1, 4), listOf(2, 3), ruGen = "Часовой Слободы"),
        Town("Город на мостах", "Town of Bridges", 120, listOf(2, 3, 6), listOf(5, 9), ruGen = "Города на мостах"),
        Town("Туманная Пристань", "Misty Landing", 230, listOf(3, 7, 2), listOf(8, 7), ruGen = "Туманной Пристани"),
        Town("Подгорье", "Underhill", 380, listOf(0, 4, 6), listOf(6, 11), ruGen = "Подгорья"),
        Town("Звонница", "Belltown", 570, listOf(1, 5, 7), emptyList(), ruGen = "Звонницы"),
        Town("Стеклянный Посад", "Glass Borough", 800, listOf(3, 6, 0), emptyList(), ruGen = "Стеклянного Посада"),
        Town("Совиный Перевал", "Owl Pass", 1080, listOf(7, 2, 5), emptyList(), ruGen = "Совиного Перевала"),
        Town("Медовая Заводь", "Honey Reach", 1410, listOf(4, 6, 1), emptyList(), ruGen = "Медовой Заводи"),
        Town("Ветряки", "Windmills", 1790, listOf(5, 2, 0), emptyList(), ruGen = "Ветряков"),
        Town("Лунная Гавань", "Moon Harbour", 2220, listOf(3, 7, 1), emptyList(), ruGen = "Лунной Гавани"),
        Town("Ярмарочная Столица", "Fair Capital", 2700, listOf(0, 1, 2, 3, 4, 5, 6, 7), emptyList(), ruGen = "Ярмарочной Столицы"),
    )

    /** Towns go on in circles after the capital: the same road again, with more stars needed. */
    fun town(i: Int): Town {
        val t = towns[i % towns.size]
        val lap = i / towns.size
        return if (lap == 0) t else t.copy(ru = "${t.ru} (${lap + 1}-й круг)", ruGen = "${t.ruGen} (${lap + 1}-й круг)", en = "${t.en} (lap ${lap + 1})", stars = t.stars + lap * 3000, shelf = emptyList())
    }
}

data class Guest(val art: Int, val ru: String, val en: String) { val title get() = L(ru, en) }

val GUESTS = listOf(
    Guest(R.drawable.guest_0, "Часовщик Тиканыч", "Tick the clockmaker"),
    Guest(R.drawable.guest_1, "Фонарщик Долговяз", "Longshanks the lamplighter"),
    Guest(R.drawable.guest_2, "Тролль-почтальон", "The troll postman"),
    Guest(R.drawable.guest_3, "Туманная дама", "The Lady of Mist"),
    Guest(R.drawable.guest_4, "Медведь Потапыч", "Mr Bruin"),
    Guest(R.drawable.guest_5, "Девочка-мотылёк", "The moth girl"),
    Guest(R.drawable.guest_6, "Пекарша Марфа", "Martha the baker"),
    Guest(R.drawable.guest_7, "Ночной сторож Филин", "Hoot the night watchman"),
)

/** A pet: a prize that came alive. [fav] is the tent it likes best: it learns twice as fast there. */
data class Pet(val id: Int, val ru: String, val en: String, val fav: Tent, val price: Int, val aboutRu: String, val aboutEn: String) {
    val art get() = PET_ART[id]
    val title get() = L(ru, en)
    val about get() = L(aboutRu, aboutEn)
}

private val PET_ART = listOf(R.drawable.pet_0, R.drawable.pet_1, R.drawable.pet_2, R.drawable.pet_3, R.drawable.pet_4, R.drawable.pet_5,
    R.drawable.pet_6, R.drawable.pet_7, R.drawable.pet_8, R.drawable.pet_9, R.drawable.pet_10, R.drawable.pet_11)

val PETS = listOf(
    Pet(0, "Сахарный дракончик", "Candyfloss dragon", Tent.CARAMEL, 30, "Свит из сахарной ваты. Дышит тёплым, так что карамель при нём тает сама.", "Spun from candyfloss. Its breath is warm, so caramel melts near it."),
    Pet(1, "Лунный кролик", "Moon rabbit", Tent.MIRRORS, 0, "Приходит только в полнолуние, к тем, кто отыграл Большую ночь.", "Comes only at full moon, to those who played the Great Night."),
    Pet(2, "Фонарная моль", "Lantern moth", Tent.GALLERY, 50, "Светится, как бумажный фонарик. В тире всегда знает, куда лететь.", "Glows like a paper lantern. At the gallery it always knows where to fly."),
    Pet(3, "Карусельная лошадка", "Carousel pony", Tent.WAGONS, 60, "Сбежала с карусели. Возит ящики и не любит стоять на месте.", "Ran away from the carousel. Hauls crates and hates standing still."),
    Pet(4, "Шарик-медуза", "Balloon jellyfish", Tent.BALLOONS, 40, "Парит под потолком и дружит со всеми шарами ярмарки.", "Floats under the ceiling and is friends with every balloon."),
    Pet(5, "Зеркальная кошка", "Mirror cat", Tent.MIRRORS, 75, "Видит, куда отразится луч, раньше, чем он туда дойдёт.", "Sees where a beam will bounce before it gets there."),
    Pet(6, "Теневой щенок", "Shadow puppy", Tent.MIRRORS, 110, "Вырезан из бумаги для театра теней. Боится только полной темноты.", "Cut from paper for the shadow theatre. Only afraid of total darkness."),
    Pet(7, "Конфетти-попугай", "Confetti parrot", Tent.BALLOONS, 95, "Перья как конфетти. Повторяет всё, что кричат зазывалы.", "Feathers like confetti. Repeats whatever the barkers shout."),
    Pet(8, "Огненный хорёк", "Fire ferret", Tent.GALLERY, 90, "Жонглирует искрами и знает толк в хлопушках.", "Juggles sparks and knows a thing or two about crackers."),
    Pet(9, "Карамельная улитка", "Caramel snail", Tent.CARAMEL, 80, "Носит на спине карамельную раковину. Никуда не спешит.", "Carries a caramel shell. Never in a hurry."),
    Pet(10, "Мышь-билетёр", "Ticket mouse", Tent.WAGONS, 0, "Проверяет билеты у ворот с самого первого дня ярмарки.", "Has checked tickets at the gate since the fair's first day."),
    Pet(11, "Ёжик-барабанщик", "Drummer hedgehog", Tent.GALLERY, 120, "Отбивает ритм, когда фургоны трогаются в путь.", "Beats the drum when the wagons set off."),
)

object Moon {
    private const val SYNODIC = 29.530588853
    private val NEW_MOON = LocalDate.of(2000, 1, 6).toEpochDay() + 0.76 // 2000-01-06 18:14 UTC

    /** 0 = new moon, 0.5 = full moon. */
    fun phase(day: Long): Double { val p = (day + 0.5 - NEW_MOON) / SYNODIC; return p - floor(p) }

    /** The Great Night: the day closest to the full moon and the day around it. */
    fun full(day: Long) = kotlin.math.abs(phase(day) - 0.5) * SYNODIC < 1.0

    fun nextFull(day: Long): Long { var d = day; while (!full(d)) d++; return d }
}
