package fr.courtillon.onimobile.ds

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** A corner of the window held by no finger: what a shot of the loupe is taken with. */
class LoupeProbe(val right: Boolean, val bottom: Boolean)

/** The loupe's lengths in pixels at one density. */
internal class LoupeGauge(density: Density) {
    private val large = with(density) { LoupeStyle.diameter.toPx() }
    private val small = with(density) { LoupeStyle.diameterSmall.toPx() }
    private val smallBelow = with(density) { LoupeStyle.smallBelow.toPx() }
    val lift = with(density) { LoupeStyle.lift.toPx() }
    val nudge = with(density) { LoupeStyle.nudge.toPx() }
    val margin = with(density) { LoupeStyle.margin.toPx() }
    val clear = with(density) { LoupeStyle.clear.toPx() }

    /** Whether a picture slot `tall` pixels high takes the small loupe. */
    fun small(tall: Float) = tall < smallBelow

    fun diameter(tall: Float) = if (small(tall)) small else large
}

/**
 * Where the loupe's centre lies for a `finger`, all in the pixels of the layer `bounds`: above the finger, leaning
 * toward the picture's centre; beside it, on that centre's side, where no room is left above. Never below, where the thumb is.
 */
internal fun loupePlace(finger: Offset, picture: Rect, bounds: Rect, diameter: Float, gauge: LoupeGauge): Offset {
    val r = diameter / 2
    val edge = r + gauge.margin
    val inward = if (picture.center.x < finger.x) -1f else 1f
    val lean = (picture.center.x - finger.x).coerceIn(-gauge.nudge, gauge.nudge)
    fun at(side: Float): Offset {
        val above = finger.y - gauge.lift - r >= bounds.top + gauge.margin
        val x = if (above) finger.x + lean * side * inward else finger.x + gauge.lift * side
        val y = if (above) finger.y - gauge.lift else finger.y
        return Offset(
            x.coerceIn(bounds.left + edge, max(bounds.left + edge, bounds.right - edge)),
            y.coerceIn(bounds.top + edge, max(bounds.top + edge, bounds.bottom - edge)),
        )
    }
    val first = at(inward)
    val reach = (first - finger).getDistance()
    if (reach >= r + gauge.clear) return first
    // A layer too narrow on that side pushed it back over the finger: the other side, if it clears it better.
    val other = at(-inward)
    return if ((other - finger).getDistance() > reach) other else first
}

/** The loupe's hand, kept by the step that lays it; `still` it stands open at rest, as a shot holds it. */
@Composable
internal fun rememberLoupeState(still: Boolean = false): LoupeState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    return remember(density, still) { LoupeState(scope, density, still) }
}

/**
 * What the loupe shows and where: the window tells it as a finger takes a grip, moves it and lets go, in the pixels of
 * the picture's slot. Every value is read as the loupe is placed and drawn, so a drag composes nothing again.
 */
@Stable
internal class LoupeState(private val scope: CoroutineScope, density: Density, private val still: Boolean = false) {
    private val gauge = LoupeGauge(density)
    private val grab = spring<Float>(LoupeStyle.grabDamping, LoupeStyle.grabStiffness)
    private val reveal = spring(LoupeStyle.revealDamping, LoupeStyle.revealStiffness, Offset.VisibilityThreshold)
    private var layer: LayoutCoordinates? = null
    private var slot: LayoutCoordinates? = null

