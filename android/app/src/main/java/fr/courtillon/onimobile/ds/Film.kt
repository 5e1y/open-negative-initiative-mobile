package fr.courtillon.onimobile.ds

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.roll.Shown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where everything lies along a strip of film, in px from the film's start: frames a `cell` apart after `pad`, the
 * perforations eight a cell at one phase, and the gauge's end, all pure functions so nothing drawn can drift apart.
 */
class FilmGeometry(val frameWidth: Float, val gap: Float, val pad: Float, val holeWidth: Float) {
    val cell = frameWidth + gap
    val pitch = cell / HOLES

    fun frameLeft(i: Int): Float = pad + i * cell
    fun frameRight(i: Int): Float = frameLeft(i) + frameWidth

    /** The film's whole length for `frames`, its pad at both ends. */
    fun length(frames: Int): Float = 2 * pad + max(0, frames) * cell - if (frames > 0) gap else 0f

    /** The farthest the film scrolls in a `viewport` wide. */
    fun maxScroll(frames: Int, viewport: Float): Float = max(0f, length(frames) - viewport)

    /** The scroll that lays frame `i` at the pad, so it lines up with the words above. */
    fun scrollTo(i: Int): Float = max(0, i) * cell

    /** Hole `k`'s left edge: centred in its eighth of a cell, each cell centred on its frame. */
    fun holeLeft(k: Int): Float = pad - gap / 2 + k * pitch + (pitch - holeWidth) / 2

    /** The holes seen through a `viewport` at `scroll`. */
    fun holes(scroll: Float, viewport: Float): IntRange {
        val origin = pad - gap / 2 + (pitch - holeWidth) / 2
        return floor((scroll - origin - holeWidth) / pitch).toInt() + 1..ceil((scroll + viewport - origin) / pitch).toInt()
    }

    /** The frames seen through a `viewport` at `scroll`, among `frames`. */
    fun frames(scroll: Float, viewport: Float, frames: Int): IntRange {
        val first = floor((scroll - pad - frameWidth) / cell).toInt() + 1
        val last = ceil((scroll + viewport - pad) / cell).toInt() - 1
        return max(0, first)..min(frames - 1, last)
    }

    /**
     * The gauge's end along the film once `f` of the frames in `order` have landed: frame by frame from the first one's
     * left edge to each landed one's right edge, a fraction between two, so a flat-field between them is jumped.
     */
    fun gaugeEnd(order: List<Int>, f: Float): Float {
        if (order.isEmpty()) return pad
        val k = floor(f).toInt().coerceIn(0, order.size)
        if (k >= order.size) return frameRight(order.last())
        val from = if (k == 0) frameLeft(order[0]) else frameRight(order[k - 1])
        return from + (frameRight(order[k]) - from) * (f - k).coerceIn(0f, 1f)
    }

    /** An x along the film as the viewport shows it, held to the viewport's edge on its side when it lies beyond. */
    fun onScreen(x: Float, scroll: Float, viewport: Float): Float = (x - scroll).coerceIn(0f, viewport)

    companion object {
        /** Perforations a frame, as 35 mm. */
        const val HOLES = 8

        fun of(density: Density, pad: Float): FilmGeometry = with(density) {
            val s = DS.FilmStyle
            FilmGeometry(s.frameWidth.toPx(), s.frameGap.toPx(), pad, s.holeWidth.toPx())
        }
    }
}

/** The film's scroll: one offset the hand drags and flings and the following glides, and when the hand last let go. */
@Stable
class FilmScroll(initial: Float = 0f, releasedAt: Long = 0L) {
    var value by mutableFloatStateOf(initial)
        private set
    /** The farthest it goes, known once the film is laid out. */
    var max by mutableFloatStateOf(Float.MAX_VALUE)
        internal set
    var held by mutableStateOf(false)
        internal set
    var releasedAt by mutableLongStateOf(releasedAt)
        internal set
    val interaction = MutableInteractionSource()
    val state = ScrollableState { d ->
        val was = value
        value = (was - d).coerceIn(0f, max)
        was - value
    }

    /** Laid at `to` at once. */
    fun jump(to: Float) {
        value = to.coerceIn(0f, max)
    }

    /** Glides to `to` on a soft spring; a hand taking the film cancels it. */
    suspend fun glide(to: Float) {
        state.animateScrollBy(value - to.coerceIn(0f, max), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow))
    }
}

/** A scroll that first shows frame `at` at the film's start. */
@Composable
fun rememberFilmScroll(at: Int = 0): FilmScroll {
    val density = LocalDensity.current
    return remember { FilmScroll(at * with(density) { (DS.FilmStyle.frameWidth + DS.FilmStyle.frameGap).toPx() }) }
}

