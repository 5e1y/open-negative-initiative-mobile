package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.random.Random

/** The hues at the square's four sides, `low` to `high` across, `down` to `up`. */
data class FieldInks(val low: Color, val high: Color, val down: Color, val up: Color)

/** The square's ground: its four hues blended in OKLab, darkest in its middle, where most of the work is done. */
internal object FieldArt {
    /** Pixels a side: enough for a blend this smooth, stretched to the square. */
    const val SIDE = 192
    private const val DARK = 0.40f
    private const val LIFT = 0.10f
    /** How early a hue shows on its way out, and each side's weight, so neither drowns the other in a corner. */
    private const val EARLY = 0.85f
    private const val ACROSS = 0.78f
    private const val UP = 1.05f

    private var last: Pair<FieldInks, ImageBitmap>? = null

    /** The ground in `inks`, drawn once and kept; a few milliseconds the first time, so asked ahead of its first frame. */
    @Synchronized
    fun of(inks: FieldInks): ImageBitmap {
        last?.let { (of, art) -> if (of == inks) return art }
        val noise = Random(1)
        val sides = listOf(inks.low, inks.high, inks.down, inks.up).map { it.convert(ColorSpaces.Oklab) }
        val pixels = IntArray(SIDE * SIDE)
        for (j in 0 until SIDE) for (i in 0 until SIDE) {
            val c = blend(sides, i * 2f / (SIDE - 1) - 1f, 1f - j * 2f / (SIDE - 1)).convert(ColorSpaces.ExtendedSrgb)
            // Half a level of noise breaks the bands eight bits would leave in so slow a blend.
            val n = noise.nextFloat()
            val byte = { v: Float -> (v * 255f + n).toInt().coerceIn(0, 255) }
            pixels[j * SIDE + i] = (0xFF shl 24) or (byte(c.red) shl 16) or (byte(c.green) shl 8) or byte(c.blue)
        }
        val art = android.graphics.Bitmap.createBitmap(pixels, SIDE, SIDE, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        last = inks to art
        return art
    }

    /** The colour at `x`, `y`, each from -1 to 1, between the four `sides` read in OKLab. */
    private fun blend(sides: List<Color>, x: Float, y: Float): Color {
        val a = if (x < 0) sides[0] else sides[1]
        val b = if (y < 0) sides[2] else sides[3]
        val p = abs(x).pow(EARLY)
        val q = abs(y).pow(EARLY)
        return Color(DARK + LIFT * max(p, q), a.green * p * ACROSS + b.green * q * UP, a.blue * p * ACROSS + b.blue * q * UP, 1f, ColorSpaces.Oklab)
    }
}
