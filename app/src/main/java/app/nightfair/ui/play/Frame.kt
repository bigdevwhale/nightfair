package app.nightfair.ui.play

import app.nightfair.ui.sign
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import app.nightfair.ui.bob
import app.nightfair.ui.bump
import app.nightfair.ui.painted
import androidx.compose.ui.composed
import app.nightfair.ui.star
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nightfair.R
import app.nightfair.data.L
import app.nightfair.game.Mechanic
import app.nightfair.ui.C
import app.nightfair.ui.Display
import app.nightfair.ui.Gap
import app.nightfair.ui.Glyph
import app.nightfair.ui.GlyphButton
import app.nightfair.ui.Label
import app.nightfair.ui.PetHelper
import app.nightfair.ui.Playbill
import app.nightfair.ui.Stars
import app.nightfair.ui.TicketButton
import app.nightfair.ui.Veil
import app.nightfair.ui.body
import app.nightfair.ui.small

/** The pet that helps in this tent, as the game sees it. */
data class Helper(val art: Int, val charges: Int, val max: Int, val name: String, val does: String)

/** What a game tells the play screen when it ends. */
fun interface Ending { fun end(won: Boolean, stars: Int) }

/**
 * The shared frame of every game: the order at the top, the board, and at the bottom undo, restart and the pet.
 * [moves] is the big number (moves, shots) shown at the right of the order.
 */
@Composable
fun GameFrame(
    backdrop: Int,
    title: String,
    number: String,
    onBack: () -> Unit,
    moves: String?,
    movesLabel: String,
    goal: @Composable RowScope.() -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onRestart: (() -> Unit)?,
    helper: Helper?,
    helperOn: Boolean,
    onHelper: () -> Unit,
    hint: String? = null,
    board: @Composable BoxScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        // the backdrop breathes very slowly, like a painted cloth in a draught
        Image(painterResource(backdrop), null, Modifier.fillMaxSize().drift(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.night.copy(alpha = 0.35f), C.night.copy(alpha = 0.6f), C.night.copy(alpha = 0.85f)))))
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphButton(Glyph.BACK, onClick = onBack)
                Spacer(Modifier.width(6.dp))
                app.nightfair.ui.TitleSign(title, Modifier.weight(1f), sub = number, size = 18.sp)
                if (moves != null) {
                    Spacer(Modifier.width(6.dp))
                    // what is left, on its own small board
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.sign(h = 14.dp)) {
                        val low = moves.toIntOrNull()?.let { it in 1..3 } == true
                        Text(moves, style = app.nightfair.ui.title.copy(fontSize = 24.sp, lineHeight = 24.sp, color = if (low) Color(0xFFE0806A) else C.gold),
                            modifier = Modifier.bump(moves, 0.3f).then(if (low) Modifier.throb() else Modifier))
                        Text(movesLabel, style = small.copy(fontSize = 10.sp, lineHeight = 11.sp))
                    }
                }
            }
            // the order: what this show needs
            Row(
                Modifier.padding(top = 2.dp).painted(app.nightfair.ui.Art.SLIP).padding(horizontal = 26.dp).padding(top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically, content = goal,
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center, content = board)
            if (hint != null) Text(hint, style = body.copy(color = C.glow, textAlign = TextAlign.Center), modifier = Modifier.padding(bottom = 4.dp))
            Row(Modifier.fillMaxWidth().height(84.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphButton(Glyph.UNDO, enabled = canUndo, onClick = onUndo)
                Spacer(Modifier.width(10.dp))
                if (onRestart != null) GlyphButton(Glyph.RESTART, onClick = onRestart)
                Spacer(Modifier.weight(1f))
                if (helper != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (helperOn) Text(L("Отмена", "Cancel"), style = small.copy(color = C.glow))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(contentAlignment = Alignment.Center) {
                        if (helperOn) Box(Modifier.size(70.dp).throb(0.12f).background(C.glow.copy(alpha = 0.25f), CircleShape))
                        PetHelper(helper.art, helper.charges, helper.max, Modifier.bob(7, 2.5f, 2.2f, 3f).bump(helper.charges, 0.25f), onClick = onHelper)
                    }
                }
            }
        }
    }
}

/** The backdrop moves a tiny bit, so the painted tent never feels frozen. */
private fun Modifier.drift(): Modifier = composed {
    val clock = app.nightfair.ui.LocalClock.current
    graphicsLayer {
        val t = clock.value
        scaleX = 1.06f; scaleY = 1.06f
        translationX = kotlin.math.sin(t * 0.11f) * size.width * 0.018f
        translationY = kotlin.math.cos(t * 0.08f) * size.height * 0.01f
    }
}

