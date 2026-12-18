package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.FilterQuality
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
import kotlin.math.ceil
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
 * The walls of a lit shape: the light its top wall throws inside its edge and the shade its foot wall throws, each a
 * Gaussian `sigma` wide of the shape's outside moved `shift` inward, as the keycap's; no face, no line.
 */
object Walls {
    /** A round rect's signed distance at (`px`, `py`) from its centre, its half sides `bx` and `by`, its corners `r`. */
    fun sdf(px: Float, py: Float, bx: Float, by: Float, r: Float): Float {
        val qx = abs(px) - (bx - r)
        val qy = abs(py) - (by - r)
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
    }

    /** The normal law's cumulative share at `x` (Abramowitz and Stegun 7.1.26). */
    fun phi(x: Float): Float {
        val z = abs(x) / sqrt(2f)
        val t = 1f / (1f + 0.3275911f * z)
        val erf = 1f - (((((1.0614054f * t - 1.4531521f) * t) + 1.4214138f) * t - 0.28449672f) * t + 0.2548296f) * t * exp(-z * z)
        return 0.5f * (1f + if (x < 0f) -erf else erf)
    }

    /** `tint` laid over `rgb` as much as the shape's outside, moved (`dx`, `dy`) and blurred, reaches the pixel. */
    fun blend(rgb: FloatArray, px: Float, py: Float, dx: Float, dy: Float, bx: Float, by: Float, r: Float, sigma: Float, tint: Color) {
        val a = phi(sdf(px - dx, py - dy, bx, by, r) / sigma) * tint.alpha
        rgb[0] += (tint.red - rgb[0]) * a
        rgb[1] += (tint.green - rgb[1]) * a
        rgb[2] += (tint.blue - rgb[2]) * a
    }

    /** The top wall's `lit` then the foot wall's `shade` laid over `rgb` at the pixel (`px`, `py`). */
    fun light(rgb: FloatArray, px: Float, py: Float, bx: Float, by: Float, r: Float, shift: Float, sigma: Float, lit: Color, shade: Color) {
        blend(rgb, px, py, 0f, shift, bx, by, r, sigma, lit)
        blend(rgb, px, py, 0f, -shift, bx, by, r, sigma, shade)
    }

    /** How far inside the edge a wall still shows, in pixels, at `blur`. */
    fun reach(blur: Float): Int = ceil(blur * (DS.CapStyle.reach + 4f * DS.CapStyle.sigma)).toInt()

    /** How deep inside the edge every wall's share is exactly nothing, its Gaussian six `sigma` behind its `shift`. */
    fun clear(shift: Float, sigma: Float): Float = shift + 6f * sigma

