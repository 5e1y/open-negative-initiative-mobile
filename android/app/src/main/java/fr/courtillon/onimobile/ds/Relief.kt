package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * The studio's keycap light (`ds/keycap/light.rs`): one Lambert light over the dark ground's ambient, each shade divided
 * by the flat face's, on four walls leaning out over the cap's rise and a dished face.
 */
object Relief {
    private val direction: Triple<Float, Float, Float> = run {
        val (azimuth, elevation) = Studio.Keys.keyLight.let { Math.toRadians(it.first.toDouble()) to Math.toRadians(it.second.toDouble()) }
        Triple((cos(elevation) * cos(azimuth)).toFloat(), (-cos(elevation) * sin(azimuth)).toFloat(), sin(elevation).toFloat())
    }
    private val ambient = Studio.Keys.keyAmbient.first

    private fun shade(x: Float, y: Float, z: Float): Float {
        val (lx, ly, lz) = direction
        return (ambient + max(0f, x * lx + y * ly + z * lz)) / (ambient + lz)
    }

    private fun wall(x: Float, y: Float, run: Float): Float {
        val length = hypot(run, Studio.Keys.keyRise)
        val lean = Studio.Keys.keyRise / length
        return shade(x * lean, y * lean, run / length)
    }

    /** The walls' shades, top, foot, left and right; a level knob's foot as steep as its top. */
    fun shades(level: Boolean): FloatArray {
        val (top, foot, side) = Triple(8f, 12f, 8f)
        val sole = wall(0f, 1f, if (level) top else foot)
        return floatArrayOf(wall(0f, -1f, top), sole + (1f - sole) * Studio.Keys.keyFootLift, wall(-1f, 0f, side), wall(1f, 0f, side))
    }

    /** The dished face's shade `t` of the way down its `height` in points: a shorter face dishes steeper. */
    fun dish(t: Float, height: Float): Float {
        val slope = 4f * Studio.Keys.keyDish * (2f * t - 1f) / max(height, 1f)
        val length = hypot(slope, 1f)
        return shade(0f, -slope / length, 1f / length)
    }

    /** `albedo` shaded by `s`, each channel clipped at white, at `alpha` of its own opacity. */
    fun lit(albedo: Color, s: Float, alpha: Float = 1f): Color =
        Color((albedo.red * s).coerceAtMost(1f), (albedo.green * s).coerceAtMost(1f), (albedo.blue * s).coerceAtMost(1f), albedo.alpha * alpha)
}

/**
 * A keycap's walls and dished face on `albedo` in the box at `at` of `size`, `wall` and `foot` its lit top and its foot,
 * as `light.rs` lays them; `points` is the box's height in desktop points, which sets the dish's slope.
 */
fun DrawScope.keycap(albedo: Color, at: Offset, size: Size, radius: Float, wall: Float, foot: Float, level: Boolean, points: Float) {
    if (size.width <= 0f || size.height <= 0f) return
    val (top, sole, left, right) = Relief.shades(level).let { listOf(it[0], it[1], it[2], it[3]) }
    val corner = CornerRadius(radius)
    val share = { v: Float -> (v / size.height).coerceIn(0f, 1f) }
    drawRoundRect(Brush.horizontalGradient(listOf(Relief.lit(albedo, left), Relief.lit(albedo, right)), at.x, at.x + size.width), at, size, corner)
    val lid = Brush.verticalGradient(
        share(wall) to Relief.lit(albedo, top), share(wall + radius) to Relief.lit(albedo, top, 0f),
        startY = at.y, endY = at.y + size.height,
    )
    drawRoundRect(lid, at, size, corner)
    val base = Brush.verticalGradient(
        1f - share(foot + radius) to Relief.lit(albedo, sole, 0f), 1f - share(foot) to Relief.lit(albedo, sole),
        startY = at.y, endY = at.y + size.height,
    )
    drawRoundRect(base, at, size, corner)
    val face = Offset(at.x + wall, at.y + wall)
    val faceSize = Size(size.width - 2 * wall, size.height - wall - foot)
    if (faceSize.width <= 0f || faceSize.height <= 0f) return
    val dishPoints = points * faceSize.height / size.height
    val dished = Brush.verticalGradient(
        listOf(Relief.lit(albedo, Relief.dish(0f, dishPoints)), Relief.lit(albedo, Relief.dish(1f, dishPoints))),
        startY = face.y, endY = face.y + faceSize.height,
    )
    drawRoundRect(dished, face, faceSize, CornerRadius(max(0f, radius - wall)))
}

