package fr.courtillon.onimobile.ds

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A key of one flat shape (owner, r28: no relief but the canisters'): its round rect filled with its face, its edge
 * antialiased, no wall, dish or light.
 */
object Caps {
    // A bitmap a key, made once for its colour and size: a cap is drawn every frame while it sinks or grows.
    private data class Made(val face: Int, val w: Int, val h: Int, val r: Float)

    private val made = object : LinkedHashMap<Made, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Made, ImageBitmap>) = size > DS.CapStyle.kept
    }

    // Keyed without formatting a string: a cap is looked up every frame it is drawn.
    fun image(face: Color, w: Int, h: Int, r: Float): ImageBitmap =
        synchronized(made) {
            made.getOrPut(Made(face.toArgb(), w, h, r)) {
                Bitmap.createBitmap(pixels(face, w, h, r), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
            }
        }

    /** The cap's pixels, `w` by `h`, as ARGB: its face wherever the round rect covers, at that coverage. */
    fun pixels(face: Color, w: Int, h: Int, r: Float): IntArray {
        val bx = w / 2f
        val by = h / 2f
        val rgb = face.toArgb() and 0xFFFFFF
        val pixels = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            val cover = (0.5f - sdf(i + 0.5f - bx, j + 0.5f - by, bx, by, r)).coerceIn(0f, 1f) * face.alpha
            if (cover > 0f) pixels[j * w + i] = ((cover * 255).roundToInt() shl 24) or rgb
        }
        return pixels
    }

    /** The signed distance from (`px`, `py`) to the edge of a round rect of half sizes `bx`, `by` and corners `r`. */
    private fun sdf(px: Float, py: Float, bx: Float, by: Float, r: Float): Float {
        val qx = kotlin.math.abs(px) - bx + r
        val qy = kotlin.math.abs(py) - by + r
        val outside = kotlin.math.hypot(kotlin.math.max(qx, 0f), kotlin.math.max(qy, 0f))
        return outside + min(kotlin.math.max(qx, qy), 0f) - r
    }
}

/**
 * A key of `face` laid in `box` at `at`, its corners `r`; `depth` 0 at rest to 1 pressed lays its pressed face over it.
 * It is made at `made`'s size and stretched to `box`, so a key that grows or sinks is never made again.
 */
fun DrawScope.cap(face: Color, at: Offset, box: Size, r: Float, depth: Float = 0f, made: Size = box) {
    val w = made.width.roundToInt()
    val h = made.height.roundToInt()
    if (w <= 0 || h <= 0 || box.width <= 0f || box.height <= 0f) return
    val radius = min(r * min(made.width, made.height) / min(box.width, box.height), min(w, h) / 2f)
    val dst = IntOffset(at.x.roundToInt(), at.y.roundToInt())
    val dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt())
    lay(face, w, h, radius, dst, dstSize, 1f)
    if (depth > 0f) lay(DS.CapStyle.press(face), w, h, radius, dst, dstSize, depth.coerceIn(0f, 1f))
}

/**
 * A cap `w` by `h` laid in `dst`: a wide one made only as wide as its two ends and a middle column stretched between
 * them, so a key across the screen costs its ends alone.
 */
private fun DrawScope.lay(face: Color, w: Int, h: Int, r: Float, dst: IntOffset, dstSize: IntSize, alpha: Float) {
    val k = ceil(r).toInt() + 1
    val made = 2 * k + 2
    if (w <= made) return drawImage(Caps.image(face, w, h, r), dstOffset = dst, dstSize = dstSize, alpha = alpha)
    val image = Caps.image(face, made, h, r)
    // Each end keeps its share of the box, as the whole cap stretched to it would.
    val end = (k * dstSize.width / w.toFloat()).roundToInt()
    val src = intArrayOf(0, k, k + 2, made)
    val x = intArrayOf(0, end, dstSize.width - end, dstSize.width)
    for (c in 0..2) {
        drawImage(
            image, IntOffset(src[c], 0), IntSize(src[c + 1] - src[c], h),
            IntOffset(dst.x + x[c], dst.y), IntSize(x[c + 1] - x[c], dstSize.height), alpha,
        )
    }
}