/** A slow pulse, for things that want attention. */
fun Modifier.throb(by: Float = 0.08f): Modifier = composed {
    val clock = app.nightfair.ui.LocalClock.current
    graphicsLayer { val k = 1f + by * (0.5f + 0.5f * kotlin.math.sin(clock.value * 5f)); scaleX = k; scaleY = k }
}

/** A count in the order: a small picture and how many are left (a tick when none). */
@Composable
fun GoalCount(art: Int?, left: Int, custom: (@Composable () -> Unit)? = null) {
    Row(Modifier.bump(left.coerceAtLeast(0), 0.4f), verticalAlignment = Alignment.CenterVertically) {
        if (custom != null) custom() else if (art != null) Image(painterResource(art), null, Modifier.size(28.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (left <= 0) "✓" else "$left", style = body.copy(color = if (left <= 0) C.teal else C.ink, fontFamily = Display, fontSize = 18.sp))
    }
}

/** A new rule, shown on the level that brings it. */
@Composable
fun IntroVeil(m: Mechanic, onGo: () -> Unit) {
    Veil {
        Playbill(Modifier.padding(28.dp).widthIn(max = 420.dp)) {
            Label(L("Новое на ярмарке", "New at the fair"), color = C.brick)
            Gap(8.dp)
            Text(L(m.ru, m.en), style = app.nightfair.ui.title.copy(color = C.ink, textAlign = TextAlign.Center))
            Gap(10.dp)
            Text(L(m.hintRu, m.hintEn), style = body.copy(color = C.ink2, textAlign = TextAlign.Center))
            Gap(18.dp)
            TicketButton(L("Начать", "Start"), onClick = onGo)
        }
    }
}

/** The end of a show: stars and what it brought, or a gentle "again". */
@Composable
fun ResultVeil(won: Boolean, stars: Int, tickets: Int, sweets: Int, extra: String?, onNext: (() -> Unit)?, onAgain: () -> Unit, onFair: () -> Unit) {
    Veil {
        Playbill(Modifier.padding(28.dp).widthIn(max = 420.dp)) {
            Label(if (won) L("Номер удался", "A fine show") else L("Не в этот раз", "Not this time"), color = C.brick)
            Gap(10.dp)
            if (won) {
                PopStars(stars)
                Gap(12.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    app.nightfair.ui.TicketCount(countUp(tickets, 700), C.ink)
                    if (sweets > 0) app.nightfair.ui.SweetCount(countUp(sweets, 900), C.ink)
                }
                if (extra != null) { Gap(10.dp); Text(extra, style = body.copy(color = C.ink2, textAlign = TextAlign.Center)) }
            } else {
                Text(L("Ходы кончились. Можно попробовать ещё раз, ничего не теряя.", "Out of moves. Try again – nothing is lost."), style = body.copy(color = C.ink2, textAlign = TextAlign.Center))
            }
            Gap(18.dp)
            if (won && onNext != null) TicketButton(L("Следующий номер", "Next show"), onClick = onNext)
            else TicketButton(L("Ещё раз", "Again"), onClick = onAgain)
            Gap(10.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (won && onNext != null) TicketButton(L("Ещё раз", "Again"), color = C.teal, onClick = onAgain)
                TicketButton(L("К ярмарке", "To the fair"), color = C.night3, onClick = onFair)
            }
        }
    }
}

/** The stars of a show, popping in one by one with a sparkle each. */
@Composable
fun PopStars(n: Int) {
    val buzz = app.nightfair.ui.rememberBuzz()
    val fx = app.nightfair.ui.rememberFx()
    val d = androidx.compose.ui.platform.LocalDensity.current.density
    Box {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { k ->
                val s = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(250L + k * 260L)
                    if (k < n) { buzz.tick(); fx.stars(androidx.compose.ui.geometry.Offset((24 + k * 56) * d, 24 * d), 24 * d, 7) }
                    s.animateTo(1f, androidx.compose.animation.core.spring(0.38f, 300f))
                }
                Box(Modifier.size(48.dp).graphicsLayer { scaleX = s.value; scaleY = s.value; rotationZ = (1f - s.value) * -90f }) {
                    androidx.compose.foundation.Canvas(Modifier.size(48.dp)) {
                        star(center, size.minDimension / 2, if (k < n) C.ochre else C.ink.copy(alpha = 0.15f), if (k < n) Color(0x66000000) else null)
                    }
                }
            }
        }
        app.nightfair.ui.FxLayer(fx, Modifier.matchParentSize())
    }
}

/** A number that counts up from zero. */
@Composable
fun countUp(to: Int, ms: Int): Int {
    val v = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(to) { kotlinx.coroutines.delay(500); v.animateTo(to.toFloat(), androidx.compose.animation.core.tween(ms)) }
    return v.value.toInt()
}
