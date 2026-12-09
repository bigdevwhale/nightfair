package app.nightfair.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.offset
import kotlin.math.cos
import kotlin.math.sin

/** A click without the grey ripple, with a little tick of the phone. */
@Composable
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    return clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled) {
        if (Haptics.on) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}

object Haptics { var on = true }

/** The outline of a paper ticket: notched halfway down both ends. */
fun ticketPath(size: Size, notch: Float): Path = Path().apply {
    val w = size.width; val h = size.height; val r = notch
    moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h / 2 - r)
    arcTo(androidx.compose.ui.geometry.Rect(w - r, h / 2 - r, w + r, h / 2 + r), 270f, -180f, false)
    lineTo(w, h); lineTo(0f, h); lineTo(0f, h / 2 + r)
    arcTo(androidx.compose.ui.geometry.Rect(-r, h / 2 - r, r, h / 2 + r), 90f, -180f, false)
    close()
}

/** The fair's main button: a paper ticket with a dashed tear line. */
@Composable
fun TicketButton(text: String, modifier: Modifier = Modifier, color: Color = C.brick, ink: Color = C.cream, enabled: Boolean = true, compact: Boolean = false, onClick: () -> Unit) {
    // the main action is a painted red admission ticket; the others are slips of paper pinned up
    val main = color == C.brick
    val pressed = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .graphicsLayer { scaleX = pressed.value; scaleY = pressed.value }
            .tap(enabled) {
                scope.launch { pressed.snapTo(0.92f); pressed.animateTo(1f, androidx.compose.animation.core.spring(0.4f, 600f)) }
                onClick()
            }
            .painted(if (main) Art.TICKET else Art.SLIP)
            .padding(horizontal = if (compact) 8.dp else if (main) 34.dp else 22.dp, vertical = if (main) 15.dp else 12.dp)
            .padding(top = if (main) 0.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = if (compact) 1 else Int.MAX_VALUE, softWrap = !compact, style = TextStyle(fontFamily = Display, fontSize = if (compact) 16.sp else 18.sp, color = if (main) C.cream else C.ink, textAlign = TextAlign.Center,
            shadow = if (main) androidx.compose.ui.graphics.Shadow(Color(0x88000000), Offset(0f, 2f), 3f) else null))
    }
}

/** A playbill: cream paper with a double rule, for notes, results and rules. */
@Composable
fun Playbill(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .painted(Art.POSTER)
            .padding(horizontal = 34.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** A five-pointed star, filled or as an outline. */
fun DrawScope.star(c: Offset, r: Float, fill: Color, line: Color? = null) {
    val p = Path()
    for (k in 0 until 10) {
        val rr = if (k % 2 == 0) r else r * 0.45f
        val a = -PI / 2 + k * PI / 5
        val x = c.x + (rr * cos(a)).toFloat(); val y = c.y + (rr * sin(a)).toFloat()
        if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, fill)
    if (line != null) drawPath(p, line, style = Stroke(r * 0.12f, join = StrokeJoin.Round))
}

@Composable
fun Stars(n: Int, size: Dp = 18.dp, of: Int = 3, on: Color = C.gold, off: Color = Color(0x33F4EAD6)) {
    Row(horizontalArrangement = Arrangement.spacedBy(size / 6)) {
        repeat(of) { k ->
            Canvas(Modifier.size(size)) { star(center, this.size.minDimension / 2, if (k < n) on else off, if (k < n) Color(0x66000000) else null) }
        }
    }
}

/** The count of tickets: a little red ticket with the number next to it. */
@Composable
fun TicketCount(n: Int, color: Color = C.cream) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Art.TICKET), null, Modifier.size(26.dp, 12.dp), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
        Spacer(Modifier.width(6.dp))
        Text("$n", style = body.copy(color = color, fontSize = 17.sp))
    }
}

@Composable
fun SweetCount(n: Int, color: Color = C.cream) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(app.nightfair.R.drawable.sweet_4), null, Modifier.size(22.dp))
        Spacer(Modifier.width(5.dp))
        Text("$n", style = body.copy(color = color, fontSize = 17.sp))
    }
}

enum class Glyph { BACK, UNDO, RESTART, CLOSE, GEAR, ROTATE }

