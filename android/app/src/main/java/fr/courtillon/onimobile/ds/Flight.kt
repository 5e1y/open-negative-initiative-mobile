package fr.courtillon.onimobile.ds

import android.animation.ValueAnimator
import android.view.SurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.math.max

/** A picture's corner radii, clockwise from its top left. */
data class Corners(val topLeft: Dp, val topRight: Dp, val bottomRight: Dp, val bottomLeft: Dp) {
    constructor(all: Dp) : this(all, all, all, all)

    companion object {
        val Square = Corners(Dp(0f))

        /** Round on its left side alone: the first tile of a cover whose others lie to its right. */
        fun left(radius: Dp) = Corners(radius, Square.topRight, Square.bottomRight, radius)
    }
}

/** `from` on its way to `to` by `share`, held between the two. */
fun lerp(from: Corners, to: Corners, share: Float): Corners {
    val t = share.coerceIn(0f, 1f)
    return Corners(
        lerp(from.topLeft, to.topLeft, t),
        lerp(from.topRight, to.topRight, t),
        lerp(from.bottomRight, to.bottomRight, t),
        lerp(from.bottomLeft, to.bottomLeft, t),
    )
}

/** The rect of `aspect`, width over height, laid whole and centred in `area`: where a photo fits a stage. */
fun fitted(area: Rect, aspect: Float): Rect {
    if (area.isEmpty || aspect <= 0f) return area
    val wide = aspect > area.width / area.height
    val size = if (wide) Size(area.width, area.width / aspect) else Size(area.height * aspect, area.height)
    return Rect(Offset(area.center.x - size.width / 2, area.center.y - size.height / 2), size)
}

/** The name a roll's open photo flies under, from its cover and to its place in the editor. */
fun flightKey(path: String?) = "photo:$path"

/** These coordinates' whole box in the root's pixels, with any scale laid on it and no parent's clip. */
private fun LayoutCoordinates.wholeInRoot() = findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)

/**
 * One picture flown above the screens: a roll's cover grows into its photo's place as the editor comes, and the photo
 * shrinks back into its cover as it leaves. The flight follows its place if that moves, at the speed it has.
 */
@Stable
class Flight(private val reduced: () -> Boolean = { !ValueAnimator.areAnimatorsEnabled() }) {
    enum class Phase { IDLE, OUT, BACK }

    /**
     * A cover's picture waiting for roll `path` to open on photo `index`, with the corners and shade it wears there,
     * and the photo's own preview it turns into as it leaves, once read.
     */
    data class Armed(val path: String, val index: Int, val bitmap: ImageBitmap, val corners: Corners, val shade: Brush?, val preview: ImageBitmap? = null)

    /** What a cover lays on its picture; none while flying back, when the cover it lands on is asked as it stands. */
    private class Look(val corners: Corners, val shade: Brush?)

    private class Flown(val key: String, val bitmap: ImageBitmap, val look: Look?, val out: Boolean, val preview: ImageBitmap? = null)

    var armed by mutableStateOf<Armed?>(null)
        private set
    var phase by mutableStateOf(Phase.IDLE)
        private set
    private var flown by mutableStateOf<Flown?>(null)

    /** Where each cover's picture lies, in the root's pixels, by its key. */
    val sources = mutableStateMapOf<String, Rect>()
    private val looks = HashMap<String, Look>()
    private val owners = HashMap<String, Any>()
    private var aim by mutableStateOf<Triple<String, Any, Rect>?>(null)

    val rect = Animatable(Rect.Zero, Rect.VectorConverter, EDGE)
    /** How far the flight is, 0 to 1 and a hair past: its corners and its shade follow it. */
    val share = Animatable(0f)
    private val chrome = Animatable(1f)
    private val veil = Animatable(1f)
    /** How far the cover has turned into the photo's preview, 0 to 1. */
    private val turn = Animatable(0f)

    /** A still of the armed flight this far along, for a picture of it; none on a phone. */
    var frozen by mutableStateOf<Float?>(null)

