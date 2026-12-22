package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The bath's two paths, kept by whoever draws it and filled again each frame, so a pass makes none. */
class BathPaths {
    internal val wet = Path()
    internal val crest = Path()
}

/** Where the bath's front stands across `width` at `share` of its pass, `y` of the way down: none in at 0, all in at 1. */
fun bathFront(share: Float, y: Float, width: Float): Float {
    val s = DarkroomStyle
    val high = s.waveHeight * width
    val turn = 2 * PI.toFloat()
    val wave = 0.65f * sin(turn * (y * s.waves + share * s.waveRun)) + 0.35f * sin(turn * (y * s.waves * 2.3f - share * s.waveRun * 1.7f))
    return -high + (width + 2 * high) * share + high * wave
}

private fun BathPaths.lay(on: Rect, share: Float) {
    wet.rewind()
    crest.rewind()
    wet.moveTo(on.left, on.top)
    val steps = DarkroomStyle.waveSteps
    for (i in 0..steps) {
        val y = i / steps.toFloat()
        val x = on.left + bathFront(share, y, on.width)
        val at = on.top + y * on.height
        wet.lineTo(x, at)
        if (i == 0) crest.moveTo(x, at) else crest.lineTo(x, at)
    }
    wet.lineTo(on.left, on.bottom)
    wet.close()
}

/** The bath's light on `on` at `share`: a soft stretch behind its front and the crest itself, at `alpha`; nothing past `on`. */
private fun DrawScope.crest(paths: BathPaths, on: Rect, share: Float, alpha: Float) {
    val s = DarkroomStyle
    val light = DS.Colour.white
    val reach = on.width * s.bathLight
    val front = on.left + on.width * share
    clipRect(on.left, on.top, on.right, on.bottom) {
        val soft = Brush.horizontalGradient(0f to light.copy(alpha = 0f), 1f to light.copy(alpha = s.bathAlpha * alpha), startX = front - reach, endX = front + on.width * s.waveHeight)
        drawPath(paths.wet, soft)
        drawPath(paths.crest, light.copy(alpha = s.crestAlpha * alpha), style = Stroke(s.crest.toPx(), cap = StrokeCap.Round))
    }
}

/** The developer passing over the picture at `on`, `share` of its way, `alpha` of its light: an edit under way, seen on the photo. */
fun DrawScope.bathPass(paths: BathPaths, on: Rect, share: Float, alpha: Float = 1f) {
    paths.lay(on, share)
    crest(paths, on, share, alpha)
}

/** `under` seen only where the bath has not come yet, at `share` of its pass over `on`, its crest between the two. */
fun DrawScope.bathLeaves(paths: BathPaths, on: Rect, share: Float, under: DrawScope.() -> Unit) {
    if (share >= 1f) return
    paths.lay(on, share)
    clipPath(paths.wet, androidx.compose.ui.graphics.ClipOp.Difference) { under() }
    if (share > 0f) crest(paths, on, share, crestLight(share))
}

/** The crest's light over one pass: it comes up as the front enters and is gone as it leaves. */
private fun crestLight(share: Float): Float = min(1f, sin(PI.toFloat() * share.coerceIn(0f, 1f)) * 2f)

/** What this draws coming up behind the bath's front as `share` goes from 0, nothing, to 1, the whole of it; a fade when motion is reduced. */
@Composable
fun Modifier.bathed(share: () -> Float): Modifier {
    if (reducedMotion()) return graphicsLayer { alpha = share() }
    val paths = remember { BathPaths() }
    return drawWithContent {
        val k = share()
        if (k <= 0f) return@drawWithContent
        if (k >= 1f) return@drawWithContent drawContent()
        val on = Rect(Offset.Zero, size)
        paths.lay(on, k)
        clipPath(paths.wet) { this@drawWithContent.drawContent() }
        crest(paths, on, k, crestLight(k))
    }
}

/** A value's gain and lift, in the matrix's 0 to 255, `share` of the way through the developer: lights first, then the rest. */
internal fun developing(share: Float): Pair<Float, Float> {
    val left = 1f - share.coerceIn(0f, 1f)
    val gain = 1f + (DarkroomStyle.harsh - 1f) * left
    return gain to -255f * DarkroomStyle.dim * left
}

/** `picture` cut to fill this box, coming up as a print does in the developer while `share` goes from 0 to 1; read as it draws. */
@Composable
fun Modifier.developed(picture: ImageBitmap?, share: () -> Float): Modifier {
    picture ?: return this
    val matrix = remember { ColorMatrix() }
    return drawWithCache {
        // The picture's middle, on the box's shape.
        val k = min(picture.width / size.width.coerceAtLeast(1f), picture.height / size.height.coerceAtLeast(1f))
        val from = IntSize((size.width * k).roundToInt().coerceIn(1, picture.width), (size.height * k).roundToInt().coerceIn(1, picture.height))
        val at = IntOffset((picture.width - from.width) / 2, (picture.height - from.height) / 2)
        val to = IntSize(size.width.roundToInt(), size.height.roundToInt())
        onDrawWithContent {
            drawContent()
            val e = share()
            if (e <= 0f) return@onDrawWithContent
            val filter = if (e >= 1f) null else {
                val (gain, lift) = developing(e)
                for (c in 0..2) {
                    matrix[c, c] = gain
                    matrix[c, 4] = lift
                }
                ColorFilter.colorMatrix(matrix)
            }
            drawImage(picture, at, from, IntOffset.Zero, to, alpha = min(1f, e * 3f), colorFilter = filter)
        }
    }
}

/** The darkroom's safelight over a wait that fills the screen, `lit` of its strength: a red glow high on the ground. */
fun Modifier.safelight(lit: () -> Float): Modifier = drawWithCache {
    val s = DarkroomStyle
    val centre = Offset(size.width / 2, 0f)
    val reach = maxOf(size.width, size.height) * s.safelightReach
    val glow = Brush.radialGradient(0f to s.safelight.copy(alpha = s.safelightAlpha), 1f to s.safelight.copy(alpha = 0f), center = centre, radius = reach)
    onDrawBehind {
        val k = lit()
        if (k > 0f) drawRect(glow, Offset.Zero, Size(size.width, size.height), alpha = k)
    }
}
