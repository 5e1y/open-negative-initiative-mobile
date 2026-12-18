package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.catchOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Edge
import uniffi.oni_mobile_ffi.Mat
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Where a double tap takes the view `d`: from Fit, or within its detent, to 100 % (twice Fit for a scan no larger than
 * the screen); from any other zoom, 100 % panned away included, back to Fit, which is null.
 */
internal fun target(d: Displayed): Double? {
    val atFit = d.fitted || abs(d.scale / d.fit - 1.0) <= DS.ViewStyle.detent
    if (!atFit) return null
    return if (1.0 <= d.fit) 2 * d.fit else 1.0
}

/**
 * The photo's point under a tap at `tx`, `ty` on the view `d`, a tap on the mat taken at the nearest edge: `centre`
 * says which point to lay at the stage's centre at scale `s` so that one stays under the finger.
 */
internal class Anchor(d: Displayed, private val tx: Double, private val ty: Double) {
    private val pw = d.photo.right - d.photo.left
    private val ph = d.photo.bottom - d.photo.top
    private val px = ((tx - d.photo.left) / pw).coerceIn(0.0, 1.0)
    private val py = ((ty - d.photo.top) / ph).coerceIn(0.0, 1.0)
    private val sx = (d.stage.left + d.stage.right) / 2
    private val sy = (d.stage.top + d.stage.bottom) / 2
    private val s0 = d.scale

    fun centre(s: Double): Pair<Double, Double> = px - (tx - sx) / (pw * s / s0) to py - (ty - sy) / (ph * s / s0)
}

/**
 * The double tap's flight: the log of the scale caught on its target on REVEAL, the view laid whole on each frame
 * through `view` with the tapped point under the finger; `landed` once, told whether it went to a zoom.
 */
internal class Glide {
    var scope: CoroutineScope? = null
    private var job: Job? = null

    fun cancel() {
        job?.cancel()
        job = null
    }

    fun toggle(d: Displayed, at: Offset, view: (Double?, Double, Double) -> Unit, landed: (Boolean) -> Unit) {
        cancel()
        val scope = scope ?: return
        val to = target(d)
        val anchor = Anchor(d, at.x.toDouble(), at.y.toDouble())
        job = scope.launch {
            catchOn(ln(d.scale).toFloat(), ln(to ?: d.fit).toFloat(), 0f) { v ->
                val s = exp(v.toDouble())
                val (cx, cy) = anchor.centre(s)
                view(s, cx, cy)
            }
            if (to == null) view(null, 0.5, 0.5)
            landed(to != null)
        }
    }
}

/**
 * The pictures' own view when the engine cannot draw on the surface, by the engine's law (`Lay`): its scale against
 * the full resolution (null fits), its offset, the stage the box leaves beside the band `covered` along `edge`.
 */
@Stable
internal class Framing {
    var scale by mutableStateOf<Double?>(null)
    var offset by mutableStateOf(Offset.Zero)
    var box by mutableStateOf(Size.Zero)
    /** The picture drawn, and the full resolution's long side, which 100 % is measured against. */
    var picture by mutableStateOf(Size.Zero)
    var fullLong by mutableStateOf<Double?>(null)
    var mat by mutableStateOf(Mat(0.0, 0.0, 0.0, 0.0, 1.0, 0.5, 0.0))
    var edge = Edge.BOTTOM
    var covered: () -> Float = { 0f }

    /** The box less the band along the edge. */
    fun stage(): Bounds {
        val (w, h) = box.width.toDouble() to box.height.toDouble()
        val band = covered().toDouble()
        return when (edge) {
            Edge.BOTTOM -> Bounds(0.0, 0.0, w, max(0.0, h - band))
            Edge.TOP -> Bounds(0.0, band, w, max(band, h))
            Edge.RIGHT -> Bounds(0.0, 0.0, max(0.0, w - band), h)
            Edge.LEFT -> Bounds(band, 0.0, max(band, w), h)
        }
    }

    fun lay(): Lay? {
        if (picture.width <= 0f || picture.height <= 0f || box.width <= 0f || box.height <= 0f) return null
        val long = max(picture.width, picture.height).toDouble()
        val k = (fullLong ?: long) / long
        return Lay(picture.width * k, picture.height * k, stage(), mat)
    }

    /** Where the picture lies now, as the engine tells its own. */
    fun displayed(): Displayed? {
        val lay = lay() ?: return null
        val s = scale ?: lay.fit
        val (ox, oy) = lay.clamp(s, offset.x.toDouble(), offset.y.toDouble())
        return Displayed(lay.image(scale, ox, oy), lay.stage, s, lay.fit, scale == null, lay.w, lay.h, 0.toUByte(), false)
    }

    /** A pinch by `by` and a drag by `pan`: never under Fit nor past `most` times it, every edge covered. */
    fun pinch(by: Float, pan: Offset) {
        val lay = lay() ?: return
        val s = ((scale ?: lay.fit) * by).coerceIn(lay.fit, lay.fit * DS.ViewStyle.most)
        val (ox, oy) = lay.clamp(s, offset.x.toDouble() + pan.x, offset.y.toDouble() + pan.y)
        scale = if (s <= lay.fit) null else s
        offset = Offset(ox.toFloat(), oy.toFloat())
    }

    /** The view set whole, as the engine's: `s` (null fits) with the point `cx`, `cy` at the stage's centre. */
    fun view(s: Double?, cx: Double, cy: Double) {
        val lay = lay() ?: return
        val to = s?.coerceIn(lay.fit, lay.fit * DS.ViewStyle.most)
        val (ox, oy) = lay.at(to, cx, cy)
        scale = to?.takeIf { it > lay.fit }
        offset = Offset(ox.toFloat(), oy.toFloat())
    }

    fun reset() {
        scale = null
        offset = Offset.Zero
    }
}