    // An overlay a shape, made once for its tints, corners and blur: a print's is drawn every frame it scrolls.
    private val made = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>) = size > DS.CapStyle.kept
    }

    /** The walls alone, `w` by `h` pixels with corners `r`, over nothing: transparent where neither reaches. */
    fun image(w: Int, h: Int, r: Float, blur: Float, lit: Color, shade: Color): ImageBitmap =
        synchronized(made) { made.getOrPut("$w $h $r $blur ${lit.toArgb()} ${shade.toArgb()}") { paint(w, h, r, blur, lit, shade) } }

    private fun paint(w: Int, h: Int, r: Float, blur: Float, lit: Color, shade: Color): ImageBitmap {
        val shift = blur * DS.CapStyle.reach
        val sigma = blur * DS.CapStyle.sigma
        val (bx, by) = w / 2f to h / 2f
        val pixels = IntArray(w * h)
        val rgb = FloatArray(3)
        val dark = FloatArray(3)
        val clear = clear(shift, sigma)
        for (j in 0 until h) for (i in 0 until w) {
            val px = i + 0.5f - bx
            val py = j + 0.5f - by
            val d = sdf(px, py, bx, by, r)
            val cover = (0.5f - d).coerceIn(0f, 1f)
            if (cover <= 0f || d < -clear) continue
            // Laid over black and over white, the two give the overlay's own colour and opacity back.
            rgb.fill(1f)
            dark.fill(0f)
            light(rgb, px, py, bx, by, r, shift, sigma, lit, shade)
            light(dark, px, py, bx, by, r, shift, sigma, lit, shade)
            val alpha = (1f - (rgb[1] - dark[1])).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val ink = { k: Int -> ((dark[k] / alpha).coerceIn(0f, 1f) * 255).roundToInt() }
            pixels[j * w + i] = ((alpha * cover * 255).roundToInt() shl 24) or (ink(0) shl 16) or (ink(1) shl 8) or ink(2)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/**
 * The walls of `shape`, a round rect at whole pixels, laid over what is drawn: its corners and edges from one small
 * overlay, its edges stretched along their length, where a wall's light does not change, and nothing over its middle.
 */
fun DrawScope.walls(shape: RoundRect, lit: Color, shade: Color, blur: Float = DS.CapStyle.blur.toPx()) {
    val (w, h) = shape.width.roundToInt() to shape.height.roundToInt()
    if (w <= 0 || h <= 0) return
    val r = min(shape.topLeftCornerRadius.x, min(w, h) / 2f)
    val k = ceil(r).toInt() + Walls.reach(blur) + 1
    val at = IntOffset(shape.left.roundToInt(), shape.top.roundToInt())
    if (w <= 2 * k + 1 || h <= 2 * k + 1) {
        drawImage(Walls.image(w, h, r, blur, lit, shade), dstOffset = at, dstSize = IntSize(w, h), filterQuality = FilterQuality.None)
        return
    }
    val side = 2 * k + 1
    val image = Walls.image(side, side, r, blur, lit, shade)
    // Three bands each way: a corner's k pixels, the one pixel in the middle stretched, the far corner's k.
    val src = intArrayOf(0, k, k + 1, side)
    val dst = intArrayOf(0, k, w - k, w)
    val dstY = intArrayOf(0, k, h - k, h)
    for (row in 0..2) for (col in 0..2) {
        if (row == 1 && col == 1) continue
        drawImage(
            image,
            srcOffset = IntOffset(src[col], src[row]), srcSize = IntSize(src[col + 1] - src[col], src[row + 1] - src[row]),
            dstOffset = IntOffset(at.x + dst[col], at.y + dstY[row]), dstSize = IntSize(dst[col + 1] - dst[col], dstY[row + 1] - dstY[row]),
            filterQuality = FilterQuality.None,
        )
    }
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
        synchronized(made) {
            made.getOrPut("${face.toArgb()} $w $h $r $blur $points") {
                Bitmap.createBitmap(pixels(face, w, h, r, blur, points), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
            }
        }

    /** The cap's pixels, `w` by `h`, as ARGB: the dished face, its side walls, then its top and foot as `Walls` light them. */
    fun pixels(face: Color, w: Int, h: Int, r: Float, blur: Float, points: Float): IntArray {
        val (top, sole, left, right) = Relief.shades(false).let { listOf(it[0], it[1], it[2], it[3]) }
        val dishTop = Relief.lit(face, Relief.dish(0f, points))
        val dishFoot = Relief.lit(face, Relief.dish(1f, points))
        val shift = blur * DS.CapStyle.reach
        val sigma = blur * DS.CapStyle.sigma
        val (lit, shade) = Relief.lit(face, top) to Relief.lit(face, sole)
        val (west, east) = Relief.lit(face, left) to Relief.lit(face, right)
        val bx = w / 2f
        val by = h / 2f
        val pixels = IntArray(w * h)
        val rgb = FloatArray(3)
        val clear = Walls.clear(shift, sigma)
        for (j in 0 until h) for (i in 0 until w) {
            val px = i + 0.5f - bx
            val py = j + 0.5f - by
            val d = Walls.sdf(px, py, bx, by, r)
            val cover = (0.5f - d).coerceIn(0f, 1f)
            if (cover <= 0f) continue
            val ty = (j + 0.5f) / h
            rgb[0] = dishTop.red + (dishFoot.red - dishTop.red) * ty
            rgb[1] = dishTop.green + (dishFoot.green - dishTop.green) * ty
            rgb[2] = dishTop.blue + (dishFoot.blue - dishTop.blue) * ty
            // Each wall's shade: the cap's outside moved inward by `shift` toward that wall and blurred; none reaches the deep face.
            if (d >= -clear) {
                Walls.blend(rgb, px, py, shift, 0f, bx, by, r, sigma, west)
                Walls.blend(rgb, px, py, -shift, 0f, bx, by, r, sigma, east)
                Walls.light(rgb, px, py, bx, by, r, shift, sigma, lit, shade)
            }
            pixels[j * w + i] = ((cover * 255).toInt() shl 24) or ((rgb[0].coerceIn(0f, 1f) * 255).toInt() shl 16) or
                ((rgb[1].coerceIn(0f, 1f) * 255).toInt() shl 8) or (rgb[2].coerceIn(0f, 1f) * 255).toInt()
        }
        return pixels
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
    lay(face, w, h, radius, blur, points, dst, dstSize, 1f)
    if (depth > 0f) lay(face, w, h, radius, blur * DS.CapStyle.pressed, points, dst, dstSize, depth.coerceIn(0f, 1f))
}

/**
 * A cap `w` by `h` laid in `dst`: a wide one made only as wide as its two ends and a middle column stretched between
 * them, where no wall's light changes along its length, so a key across the screen costs its ends alone.
 */
private fun DrawScope.lay(face: Color, w: Int, h: Int, r: Float, blur: Float, points: Float, dst: IntOffset, dstSize: IntSize, alpha: Float) {
    val k = ceil(r).toInt() + Walls.reach(blur) + 1
    val made = 2 * k + 2
    if (w <= made) return drawImage(Caps.image(face, w, h, r, blur, points), dstOffset = dst, dstSize = dstSize, alpha = alpha)
    val image = Caps.image(face, made, h, r, blur, points)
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