/** Line icons drawn in the fair's cream ink. */
@Composable
fun GlyphButton(g: Glyph, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).alpha(if (enabled) 1f else 0.4f).tap(enabled, onClick).painted(Art.TOKEN),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) { glyph(g, Color(0xFFE8C98A)) }
    }
}

fun DrawScope.glyph(g: Glyph, color: Color) {
    val w = size.width; val s = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (g) {
        Glyph.BACK -> drawPath(Path().apply { moveTo(w * 0.62f, w * 0.15f); lineTo(w * 0.27f, w * 0.5f); lineTo(w * 0.62f, w * 0.85f) }, color, style = s)
        Glyph.CLOSE -> { drawLine(color, Offset(w * 0.2f, w * 0.2f), Offset(w * 0.8f, w * 0.8f), s.width, StrokeCap.Round); drawLine(color, Offset(w * 0.8f, w * 0.2f), Offset(w * 0.2f, w * 0.8f), s.width, StrokeCap.Round) }
        Glyph.UNDO -> {
            drawArc(color, 200f, 250f, false, Offset(w * 0.18f, w * 0.22f), Size(w * 0.64f, w * 0.6f), style = s)
            drawPath(Path().apply { moveTo(w * 0.08f, w * 0.38f); lineTo(w * 0.2f, w * 0.55f); lineTo(w * 0.36f, w * 0.42f) }, color, style = s)
        }
        Glyph.RESTART, Glyph.ROTATE -> {
            drawArc(color, -60f, 300f, false, Offset(w * 0.18f, w * 0.18f), Size(w * 0.64f, w * 0.64f), style = s)
            drawPath(Path().apply { moveTo(w * 0.62f, w * 0.1f); lineTo(w * 0.68f, w * 0.27f); lineTo(w * 0.5f, w * 0.32f) }, color, style = s)
        }
        Glyph.GEAR -> {
            drawCircle(color, w * 0.18f, style = s)
            for (k in 0 until 8) {
                val a = k * PI / 4
                drawLine(color, Offset(w / 2 + (w * 0.3f * cos(a)).toFloat(), w / 2 + (w * 0.3f * sin(a)).toFloat()),
                    Offset(w / 2 + (w * 0.44f * cos(a)).toFloat(), w / 2 + (w * 0.44f * sin(a)).toFloat()), s.width, StrokeCap.Round)
            }
        }
    }
}

/** A dark veil with something in the middle; a tap outside closes it when [onDismiss] is given. */
@Composable
fun Veil(onDismiss: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    // the dim fades in and the playbill drops onto it with a little bounce
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.spring(0.62f, 260f)) }
    Box(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(C.dim.copy(alpha = C.dim.alpha * shown.value.coerceIn(0f, 1f))) }
            .then(if (onDismiss != null) Modifier.tap(onClick = onDismiss) else Modifier.tap {}),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer {
            val v = shown.value
            alpha = v.coerceIn(0f, 1f); scaleX = 0.86f + 0.14f * v; scaleY = 0.86f + 0.14f * v
            translationY = (1f - v) * 60f * density; rotationZ = (1f - v) * -2.5f
        }, contentAlignment = Alignment.Center, content = content)
    }
}

/** A pet's picture with its charges as small glowing dots underneath. */
@Composable
fun PetHelper(art: Int, charges: Int, max: Int, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier.tap(enabled && charges > 0, onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        // the pet sits on its own little velvet cushion
        Box(contentAlignment = Alignment.BottomCenter) {
            Image(painterResource(Art.CUSHION), null, Modifier.size(64.dp, 34.dp).offset(y = 6.dp), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            Image(painterResource(art), null, Modifier.size(56.dp).alpha(if (charges > 0) 1f else 0.45f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(max) { k -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (k < charges) C.glow else Color(0x44F4EAD6))) }
        }
    }
}

/** A small heading in spaced capitals. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = C.ochre) = Text(text.uppercase(), modifier, style = label.copy(color = color))

@Composable
fun ColumnScope.Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun Centered(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)

@Suppress("unused")
private fun Modifier.pad(d: Dp) = padding(d)

/** A title painted on a hanging wooden signboard, with an optional small line under it. */
@Composable
fun TitleSign(text: String, modifier: Modifier = Modifier, sub: String? = null, size: androidx.compose.ui.unit.TextUnit = 19.sp) {
    Column(modifier.sign(h = 18.dp)) {
        Text(text, style = title.copy(fontSize = size), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = small, maxLines = 1)
    }
}
