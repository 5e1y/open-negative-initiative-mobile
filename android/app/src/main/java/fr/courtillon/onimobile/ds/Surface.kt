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
    Ground.RAISED -> DS.Colour.raised
    Ground.LIFTED -> DS.Colour.lifted
    Ground.GROUND -> DS.Colour.ground
    Ground.SKELETON -> DS.Colour.skeleton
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
    val fill = if (over) DS.Colour.raised.copy(alpha = DS.VeilStyle.over) else DS.Colour.raised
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

/** A tag's capsule over the print: its fill seen through under the veil's lit hairline; no shadow, no blur over the photo. */
fun Modifier.tag(): Modifier = drawWithCache {
    val r = size.minDimension / 2
    val top = TopLight(rounded(size, r), this)
    onDrawBehind {
        drawRoundRect(DS.TagStyle.fill, cornerRadius = CornerRadius(r))
        top.draw(this)
    }
}

/**
 * A group of rows: a card one step above the surface it lies `on` (see `above`), the veil's lit hairline, no shadow.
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
            val top = TopLight(rounded(size, r), this)
            onDrawBehind {
                drawRoundRect(fill, cornerRadius = CornerRadius(r))
                top.draw(this)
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
 * The veil's lit hairline, its top alone: the strip the shape moved down `hairlineDrop` leaves bare in its upper half,
 * with the light above it, blurred and kept inside; the sides and the foot catch none.
 */
internal class TopLight(shape: RoundRect, density: Density, ink: Color = DS.VeilStyle.hairline) {
    private val clip = Path().apply { addRoundRect(shape) }.asAndroidPath()
    private val lit = android.graphics.Path().apply {
        val drop = with(density) { DS.VeilStyle.hairlineDrop.toPx() }
        val out = with(density) { 2 * DS.VeilStyle.hairlineBlur.toPx() } + drop + 1f
        val upper = android.graphics.Path().apply {
            addRect(shape.left, shape.top, shape.right, (shape.top + shape.bottom) / 2, android.graphics.Path.Direction.CW)
        }
        op(clip, android.graphics.Path(clip).apply { offset(0f, drop) }, android.graphics.Path.Op.DIFFERENCE)
        op(upper, android.graphics.Path.Op.INTERSECT)
        // The light falling on the top from above it, so the lip is as bright as a ring's round the whole shape.
        op(android.graphics.Path().apply { addRect(shape.left - out, shape.top - out, shape.right + out, shape.top, android.graphics.Path.Direction.CW) }, android.graphics.Path.Op.UNION)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.toArgb()
        maskFilter = BlurMaskFilter(with(density) { DS.VeilStyle.hairlineBlur.toPx() }, BlurMaskFilter.Blur.NORMAL)
    }

    fun draw(scope: DrawScope) = scope.drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.clipPath(clip)
        native.drawPath(lit, paint)
        native.restore()
    }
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

/** Which edge of its container the work signal runs along: a bar's foot, left to right, or a rail's right, downwards. */
enum class WorkEdge { BOTTOM, END }

/**
 * The work signal along the container's `edge` while `shown`, drawn in its bounds (nothing laid, its sweep read at draw
 * alone), and said to accessibility as an indeterminate progress in a polite live region.
 */
fun Modifier.workEdge(shown: Boolean, edge: WorkEdge): Modifier = composed {
    val alpha = fade(shown)
    // The sweep runs only while the line can be seen, its fade read here as a yes or no alone.
    val seen by remember { derivedStateOf { alpha.value > 0f } }
    val phase = if (shown || seen) sweep() else null
    val said = stringResource(R.string.work_signal)
    val told = if (shown) Modifier.semantics {
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        contentDescription = said
        liveRegion = LiveRegionMode.Polite
    } else Modifier
    told.drawWithCache {
        val line = WorkLine(this, size, edge)
        onDrawWithContent {
            drawContent()
            val shade = alpha.value
            if (shade > 0f && phase != null) line.draw(this, phase.value, shade)
        }
    }
}