/**
 * A keycap of one shape: its round rect filled with the dished face, the walls only the light and shade each throws
 * inside the edge, a Gaussian of `CapStyle.blur` in its wall's own tint, so no line parts the face from a wall.
 */
object Caps {
    // A bitmap a key, made once for its colour and size: a cap is drawn every frame while it sinks or grows.
    private val made = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>) = size > DS.CapStyle.kept
    }

    fun image(face: Color, w: Int, h: Int, r: Float, blur: Float, points: Float): ImageBitmap =
        synchronized(made) { made.getOrPut("${face.toArgb()} $w $h $r $blur $points") { paint(face, w, h, r, blur, points) } }

    private fun sdf(px: Float, py: Float, bx: Float, by: Float, r: Float): Float {
        val qx = abs(px) - (bx - r)
        val qy = abs(py) - (by - r)
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
    }

    /** The normal law's cumulative share at `x` (Abramowitz and Stegun 7.1.26). */
    private fun phi(x: Float): Float {
        val z = abs(x) / sqrt(2f)
        val t = 1f / (1f + 0.3275911f * z)
        val erf = 1f - (((((1.0614054f * t - 1.4531521f) * t) + 1.4214138f) * t - 0.28449672f) * t + 0.2548296f) * t * exp(-z * z)
        return 0.5f * (1f + if (x < 0f) -erf else erf)
    }

    private fun paint(face: Color, w: Int, h: Int, r: Float, blur: Float, points: Float): ImageBitmap {
        val (top, sole, left, right) = Relief.shades(false).let { listOf(it[0], it[1], it[2], it[3]) }
        val dishTop = Relief.lit(face, Relief.dish(0f, points))
        val dishFoot = Relief.lit(face, Relief.dish(1f, points))
        val shift = blur * DS.CapStyle.reach
        val sigma = blur * DS.CapStyle.sigma
        // Each wall's shade: the cap's outside moved inward by `shift` toward that wall and blurred.
        val walls = listOf(
            Triple(shift, 0f, Relief.lit(face, left)), Triple(-shift, 0f, Relief.lit(face, right)),
            Triple(0f, shift, Relief.lit(face, top)), Triple(0f, -shift, Relief.lit(face, sole)),
        )
        val bx = w / 2f
        val by = h / 2f
        val pixels = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            val px = i + 0.5f - bx
            val py = j + 0.5f - by
            val cover = (0.5f - sdf(px, py, bx, by, r)).coerceIn(0f, 1f)
            if (cover <= 0f) continue
            val ty = (j + 0.5f) / h
            var cr = dishTop.red + (dishFoot.red - dishTop.red) * ty
            var cg = dishTop.green + (dishFoot.green - dishTop.green) * ty
            var cb = dishTop.blue + (dishFoot.blue - dishTop.blue) * ty
            for ((dx, dy, tint) in walls) {
                val a = phi(sdf(px - dx, py - dy, bx, by, r) / sigma)
                cr += (tint.red - cr) * a
                cg += (tint.green - cg) * a
                cb += (tint.blue - cb) * a
            }
            pixels[j * w + i] = ((cover * 255).toInt() shl 24) or ((cr.coerceIn(0f, 1f) * 255).toInt() shl 16) or
                ((cg.coerceIn(0f, 1f) * 255).toInt() shl 8) or (cb.coerceIn(0f, 1f) * 255).toInt()
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/**
 * A keycap of `face` laid in `box` at `at`, its corners `r`; `depth` 0 at rest to 1 pressed softens its walls. It is
 * made at `made`'s size and stretched to `box`, so a cap that grows or sinks is never made again.
 */
fun DrawScope.cap(face: Color, at: Offset, box: Size, r: Float, depth: Float = 0f, made: Size = box) {
    val w = made.width.roundToInt()
    val h = made.height.roundToInt()
    if (w <= 0 || h <= 0 || box.width <= 0f || box.height <= 0f) return
    val radius = min(r * min(made.width, made.height) / min(box.width, box.height), min(w, h) / 2f)
    val blur = DS.CapStyle.blur.toPx()
    val points = h / density / DS.PHONE
    val dst = IntOffset(at.x.roundToInt(), at.y.roundToInt())
    val dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt())
    drawImage(Caps.image(face, w, h, radius, blur, points), dstOffset = dst, dstSize = dstSize)
    if (depth > 0f) {
        drawImage(Caps.image(face, w, h, radius, blur * DS.CapStyle.pressed, points), dstOffset = dst, dstSize = dstSize, alpha = depth.coerceIn(0f, 1f))
    }
}
