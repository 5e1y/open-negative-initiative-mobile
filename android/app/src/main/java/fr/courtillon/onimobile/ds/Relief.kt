package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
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
