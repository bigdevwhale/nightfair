package app.nightfair.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.height
import androidx.compose.ui.composed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import app.nightfair.ui.play.throb
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nightfair.data.Book
import app.nightfair.data.GUESTS
import app.nightfair.data.L
import app.nightfair.data.Moon
import app.nightfair.data.PETS
import app.nightfair.data.Profile
import app.nightfair.data.Road
import app.nightfair.data.Tent
import app.nightfair.data.today
import java.time.LocalTime

/** What each tent is, in a word and in a few lines. A getter, so a language switch (the process lives on) reads the new one (#1). */
private val ABOUT: Map<Tent, Pair<String, String>> get() = mapOf(
    Tent.CARAMEL to (L("Три в ряд", "Match three") to L(
        "Меняйте местами соседние сладости и собирайте ряды по три. В окошке над лотком видно, что упадёт следующим, так что можно думать на ход вперёд.",
        "Swap neighbouring sweets to make rows of three. The window above the tray shows what falls next, so you can plan a move ahead.")),
    Tent.GALLERY to (L("Стрельба по фонарикам", "Lantern shooter") to L(
        "Цельтесь в связку: три фонарика одного цвета лопаются, а всё, что на них держалось, падает. Снимите звёзды, пока не кончились выстрелы.",
        "Aim at the cluster: three lanterns of a colour burst, and all that hung on them falls. Shoot down the stars before you run out of shots.")),
    Tent.BALLOONS to (L("Слияние шаров", "Merge balloons") to L(
        "Смахивайте все шарики в одну сторону: два одинаковых сливаются в шар побольше. Надуйте заказ, пока не кончились ходы.",
        "Swipe all the balloons one way: two alike merge into a bigger one. Make the order before you run out of moves.")),
    Tent.MIRRORS to (L("Головоломка со светом", "Light puzzle") to L(
        "Двигайте зеркала и ящики, чтобы луч фонаря дошёл до каждого кристалла. Чем меньше шагов, тем больше звёзд.",
        "Push mirrors and crates so the lamp's beam reaches every crystal. The fewer steps, the more stars.")),
    Tent.WAGONS to (L("Укладка", "Packing") to L(
        "Уложите все ящики в фургон без единой щели. Нажмите на ящик, чтобы повернуть его, и перетащите в фургон.",
        "Pack every crate into the wagon without a gap. Tap a crate to turn it and drag it aboard.")),
    Tent.GARLANDS to (L("Провода и лампочки", "Wires and bulbs") to L(
        "Нажимайте на куски провода, чтобы поворачивать их. Когда ток от динамо дойдёт до каждой лампочки, гирлянда загорится.",
        "Tap pieces of wire to turn them. When the current from the dynamo reaches every bulb, the garland lights up.")),
    Tent.FLAGS to (L("Нити и полотно", "Threads and cloth") to L(
        "Протяните нить между катушками одного цвета. Нити не перекрещиваются, а полотно должно быть заткано целиком – тогда флаг готов.",
        "Pull a thread between spools of the same colour. Threads can't cross, and the whole cloth must be woven – then the flag is done.")),
)

/** The tents in the order they are swiped: the open ones first. */
private val ORDER = listOf(Tent.CARAMEL, Tent.GALLERY, Tent.BALLOONS, Tent.WAGONS, Tent.MIRRORS, Tent.GARLANDS, Tent.FLAGS)

private var shownTent: Tent? = null

