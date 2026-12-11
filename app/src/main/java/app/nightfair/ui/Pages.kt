package app.nightfair.ui

import android.content.Intent
import androidx.compose.ui.draw.rotate
import app.nightfair.ui.play.throb
import android.net.Uri
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nightfair.BuildConfig
import app.nightfair.data.Book
import app.nightfair.data.L
import app.nightfair.data.PETS
import app.nightfair.data.Profile
import app.nightfair.data.Road
import app.nightfair.data.Settings
import app.nightfair.data.Tent
import app.nightfair.data.today

/** A page with a painted backdrop, a back button and a title. */
@Composable
private fun Page(backdrop: Int, title: String, onBack: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(C.night)) {
        Image(painterResource(backdrop), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.night.copy(alpha = 0.5f), C.night.copy(alpha = 0.85f)))))
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphButton(Glyph.BACK, onClick = onBack)
                Spacer(Modifier.width(10.dp))
                TitleSign(title, Modifier.weight(1f, fill = false))
            }
            content()
        }
    }
}

@Composable
fun TentScreen(t: Tent, p: Profile, go: (Screen) -> Unit, save: ((Profile) -> Profile) -> Unit) {
    val next = p.next(t)
    var page by remember { mutableIntStateOf((next - 1) / 10) }
    var rules by remember { mutableStateOf(false) }
    var choose by remember { mutableStateOf(false) }
    Page(Look.backdrop(t, p.town, next), t.title, { go(Screen.Fair) }) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(t.art), null, Modifier.padding(top = 4.dp).size(200.dp))
            Text(L("Номер $next", "Show $next"), style = title.copy(fontSize = 34.sp, color = C.gold))
            Text(L("★ ${p.starsOf(t)} в этом шатре", "★ ${p.starsOf(t)} in this tent"), style = small)
            Spacer(Modifier.height(12.dp))
            // the programme: ten shows a page
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphButton(Glyph.BACK, enabled = page > 0) { page-- }
                Column(Modifier.weight(1f)) {
                    for (row in 0 until 2) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (k in 0 until 5) {
                            val n = page * 10 + row * 5 + k + 1
                            Stub(n, p.starAt(t, n), n == next, n <= next) { go(Screen.Play(t, n)) }
                        }
                    }
                }
                Box(Modifier.size(46.dp).tap(page < (next - 1) / 10) { page++ }.alpha(if (page < (next - 1) / 10) 1f else 0.3f), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(22.dp)) { scale(-1f, 1f) { glyph(Glyph.BACK, C.cream) } }
                }
            }
            Spacer(Modifier.height(10.dp))
            // the pet that helps here
            val pet = p.helpers[t.id]?.takeIf { it in p.pets }
            Row(Modifier.painted(Art.SLIP).tap { choose = true }.padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pet != null) {
                    PetHelper(PETS[pet].art, p.pets[pet]!!.charges, p.pets[pet]!!.max) { choose = true }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(PETS[pet].title, style = body.copy(color = C.ink, fontFamily = Display))
                        Text(L("Помогает: ${t.help}", "Helps: ${t.help}"), style = small.copy(color = C.ink2))
                        Text(L("Сменить помощника", "Change helper"), style = small.copy(color = C.brick))
                    }
                } else Text(L("Выбрать помощника", "Choose a helper"), style = body.copy(color = C.brick))
            }
            Spacer(Modifier.weight(1f))
            // what comes next and the rules, on a slip pinned above the ticket
            Column(Modifier.fillMaxWidth().painted(Art.SLIP).tap { rules = true }.padding(horizontal = 20.dp).padding(top = 13.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                t.schedule?.next(next)?.let { m -> Text(L("Дальше в программе: «${m.ru}» с номера ${m.at}", "Coming up: “${m.en}” from show ${m.at}"), style = small.copy(color = C.ink2, textAlign = TextAlign.Center)) }
                Text(L("Правила шатра ›", "Tent rules ›"), style = body.copy(color = C.brick, fontFamily = Display))
            }
            Spacer(Modifier.height(10.dp))
            TicketButton(L("Играть номер $next", "Play show $next"), Modifier.padding(bottom = 16.dp)) { go(Screen.Play(t, next)) }
        }
    }
    if (rules) Veil({ rules = false }) {
        Playbill(Modifier.padding(22.dp).widthIn(max = 440.dp)) {
            Label(t.title, color = C.brick)
            Spacer(Modifier.height(6.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (m in t.schedule?.open(next) ?: emptyList()) {
                    Text(L(m.ru, m.en), style = body.copy(color = C.ink, fontFamily = Display))
                    Text(L(m.hintRu, m.hintEn), style = small.copy(color = C.ink2))
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    if (choose) Veil({ choose = false }) {
        Column(Modifier.padding(20.dp).widthIn(max = 440.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(L("Кто поможет в шатре", "Who helps in this tent"), color = C.gold)
            Text(L("Любимый шатёр питомца – там он учится вдвое быстрее", "In its favourite tent a pet learns twice as fast"), style = small, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            val owned = PETS.filter { it.id in p.pets }
            for (rowPets in owned.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (pt in rowPets) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp).tap { save { it.copy(helpers = it.helpers + (t.id to pt.id)) }; choose = false }) {
                    Image(painterResource(pt.art), null, Modifier.size(64.dp))
                    Text(pt.title, style = small.copy(fontSize = 11.sp, textAlign = TextAlign.Center), maxLines = 2)
                    if (pt.fav == t) Text("♥", style = small.copy(color = C.brick))
                }
            }
        }
    }
}


/** A ticket stub in the programme: its number and stars; the next show glows. */
@Composable
private fun Stub(n: Int, stars: Int, current: Boolean, open: Boolean, onClick: () -> Unit) {
    Column(
        // a painted ticket stub: red for the show that's on, old paper for those played, a dark stub for the rest
        Modifier.padding(3.dp).size(46.dp, 56.dp).alpha(if (open) 1f else 0.45f)
            .then(if (current) Modifier.throb(0.05f) else Modifier)
            .rotate(((n * 37) % 7 - 3) * 0.9f)
            .painted(if (current) Art.TICKET else Art.SLIP, if (current || stars > 0) 1f else 0.28f)
            .tap(open, onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("$n", style = title.copy(fontSize = 16.sp, color = if (current) C.cream else if (stars > 0) C.ink else C.cream))
        if (stars > 0) Stars(stars, 10.dp, on = C.brick, off = C.ink.copy(alpha = 0.15f))
    }
}

@Composable
fun PetsScreen(p: Profile, go: (Screen) -> Unit, save: ((Profile) -> Profile) -> Unit, show: Int? = null) {
    var open by remember { mutableStateOf(show) }
    val shelf = Book.shelf(p)
    // the prize booth: every pet sits on a shelf; prizes for sale have a price tag, the rest are shadows
    BoxWithConstraints(Modifier.fillMaxSize().background(C.night)) {
        val W = maxWidth; val H = maxHeight
        Image(painterResource(Art.SHELVES), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val ledges = listOf(0.389f, 0.517f, 0.641f, 0.807f)
        for ((k, pt) in PETS.withIndex()) {
            val owned = pt.id in p.pets
            val onShelf = pt.id in shelf
            val x = W * (0.2f + 0.3f * (k % 3)); val y = H * ledges[k / 3]
            val size = 78.dp
            Image(painterResource(pt.art), null,
                Modifier.offset(x - size / 2, y - size + 6.dp).size(size).then(if (owned) Modifier.bob(k, 1.5f, 1.2f) else Modifier).tap { open = pt.id }
                    .alpha(if (owned) 1f else if (onShelf) 0.95f else 0.55f),
                colorFilter = if (owned || onShelf) null else ColorFilter.tint(Color(0xFF1A1020)))
            // a paper tag hangs from the shelf edge: the name, or the price
            if (owned || onShelf) Box(
                Modifier.offset(x - 50.dp, y + 2.dp).width(100.dp).height(24.dp).painted(Art.SLIP).padding(top = 5.dp).tap { open = pt.id },
                contentAlignment = Alignment.Center,
            ) {
                if (owned) Text(pt.title, style = small.copy(fontSize = 10.sp, color = C.ink, textAlign = TextAlign.Center), maxLines = 1)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("Приз · ", "Prize · "), style = small.copy(fontSize = 10.sp, color = C.ink2))
                    Text("${pt.price}", style = small.copy(fontSize = 13.sp, color = C.brick, fontFamily = Display))
                    Spacer(Modifier.width(3.dp))
                    Image(painterResource(Art.TICKET), null, Modifier.size(18.dp, 10.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(Glyph.BACK) { go(Screen.Fair) }
            Spacer(Modifier.width(10.dp))
            TitleSign(L("Призы", "Prizes"), Modifier.weight(1f))
            Row(Modifier.sign(h = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { TicketCount(p.tickets); SweetCount(p.sweets) }
        }
    }
    open?.let { id -> PetVeil(id, p, id in shelf, save) { open = null } }
}

@Composable
private fun PetVeil(id: Int, p: Profile, onShelf: Boolean, save: ((Profile) -> Profile) -> Unit, close: () -> Unit) {
    val pt = PETS[id]
    val st = p.pets[id]
    // hearts that float up when the pet is patted (clock time of each pat)
    val pats = remember { androidx.compose.runtime.mutableStateListOf<Float>() }
    val clockNow = LocalClock.current
    Veil(close) {
        Playbill(Modifier.padding(horizontal = 12.dp, vertical = 24.dp).widthIn(max = 420.dp)) {
            if (st == null && !onShelf) {
                Text("?", style = title.copy(color = C.ink, fontSize = 40.sp))
                Text(
                    if (id == 1) L("Этот питомец приходит в полнолуние к тем, кто сыграл все номера Большой ночи.", "This pet comes at full moon to those who play every show of the Great Night.")
                    else {
                        val town = Road.towns.indexOfFirst { id in it.shelf }
                        L("Появится на полке призов в городе «${Road.towns[town].ru}».", "Will be on the prize shelf in ${Road.towns[town].en}.")
                    },
                    style = body.copy(color = C.ink2, textAlign = TextAlign.Center),
                )
                return@Playbill
            }
            PetPortrait(pt.art, if (st == null) 130.dp else 120.dp, pats, canPat = st != null && st.petted != today()) { save { Book.pat(it, id) ?: it } }
            Text(pt.title, style = title.copy(color = C.ink))
            Text(pt.about, style = body.copy(color = C.ink2, textAlign = TextAlign.Center))
            Spacer(Modifier.height(6.dp))
            Text(L("Любимый шатёр: ${pt.fav.title}", "Favourite tent: ${pt.fav.title}"), style = small.copy(color = C.brick))
            if (st == null) {
                Spacer(Modifier.height(12.dp))
                TicketButton(L("Выкупить приз за ${pt.price}", "Buy the prize for ${pt.price}"), enabled = p.tickets >= pt.price) { save { Book.buy(it, id) ?: it } }
                if (p.tickets < pt.price) Text(L("Не хватает ${pt.price - p.tickets} билетиков", "${pt.price - p.tickets} tickets short"), style = small.copy(color = C.ink2))
                return@Playbill
            }
            // friendship and the sparks of help, drawn as hearts and little lamps
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("Дружба", "Friendship"), style = small.copy(color = C.ink2))
                    Text("♥".repeat(st.bond) + "♡".repeat(10 - st.bond), style = body.copy(color = C.brick, fontSize = 14.sp))
                    if (st.bond < 5) Text(L("с 5 ♥ – четыре огонька", "5 ♥ – four sparks"), style = small.copy(color = C.ink2, fontSize = 11.sp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("Огоньки", "Sparks"), style = small.copy(color = C.ink2))
                    Sparks(st.charges, st.max)
                }
            }
            // how a pet works, as a little strip of pictures: where it helps, what a spark buys, how sparks come back
            val tents = Tent.entries.filter { p.helpers[it.id] == id }
            val home = tents.firstOrNull()
            // call it to a tent right here: tap a tent to send the pet there, the lit ones are where it helps
            Spacer(Modifier.height(10.dp))
            Text(L("Нажмите на шатёр: позвать туда или увести обратно", "Tap a tent: send the pet there or call it back"), style = small.copy(color = C.ink2, fontSize = 12.sp))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (t in Tent.entries.filter { p.open(it, BuildConfig.OPEN_ALL) }) {
                    val here = p.helpers[t.id] == id
                    Box(Modifier.size(38.dp).tap {
                        // a tap on a lit tent calls the pet home: the tent goes back to the mouse at the gate (or stays without help, if this is the mouse)
                        save { q -> if (!here) q.copy(helpers = q.helpers + (t.id to id)) else if (id != 10 && 10 in q.pets) q.copy(helpers = q.helpers + (t.id to 10)) else q.copy(helpers = q.helpers - t.id) }
                    }, contentAlignment = Alignment.Center) {
                        if (here) Canvas(Modifier.matchParentSize()) { drawCircle(Brush.radialGradient(listOf(C.glow.copy(alpha = 0.8f), Color.Transparent)), size.minDimension * 0.55f) }
                        Image(painterResource(t.art), null, Modifier.size(if (here) 36.dp else 30.dp).alpha(if (here) 1f else 0.45f))
                        if (t == pt.fav) Text("♥", style = small.copy(color = C.brick, fontSize = 11.sp), modifier = Modifier.align(Alignment.TopEnd))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                Step({ Box(Modifier.graphicsLayer { scaleX = 2f; scaleY = 2f }) { Sparks(1, 1) } }, (home ?: pt.fav).let { L("за огонёк ${it.helpRu}", "for a spark it ${it.helpEn}") })
                Step({ Text("♥", style = title.copy(fontSize = 30.sp, color = C.brick)) }, L("погладить\n+1 огонёк", "pat\n+1 spark"))
                Step({ Image(painterResource(app.nightfair.R.drawable.sweet_4), null, Modifier.size(34.dp)) },
                    if (st.charges < st.max) L("покормить\n+1 огонёк", "feed\n+1 spark") else L("покормить\n+дружба", "feed\n+friendship"))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // with every spark lit a treat still counts for friendship, so a full pet can be fed too (#2)
                TicketButton(L("Покормить · ${Book.FEED_COST}", "Feed · ${Book.FEED_COST}"), Modifier.weight(1f), color = C.teal, compact = true, enabled = p.sweets >= Book.FEED_COST) { save { Book.feed(it, id) ?: it } }
                TicketButton(if (st.petted == today()) L("Поглажен", "Patted") else L("Погладить", "Pat"), Modifier.weight(1f), color = C.plum, compact = true, enabled = st.petted != today()) {
                    pats += clockNow.value; save { Book.pat(it, id) ?: it }
                }
            }
        }
    }
}

@Composable
fun RoadScreen(p: Profile, go: (Screen) -> Unit) {
    var about by remember { mutableStateOf<Int?>(null) }
    // the road on an old map: this lap's twelve towns, from the bottom up to the capital
    val lap = p.town / 12
    val first = lap * 12
    val spots = listOf(0.30f to 0.80f, 0.66f to 0.745f, 0.36f to 0.69f, 0.70f to 0.635f, 0.32f to 0.58f, 0.64f to 0.525f,
        0.30f to 0.47f, 0.68f to 0.415f, 0.36f to 0.36f, 0.70f to 0.305f, 0.38f to 0.25f, 0.58f to 0.175f)
    BoxWithConstraints(Modifier.fillMaxSize().background(C.night)) {
        val W = maxWidth; val H = maxHeight
        Image(painterResource(Art.MAP), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // the trail: inked where the fair has been, dotted ahead
        Canvas(Modifier.fillMaxSize()) {
            val pts = spots.map { (x, y) -> Offset(size.width * x, size.height * y) }
            for (k in 0 until pts.size - 1) {
                val a = pts[k]; val b = pts[k + 1]
                val mid = Offset((a.x + b.x) / 2 + (if (k % 2 == 0) 1 else -1) * size.width * 0.06f, (a.y + b.y) / 2)
                val path = Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x, mid.y, b.x, b.y) }
                val done = first + k + 1 <= p.town
                drawPath(path, if (done) Color(0xCC7A2E22) else Color(0x995A4636), style = androidx.compose.ui.graphics.drawscope.Stroke(
                    if (done) 3.5.dp.toPx() else 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    pathEffect = if (done) null else PathEffect.dashPathEffect(floatArrayOf(2f, 14f))))
            }
        }
        for ((k, spot) in spots.withIndex()) {
            val i = first + k
            val town = Road.town(i)
            val here = i == p.town
            val reached = i <= p.town
            val (fx, fy) = spot
            val s = if (k == 11) 74.dp else 58.dp
            Image(painterResource(Art.TOWNS[k]), null,
                Modifier.offset(W * fx - s / 2, H * fy - s * 0.6f).size(s).alpha(if (reached || i == p.town + 1) 1f else 0.6f).tap { about = i },
                colorFilter = if (reached || i == p.town + 1) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.25f) }))
            // the name on a slip of paper beside the town
            val right = fx < 0.5f
            Box(Modifier.offset(if (right) W * fx + s * 0.42f else W * fx - s * 0.42f - 128.dp, H * fy - 13.dp).width(128.dp), contentAlignment = if (right) Alignment.CenterStart else Alignment.CenterEnd) {
                Column(Modifier.painted(Art.SLIP, if (reached) 1f else 0.85f).padding(horizontal = 9.dp).padding(top = 6.dp, bottom = 2.dp).tap { about = i }) {
                    // long names («Ярмарочная Столица») take a second line rather than being cut off
                    Text(town.title, style = small.copy(fontSize = 11.sp, color = C.ink, fontFamily = Display, lineHeight = 12.sp), maxLines = 2)
                    if (!reached) Text("★ ${town.stars}", style = small.copy(fontSize = 9.sp, color = C.brick, lineHeight = 10.sp))
                }
            }
            if (here) Image(painterResource(Tent.WAGONS.art), null, Modifier.offset(W * fx - s * 0.95f, H * fy - s * 0.15f).size(40.dp).bob(3, 2f, 2.5f, 3f))
        }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphButton(Glyph.BACK) { go(Screen.Fair) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.sign(h = 18.dp)) {
                    Text(if (lap == 0) L("Дорога ярмарки", "The fair's road") else L("Дорога ярмарки, круг ${lap + 1}", "The fair's road, lap ${lap + 1}"), style = title.copy(fontSize = 19.sp))
                }
            }
            Spacer(Modifier.weight(1f))
            val left = (p.nextTown.stars - p.totalStars).coerceAtLeast(0)
            Column(Modifier.fillMaxWidth().painted(Art.SLIP).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (left > 0) L("До ${p.nextTown.ruGen} ещё $left ★. Звёзды дают все шатры.", "$left more ★ to ${p.nextTown.en}. Every tent gives stars.") else L("Звёзд хватает. Осталось уложить фургоны!", "Enough stars. Now pack the wagons!"),
                    style = small.copy(color = C.ink, textAlign = TextAlign.Center))
            }
            TicketButton(L("Собраться в дорогу", "Pack up and go"), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp), enabled = p.canTravel) {
                go(Screen.Play(Tent.WAGONS, p.town + 1, Kind.TRAVEL))
            }
        }
        about?.let { i ->
            val town = Road.town(i)
            Veil({ about = null }) {
                Playbill(Modifier.padding(28.dp).widthIn(max = 400.dp)) {
                    Image(painterResource(Art.TOWNS[i % 12]), null, Modifier.size(110.dp))
                    Text(town.title, style = title.copy(color = C.ink, textAlign = TextAlign.Center))
                    Spacer(Modifier.height(6.dp))
                    val opens = Tent.entries.filter { it.playable && it.town == i }
                    Text(when { i < p.town -> L("Ярмарка здесь уже побывала.", "The fair has been here."); i == p.town -> L("Ярмарка сейчас здесь.", "The fair is here now."); else -> L("Нужно ★ ${town.stars}", "Needs ★ ${town.stars}") },
                        style = body.copy(color = C.ink2, textAlign = TextAlign.Center))
                    if (opens.isNotEmpty() && i > 0) Text(L("Откроется: ", "Opens: ") + opens.joinToString { it.title }, style = body.copy(color = C.brick, textAlign = TextAlign.Center))
                    if (town.shelf.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(L("Призы на полке", "Prizes on the shelf"), style = small.copy(color = C.ink2))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { for (id in town.shelf) Image(painterResource(PETS[id].art), null, Modifier.size(64.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(s: Settings, go: (Screen) -> Unit, set: ((Settings) -> Settings) -> Unit) {
    val ctx = LocalContext.current
    Page(app.nightfair.R.drawable.bg_night, L("Настройки", "Settings"), { go(Screen.Fair) }) {
        // a choice is a row of tickets: the one in force is the red admission ticket, the rest are paper slips
        @Composable
        fun Choice(options: List<Pair<String, Boolean>>, pick: (Int) -> Unit) =
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                options.forEachIndexed { i, (text, on) ->
                    Box(Modifier.weight(1f).height(58.dp).rotate(if (i % 2 == 0) -0.8f else 0.8f).tap { pick(i) }.painted(if (on) Art.TICKET else Art.SLIP).padding(horizontal = 6.dp).padding(top = if (on) 0.dp else 5.dp), contentAlignment = Alignment.Center) {
                        Text(text, style = title.copy(fontSize = if (options.size > 2) 15.sp else 17.sp, color = if (on) C.cream else C.ink, textAlign = TextAlign.Center), maxLines = 1, softWrap = false)
                    }
                }
            }
        val lang = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags().take(2)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(L("Язык", "Language"), color = C.gold)
            val tags = listOf("", "ru", "en")
            Choice(listOf(L("Системный", "System") to (lang == ""), "Русский" to (lang == "ru"), "English" to (lang == "en"))) { app.nightfair.setLanguage(tags[it]) }
            Spacer(Modifier.height(18.dp))
            Label(L("Отклик вибрацией", "Haptic feedback"), color = C.gold)
            Choice(listOf(L("Включён", "On") to s.haptics, L("Выключен", "Off") to !s.haptics)) { i -> set { it.copy(haptics = i == 0) } }
            Spacer(Modifier.height(20.dp))
            // the StillCraft links are written on one pinned slip, like a note at the gate
            Column(Modifier.fillMaxWidth().rotate(-0.5f).painted(Art.SLIP).padding(horizontal = 22.dp).padding(top = 20.dp, bottom = 14.dp)) {
                Text("StillCraft", style = title.copy(fontSize = 20.sp, color = C.ink))
                val links = listOf(
                    L("Чат StillCraft в Telegram", "StillCraft chat on Telegram") to "https://t.me/+Q4gFEDk8O842OGVi",
                    L("Сообщить об ошибке", "Report a bug") to "https://t.me/ArcaneWhisperBot?start=bug_nightfair",
                    L("Предложить идею", "Suggest an idea") to "https://t.me/ArcaneWhisperBot?start=wish_nightfair",
                    L("Следить за обновлениями", "Follow updates") to "https://t.me/ArcaneWhisperBot?start=f_nightfair",
                    L("Исходный код", "Source code") to "https://github.com/bigdevwhale/nightfair",
                )
                for ((text, url) in links) Row(Modifier.fillMaxWidth().tap { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, style = body.copy(color = C.brick), modifier = Modifier.weight(1f))
                    Text("›", style = title.copy(fontSize = 20.sp, color = C.brick))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(L("Без рекламы, без покупок и без сбора данных. Всё хранится только в телефоне.", "No ads, no purchases, no tracking. Everything stays on your phone."), style = small, textAlign = TextAlign.Center)
            Text(L("Версия ${BuildConfig.VERSION_NAME}", "Version ${BuildConfig.VERSION_NAME}"), style = small, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Step(icon: @Composable () -> Unit, text: String) =
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(42.dp), contentAlignment = Alignment.Center) { icon() }
        Text(text, style = small.copy(color = C.ink, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center))
    }

/** Help left: little oil lamps, lit or cold. */
@Composable
private fun Sparks(n: Int, max: Int) {
    val clock = LocalClock.current
    Canvas(Modifier.padding(top = 4.dp).size((max * 22).dp, 20.dp)) {
        val r = size.height * 0.28f
        for (i in 0 until max) {
            val c = Offset(size.height * 0.5f + i * size.height * 1.1f, size.height * 0.55f)
            if (i < n) {
                val k = 0.85f + 0.15f * kotlin.math.sin(clock.value * 3f + i)
                drawCircle(Brush.radialGradient(listOf(C.glow.copy(alpha = 0.7f * k), Color.Transparent), c, r * 2.2f), r * 2.2f, c)
                drawCircle(Brush.radialGradient(listOf(Color.White, C.glow, C.ochre), c, r), r * k, c)
            } else drawCircle(C.ink2.copy(alpha = 0.45f), r * 0.8f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.25f))
        }
    }
}

/** The pet itself: it breathes and bobs, and a tap pats it (once a day) with a puff of hearts. */
@Composable
private fun PetPortrait(art: Int, s: androidx.compose.ui.unit.Dp, pats: MutableList<Float>, canPat: Boolean, pat: () -> Unit) {
    val clock = LocalClock.current
    Box(Modifier.size(s + 24.dp, s + 10.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            // a soft lamp-glow behind the pet
            drawCircle(Brush.radialGradient(listOf(C.glow.copy(alpha = 0.45f), Color.Transparent), center, size.minDimension * 0.5f), size.minDimension * 0.5f, center)
        }
        Image(painterResource(art), null, Modifier.size(s).graphicsLayer {
            val t = clock.value
            translationY = kotlin.math.sin(t * 1.6f) * 4.dp.toPx()
            scaleX = 1f + 0.015f * kotlin.math.sin(t * 3.2f); scaleY = 1f - 0.015f * kotlin.math.sin(t * 3.2f)
        }.tap(enabled = canPat) { pats += clock.value; pat() })
        Canvas(Modifier.matchParentSize()) {
            for (at in pats) {
                val age = clock.value - at
                if (age > 1.4f) continue
                for (k in 0 until 6) {
                    val x = size.width * (0.3f + 0.08f * k) + kotlin.math.sin(age * 4f + k) * 8f
                    val y = size.height * 0.55f - age * size.height * (0.35f + 0.05f * (k % 3))
                    heart(Offset(x, y), size.width * 0.05f, C.brick.copy(alpha = (1f - age / 1.4f).coerceIn(0f, 1f)))
                }
            }
        }
        if (canPat) Text(L("погладь меня", "pat me"), style = androidx.compose.ui.text.TextStyle(fontFamily = Hand, fontSize = 18.sp, color = C.brick),
            modifier = Modifier.align(Alignment.BottomEnd).graphicsLayer { rotationZ = -8f; alpha = 0.6f + 0.4f * kotlin.math.sin(clock.value * 2.5f) })
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.heart(c: Offset, r: Float, color: Color) {
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(c.x, c.y + r)
        cubicTo(c.x - r * 1.6f, c.y - r * 0.2f, c.x - r * 0.7f, c.y - r * 1.4f, c.x, c.y - r * 0.5f)
        cubicTo(c.x + r * 0.7f, c.y - r * 1.4f, c.x + r * 1.6f, c.y - r * 0.2f, c.x, c.y + r)
        close()
    }
    drawPath(path, color)
}