/**
 * The work signal's line along `edge` of `box`, made once a size: the segment's gradient slid with the canvas, the
 * span's ends faded by a mask over it, so a frame draws without allocating.
 */
private class WorkLine(density: Density, box: Size, private val edge: WorkEdge) {
    private val along = if (edge == WorkEdge.BOTTOM) box.width else box.height
    private val inset = with(density) { DS.WorkEdge.inset.toPx() }
    private val span = along - 2 * inset
    private val length = DS.WorkEdge.segment * span
    private val bounds: android.graphics.RectF
    /** The line's bounds in the segment's own coordinates, moved each frame. */
    private val local = android.graphics.RectF()
    private val segment: android.graphics.LinearGradient?
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mask = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        val thick = with(density) { DS.WorkEdge.thickness.toPx() }
        val fade = with(density) { DS.WorkEdge.fade.toPx() }
        bounds = if (edge == WorkEdge.BOTTOM) android.graphics.RectF(inset, box.height - thick, box.width - inset, box.height)
        else android.graphics.RectF(box.width - thick, inset, box.width, box.height - inset)
        val clear = DS.WorkEdge.ink.copy(alpha = 0f).toArgb()
        val full = DS.WorkEdge.ink.toArgb()
        val opaque = android.graphics.Color.BLACK
        val gone = android.graphics.Color.TRANSPARENT
        fun gradient(to: Float, colours: IntArray, stops: FloatArray) = if (edge == WorkEdge.BOTTOM) {
            android.graphics.LinearGradient(0f, 0f, to, 0f, colours, stops, android.graphics.Shader.TileMode.CLAMP)
        } else android.graphics.LinearGradient(0f, 0f, 0f, to, colours, stops, android.graphics.Shader.TileMode.CLAMP)
        segment = if (span > 0f && length > 0f) {
            val f = (fade / length).coerceAtMost(0.5f)
            gradient(length, intArrayOf(clear, full, full, clear), floatArrayOf(0f, f, 1f - f, 1f))
        } else null
        ink.shader = segment
        if (span > 0f) {
            val f = (fade / span).coerceAtMost(0.5f)
            mask.shader = gradient(span, intArrayOf(gone, opaque, opaque, gone), floatArrayOf(0f, f, 1f - f, 1f)).apply {
                setLocalMatrix(android.graphics.Matrix().apply { if (edge == WorkEdge.BOTTOM) setTranslate(inset, 0f) else setTranslate(0f, inset) })
            }
            mask.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        }
    }

    /** The segment at `phase` of its sweep, at `shade` of its ink: wholly before the span at 0, wholly past it at 1. */
    fun draw(scope: DrawScope, phase: Float, shade: Float) {
        if (segment == null) return
        val at = inset - length + phase * (span + length)
        val dx = if (edge == WorkEdge.BOTTOM) at else 0f
        val dy = if (edge == WorkEdge.BOTTOM) 0f else at
        local.set(bounds)
        local.offset(-dx, -dy)
        ink.alpha = (shade * 255).roundToInt().coerceIn(0, 255)
        scope.drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.saveLayer(bounds, null)
            // The gradient lies from the canvas's origin: moving the canvas slides it, its shader left untouched.
            native.save()
            native.translate(dx, dy)
            native.drawRect(local, ink)
            native.restore()
            native.drawRect(bounds, mask)
            native.restore()
        }
    }
}

/**
 * Chrome stepping back while the photo is judged, to `receded` while `on`, never moving; `still`, it takes no touch at
 * all, so nothing under a finger holding Before is pressed.
 */
@Composable
fun Modifier.recede(on: Boolean, still: Boolean): Modifier {
    val alpha by animateRecede(on)
    val faded = graphicsLayer { this.alpha = alpha }
    if (!still) return faded
    return faded.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}
