package fr.courtillon.onimobile.ds

import androidx.compose.ui.composed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

enum class Ground { RAISED, LIFTED, GROUND, SKELETON }

fun ground(ground: Ground) = when (ground) {
    Ground.RAISED -> DS.Colour.surface
    Ground.LIFTED -> DS.Colour.control
    Ground.GROUND -> DS.Colour.ground
    Ground.SKELETON -> DS.Colour.surface
}

/** The surface what is composed here lies on: a group a step above it takes the next. */
val LocalGround = staticCompositionLocalOf { Ground.GROUND }

/**
 * A surface of the stack: raised for a sheet or a card, the ground under a screen, rounded (concentric in what holds
 * it) or not, its content centred unless told.
 */
@Composable
fun Surface(
    modifier: Modifier = Modifier,
    ground: Ground = Ground.RAISED,
    rounded: Boolean = false,
    alignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val shape = if (rounded) RoundedCornerShape(DS.Corner.inner()) else RectangleShape
    CompositionLocalProvider(LocalGround provides ground) {
        Box(modifier.clip(shape).background(ground(ground), shape), contentAlignment = alignment, content = content)
    }
}

/** A veil floating a fact: the raised grey, its fill alone (r28); `docked` to a screen's edge, its foot is square; `fill` one step up on a sheet. */
fun Modifier.veil(radius: Dp, docked: Boolean = false, fill: Color = DS.Colour.surface): Modifier = drawWithCache {
    val shape = Path().apply { addRoundRect(rounded(size, radius.toPx(), docked)) }
    onDrawBehind { drawPath(shape, fill) }
}

/** A tag's capsule over the photo (direction §4.12): the ground at 72 %, full radius; no hairline, shadow or blur. */
fun Modifier.tag(): Modifier = drawWithCache {
    val r = size.minDimension / 2
    onDrawBehind {
        drawRoundRect(DS.TagStyle.fill, cornerRadius = CornerRadius(r))
    }
}

/**
 * A group of rows: a card one step above the surface it lies `on` (see `above`), flat: no shadow, no lit edge.
 * A step of the surfaces, not a material: what it holds keeps its own, laid a `Stack` and rounding concentric in it.
 */
@Composable
fun Group(on: Ground = LocalGround.current, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val step = above(on)
    val fill = ground(step)
    val card = Modifier
        .fillMaxWidth()
        .drawWithCache {
            val r = DS.GroupStyle.radius.toPx()
            onDrawBehind { drawRoundRect(fill, cornerRadius = CornerRadius(r)) }
        }
    Nest(DS.GroupStyle.radius, DS.GroupStyle.padding, modifier.then(card)) {
        CompositionLocalProvider(LocalGround provides step) { Stack(content = content) }
    }
}

/**
 * The surface a step above `on`: raised on the ground or a skeleton, lifted on a sheet. Nothing is above the lifted
 * grey, so asking a step up from it fails rather than lay two surfaces of one grey.
 */
fun above(on: Ground): Ground = when (on) {
    Ground.GROUND, Ground.SKELETON -> Ground.RAISED
    Ground.RAISED -> Ground.LIFTED
    Ground.LIFTED -> throw IllegalArgumentException("no surface is a step above the lifted grey")
}

/** A round rect filling `box`, its corners `r`, its foot's square where `square`. */
internal fun rounded(box: Size, r: Float, square: Boolean = false): RoundRect {
    val foot = if (square) CornerRadius.Zero else CornerRadius(r)
    return RoundRect(Rect(Offset.Zero, box), CornerRadius(r), CornerRadius(r), foot, foot)
}

/** A hollow of `box`, corners `r`: `under` lays its floor, what it holds goes next, then `over` lays its edge. */
class Hollow(density: Density, private val box: Size, r: Float) {
    private val radius = CornerRadius(r)
    private val line = with(density) { DS.Stroke.hairline.toPx() }
    private val stroke = Stroke(line)

    fun under(scope: DrawScope, floor: Color = DS.HollowStyle.floor) = scope.drawRoundRect(floor, Offset.Zero, box, radius)

    fun over(scope: DrawScope) =
        scope.drawRoundRect(DS.HollowStyle.edge, Offset(line / 2, line / 2), Size(box.width - line, box.height - line), radius, style = stroke)
}

/** A hollow filling the element, under what it holds. */
fun Modifier.hollow(r: Dp, floor: Color = DS.HollowStyle.floor): Modifier = drawWithCache {
    val well = Hollow(this, size, r.toPx())
    onDrawBehind {
        well.under(this, floor)
        well.over(this)
    }
}

/** While `on`, the chrome takes no touch, so nothing under a finger holding Before is pressed; it never dims. */
fun Modifier.still(on: Boolean): Modifier {
    if (!on) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}