@Composable
fun FairScreen(p: Profile, go: (Screen) -> Unit, save: ((Profile) -> Profile) -> Unit) {
    var wishes by remember { mutableStateOf(false) }
    var moonSheet by remember { mutableStateOf(false) }
    val town = Road.town(p.town)
    val full = Moon.full(today())
    val last = Tent.of(p.last)?.takeIf { p.open(it, OPEN_ALL) } ?: Tent.CARAMEL
    // come back to the tent you were looking at (or last played)
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = ORDER.indexOf(shownTent ?: last)) { ORDER.size }
    LaunchedEffect(pager.currentPage) { shownTent = ORDER[pager.currentPage] }

    Box(Modifier.fillMaxSize().background(C.night)) {
        // one page for every tent; swipe between them
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
            TentPage(ORDER[page], p, off, go)
        }
        // motes of light drifting over everything
        val fx = rememberFx()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val dens = androidx.compose.ui.platform.LocalDensity.current.density
            val w = maxWidth.value * dens; val h = maxHeight.value * dens
            LaunchedEffect(Unit) {
                repeat(8) { fx.mote(w, h, 14 * dens) }
                while (true) { kotlinx.coroutines.delay(520); fx.mote(w, h, 14 * dens) }
            }
            FxLayer(fx)
        }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 14.dp)) {
            // the town's name board (tap: the road) and what the fair has
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).tap { go(Screen.Road) }.sign(h = 18.dp)) {
                    Text(town.title, style = title.copy(fontSize = 20.sp), maxLines = 1)
                    val left = (p.nextTown.stars - p.totalStars).coerceAtLeast(0)
                    Text(if (left > 0) L("★ ${p.totalStars} · до переезда ещё $left", "★ ${p.totalStars} · $left more to move on") else L("★ ${p.totalStars} · можно в дорогу!", "★ ${p.totalStars} · ready to move on!"), style = small)
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.sign(h = 14.dp)) {
                    TicketCount(p.tickets); SweetCount(p.sweets)
                }
                Spacer(Modifier.width(6.dp))
                GlyphButton(Glyph.GEAR) { go(Screen.Settings) }
            }
            if (full) Text(L("Полнолуние: Большая ночь! Нажмите здесь.", "Full moon: the Great Night! Tap here."), style = small.copy(color = C.glow),
                modifier = Modifier.padding(top = 6.dp, start = 4.dp).throb(0.04f).tap { moonSheet = true })
            Spacer(Modifier.weight(1f))
            // a little lantern for every tent; the one shown is lit
            Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                for ((k, t) in ORDER.withIndex()) {
                    val on = k == pager.currentPage
                    Box(Modifier.size(if (on) 11.dp else 7.dp).clip(CircleShape).background(when { on -> C.glow; p.open(t, OPEN_ALL) -> C.cream.copy(alpha = 0.55f); else -> C.cream.copy(alpha = 0.2f) }))
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                RoundArt(PETS[10].art, L("Питомцы", "Pets")) { go(Screen.Pets) }
                val ready = p.wishes.count { it.complete && !it.claimed }
                RoundArt(GUESTS[p.wishes.firstOrNull()?.guest ?: 0].art, L("Гости", "Guests"), badge = ready) { wishes = true }
                RoundArt(app.nightfair.R.drawable.tent_4, L("Дорога", "The road"), badge = if (p.canTravel) 1 else 0) { go(Screen.Road) }
            }
        }
        if (wishes) WishesVeil(p, save) { wishes = false }
        if (moonSheet) MoonVeil(p, go) { moonSheet = false }
        if (!p.greeted) Greeting { save { it.copy(greeted = true) } }
    }
}

