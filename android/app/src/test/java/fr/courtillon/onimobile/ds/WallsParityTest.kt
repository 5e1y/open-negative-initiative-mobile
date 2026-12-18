package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The keycap drawn through `Walls` keeps every pixel of the cap whose walls were laid inline, frozen below. */
class WallsParityTest {
    private fun sdf(px: Float, py: Float, bx: Float, by: Float, r: Float): Float {
        val qx = abs(px) - (bx - r)
        val qy = abs(py) - (by - r)
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
    }

    private fun phi(x: Float): Float {
        val z = abs(x) / sqrt(2f)
        val t = 1f / (1f + 0.3275911f * z)
        val erf = 1f - (((((1.0614054f * t - 1.4531521f) * t) + 1.4214138f) * t - 0.28449672f) * t + 0.2548296f) * t * exp(-z * z)
        return 0.5f * (1f + if (x < 0f) -erf else erf)
    }

    /** The cap's pixels as they were painted before its walls were shared. */
    private fun before(face: Color, w: Int, h: Int, r: Float, blur: Float, points: Float): IntArray {
        val (top, sole, left, right) = Relief.shades(false).let { listOf(it[0], it[1], it[2], it[3]) }
        val dishTop = Relief.lit(face, Relief.dish(0f, points))
        val dishFoot = Relief.lit(face, Relief.dish(1f, points))
        val shift = blur * DS.CapStyle.reach
        val sigma = blur * DS.CapStyle.sigma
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
        return pixels
    }

    @Test
    fun theKeycapKeepsEveryPixel() {
        // The accent key and a plain keycap at a phone's 2.625, a knob and the docked key's size among them.
        val cases = listOf(
            listOf(DS.Colour.accent, 412, 121, 24f, 7.875f, 46f),
            listOf(DS.Colour.control, 300, 121, 24f, 7.875f, 46f),
            listOf(DS.Colour.control, 58, 84, 10f, 7.875f, 32f),
            listOf(DS.Colour.accent, 560, 147, 26f, 7.875f, 56f),
            listOf(DS.Colour.warning, 120, 121, 24f, 5.5f, 46f),
        )
        for (c in cases) {
            val (face, w, h) = Triple(c[0] as Color, c[1] as Int, c[2] as Int)
            val (r, blur, points) = Triple(c[3] as Float, c[4] as Float, c[5] as Float)
            assertArrayEquals("$c", before(face, w, h, r, blur, points), Caps.pixels(face, w, h, r, blur, points))
        }
        // Twin: a wall's tint one step off changes the cap, so the comparison sees a wall.
        val off = Caps.pixels(DS.Colour.accent, 412, 121, 24f, 7.875f, 46f)
        assertNotEquals(before(DS.Colour.accent, 412, 121, 24f, 7.0f, 46f).toList(), off.toList())
    }
}
