package fr.courtillon.onimobile.ds

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** The column a band on its side holds to: its left edge from the box's left, and its width. */
data class DimSpan(val start: Dp, val width: Dp)

/**
 * The band laid in pixels: `near` within `hold` of the lens at `lens`, a smoothstep to `far` across `feather`; on its
 * side, held whole to `side` then a smoothstep to `far` across `sideFeather`.
 */
internal class DimPlan(
    val lens: Float,
    val hold: Float,
    val feather: Float,
    val side: Float? = null,
    val sideFeather: Float = 1f,
    val near: Float = DS.DimStyle.near,
    val far: Float = DS.DimStyle.far,
) {
    /** Down the stage, `y` px from its top. */
    fun v(y: Float): Float = near + (far - near) * smoothstep((abs(y - lens) - hold) / feather)

    /** Across the stage, `x` px from its left: 1 over the column, 0 past its feather. */
    fun h(x: Float): Float = side?.let { 1f - smoothstep((x - it) / sideFeather) } ?: 1f

    fun alpha(x: Float, y: Float): Float = far + (v(y) - far) * h(x)

    /** The map's size for a stage of `w` x `h` px: a column of quarters upright, eighths both ways on its side. */
    fun grid(w: Int, h: Int): IntSize =
        if (side == null) IntSize(1, max(1, ceil(h / 4f).toInt())) else IntSize(max(1, ceil(w / 8f).toInt()), max(1, ceil(h / 8f).toInt()))

    /** The map's pixels in rows, each the ground at the band's alpha where its centre lies on the stage. */
    fun bake(w: Int, h: Int): IntArray {
        val g = grid(w, h)
        val sx = w.toFloat() / g.width
        val sy = h.toFloat() / g.height
        val rgb = DS.Colour.ground.toArgb() and 0xFFFFFF
        return IntArray(g.width * g.height) { k ->
            val a = alpha((k % g.width + 0.5f) * sx, (k / g.width + 0.5f) * sy)
            ((a * 255f).roundToInt().coerceIn(0, 255) shl 24) or rgb
        }
    }

    private fun smoothstep(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
}

/** The band over a stage `h` px tall, its lens at `centre` of it, held to `span` on its side, in this density's pixels. */
internal fun Density.dimPlan(h: Int, centre: Float, span: DimSpan?): DimPlan {
    val st = DS.DimStyle
    return DimPlan(
        lens = centre * h,
        hold = st.nearRows * DS.DialStyle.item.toPx(),
        feather = st.feather.toPx(),
        side = span?.let { (it.start + it.width + st.sideHold).toPx() },
        sideFeather = st.sideFeather.toPx(),
    )
}

/**
 * The photo dimmed in a band about a lens at `centre` of the box's height, held to the column `span` on a phone on its
 * side, at `visible` of its strength. The canvas colour only, never tinted, never blurred: the photo keeps its cast.
 */
fun Modifier.dim(centre: Float, span: DimSpan?, visible: Float): Modifier = this then DimElement(centre, span, visible)

private data class DimElement(val centre: Float, val span: DimSpan?, val visible: Float) : ModifierNodeElement<DimNode>() {
    override fun create() = DimNode(centre, span, visible)

    override fun update(node: DimNode) {
        node.centre = centre
        node.span = span
        node.visible = visible
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "dim"
        properties["centre"] = centre
        properties["span"] = span
        properties["visible"] = visible
    }
}

private class DimNode(var centre: Float, var span: DimSpan?, var visible: Float) : Modifier.Node(), DrawModifierNode {
    // Baked once a size, centre and span, drawn scaled and filtered: one draw, no layer, a fade only its paint's alpha.
    private var map: ImageBitmap? = null
    // The grey laid exactly by the filter: a premultiplied pixel rounds its grey at a low alpha, a step over the canvas.
    private val tint = ColorFilter.tint(DS.Colour.ground, BlendMode.SrcIn)
    private var made = IntSize.Zero
    private var madeAt = Float.NaN
    private var madeFor = Float.NaN
    private var madeSpan: DimSpan? = null

    override fun ContentDrawScope.draw() {
        drawContent()
        if (visible <= 0f || size.minDimension <= 0f) return
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        val fresh = made == IntSize(w, h) && madeAt == centre && madeFor == density && madeSpan == span
        val image = map?.takeIf { fresh } ?: run {
            val plan = dimPlan(h, centre, span)
            val g = plan.grid(w, h)
            Bitmap.createBitmap(plan.bake(w, h), g.width, g.height, Bitmap.Config.ARGB_8888).asImageBitmap().also {
                map = it
                made = IntSize(w, h)
                madeAt = centre
                madeFor = density
                madeSpan = span
            }
        }
        drawImage(
            image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstSize = IntSize(w, h),
            alpha = visible.coerceAtMost(1f),
            colorFilter = tint,
            filterQuality = FilterQuality.Low,
        )
    }

    override fun onDetach() {
        map = null
    }
}