/** One tent: its own backdrop, the tent itself, what game it is, how far you are, and the button to play. */
@Composable
private fun TentPage(t: Tent, p: Profile, off: Float, go: (Screen) -> Unit) {
    val open = p.open(t, OPEN_ALL)
    val next = p.next(t)
    val (genre, about) = ABOUT[t]!!
    Box(Modifier.fillMaxSize().clipToBounds()) {
        // the backdrop moves slower than the page, the tent a little faster: a sense of depth
        Image(painterResource(if (t.playable) Look.backdrop(t, p.town, next) else Look.square(p.town, false)), null,
            Modifier.fillMaxSize().graphicsLayer { translationX = off * size.width * 0.55f; scaleX = 1.08f; scaleY = 1.08f }, contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x990B0F1C), Color(0x330B0F1C), Color(0xCC0B0F1C), Color(0xF20B0F1C)))))
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(top = 78.dp, bottom = 118.dp).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.3f))
            val locked = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                0.08f, 0.1f, 0.03f, 0f, 8f, 0.08f, 0.11f, 0.04f, 0f, 12f, 0.1f, 0.13f, 0.07f, 0f, 28f, 0f, 0f, 0f, 0.9f, 0f)))
            if (t.playable) {
                // the game shows itself, round and round, in a little framed window
                GameDemo(t, Modifier.fillMaxWidth().height(190.dp).padding(horizontal = 14.dp).graphicsLayer { translationX = -off * 60f * density; alpha = if (open) 1f else 0.55f }, Look.backdrop(t, p.town, next))
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.graphicsLayer { translationX = -off * 90f * density }) {
                    Box {
                        Image(painterResource(t.art), null, Modifier.size(92.dp).then(if (open) Modifier.bob(t.ordinal, 2f, 1.1f) else Modifier), colorFilter = if (open) null else locked)
                        val pet = p.helpers[t.id]?.takeIf { open && it in p.pets }
                        if (pet != null) Image(painterResource(PETS[pet].art), null, Modifier.align(Alignment.BottomEnd).offset(12.dp, 6.dp).size(44.dp).hopping(t.ordinal))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Label(genre, color = C.gold)
                        Text(t.title, style = title.copy(fontSize = 28.sp, shadow = androidx.compose.ui.graphics.Shadow(Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 2f), 8f)))
                    }
                }
            } else {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.graphicsLayer { translationX = -off * 90f * density }) {
                    Image(painterResource(t.art), null, Modifier.size(200.dp), colorFilter = locked)
                }
                Spacer(Modifier.height(4.dp))
                Label(genre, color = C.gold)
                Text(t.title, style = title.copy(fontSize = 30.sp, textAlign = TextAlign.Center, shadow = androidx.compose.ui.graphics.Shadow(Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 2f), 8f)))
            }
            Spacer(Modifier.height(10.dp))
            Text(about, style = body.copy(textAlign = TextAlign.Center, color = C.cream.copy(alpha = 0.88f), fontSize = 15.sp, lineHeight = 20.sp), maxLines = 4)
            Spacer(Modifier.weight(0.6f))
            if (open) {
                // how far you are, on a slip of paper
                Row(Modifier.fillMaxWidth().painted(Art.SLIP).tap { go(Screen.TentPage(t)) }.padding(horizontal = 20.dp).padding(top = 15.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("№ $next", style = title.copy(color = C.brick, fontSize = 24.sp))
                        Text(L("★ ${p.starsOf(t)}", "★ ${p.starsOf(t)}"), style = small.copy(color = C.ink2))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        val m = t.schedule?.next(next)
                        Text(if (m != null) L("Дальше: «${m.ru}»", "Next: “${m.en}”") else L("Все правила открыты", "Every rule is open"), style = body.copy(color = C.ink, fontFamily = Display, fontSize = 15.sp), maxLines = 1)
                        Text(if (m != null) L("с номера ${m.at}", "from show ${m.at}") else L("Номера не кончаются", "Shows never run out"), style = small.copy(color = C.ink2))
                        Text(L("Программа шатра ›", "The programme ›"), style = small.copy(color = C.brick))
                    }
                }
                Spacer(Modifier.height(10.dp))
                TicketButton(L("Играть № $next", "Play show $next")) { go(Screen.Play(t, next)) }
            } else {
                Column(Modifier.fillMaxWidth().painted(Art.SLIP, 0.9f).padding(horizontal = 20.dp).padding(top = 15.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (t.playable) {
                        Text(L("Откроется в городе «${Road.town(t.town).title}»", "Opens at ${Road.town(t.town).title}"), style = body.copy(color = C.ink, fontFamily = Display, textAlign = TextAlign.Center))
                        Text(L("Нужно ★ ${Road.town(t.town).stars} на всю ярмарку", "Needs ★ ${Road.town(t.town).stars} across the fair"), style = small.copy(color = C.ink2))
                    } else Text(L("Ещё в пути", "Still on the road"), style = body.copy(color = C.ink, fontFamily = Display))
                }
            }
        }
    }
}

@Composable
fun RoundArt(art: Int, text: String, badge: Int = 0, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.tap(onClick = onClick)) {
        Box {
            Box(Modifier.size(66.dp).painted(Art.TOKEN), contentAlignment = Alignment.Center) {
                Image(painterResource(art), null, Modifier.size(48.dp).clip(CircleShape))
            }
            if (badge > 0) Box(Modifier.align(Alignment.TopEnd).throb(0.15f).size(20.dp).clip(CircleShape).background(C.brick), contentAlignment = Alignment.Center) {
                Text("$badge", style = small.copy(color = C.cream, fontSize = 11.sp))
            }
        }
        Text(text, style = small.copy(color = C.cream, shadow = androidx.compose.ui.graphics.Shadow(Color(0xDD000000), androidx.compose.ui.geometry.Offset(0f, 1f), 6f)))
    }
}

/** The guests' notes for today: three wishes, each with its reward. */
@Composable
private fun WishesVeil(p: Profile, save: ((Profile) -> Profile) -> Unit, close: () -> Unit) {
    Veil(close) {
        Column(Modifier.padding(20.dp).widthIn(max = 440.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(L("Записки гостей на сегодня", "Today's notes from guests"), color = C.gold)
            Spacer(Modifier.size(10.dp))
            p.wishes.forEachIndexed { i, w ->
                val g = GUESTS[w.guest]
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).rotate(if (i % 2 == 0) -1.2f else 1f).painted(Art.SLIP).padding(horizontal = 14.dp).padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(g.art), null, Modifier.size(64.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.title, style = small.copy(color = C.ink2))
                        Text(w.text(), style = body.copy(fontFamily = Hand, fontSize = 21.sp, color = C.ink, lineHeight = 22.sp))
                        Text("${w.done} / ${w.n}", style = small.copy(color = C.ink2))
                    }
                    when {
                        w.claimed -> Text("✓", style = title.copy(color = C.teal))
                        w.complete -> TicketButton("+${w.reward}", color = C.brick) { save { Book.claim(it, i) } }
                        else -> Text("+${w.reward}", style = body.copy(color = C.ink2))
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
            // the small print sits on its own slip, so it reads over whatever page is behind the veil
            Column(Modifier.fillMaxWidth().rotate(-0.6f).painted(Art.SLIP).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L("Новые записки появятся завтра. Невыполненные просто исчезнут, без штрафов.", "New notes come tomorrow. Unfinished ones just go, no penalty."), style = small.copy(color = C.ink), textAlign = TextAlign.Center)
                Spacer(Modifier.size(4.dp))
                Text(L("Фонарь над воротами: ${p.lantern} из 7 вечеров", "Lantern over the gate: ${p.lantern} of 7 evenings"), style = small.copy(color = C.brick), textAlign = TextAlign.Center)
            }
        }
    }
}