    /** The root's scope, which outlives every screen: a flight goes on as the screen it left is let go. */
    var scope: CoroutineScope? = null
    /** The surface the engine draws the photo on and its box in the root's pixels, for a copy of what it shows. */
    var surface: WeakReference<SurfaceView>? = null
    var stage: Rect? = null
    private var job: Job? = null
    private var fade: Job? = null
    private var down: (() -> Unit)? = null

    /** Whether a flight may leave now: none under way, and motion not reduced. */
    fun able() = phase == Phase.IDLE && !reduced()

    /**
     * Arms `bitmap`'s flight from roll `path`'s cover to its photo `index`: only for a prepared roll whose cover shows
     * that photo, with motion on. Anything else disarms, and the screens change as they always do.
     */
    fun arm(path: String, prepared: Boolean, index: Int?, bitmap: ImageBitmap?, corners: Corners, shade: Brush? = null): Boolean {
        armed = if (prepared && index != null && bitmap != null && able()) Armed(path, index, bitmap, corners, shade) else null
        return armed != null
    }

    fun disarm() {
        armed = null
    }

    /** `full` in place of `rough`, the same picture read whole, wherever roll `path`'s flight still holds the rough one. */
    fun sharpen(path: String, rough: ImageBitmap, full: ImageBitmap) {
        armed?.takeIf { it.path == path && it.bitmap === rough }?.let { armed = it.copy(bitmap = full) }
        flown?.takeIf { it.bitmap === rough }?.let { flown = Flown(it.key, full, it.look, it.out, it.preview) }
    }

    /**
     * Photo `index`'s own preview, read: the cover armed for it or flying to it turns into it, as the desktop's tile
     * does, so the picture landing is the one the stage shows until the photo's render.
     */
    fun develop(key: String, index: Int, preview: ImageBitmap) {
        armed?.takeIf { flightKey(it.path) == key && it.index == index && it.preview == null }?.let { armed = it.copy(preview = preview) }
        val flying = flown?.takeIf { it.key == key && it.out && it.preview == null } ?: return
        flown = Flown(flying.key, flying.bitmap, flying.look, true, preview)
        scope?.launch { turnInto() }
    }

    /** The cover turned into the preview on CROSS_FADE. */
    private suspend fun turnInto() {
        turn.snapTo(0f)
        turn.animateTo(1f, tween(FlightStyle.crossFadeMs, easing = LinearEasing))
    }

    /** Whether the armed flight leaves now that roll `folder` shows photo `index`: the one armed, its cover still laid. */
    fun due(folder: String?, index: Int?): Boolean =
        armed?.let { it.path == folder && it.index == index && sources[flightKey(it.path)] != null } == true

    /** Whether the picture `key` is in the air: its cover and its place leave it to the flight. */
    fun flies(key: String): Boolean = flown?.key == key || frozen != null && armed?.let { flightKey(it.path) } == key

    /** Whether the photo's place `key` is kept for a picture in the air or armed to come. */
    fun awaited(key: String): Boolean = flies(key) || armed?.let { flightKey(it.path) } == key

    /** The editor's bar and strip: unseen as a flight leaves, faded in just after; whole with no flight. */
    fun chromeShare(): Float = if (armed != null) 0f else chrome.value

    /** Where the photo `key` lies in the editor, in the root's pixels, once laid. */
    fun target(key: String): Rect? = aim?.takeIf { it.first == key }?.third

    internal fun lies(key: String, owner: Any, at: Rect, corners: Corners, shade: Brush?) {
        owners[key] = owner
        looks[key] = Look(corners, shade)
        if (sources[key] != at) sources[key] = at
    }

    /** A cover gone: its place is forgotten unless another screen's cover has since taken the key. */
    internal fun left(key: String, owner: Any) {
        if (owners[key] !== owner) return
        owners.remove(key)
        looks.remove(key)
        sources.remove(key)
    }

    internal fun aimed(key: String, owner: Any, at: Rect) {
        if (aim?.let { it.first == key && it.third == at } != true) aim = Triple(key, owner, at)
    }

