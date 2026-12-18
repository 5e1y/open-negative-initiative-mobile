package fr.courtillon.onimobile.ds

import android.graphics.BlurMaskFilter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import android.graphics.Paint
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.roundToInt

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

/**
 * A veil floating a fact: the raised grey (at `VeilStyle.over` `over` the photo), a lit hairline inside its top, a float's
 * shadow if `float` else a sheet's; `docked` to a screen's edge, its foot is square and it casts none beside the photo.
 */
fun Modifier.veil(radius: Dp, over: Boolean = false, float: Boolean = !over, docked: Boolean = false): Modifier = drawWithCache {
    val box = rounded(size, radius.toPx(), docked)
    val shape = Path().apply { addRoundRect(box) }
    val fill = if (over) DS.Colour.surface.copy(alpha = DS.VeilStyle.over) else DS.Colour.surface
    val top = TopLight(box, this)
    val shadow = Paint().apply {
        color = android.graphics.Color.TRANSPARENT
        if (float) setShadowLayer(DS.VeilStyle.floatBlur.toPx(), 0f, DS.VeilStyle.floatDrop.toPx(), DS.VeilStyle.floatShadow.toArgb())
        else setShadowLayer(DS.VeilStyle.sheetBlur.toPx(), 0f, 0f, DS.VeilStyle.sheetShadow.toArgb())
    }
    onDrawBehind {
        // Round the veil, never under it, so a veil seen through keeps its own grey.
        if (!docked) drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.clipOutPath(shape.asAndroidPath())
            native.drawPath(shape.asAndroidPath(), shadow)
            native.restore()
        }
        drawPath(shape, fill)
        top.draw(this)
    }
}

/** A tag's capsule over the photo (direction §4.12): the ground at 72 %, full radius; no hairline, shadow or blur. */
fun Modifier.tag(): Modifier = drawWithCache {
    val r = size.minDimension / 2
    onDrawBehind {
        drawRoundRect(DS.TagStyle.fill, cornerRadius = CornerRadius(r))
    }
}

/**
 * A group of rows: a card one step above the surface it lies `on` (see `above`), no shadow; on the ground its top
 * catches the lit hairline, inside a sheet none, so nothing reads as a rule across it.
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
            val top = if (step == Ground.RAISED) TopLight(rounded(size, r), this) else null
            onDrawBehind {
                drawRoundRect(fill, cornerRadius = CornerRadius(r))
                top?.draw(this)
            }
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

/**
 * The lit hairline (direction §2.2): white 10 % along a raised surface's top edge alone, one hairline thick, following
 * its corners; the sides and the foot catch none.
 */
internal class TopLight(shape: RoundRect, density: Density, ink: Color = DS.VeilStyle.hairline) {
    private val clip = Path().apply { addRoundRect(shape) }.asAndroidPath()
    private val lit = android.graphics.Path().apply {
        val drop = with(density) { DS.VeilStyle.hairlineDrop.toPx() }
        val upper = android.graphics.Path().apply {
            addRect(shape.left, shape.top, shape.right, (shape.top + shape.bottom) / 2, android.graphics.Path.Direction.CW)
        }
        op(clip, android.graphics.Path(clip).apply { offset(0f, drop) }, android.graphics.Path.Op.DIFFERENCE)
        op(upper, android.graphics.Path.Op.INTERSECT)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.toArgb() }

    fun draw(scope: DrawScope) = scope.drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPath(lit, paint) }
}

/**
 * An inner shadow inside `shape`: `colour` thrown in from all round it, dropped `drop` and blurred `blur`; its paths
 * and paint made once, so a cached surface draws it without allocating.
 */
class InnerShadow(shape: RoundRect, colour: Color, blur: Float, private val drop: Float) {
    private val clip = Path().apply { addRoundRect(shape) }.asAndroidPath()
    // Everything round the shape, a wide rect with the shape cut out, blurred as one.
    private val ring = android.graphics.Path().apply {
        val out = 2 * blur + abs(drop) + 1f
        fillType = android.graphics.Path.FillType.EVEN_ODD
        addRect(shape.left - out, shape.top - out, shape.right + out, shape.bottom + out, android.graphics.Path.Direction.CW)
        addPath(clip)
    }
    private val alpha = colour.alpha
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colour.toArgb()
        if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }

    /** Drawn at `at`, at `strength` of its colour's opacity. */
    fun draw(scope: DrawScope, at: Offset, strength: Float = 1f) = scope.drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        paint.alpha = (alpha * strength * 255).roundToInt().coerceIn(0, 255)
        native.save()
        native.translate(at.x, at.y)
        native.clipPath(clip)
        native.translate(0f, drop)
        native.drawPath(ring, paint)
        native.restore()
    }
}