/** The Great Night: one special show in every tent, tonight only. */
@Composable
private fun MoonVeil(p: Profile, go: (Screen) -> Unit, close: () -> Unit) {
    Veil(close) {
        Playbill(Modifier.padding(24.dp).widthIn(max = 420.dp)) {
            Label(L("Полнолуние", "Full moon"), color = C.brick)
            Text(L("Большая ночь", "The Great Night"), style = title.copy(color = C.ink))
            Spacer(Modifier.size(6.dp))
            Text(L("Сегодня в каждом шатре особый номер, посложнее. Сыграйте все пять до утра.", "Tonight every tent has a special, harder show. Play all five before morning."), style = body.copy(color = C.ink2, textAlign = TextAlign.Center))
            Spacer(Modifier.size(10.dp))
            val done = if (p.moonDay == today()) p.moonDone else emptyList()
            for (t in Book.MOON_TENTS) {
                val ok = t.id in done
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).tap(!ok && p.open(t, OPEN_ALL)) { go(Screen.Play(t, Book.moonLevel(p, t), Kind.MOON)) }, verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(t.art), null, Modifier.size(40.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t.title, style = body.copy(color = if (p.open(t, OPEN_ALL)) C.ink else C.ink2), modifier = Modifier.weight(1f))
                    Text(if (ok) "✓" else if (p.open(t, OPEN_ALL)) "→" else "–", style = title.copy(fontSize = 18.sp, color = if (ok) C.teal else C.brick))
                }
            }
            Spacer(Modifier.size(8.dp))
            Text(if (1 in p.pets) L("За все пять: 60 билетиков.", "All five: 60 tickets.") else L("За все пять в полночь придёт лунный кролик.", "Play all five and a moon rabbit comes at midnight."), style = small.copy(color = C.ink2))
        }
    }
}

@Composable
private fun Greeting(onGo: () -> Unit) {
    Veil {
        Playbill(Modifier.padding(26.dp).widthIn(max = 420.dp)) {
            Label(L("Добро пожаловать", "Welcome"), color = C.brick)
            Text(L("Ночная ярмарка", "Night Fair"), style = title.copy(color = C.ink, fontSize = 28.sp))
            Spacer(Modifier.size(10.dp))
            Text(
                L("Вам досталась старая кочевая ярмарка. Каждый шатёр – своя игра: три в ряд, тир, шарики, зеркала и фургоны. За номера дают звёзды и билетики. Звёзды везут ярмарку в новые города, а на билетики можно выкупить призы, которые в полночь оживают и помогают в шатрах.",
                    "You've inherited an old travelling fair. Every tent is a game: match three, the shooting gallery, balloons, mirrors and wagons. Shows earn stars and tickets. Stars take the fair to new towns; tickets buy prizes that come alive at midnight and help in the tents."),
                style = body.copy(color = C.ink2, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.size(8.dp))
            Text(L("Здесь нет жизней, энергии и рекламы. Отмена хода бесплатна.", "No lives, no energy, no ads. Undo is free."), style = small.copy(color = C.brick, textAlign = TextAlign.Center))
            Spacer(Modifier.size(16.dp))
            TicketButton(L("Открыть ворота", "Open the gates"), onClick = onGo)
        }
    }
}


/** A pet waiting by its tent: now and then it gives a little hop. */
private fun Modifier.hopping(seed: Int): Modifier = composed {
    val clock = LocalClock.current
    graphicsLayer {
        val t = (clock.value + seed * 1.37f) % 4.5f
        val hop = if (t < 0.45f) kotlin.math.sin(t / 0.45f * 3.1416f) else 0f
        translationY = -hop * size.height * 0.18f
        val sq = if (t in 0.45f..0.65f) kotlin.math.sin((t - 0.45f) / 0.2f * 3.1416f) * 0.08f else 0f
        scaleX = 1f + sq; scaleY = 1f - sq
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
    }
}
