package fr.courtillon.onimobile.ds

import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp

enum class Ground { GROUND, CANVAS, WELL, SKELETON }

fun ground(ground: Ground) = when (ground) {
    Ground.GROUND -> DS.Colour.ground
    Ground.CANVAS -> DS.Colour.canvas
    Ground.WELL -> DS.Colour.well
    Ground.SKELETON -> DS.Colour.skeleton
}

/** A screen's ground: the panel's, the canvas's dark or a photo's well, rounded or not, its content centred unless told. */
@Composable
fun Surface(
    modifier: Modifier = Modifier,
    ground: Ground = Ground.GROUND,
    rounded: Boolean = false,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val shape = if (rounded) RoundedCornerShape(DS.Radius.badge) else RectangleShape
    Box(modifier.clip(shape).background(ground(ground), shape), contentAlignment = alignment, content = content)
}

/**
 * `ds::outward`: a surface standing out of the window, `fill` sheened at its top and shaded at its foot, its lit edge,
 * a light along its top, and the shadow it casts, `lift` 0 for a card afloat and 1 for a sheet.
 */
fun Modifier.outward(fill: Color, radius: Dp, lift: Float = 1f): Modifier = drawBehind {
    val r = radius.toPx()
    castShadow(r, DS.RaiseStyle.drop.toPx() * (1 + lift), DS.RaiseStyle.blur.toPx() * (1 + lift))
    raised(fill, Offset.Zero, size, r)
}

/** A raised face at `at` of `box`: sheen to shade, the lit edge, and the light a line under its top. */
fun DrawScope.raised(fill: Color, at: Offset, box: Size, r: Float) {
    val sheen = toward(fill, 1f, DS.RaiseStyle.sheen)
    val shade = toward(fill, 0f, DS.RaiseStyle.shade)
    drawRoundRect(Brush.verticalGradient(listOf(sheen, shade), at.y, at.y + box.height), at, box, CornerRadius(r))
    val line = 1f * density
    drawRoundRect(DS.RaiseStyle.edge, at + Offset(line / 2, line / 2), Size(box.width - line, box.height - line), CornerRadius(r), style = Stroke(line))
    val end = (r * DS.RaiseStyle.lightEnd).coerceAtMost(box.width / 2)
    drawRect(DS.RaiseStyle.light, at + Offset(end, line), Size(box.width - 2 * end, line))
}

/** The shadow a raised surface casts on the window, dropped and blurred. */
fun DrawScope.castShadow(r: Float, drop: Float, blur: Float, at: Offset = Offset.Zero, box: Size = size) {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            color = android.graphics.Color.TRANSPARENT
            setShadowLayer(blur, 0f, drop, DS.RaiseStyle.shadow.toArgb())
        }
        canvas.nativeCanvas.drawRoundRect(at.x, at.y, at.x + box.width, at.y + box.height, r, r, paint)
    }
}

/** `fill` moved `share` of the way toward white (1) or black (0), its alpha kept. */
fun toward(fill: Color, to: Float, share: Float): Color =
    Color(fill.red + (to - fill.red) * share, fill.green + (to - fill.green) * share, fill.blue + (to - fill.blue) * share, fill.alpha)

/**
 * A hollow sunk in the panel (the tabs', a switch's slot): its canvas floor, the shade under its rim, its dark edge and
 * its lit lower lip; the rim lies over what it holds where `over`, as a switch's, else under it, as the tabs' pill.
 */
fun Modifier.hollow(r: Dp, over: Boolean = false): Modifier = drawWithContent {
    val radius = CornerRadius(r.toPx())
    val line = 1f * density
    val rim = {
        val reach = DS.TabsStyle.reach.toPx() + DS.TabsStyle.drop.toPx()
        drawRoundRect(Brush.verticalGradient(listOf(DS.TabsStyle.shade, Color.Transparent), 0f, reach), cornerRadius = radius)
        drawRoundRect(DS.TabsStyle.wellEdge, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), radius, style = Stroke(line))
    }
    drawRoundRect(DS.SliderStyle.lip, Offset(0f, line), size, radius)
    drawRoundRect(DS.Colour.canvas, cornerRadius = radius)
    if (!over) rim()
    drawContent()
    if (over) rim()
}