    /** The slot's origin in the loupe's layer, and that layer's size. */
    private var origin by mutableStateOf(Offset.Zero)
    private var room by mutableStateOf(Size.Zero)
    private var tall by mutableFloatStateOf(Float.MAX_VALUE)
    private var finger by mutableStateOf(Offset.Zero)
    private var glide by mutableStateOf(Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold))
    private var fade: Job? = null

    /** The picture, the window on it and the grip point the loupe is centred on. */
    var picture by mutableStateOf(Rect.Zero)
        private set
    var window by mutableStateOf(Rect.Zero)
        private set
    var point by mutableStateOf(Offset.Zero)
        private set

    /** Whether it is laid at all, then its opacity and the share of its size it is drawn at. */
    var visible by mutableStateOf(still)
        private set
    var shown by mutableFloatStateOf(if (still) 1f else 0f)
        private set
    var scale by mutableFloatStateOf(1f)
        private set

    val diameter: Dp get() = if (gauge.small(tall)) LoupeStyle.diameterSmall else LoupeStyle.diameter

    /** Its centre in its layer; at rest it is where the finger puts it, in hand it glides there. */
    val centre: Offset get() = if (still) rest() else glide.value

    /** The grip point in its layer: the side it opens from. */
    val grip: Offset get() = point + origin

    private fun rest() = loupePlace(finger + origin, picture.translate(origin), Rect(Offset.Zero, room), gauge.diameter(tall), gauge)

    /** The layer it is drawn in and the slot the window speaks in, as each is placed. */
    fun layerPlaced(coordinates: LayoutCoordinates) {
        layer = coordinates
        room = coordinates.size.toSize()
        resolve()
    }

    fun slotPlaced(coordinates: LayoutCoordinates) {
        slot = coordinates
        resolve()
    }

    private fun resolve() {
        val (over, under) = (layer ?: return) to (slot ?: return)
        if (over.isAttached && under.isAttached) origin = over.localPositionOf(under, Offset.Zero)
    }

    private fun set(picture: Rect, tall: Float, window: Rect, point: Offset, finger: Offset) {
        this.picture = picture
        this.tall = tall
        this.window = window
        this.point = point
        this.finger = finger
    }

    /** A corner held by no finger, the loupe standing open at rest. */
    fun hold(picture: Rect, tall: Float, window: Rect, point: Offset) = set(picture, tall, window, point, point)

    /** A grip taken at `point` of `window` by a `finger`, in a slot `tall`: it opens where the finger puts it. */
    fun grab(picture: Rect, tall: Float, window: Rect, point: Offset, finger: Offset) {
        resolve()
        set(picture, tall, window, point, finger)
        glide = Animatable(rest(), Offset.VectorConverter, Offset.VisibilityThreshold)
        if (!visible) {
            shown = 0f
            scale = LoupeStyle.openFrom
            visible = true
        }
        fade?.cancel()
        fade = scope.launch {
            launch { animate(shown, 1f, animationSpec = tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing)) { v, _ -> shown = v } }
            animate(scale, 1f, animationSpec = grab) { v, _ -> scale = v }
        }
    }

    /** The grip moved: what it shows follows at once, the disc glides after the finger. */
    fun move(window: Rect, point: Offset, finger: Offset) {
        if (!visible || still) return
        this.window = window
        this.point = point
        this.finger = finger
        val (gliding, to) = glide to rest()
        scope.launch { gliding.animateTo(to, reveal) }
    }

    /** The grip let go: it fades as it shrinks a little, then is gone. */
    fun release() {
        if (!visible || still) return
        fade?.cancel()
        fade = scope.launch {
            val shrink = launch { animate(scale, LoupeStyle.closeTo, animationSpec = grab) { v, _ -> scale = v } }
            animate(shown, 0f, animationSpec = tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)) { v, _ -> shown = v }
            shrink.cancel()
            visible = false
        }
    }
}

/**
 * The measuring window's loupe, a layer over the whole step: while `state` holds a grip, a disc by the finger shows
 * `image` around the grip point enlarged, the window's hairline at its own width on it and no handle in the way.
 */
@Composable
internal fun Loupe(state: LoupeState, image: ImageBitmap?, modifier: Modifier = Modifier) {
    val paths = remember { WindowPaths() }
    Box(modifier.fillMaxSize().onPlaced(state::layerPlaced)) {
        if (state.visible) {
            val place: GraphicsLayerScope.() -> Unit = remember(state) {
                {
                    val centre = state.centre
                    // Whole pixels, so the disc is never resampled and its hairline stays as sharp as the window's.
                    translationX = (centre.x - size.width / 2).roundToInt().toFloat()
                    translationY = (centre.y - size.height / 2).roundToInt().toFloat()
                    alpha = state.shown
                    scaleX = state.scale
                    scaleY = state.scale
                    // It grows out of the grip's side of its rim.
                    val toGrip = state.grip - centre
                    val far = toGrip.getDistance()
                    transformOrigin = if (far > 0f) TransformOrigin(0.5f + toGrip.x / far / 2, 0.5f + toGrip.y / far / 2) else TransformOrigin.Center
                }
            }
            val disc = Modifier.size(state.diameter)
            // Its shadow is a sibling under it, outside the disc's clip; one shape, so its opacity needs no buffer.
            Box(
                disc.graphicsLayer {
                    place()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }.drawWithCache {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = LoupeStyle.shadow.toArgb()
                        maskFilter = BlurMaskFilter(LoupeStyle.shadowBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    val drop = LoupeStyle.shadowDrop.toPx()
                    onDrawBehind {
                        drawIntoCanvas { it.nativeCanvas.drawCircle(center.x, center.y + drop, size.minDimension / 2, paint) }
                    }
                },
            )
            // The outline's clip smooths its edge; its own buffer keeps whatever blends inside it to its own pixels.
            Box(
                disc.graphicsLayer {
                    place()
                    shape = CircleShape
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawBehind {
                    drawRect(LoupeStyle.ground)
                    val picture = state.picture.enlarged(state.point, center)
                    if (image != null) withTransform({
                        translate(picture.left, picture.top)
                        scale(picture.width / image.width, picture.height / image.height, Offset.Zero)
                    }) {
                        drawImage(image, dstSize = IntSize(image.width, image.height), filterQuality = FilterQuality.High)
                    }
                    // Laid after the enlarging, so the hairline keeps its width; bare, no handle hides the film judged.
                    measuringWindow(picture, state.window.enlarged(state.point, center), paths, bare = true)
                    val ring = LoupeStyle.ring.toPx()
                    drawCircle(LoupeStyle.ringInk, size.minDimension / 2 - ring / 2, style = Stroke(ring))
                },
            )
        }
    }
}

/** This rect as the loupe shows it: enlarged about `point`, which lands on `centre`. */
private fun Rect.enlarged(point: Offset, centre: Offset): Rect {
    val by = LoupeStyle.magnify
    return Rect(
        centre.x + (left - point.x) * by,
        centre.y + (top - point.y) * by,
        centre.x + (right - point.x) * by,
        centre.y + (bottom - point.y) * by,
    )
}