/**
 * A strip of film drawn as one piece: its base, its perforations at one pitch from end to end, each frame pending,
 * landed or the flat-field's, the gauge under it from the first frame to the last landed one, both ends fading to the
 * canvas. It follows `latest` landed but for a while after the hand has moved it; `colour` picks the base and its ink.
 */
@Composable
fun FilmStrip(
    frames: Int,
    flat: Int?,
    landed: (Int) -> Shown?,
    colour: Boolean,
    scroll: FilmScroll,
    description: String,
    modifier: Modifier = Modifier,
    latest: Int? = null,
    pad: androidx.compose.ui.unit.Dp = DS.Touch.edge,
) {
    val s = DS.FilmStyle
    val density = LocalDensity.current
    val geometry = remember(density, pad) { FilmGeometry.of(density, with(density) { pad.toPx() }) }
    val order = remember(frames, flat) { (0 until frames).filter { it != flat } }
    // Frames landed before the strip was shown stand grown; one landing after grows in.
    val grows = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val known = remember { (0 until frames).filterTo(HashSet()) { landed(it) != null } }
    val count = order.count { landed(it) != null }
    val gauge = remember { Animatable(count.toFloat()) }
    LaunchedEffect(latest, count) {
        // Several landed at once (the app back from away): each grows in `catchUpMs` after the one before.
        val fresh = (0 until frames).filter { landed(it) != null && known.add(it) }
        fresh.forEachIndexed { k, i ->
            val grow = Animatable(s.landFrom).also { grows[i] = it }
            launch {
                if (fresh.size > 1) delay(k * s.catchUpMs)
                grow.animateTo(1f, tween(s.landMs))
            }
        }
        gauge.animateTo(count.toFloat(), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow))
    }
    LaunchedEffect(scroll) {
        scroll.interaction.interactions.collect {
            when (it) {
                is DragInteraction.Start -> scroll.held = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    scroll.held = false
                    scroll.releasedAt = SystemClock.uptimeMillis()
                }
            }
        }
    }
    // The last landed frame kept in view, the one before it at the start; a hand on the film holds it a while.
    val followed = remember { intArrayOf(latest ?: -1) }
    LaunchedEffect(latest, scroll.held, scroll.releasedAt) {
        val at = latest ?: return@LaunchedEffect
        if (scroll.held) return@LaunchedEffect
        val wait = scroll.releasedAt + s.followAfterMs - SystemClock.uptimeMillis()
        if (scroll.releasedAt > 0 && wait > 0) delay(wait)
        // A frame on, the film glides; several at once, as after the app was away, it jumps there.
        val to = geometry.scrollTo(at - 1)
        val leap = order.indexOf(at) - order.indexOf(followed[0]) > 1
        followed[0] = at
        if (leap) scroll.jump(to) else scroll.glide(to)
    }
    val scope = rememberCoroutineScope()
    val tall = s.frameHeight + s.rail * 2 + s.gaugeGap + s.gauge
    Spacer(
        modifier
            .fillMaxWidth()
            .height(tall)
            .onSizeChanged { scroll.max = geometry.maxScroll(frames, it.width.toFloat()) }
            .scrollable(scroll.state, Orientation.Horizontal, reverseDirection = false, interactionSource = scroll.interaction)
            .semantics {
                contentDescription = description
                horizontalScrollAxisRange = ScrollAxisRange({ scroll.value }, { scroll.max })
                scrollBy { x, _ ->
                    scope.launch { scroll.state.animateScrollBy(-x) }
                    true
                }
            }
            // One layer, so the ends' fade takes out the film and the gauge alike.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val clip = Path()
                val base = if (colour) s.base else s.monoBase
                val edge = if (colour) s.edgeInk else s.monoEdgeInk
                val fade = (s.fade.toPx() / size.width).coerceAtMost(0.5f)
                val ends = Brush.horizontalGradient(0f to Color.Transparent, fade to Color.Black, 1f - fade to Color.Black, 1f to Color.Transparent)
                onDrawBehind {
                    val x = scroll.value.coerceIn(0f, geometry.maxScroll(frames, size.width))
                    film(geometry, x, frames, flat, landed, base, edge, grows, clip)
                    gauge(geometry, x, frames, order, gauge.value, flat)
                    drawRect(ends, blendMode = BlendMode.DstIn)
                }
            },
    )
}

