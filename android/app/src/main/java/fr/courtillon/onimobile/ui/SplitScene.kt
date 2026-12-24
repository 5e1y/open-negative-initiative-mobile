package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.SplitStyle
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.lifted
import fr.courtillon.onimobile.ds.sprung
import fr.courtillon.onimobile.roll.Split
import fr.courtillon.onimobile.roll.SplitScan
import kotlin.math.max
import kotlin.math.min

/** Where scans of `aspects` lie under one another in a room `wide`, narrow ones side by side, and how tall they stand. */
internal class SplitLaid(val rects: List<Rect>, val tall: Float) {
    companion object {
        fun of(aspects: List<Float>, wide: Float, tall: Float, columns: Int, gap: Float): SplitLaid {
            aspects.singleOrNull()?.let { a ->
                val w = min(wide, tall * SplitStyle.alone * a)
                return SplitLaid(listOf(Rect(Offset((wide - w) / 2, 0f), Size(w, w / a))), w / a)
            }
            val cells = columns * 2
            val cell = (wide - gap * (cells - 1)) / cells
            val rects = ArrayList<Rect>()
            var (at, top, foot) = Triple(0, 0f, 0f)
            for (a in aspects) {
                val takes = if (a < SplitStyle.narrow) 1 else 2
                if (at + takes > cells) {
                    at = 0
                    top = foot + gap
                }
                val w = cell * takes + gap * (takes - 1)
                rects += Rect(Offset(at * (cell + gap), top), Size(w, w / a))
                at += takes
                foot = max(foot, top + w / a)
            }
            return SplitLaid(rects, foot)
        }
    }
}

/** Part `place` of a picture lying at `at`. */
internal fun Rect.part(place: Rect) = Rect(left + place.left * width, top + place.top * height, left + place.right * width, top + place.bottom * height)

/**
 * The scans of `split` parted a frame at a time: each in its turn goes dark while its photos light up one after the other,
 * and `said` counts them. Then, at the hand's word, the photos fly to their places. Times are in seconds; `still`, all is done at once.
 */
@Stable
internal class SplitScene(val split: Split, val still: Boolean) {
    var t by mutableFloatStateOf(0f)
        private set
    private val began = FloatArray(split.scans.size) { if (still) Float.NEGATIVE_INFINITY else Float.POSITIVE_INFINITY }
    private var next = if (still) split.scans.size else 0
    private var due = SplitStyle.begins
    private var over by mutableStateOf(still)
    /** When the photos took off, none while they lie on their scans. */
    var left by mutableStateOf<Float?>(null)
        private set

    /** Every scan parted: the hand may take over. */
    val ready: Boolean get() = over

    fun step(now: Float) {
        t = now
        if (next >= split.scans.size) {
            if (now >= due) over = true
            return
        }
        val scan = split.scans[next]
        if (now < due || !scan.read) return
        began[next] = now
        next++
        due = now + if (next < split.scans.size) SplitStyle.next(scan.count) else SplitStyle.apart(scan.count) * scan.count + SplitStyle.rests
    }

    suspend fun run() {
        if (still) return
        val start = withFrameNanos { it }
        while (!over) step((withFrameNanos { it } - start) / 1e9f)
    }

    /** The photos all told apart at once: the hand did not wait. */
    fun skip() {
        next = split.scans.size
        over = true
    }

    private fun since(k: Int, i: Int) = t - began[k] - i * SplitStyle.apart(split.scans[k].count)

    /** How far scan `k` has come up into its place. */
    fun risen(k: Int): Float = if (still) 1f else eased(t - k * SplitStyle.comesApart, 0f, SplitStyle.comes)

    /** How dark scan `k`'s film has gone. */
    fun dark(k: Int): Float = if (over) 1f else eased(t - began[k], 0f, SplitStyle.dims)