/**
 * A hollow at `at` of `box`, corners `r`, by `style`, its gradients, shade and stroke made once a size (in a cache):
 * `under` lays its lip and `floor`, what it holds goes next, then `over` lays its shade at `strength` and its edge.
 */
class Hollow(density: Density, private val at: Offset, private val box: Size, r: Float, style: DS.HollowStyle.Set) {
    private val radius = CornerRadius(r)
    private val lip = style.lip
    private val lipAt: Offset
    private val lipSize: Size
    private val lipRadius: CornerRadius
    private val lipInk: Brush?
    private val shade: InnerShadow?
    private val shadeInk: Brush?
    private val edge = style.edge
    private val edgeAt: Offset
    private val edgeSize: Size
    private val stroke: Stroke?

    init {
        with(density) {
            val rise = style.lipRise.toPx()
            val foot = style.lipFoot
            if (foot == null) {
                lipAt = at + Offset(0f, rise)
                lipSize = box
                lipRadius = radius
                lipInk = null
            } else {
                val tall = box.height + rise
                lipAt = at
                lipSize = Size(box.width, tall)
                lipRadius = CornerRadius(r + style.lipFlare)
                lipInk = Brush.verticalGradient(box.height / tall to style.lip, 1f to foot, startY = at.y, endY = at.y + tall)
            }
            shade = if (style.blur > 0.dp) InnerShadow(rounded(box, r), style.shade, style.blur.toPx(), style.drop.toPx()) else null
            shadeInk = if (shade == null) {
                val reach = style.reach?.toPx() ?: box.height
                Brush.verticalGradient(listOf(style.shade, Color.Transparent), at.y, at.y + reach)
            } else null
            val line = DS.Stroke.hairline.toPx()
            stroke = if (style.edge.alpha == 0f) null else Stroke(line)
            val inset = if (style.edgeInside) line / 2 else 0f
            edgeAt = at + Offset(inset, inset)
            edgeSize = Size(box.width - 2 * inset, box.height - 2 * inset)
        }
    }

    /** Its lip under its foot and its `floor`, both at `depth` of their opacity: a well pressing in from nothing. */
    fun under(scope: DrawScope, floor: Color, depth: Float = 1f) = with(scope) {
        if (lipInk == null) drawRoundRect(lip, lipAt, lipSize, lipRadius, alpha = depth) else drawRoundRect(lipInk, lipAt, lipSize, lipRadius, alpha = depth)
        drawRoundRect(floor, at, box, radius, alpha = depth)
    }

    /** Its shade, at `strength` of its opacity, and its edge, at `depth` of its own, over what it holds. */
    fun over(scope: DrawScope, strength: Float = 1f, depth: Float = 1f) = with(scope) {
        if (shade != null) shade.draw(this, at, strength)
        if (shadeInk != null) drawRoundRect(shadeInk, at, box, radius, alpha = strength)
        if (stroke != null) drawRoundRect(edge, edgeAt, edgeSize, radius, style = stroke, alpha = depth)
    }
}

/** The hollow of `box` at `at`, corners `r`, by `style`, to be made in a draw cache. */
fun Density.hollow(at: Offset, box: Size, r: Float, style: DS.HollowStyle.Set) = Hollow(this, at, box, r, style)

/**
 * A hollow filling the element, the tabs' unless told: the rim lies over what it holds where `over`, as a switch's,
 * else under it, as the tabs' pill. Its layers are made once a size.
 */
fun Modifier.hollow(
    r: Dp,
    over: Boolean = false,
    style: DS.HollowStyle.Set = DS.HollowStyle.tabs,
    floor: Color = style.floor,
): Modifier = drawWithCache {
    val well = hollow(Offset.Zero, size, r.toPx(), style)
    onDrawWithContent {
        well.under(this, floor)
        if (over) {
            drawContent()
            well.over(this)
        } else {
            well.over(this)
            drawContent()
        }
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
