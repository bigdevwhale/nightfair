package app.nightfair.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.nightfair.data.Book
import app.nightfair.data.L
import app.nightfair.data.PETS
import app.nightfair.data.Profile
import app.nightfair.data.Road
import app.nightfair.data.Store
import app.nightfair.data.Tent
import app.nightfair.game.Mechanic
import app.nightfair.game.balloons.BalloonLevel
import app.nightfair.game.gallery.GalleryLevel
import app.nightfair.game.match.MatchLevel
import app.nightfair.game.mirrors.MirrorLevel
import app.nightfair.game.wagons.WagonLevel
import app.nightfair.ui.play.BalloonScreen
import app.nightfair.ui.play.Ending
import app.nightfair.ui.play.GalleryScreen
import app.nightfair.ui.play.Helper
import app.nightfair.ui.play.IntroVeil
import app.nightfair.ui.play.MatchScreen
import app.nightfair.ui.play.MirrorScreen
import app.nightfair.ui.play.ResultVeil
import app.nightfair.ui.play.WagonScreen
import app.nightfair.ui.play.GarlandScreen
import app.nightfair.ui.play.FlagScreen
import app.nightfair.game.garlands.GarlandLevel
import app.nightfair.game.flags.FlagLevel
import kotlinx.coroutines.launch

private data class Result(val won: Boolean, val stars: Int, val tickets: Int, val sweets: Int, val extra: String?)

@Composable
fun PlayScreen(s: Screen.Play, p: Profile, go: (Screen) -> Unit, store: Store) {
    val scope = rememberCoroutineScope()
    var result by remember(s) { mutableStateOf<Result?>(null) }
    var helped by remember(s) { mutableStateOf(false) }
    val t = s.tent
    val n = s.level
    val travel = s.kind == Kind.TRAVEL
    val moon = s.kind == Kind.MOON

    val petId = p.helpers[t.id]?.takeIf { it in p.pets }
    val helper = petId?.let { id -> val st = p.pets[id]!!; Helper(PETS[id].art, st.charges, st.max, PETS[id].title, t.help) }
    val onHelp: () -> Boolean = {
        val st = petId?.let { p.pets[it] }
        if (st != null && st.charges > 0) { helped = true; scope.launch { store.update { Book.help(it, t) ?: it } }; true } else false
    }
    val title = when { travel -> L("Сборы в дорогу", "Packing up"); moon -> L("Большая ночь", "The Great Night") + " · " + t.title; else -> t.title }
    val number = when { travel -> L("Дальше – ${Road.town(p.town + 1).title}", "Next: ${Road.town(p.town + 1).title}"); else -> L("Номер $n", "Show $n") }
    val backdrop = Look.backdrop(t, p.town, n)

    val ending = Ending { won, stars ->
        if (!won) { result = Result(false, 0, 0, 0, null); return@Ending }
        scope.launch {
            if (travel) {
                store.update { Book.travel(it) }
                result = Result(true, stars, 0, 0, L("Ярмарка переехала: ${Road.town(p.town + 1).title}!", "The fair has moved to ${Road.town(p.town + 1).title}!"))
            } else {
                var r: Book.Reward? = null
                store.update { val (q, rw) = Book.finish(it, t, n, stars, helped, moon); r = rw; q }
                val rw = r!!
                val extra = when {
                    rw.rabbit -> L("В полночь к вам прибежал лунный кролик!", "At midnight a moon rabbit came to you!")
                    !moon && rw.first -> t.schedule?.next(n)?.let { m -> if (m.at - n <= 3) L("Скоро: ${m.ru} (с номера ${m.at})", "Coming: ${m.en} (from show ${m.at})") else null }
                    else -> null
                }
                result = Result(true, stars, rw.tickets, rw.sweets, extra)
            }
        }
    }

    // the rule this level brings, shown once
    val intro: Mechanic? = remember(s) {
        if (moon || travel) null else (t.schedule?.introAt(n) ?: t.schedule?.list?.first()?.takeIf { n == 1 })
            ?.takeIf { "${t.id}:${it.id}" !in p.seen }
    }
    var showIntro by remember(s) { mutableStateOf(intro != null) }

    Box(Modifier.fillMaxSize()) {
        key(s) {
            val back = { go(Screen.Fair) }
            when (t) {
                Tent.CARAMEL -> MatchScreen(remember(s) { MatchLevel.of(n) }, Look.sweets(p.town, n), backdrop, title, number, helper, onHelp, back, ending)
                Tent.GALLERY -> GalleryScreen(remember(s) { GalleryLevel.of(n) }, Look.lanterns(p.town, n), backdrop, title, number, helper, onHelp, back, ending)
                Tent.BALLOONS -> BalloonScreen(remember(s) { BalloonLevel.of(n) }, backdrop, title, number, helper, onHelp, back, ending)
                Tent.MIRRORS -> MirrorScreen(remember(s) { MirrorLevel.of(n) }, Look.hall(p.town, n), backdrop, title, number, petId ?: 10, helper, onHelp, back, ending)
                Tent.WAGONS -> WagonScreen(remember(s) { if (travel) WagonLevel.of(1000 + p.town, travel = true, town = p.town + 1) else WagonLevel.of(n) },
                    Look.wagon(p.town, n), backdrop, title, number, helper, onHelp, back, ending)
                Tent.GARLANDS -> GarlandScreen(remember(s) { GarlandLevel.of(n) }, backdrop, title, number, helper, onHelp, back, ending)
                Tent.FLAGS -> FlagScreen(remember(s) { FlagLevel.of(n) }, backdrop, title, number, helper, onHelp, back, ending)
            }
        }
        if (showIntro && intro != null) IntroVeil(intro) {
            showIntro = false
            scope.launch { store.update { it.copy(seen = it.seen + "${t.id}:${intro.id}") } }
        }
        result?.let { r ->
            val next = if (r.won && s.kind == Kind.SHOW) ({ go(Screen.Play(t, p.next(t).coerceAtLeast(n + 1))) }) else null
            ResultVeil(r.won, r.stars, r.tickets, r.sweets, r.extra,
                onNext = next,
                onAgain = { go(s.copy(attempt = s.attempt + 1)) },
                onFair = { go(Screen.Fair) })
        }
    }
}