    internal fun unaimed(owner: Any) {
        if (aim?.second === owner) aim = null
    }

    /** The armed picture leaves its cover for the photo's place; `landed` once it is down, however it ends. */
    fun out(landed: () -> Unit = {}): Boolean {
        val a = armed ?: return false
        val key = flightKey(a.path)
        val from = sources[key]
        val scope = scope
        if (from == null || scope == null || phase != Phase.IDLE) {
            armed = null
            return false
        }
        fly(scope, landed) {
            rect.snapTo(from)
            share.snapTo(0f)
            veil.snapTo(1f)
            chrome.snapTo(0f)
            flown = Flown(key, a.bitmap, Look(a.corners, a.shade), out = true, a.preview)
            armed = null
            phase = Phase.OUT
            turn.snapTo(0f)
            if (a.preview != null) launch { turnInto() }
            fade?.cancel()
            fade = scope.launch {
                delay(FlightStyle.chromeDelayMs)
                chrome.animateTo(1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing))
            }
            travel { target(key) }
        }
        return true
    }

    /**
     * `bitmap`, the photo as the screen shows it at `from`, shrinks into the cover `key` once that is laid; with no
     * cover to take it, it fades where it stands. `landed` once it is down.
     */
    fun back(key: String, bitmap: ImageBitmap, from: Rect, landed: () -> Unit = {}): Boolean {
        val scope = scope
        if (scope == null || !able()) return false
        fly(scope, landed) {
            rect.snapTo(from)
            share.snapTo(0f)
            veil.snapTo(1f)
            flown = Flown(key, bitmap, null, out = false)
            armed = null
            phase = Phase.BACK
            repeat(FlightStyle.patience) { if (sources[key] == null) withFrameNanos {} }
            if (sources[key] == null) veil.animateTo(0f, tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing))
            else travel { sources[key] }
        }
        return true
    }

    /** The flight ended where it is, at once: the screen it flew over turned, or went. */
    fun cut() {
        val flying = job ?: return
        job = null
        land()
        flying.cancel()
    }

    /** Runs `flight` from this very call, so its first frame is drawn where it leaves from. */
    private fun fly(scope: CoroutineScope, landed: () -> Unit, flight: suspend CoroutineScope.() -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val mine = coroutineContext[Job]
            job = mine
            down = landed
            try {
                flight()
            } finally {
                // A flight cut short has landed already, and another may be in the air.
                if (job === mine) {
                    job = null
                    land()
                }
            }
        }
    }

    private fun land() {
        val told = down
        down = null
        flown = null
        phase = Phase.IDLE
        told?.invoke()
    }

    /** Flies to wherever `place` says, each time it says another, and returns once down on the last. */
    private suspend fun travel(place: () -> Rect?) = coroutineScope {
        launch { share.animateTo(1f, spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness)) }
        val landed = CompletableDeferred<Unit>()
        launch {
            snapshotFlow(place).filterNotNull().distinctUntilChanged().collect { to ->
                // Read before the leg under way is cut by the next: the picture turns at the speed it has.
                val speed = rect.velocity
                launch { if (rect.animateTo(to, SHEET, speed).endReason == AnimationEndReason.Finished) landed.complete(Unit) }
            }
        }
        landed.await()
        coroutineContext.cancelChildren()
    }

    /** The picture in the air, drawn in a layer whose top left lies at `origin` in the root. */
    internal fun DrawScope.drawFlight(origin: Offset) {
        val still = frozen
        val waiting = armed
        val flying = flown
        val bitmap: ImageBitmap
        val preview: ImageBitmap?
        val turned: Float
        val at: Rect
        val t: Float
        val look: Look?
        val out: Boolean
        if (still != null && waiting != null) {
            val key = flightKey(waiting.path)
            at = lerp(sources[key] ?: return, target(key) ?: return, still)
            bitmap = waiting.bitmap
            preview = waiting.preview
            turned = (still * FlightStyle.crossFadeShare).coerceIn(0f, 1f)
            t = still
            look = Look(waiting.corners, waiting.shade)
            out = true
        } else if (flying != null) {
            at = rect.value
            bitmap = flying.bitmap
            preview = flying.preview
            turned = turn.value
            t = share.value.coerceIn(0f, 1f)
            look = flying.look ?: looks[flying.key]
            out = flying.out
        } else return
        if (at.width <= 0f || at.height <= 0f) return
        val box = at.translate(-origin)
        // Rounded as its cover is at that end of the flight, square in the photo's place.
        val worn = if (out) 1f - t else t
        val c = lerp(Corners.Square, look?.corners ?: Corners.Square, worn)
        val outline = Path().apply {
            addRoundRect(
                RoundRect(box, CornerRadius(c.topLeft.toPx()), CornerRadius(c.topRight.toPx()), CornerRadius(c.bottomRight.toPx()), CornerRadius(c.bottomLeft.toPx())),
            )
        }
        // Each picture fills its box and is cut to it, as a cover's tile is: whole once the box has the photo's shape.
        fun filled(picture: ImageBitmap, alpha: Float) {
            val fill = max(box.width / picture.width, box.height / picture.height)
            translate(box.center.x - picture.width * fill / 2, box.center.y - picture.height * fill / 2) {
                scale(fill, fill, Offset.Zero) { drawImage(picture, alpha = alpha) }
            }
        }
        clipPath(outline) {
            // The preview laid over the cover as it turns, never both half seen over the ground.
            if (turned < 1f || preview == null) filled(bitmap, veil.value)
            if (preview != null && turned > 0f) filled(preview, veil.value * turned)
            look?.shade?.let { shade -> translate(box.left, box.top) { drawRect(shade, size = box.size, alpha = worn * veil.value) } }
        }
    }

    private companion object {
        val EDGE = Rect(FlightStyle.settled, FlightStyle.settled, FlightStyle.settled, FlightStyle.settled)
        val SHEET = spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness, EDGE)
    }
}