/** The base, both rails' holes, then every frame in view, at scroll `x`. */
private fun DrawScope.film(
    g: FilmGeometry, x: Float, frames: Int, flat: Int?, landed: (Int) -> Shown?, base: Color, edge: Color,
    grows: Map<Int, Animatable<Float, AnimationVector1D>>, clip: Path,
) {
    val s = DS.FilmStyle
    val rail = s.rail.toPx()
    val strip = s.frameHeight.toPx() + 2 * rail
    drawRect(base, size = Size(size.width, strip))
    val hole = Size(s.holeWidth.toPx(), s.holeHeight.toPx())
    val holeRadius = CornerRadius(s.holeRadius.toPx())
    val tops = floatArrayOf((rail - hole.height) / 2, strip - rail + (rail - hole.height) / 2)
    for (k in g.holes(x, size.width)) for (top in tops) drawRoundRect(s.hole, Offset(g.holeLeft(k) - x, top), hole, holeRadius)
    val high = s.frameHeight.toPx()
    val radius = s.frameRadius.toPx()
    val line = DS.Stroke.hairline.toPx()
    for (i in g.frames(x, size.width, frames)) {
        val at = Offset(g.frameLeft(i) - x, rail)
        val box = Size(g.frameWidth, high)
        val shown = landed(i)
        val image = shown?.negative
        when {
            i == flat -> drawCircle(edge.copy(alpha = s.flatInk), s.flatMark.toPx() / 2, at + Offset(box.width / 2, box.height / 2), style = Stroke(line))
            image == null -> {
                drawRoundRect(s.pending, at, box, CornerRadius(radius))
                drawRoundRect(edge.copy(alpha = s.pendingEdge), at + Offset(line / 2, line / 2), Size(box.width - line, box.height - line), CornerRadius(radius - line / 2), style = Stroke(line))
            }
            else -> {
                val grow = grows[i]?.value ?: 1f
                val t = ((grow - s.landFrom) / (1f - s.landFrom)).coerceIn(0f, 1f)
                val w = box.width * grow
                val h = box.height * grow
                val inner = at + Offset((box.width - w) / 2, (box.height - h) / 2)
                clip.rewind()
                clip.addRoundRect(RoundRect(inner.x, inner.y, inner.x + w, inner.y + h, CornerRadius(radius)))
                clipPath(clip) { crop(image, inner, Size(w, h), t * if (shown.voted) 1f else s.unvoted) }
                // A frame landing flashes, the flash fading as its negative settles.
                if (t < 1f) drawRoundRect(DS.Ink.full.copy(alpha = 1f - t), inner, Size(w, h), CornerRadius(radius), style = Stroke(s.beamLine.toPx() * 2))
            }
        }
    }
}

/** `image` filling `size` at `at`, cut to its shape from its centre. */
private fun DrawScope.crop(image: ImageBitmap, at: Offset, size: Size, alpha: Float) {
    val (iw, ih) = image.width.toFloat() to image.height.toFloat()
    val scale = max(size.width / iw, size.height / ih)
    val (sw, sh) = size.width / scale to size.height / scale
    drawImage(
        image,
        IntOffset(((iw - sw) / 2).roundToInt(), ((ih - sh) / 2).roundToInt()),
        IntSize(sw.roundToInt(), sh.roundToInt()),
        IntOffset(at.x.roundToInt(), at.y.roundToInt()),
        IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
    )
}

/**
 * The gauge `gaugeGap` under the film: its track the roll's length, its fill from the first frame to the last landed
 * one's right edge at `f` landed, the flat-field's frame left out; both held to the viewport.
 */
private fun DrawScope.gauge(g: FilmGeometry, x: Float, frames: Int, order: List<Int>, f: Float, flat: Int?) {
    if (frames == 0 || order.isEmpty()) return
    val s = DS.FilmStyle
    val y = (s.frameHeight + s.rail * 2 + s.gaugeGap).toPx() + s.gauge.toPx() / 2
    val w = size.width
    val track = s.gaugeTrack.toPx()
    drawLine(s.gaugeTrackInk, Offset(g.onScreen(g.frameLeft(0), x, w), y), Offset(g.onScreen(g.frameRight(frames - 1), x, w), y), track)
    if (f <= 0f) return
    val from = g.frameLeft(order[0])
    val to = g.gaugeEnd(order, f)
    val thick = s.gauge.toPx()
    // The flat-field's frame is no frame of the roll's measure: the fill passes it by.
    val gaps = flat?.takeIf { it in 0 until frames }?.let { listOf(g.frameLeft(it) - g.gap / 2 to g.frameRight(it) + g.gap / 2) }.orEmpty()
    var start = from
    for ((l, r) in gaps + (to to to)) {
        val end = min(l, to)
        if (end > start) {
            val a = g.onScreen(start, x, w)
            val b = g.onScreen(end, x, w)
            if (b > a) drawLine(s.gaugeInk, Offset(a + thick / 2, y), Offset(max(a + thick / 2, b - thick / 2), y), thick, StrokeCap.Round)
        }
        start = max(start, r)
    }
}
