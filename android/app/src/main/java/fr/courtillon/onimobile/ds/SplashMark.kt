package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

/** The splash's mark drawn by the app, the very same at rest, so the one takes the other's place unseen. */
internal class SplashMark {
    private val s = OpeningStyle
    private val notch = PathParser().parsePathString(s.notch).toPath()
    private val disc = PathParser().parsePathString(s.disc).toPath()

    /** Coming apart for `t` seconds, its centre at `middle`, `unit` pixels for each of the splash picture's. */
    fun DrawScope.draw(middle: Offset, unit: Float, t: Float) {
        if (t >= s.notchFor + s.notchLag * s.notches && t >= s.discFor) return
        withTransform({
            translate(middle.x, middle.y)
            scale(unit * s.markUnit, unit * s.markUnit, Offset.Zero)
            translate(-s.centre.x, -s.centre.y)
        }) {
            val top = s.centre - Offset(0f, s.ring)
            for (i in 0 until s.notches) {
                val gone = ((t - i * s.notchLag) / s.notchFor).coerceIn(0f, 1f)
                if (gone < 1f) rotate(i * 360f / s.notches, s.centre) { scale(1f - gone * gone, top) { drawPath(notch, DS.Colour.white) } }
            }
            val left = 1f - (t / s.discFor).coerceIn(0f, 1f)
            if (left > 0f) scale(left * left * left, 1f, s.centre) { drawPath(disc, DS.Colour.white) }
        }
    }
}
