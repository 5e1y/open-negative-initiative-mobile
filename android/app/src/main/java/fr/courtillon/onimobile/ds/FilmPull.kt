package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The roll's band in pixels: its photos end to end, each `pitch` wide, no frame and no rail round them. */
class FilmGauge(val height: Float) {
    val pitch = height * DarkroomStyle.framePitch

    /** Photo `k`'s left edge from where the band comes in once `pulled` photos are out: the first out leads, each next one behind it. */
    fun left(k: Int, pulled: Float): Float = (pulled - k - 1) * pitch

    /** The photos any part of which lies in the band's first `room` pixels. */
    fun seen(pulled: Float, room: Float, count: Int): IntRange {
        val first = ceil(pulled - 1 - room / pitch).toInt().coerceAtLeast(0)
        val last = floor(pulled).toInt().coerceAtMost(count - 1)
        return first..last
    }
}

/** A photo read back as the negative it was: each value turned over between a film's densest and its clear base. */
private fun turned(clear: Color, dense: Color) = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        val (from, to) = listOf(clear.red, clear.green, clear.blue) to listOf(dense.red, dense.green, dense.blue)
        for (c in 0..2) {
            this[c, c] = to[c] - from[c]
            this[c, 4] = from[c] * 255f
        }
    },
)

private val colourNegative = turned(DarkroomStyle.mask, DarkroomStyle.maskDense)
private val greyNegative = turned(DarkroomStyle.greyBase, DarkroomStyle.greyDense)

/**
 * A roll's photos drawn in as one band from `from` (its middle height) up to `end`, `pulled` of them so far: each a negative
 * until it has run through the light at `gate`, its photo from there. A photo with no picture yet is left to the ground.
 */
fun DrawScope.filmPull(gauge: FilmGauge, from: Offset, end: Float, gate: Float, pulled: Float, count: Int, mono: Boolean = false, picture: (Int) -> ImageBitmap?) {
    val top = from.y - gauge.height / 2
    if (end <= from.x || pulled <= 0f) return
    clipRect(from.x, top, end, top + gauge.height) {
        for (k in gauge.seen(pulled, end - from.x, count)) {
            // Both edges on whole pixels, each photo's end the next one's start: no seam shows between two.
            val left = (from.x + gauge.left(k, pulled)).roundToInt().toFloat()
            val frame = Rect(left, top, (from.x + gauge.left(k - 1, pulled)).roundToInt().toFloat(), top + gauge.height)
            val image = picture(k) ?: continue
            if (frame.left < gate) clipRect(frame.left, frame.top, min(frame.right, gate), frame.bottom) { fill(image, frame, if (mono) greyNegative else colourNegative) }
            if (frame.right > gate) clipRect(max(frame.left, gate), frame.top, frame.right, frame.bottom) { fill(image, frame, null) }
        }
    }
    if (from.x + pulled * gauge.pitch > gate) gateLight(gate, top, gauge.height)
}

/** The gate's light across the film at `x`: a fine line and its glow either side, added to what runs under it. */
private fun DrawScope.gateLight(x: Float, top: Float, height: Float) {
    val s = DarkroomStyle
    val glow = s.gateGlow.toPx()
    val light = DS.Colour.white
    val over = height * 0.1f
    val soft = Brush.horizontalGradient(0f to light.copy(alpha = 0f), 0.5f to light.copy(alpha = s.gateGlowAlpha), 1f to light.copy(alpha = 0f), startX = x - glow, endX = x + glow)
    drawRect(soft, Offset(x - glow, top), Size(glow * 2, height), blendMode = BlendMode.Plus)
    val w = s.gate.toPx()
    drawRoundRect(light, Offset(x - w / 2, top - over), Size(w, height + over * 2), CornerRadius(w / 2))
}

/** `image` cut to fill `to`, through `filter`. */
internal fun DrawScope.fill(image: ImageBitmap, to: Rect, filter: ColorFilter?, alpha: Float = 1f) {
    val k = min(image.width / to.width, image.height / to.height)
    val from = IntSize((to.width * k).roundToInt().coerceIn(1, image.width), (to.height * k).roundToInt().coerceIn(1, image.height))
    val left = to.left.roundToInt()
    val top = to.top.roundToInt()
    drawImage(
        image, IntOffset((image.width - from.width) / 2, (image.height - from.height) / 2), from,
        IntOffset(left, top), IntSize(to.right.roundToInt() - left, to.bottom.roundToInt() - top), alpha = alpha, colorFilter = filter,
    )
}
