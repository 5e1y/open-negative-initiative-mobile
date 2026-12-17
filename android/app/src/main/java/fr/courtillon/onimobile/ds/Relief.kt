package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
 * A soft keycap of `face` at `at` of `box`, its corners `r`: lit from above, sheened over its upper half, its foot in
 * shade, standing on the panel by the shadow it casts; `depth` 0 at rest to 1 pressed sinks it and dims its light.
 */
fun DrawScope.pillow(face: Color, at: Offset, box: Size, r: Float, depth: Float = 0f) {
    if (box.width <= 0f || box.height <= 0f) return
    val p = DS.PillowStyle
    val rest = 1f - depth
    val sunk = at + Offset(0f, p.travel.toPx() * depth)
    val corner = CornerRadius(r)
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.TRANSPARENT
            setShadowLayer(p.blur.toPx() * (0.35f + 0.65f * rest), 0f, p.drop.toPx() * (0.25f + 0.75f * rest), p.shadow.toArgb())
        }
        canvas.nativeCanvas.drawRoundRect(sunk.x, sunk.y, sunk.x + box.width, sunk.y + box.height, r, r, paint)
    }
    val lit = toward(face, 0f, p.pressedSink * depth)
    val body = Brush.verticalGradient(
        0f to toward(lit, 1f, p.lift * rest), 0.5f to lit, 1f to toward(lit, 0f, p.sink),
        startY = sunk.y, endY = sunk.y + box.height,
    )
    drawRoundRect(body, sunk, box, corner)
    val inset = box.height * p.sheenInset
    val sheenBox = Size(box.width - 2 * inset, box.height * p.sheenReach)
    val sheen = p.sheen.copy(alpha = p.sheen.alpha * (p.pressedSheen + (1f - p.pressedSheen) * rest))
    drawRoundRect(
        Brush.verticalGradient(listOf(sheen, Color.Transparent), sunk.y + inset * 0.5f, sunk.y + inset * 0.5f + sheenBox.height),
        sunk + Offset(inset, inset * 0.5f), sheenBox, CornerRadius(max(0f, r - inset)),
    )
    val line = density
    val edge = Size(box.width - line, box.height - line)
    val edgeAt = sunk + Offset(line / 2, line / 2)
    drawRoundRect(Brush.verticalGradient(listOf(p.rim, Color.Transparent), sunk.y, sunk.y + box.height * 0.5f), edgeAt, edge, corner, style = Stroke(line))
    drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, p.footRim), sunk.y + box.height * 0.5f, sunk.y + box.height), edgeAt, edge, corner, style = Stroke(line))
}