/** The app's one flight; a screen drawn alone holds one that never leaves. */
val LocalFlight = staticCompositionLocalOf { Flight() }

/**
 * Where the picture `key` flies from and lands back: its box, its `corners` and the `shade` laid over it are told to
 * the flight, and it is unseen while its picture is in the air.
 */
@Composable
fun Modifier.flightSource(key: String, corners: Corners, shade: Brush? = null): Modifier {
    val flight = LocalFlight.current
    val owner = remember { Any() }
    DisposableEffect(flight, key) { onDispose { flight.left(key, owner) } }
    return onGloballyPositioned { flight.lies(key, owner, it.wholeInRoot(), corners, shade) }
        .graphicsLayer { alpha = if (flight.flies(key)) 0f else 1f }
}

/** The photo's place in the editor, told to the flight under `key`. */
@Composable
fun Modifier.flightTarget(key: String): Modifier {
    val flight = LocalFlight.current
    val owner = remember { Any() }
    DisposableEffect(flight) { onDispose { flight.unaimed(owner) } }
    return onGloballyPositioned { flight.aimed(key, owner, it.wholeInRoot()) }
}

/** Unseen while the picture `key` is in the air or armed to come: the flying one stands for it. */
fun Modifier.flightHidden(flight: Flight, key: String) = graphicsLayer { alpha = if (flight.awaited(key)) 0f else 1f }

/** The editor's bar and strip, let in just after the picture has left its cover. */
fun Modifier.flightChrome(flight: Flight) = graphicsLayer { alpha = flight.chromeShare() }

/** The surface the photo is drawn on, its box told to the flight for a copy of what it shows. */
fun Modifier.flightStage(flight: Flight) = onGloballyPositioned { flight.stage = it.wholeInRoot() }

/** The layer the picture flies in, over every screen and under the dialogs; `frozen` holds a still of it for a shot. */
@Composable
fun FlightLayer(modifier: Modifier = Modifier, frozen: Float? = null) {
    val flight = LocalFlight.current
    SideEffect { flight.frozen = frozen }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.drawBehind { with(flight) { drawFlight(origin) } })
}
