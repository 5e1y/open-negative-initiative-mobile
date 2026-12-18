package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import fr.courtillon.onimobile.ds.DS
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Mat
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The engine's fit law (`Framing` in its screen), mirrored line for line so the pictures and the stand-in tile lie
 * where its surface lays the photo: a photo of `w` by `h` pixels in `stage` within `mat`, every length in pixels.
 */
internal class Lay(val w: Double, val h: Double, val stage: Bounds, val mat: Mat) {
    private val sw = stage.right - stage.left
    private val sh = stage.bottom - stage.top

    /** The region left inside `share` of the mat, from the stage's corner: its left, top, width and height. */
    fun region(share: Double): DoubleArray {
        val (l, t) = max(mat.left, 0.0) * share to max(mat.top, 0.0) * share
        val (r, b) = max(mat.right, 0.0) * share to max(mat.bottom, 0.0) * share
        return doubleArrayOf(l, t, max(sw - l - r, 1.0), max(sh - t - b, 1.0))
    }

    /** The scale fitting the photo whole inside the full mat. */
    val fit: Double = region(1.0).let { min(it[2] / w, it[3] / h) }

    /** The share of the mat left at scale `s`: whole at Fit, none from `release` times it. */
    fun melted(s: Double): Double =
        if (mat.release > 1.0) (1.0 - (s / fit - 1.0) / (mat.release - 1.0)).coerceIn(0.0, 1.0) else if (s <= fit) 1.0 else 0.0

    /** The share of the height to spare laid above the photo: the bias for a frame fitted by its width, not too wide. */
    private fun above(): Double {
        val (rw, rh) = region(1.0).let { it[2] to it[3] }
        val byWidth = w * rh > h * rw
        return if (byWidth && h > 0.0 && w / h <= mat.panorama) mat.bias.coerceIn(0.0, 1.0) else 0.5
    }

    /** The photo at scale `s` (Fit when null) moved by `offset` from its place, in the stage's coordinates. */
    fun image(s: Double?, ox: Double = 0.0, oy: Double = 0.0): Bounds {
        val scale = s ?: fit
        val (iw, ih) = w * scale to h * scale
        val (rx, ry, rw, rh) = region(melted(scale)).toList()
        val share = if (ih < rh) above() else 0.5
        val x = stage.left + rx + (rw - iw) / 2 + ox
        val y = stage.top + ry + share * (rh - ih) + oy
        return Bounds(x, y, x + iw, y + ih)
    }

    /** How far a pan reaches at scale `s` along each axis: the photo still covering the region it overflows. */
    fun limit(s: Double): Pair<Double, Double> {
        val (_, _, rw, rh) = region(melted(s)).toList()
        return max(w * s - rw, 0.0) / 2 to max(h * s - rh, 0.0) / 2
    }

    /** `offset` held where the photo still covers the region it overflows at scale `s`. */
    fun clamp(s: Double, ox: Double, oy: Double): Pair<Double, Double> {
        val (lx, ly) = limit(s)
        return ox.coerceIn(-lx, lx) to oy.coerceIn(-ly, ly)
    }

    /** The offset laying the photo's point `cx`, `cy` (fractions) at the stage's centre at scale `s`, held lawful. */
    fun at(s: Double?, cx: Double, cy: Double): Pair<Double, Double> {
        val to = s ?: fit
        val (rx, ry, rw, rh) = region(melted(to)).toList()
        val (x, y) = sw / 2 - (cx - 0.5) * w * to to sh / 2 - (cy - 0.5) * h * to
        return clamp(to, x - (rx + rw / 2), y - (ry + rh / 2))
    }
}

/** Where a photo of `w` by `h` pixels lies at `over` times Fit in `stage` within `mat`. */
internal fun fitted(stage: Bounds, w: Double, h: Double, mat: Mat, over: Double = 1.0): Bounds =
    Lay(w, h, stage, mat).let { it.image(it.fit * over) }

/** The hairline's strength at `over` times Fit: whole at Fit, gone by `hairlineGone` times it. */
internal fun hairlineAlpha(over: Double): Float {
    val gone = DS.PrintStyle.hairlineGone.toDouble()
    return (1.0 - (over - 1.0) / (gone - 1.0)).coerceIn(0.0, 1.0).toFloat()
}

/** The part of `a` inside `b`, empty where they part. */
internal fun meet(a: Bounds, b: Bounds): Bounds {
    val (l, t) = max(a.left, b.left) to max(a.top, b.top)
    return Bounds(l, t, max(l, min(a.right, b.right)), max(t, min(a.bottom, b.bottom)))
}

/**
 * A line a physical pixel wide just outside the print `d` lays, never over one of its pixels, clipped to its stage, at
 * `strength` of the hairline's ink and less as the print is zoomed past Fit.
 */
internal fun DrawScope.hairline(d: Displayed, strength: Float) {
    val alpha = strength * hairlineAlpha(d.scale / d.fit)
    if (alpha <= 0f) return
    val p = d.photo
    val (l, t) = floor(p.left).toFloat() to floor(p.top).toFloat()
    val (r, b) = ceil(p.right).toFloat() to ceil(p.bottom).toFloat()
    val ink = DS.PrintStyle.hairline.let { it.copy(alpha = it.alpha * alpha) }
    val s = d.stage
    clipRect(s.left.toFloat(), s.top.toFloat(), s.right.toFloat(), s.bottom.toFloat()) {
        drawRect(ink, Offset(l - 1f, t - 1f), Size(1f, b - t + 2f))
        drawRect(ink, Offset(r, t - 1f), Size(1f, b - t + 2f))
        drawRect(ink, Offset(l, t - 1f), Size(r - l, 1f))
        drawRect(ink, Offset(l, b), Size(r - l, 1f))
    }
}
