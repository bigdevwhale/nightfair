package app.nightfair.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.nightfair.R

/** The painted things of the fair that the interface is made of, instead of boxes drawn in code. */
object Art {
    val TICKET = R.drawable.wide_0
    val SLIP = R.drawable.wide_1
    val SIGN = R.drawable.wide_2
    val ROPE = R.drawable.wide_3
    val TOKEN = R.drawable.round_0
    val BRASS = R.drawable.round_1
    val CUSHION = R.drawable.round_2
    val SEAL = R.drawable.round_3
    val POSTER = R.drawable.poster_0
    val MOULD = R.drawable.tile_0
    val MOULD2 = R.drawable.tile_1
    val CUBBY = R.drawable.tile_2
    val PLANKS = R.drawable.tile_3
    val PINE = R.drawable.tile_4
    val WALNUT = R.drawable.tile_5
    val STRAW = R.drawable.tile_6
    val VELVET = R.drawable.tile_7
    val MAP = R.drawable.bg_map
    val SHELVES = R.drawable.bg_shelves
    val TOWNS = listOf(R.drawable.mtown_0, R.drawable.mtown_1, R.drawable.mtown_2, R.drawable.mtown_3, R.drawable.mtown_4, R.drawable.mtown_5,
        R.drawable.mtown_6, R.drawable.mtown_7, R.drawable.mtown_8, R.drawable.mtown_9, R.drawable.mtown_10, R.drawable.mtown_11)
}

/** A painted thing stretched behind the content (a ticket, a slip of paper, a signboard). */
@Composable
fun Modifier.painted(res: Int, alpha: Float = 1f): Modifier {
    // drawn under the content at the content's own size (paint() would change the layout)
    val p = painterResource(res)
    return this.then(Modifier.drawBehind { with(p) { draw(size, alpha = alpha) } })
}

/**
 * A hanging signboard: the ropes take the top [rope] of the box, the board the rest, and the content
 * is padded to sit on the board itself, so text never rides on the ropes or the rim, however tall the box.
 */
@Composable
fun Modifier.sign(rope: androidx.compose.ui.unit.Dp = 12.dp, h: androidx.compose.ui.unit.Dp = 16.dp, v: androidx.compose.ui.unit.Dp = 7.dp): Modifier {
    val img = image(Art.SIGN)
    // in the picture the ropes end and the board starts at about a third of its height
    val cut = (img.height * 0.33f).toInt()
    return this.then(Modifier.drawBehind {
        val r = rope.toPx()
        drawImage(img, IntOffset.Zero, IntSize(img.width, cut), IntOffset.Zero, IntSize(size.width.toInt(), r.toInt()))
        drawImage(img, IntOffset(0, cut), IntSize(img.width, img.height - cut), IntOffset(0, r.toInt()), IntSize(size.width.toInt(), (size.height - r).toInt().coerceAtLeast(1)))
    }).padding(start = h, end = h, top = rope + v, bottom = v)
}

@Composable
fun image(res: Int): ImageBitmap = ImageBitmap.imageResource(res)

/** Draws a whole picture into a rectangle. */
fun DrawScope.picture(img: ImageBitmap, r: Rect, alpha: Float = 1f, tint: Color? = null) {
    drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset(r.left.toInt(), r.top.toInt()), IntSize(r.width.toInt().coerceAtLeast(1), r.height.toInt().coerceAtLeast(1)),
        alpha = alpha, colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.Modulate) })
}

/** A brush that repeats a texture; [tile] is the size of one repeat in pixels. */
fun textureBrush(img: ImageBitmap, tile: Float, at: Offset = Offset.Zero): Brush {
    val sh = ImageShader(img, TileMode.Repeated, TileMode.Repeated)
    return object : ShaderBrush() {
        override fun createShader(size: Size) = sh.also {
            val m = android.graphics.Matrix()
            m.setScale(tile / img.width, tile / img.height)
            m.postTranslate(at.x, at.y)
            it.setLocalMatrix(m)
        }
    }
}

/**
 * A carved wooden frame around a board: the wood texture, a dark shadow inside its lip and a soft
 * shadow on the cloth under it. [r] is the board itself; the frame grows outside it by [thick].
 */
fun DrawScope.woodFrame(r: Rect, thick: Float, wood: ImageBitmap, corner: Float = thick * 0.6f) {
    val outer = RoundRect(r.inflate(thick), CornerRadius(corner + thick))
    // the shadow it casts
    drawRoundRect(Color(0x77000000), Offset(outer.left, outer.top) + Offset(0f, thick * 0.35f), Size(outer.width, outer.height), CornerRadius(corner + thick))
    val ring = Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(outer)
        addRoundRect(RoundRect(r, CornerRadius(corner)))
    }
    drawPath(ring, textureBrush(wood, thick * 3.2f))
    // light on the outer edge, shade inside the lip
    drawRoundRect(Color(0x33FFE6B0), Offset(outer.left, outer.top), Size(outer.width, outer.height), CornerRadius(corner + thick), style = Stroke(thick * 0.12f))
    drawRoundRect(Color(0x99000000), r.topLeft - Offset(thick * 0.1f, thick * 0.1f), Size(r.width + thick * 0.2f, r.height + thick * 0.2f), CornerRadius(corner), style = Stroke(thick * 0.22f))
}

/** A soft dark shade along the inside top and left of a board, as if it were sunk into the frame. */
fun DrawScope.innerShade(r: Rect, depth: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0x88000000), Color.Transparent), r.top, r.top + depth), r.topLeft, Size(r.width, depth))
    drawRect(Brush.horizontalGradient(listOf(Color(0x55000000), Color.Transparent), r.left, r.left + depth * 0.7f), r.topLeft, Size(depth * 0.7f, r.height))
}