    /** How much photo `i` of scan `k` lights up as it is cut out: nothing, its most at `peak`, nothing again. */
    fun light(k: Int, i: Int): Float {
        if (over) return 0f
        val x = since(k, i) / SplitStyle.cuts
        return if (x <= 0f || x >= 1f) 0f else if (x < SplitStyle.peak) eased(x, 0f, SplitStyle.peak) else 1f - eased(x, SplitStyle.peak, 1f - SplitStyle.peak)
    }

    /** How many photos are told apart so far. */
    fun said(): Int = if (over) split.count else split.scans.indices.sumOf { k -> (0 until split.scans[k].count).count { since(k, it) >= 0f } }

    /** The photos take off, each from its place on its scan. */
    fun fly() {
        if (left == null) left = t
    }

    private fun lag(n: Int) = min(SplitStyle.fliesApart, SplitStyle.spread / max(1, n))

    suspend fun flight(n: Int) {
        val at = left ?: return
        if (still) return
        val start = withFrameNanos { it }
        val whole = lag(n) * n + SplitStyle.flies + SplitStyle.stands
        while (t - at < whole) t = at + (withFrameNanos { it } - start) / 1e9f
    }

    /** This far into the flight, for a picture of it. */
    fun hold(now: Float, flying: Float? = null) {
        while (t < now && !over) step(t + 1f / 60)
        t = now
        if (flying != null) {
            left = now
            t = now + flying
        }
    }

    private val flying: Float get() = left?.let { t - it } ?: 0f
    /** How far photo `i` of `n` is from its scan, a spring's swing past its place included. */
    fun flown(i: Int, n: Int): Float = if (still) 1f else sprung(flying - i * lag(n), SplitStyle.swings, SplitStyle.damping)
    val gone: Float get() = if (still) 1f else span(flying, 0f, SplitStyle.goes)
    val counted: Float get() = if (still) 1f else span(flying, SplitStyle.counts, SplitStyle.goes)
}

/** `picture` laid whole at `at`, the grey of a photo to come where it is not read. */
internal fun DrawScope.laid(picture: ImageBitmap?, at: Rect, alpha: Float = 1f) {
    if (picture == null) return drawRect(DS.StripStyle.skeleton, at.topLeft, at.size, alpha)
    withTransform({
        translate(at.left, at.top)
        scale(at.width / picture.width, at.height / picture.height, Offset.Zero)
    }) { drawImage(picture, alpha = alpha) }
}

/** Scan `s` at `at`, its film at `film` of its light under its photos at theirs, each lit by `light`. */
internal fun DrawScope.scan(s: SplitScan, picture: ImageBitmap?, at: Rect, film: Float, light: (Int) -> Float = { 0f }) {
    laid(picture, at, film)
    if (film >= 1f) return
    s.views.forEachIndexed { i, v ->
        if (v.out) return@forEachIndexed
        val up = light(i)
        val place = at.part(v.place)
        val grown = lifted(place, 1f + SplitStyle.lifts * up)
        clipRect(grown.left, grown.top, grown.right, grown.bottom) {
            laid(picture, Rect(grown.center + (at.topLeft - place.center) * (grown.width / place.width), at.size * (grown.width / place.width)))
            if (up > 0f) drawRect(Color.White, grown.topLeft, grown.size, SplitStyle.flash * up)
        }
    }
}

/** A photo in the air, `place` of scan `s`, `k` of the way from its place on it to its cell, cut to the shape between. */
internal class SplitPrint(private val s: SplitScan, private val place: Rect, private val from: Rect, val to: Rect) {
    fun DrawScope.draw(k: Float) {
        val at = lerp(from, to, k)
        // The photo at the size that covers the shape it has now, its middle in the middle.
        val by = max(at.width / from.width, at.height / from.height)
        val whole = Size(from.width / place.width * by, from.height / place.height * by)
        clipRect(at.left, at.top, at.right, at.bottom) {
            laid(s.picture, Rect(Offset(at.center.x - place.center.x * whole.width, at.center.y - place.center.y * whole.height), whole))
        }
    }
}
