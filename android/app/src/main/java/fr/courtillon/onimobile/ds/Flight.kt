package fr.courtillon.onimobile.ds

import kotlin.math.PI
import kotlin.math.sin
import android.view.SurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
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
import kotlin.math.min
import kotlin.math.roundToInt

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

/** How a pile's top print lies: what the flight leaves from and lands as (home.md §8). */
@Immutable data class PrintLook(val corners: Corners, val lean: Float, val border: Dp, val edge: Color) {
    companion object {
        /** A picture with no border and no lean, cut to `corners`: an older cover's look. */
        fun bare(corners: Corners) = PrintLook(corners, 0f, Dp(0f), Color.Transparent)
    }
}

/** The canister lying over a pile's top print, drawn by the flight over the print near the pile. */
@Immutable data class CoverLook(val image: ImageBitmap, val shadow: ImageBitmap?, val shadowOffset: IntOffset, val lean: Float)

/** How far the print's look is worn at `share` of the way: whole at the pile, bare over the last or first `shed`. */
internal fun worn(share: Float, out: Boolean): Float =
    if (out) (1f - share / FlightStyle.shed).coerceIn(0f, 1f)
    else ((share - (1f - FlightStyle.shed)) / FlightStyle.shed).coerceIn(0f, 1f)

/** `r` grown `by` about its centre: a print lifted off its pile. */
internal fun lifted(r: Rect, by: Float = FlightStyle.lift): Rect =
    Rect(Offset(r.center.x - r.width * by / 2, r.center.y - r.height * by / 2), Size(r.width * by, r.height * by))

/** The photo scrubbed by a held back swipe at `p`: `peekReach · p` of the way to its lifted print; at the stage unlaid. */
internal fun scrubbed(stage: Rect, target: Rect?, p: Float): Rect =
    target?.let { lerp(stage, lifted(it), FlightStyle.peekReach * p.coerceIn(0f, 1f)) } ?: stage

/** These coordinates' whole box in the root's pixels, with any scale laid on it and no parent's clip. */
private fun LayoutCoordinates.wholeInRoot() = findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)

/**
 * One picture flown above the screens: a pile's top print grows into its photo's place as the editor comes, and the
 * photo goes back onto its pile as a print as it leaves. The flight follows its place if that moves, at its speed.
 */
@Stable
class Flight(private val reduced: () -> Boolean) {
    enum class Phase { IDLE, OUT, BACK }

    /**
     * A print's picture waiting for roll `path` to open on photo `index`, with the look it wears there, and the
     * photo's own preview it turns into as it leaves, once read.
     */
    data class Armed(
        val path: String,
        val index: Int,
        val bitmap: ImageBitmap,
        val look: PrintLook,
        val shade: Brush?,
        val preview: ImageBitmap? = null,
        /** The pile's prints, top first, and the photo each shows once read: those under the top fly to their own places. */
        val prints: List<ImageBitmap> = emptyList(),
        val photos: List<Int> = emptyList(),
    )

    /** A print under the top one, `k` deep, flying from `from` (unrotated, leaning `lean`) to photo `index`'s place. */
    private class Mate(val k: Int, val index: Int, val bitmap: ImageBitmap, val from: Rect, val lean: Float, val share: Animatable<Float, AnimationVector1D>)

    /** What a print lays on its picture; none while flying back, when the print it lands on is asked as it stands. */
    private class Look(val print: PrintLook, val shade: Brush?)

    private class Flown(val key: String, val bitmap: ImageBitmap, val look: Look?, val out: Boolean, val preview: ImageBitmap? = null, val from: Rect = Rect.Zero)

    var armed by mutableStateOf<Armed?>(null)
        private set
    var phase by mutableStateOf(Phase.IDLE)
        private set
    private var flown by mutableStateOf<Flown?>(null)

    /** Where each print's picture lies, unrotated, in the root's pixels, by its key. */
    val sources = mutableStateMapOf<String, Rect>()
    private val looks = HashMap<String, Look>()
    private val owners = HashMap<String, Any>()
    /** The canister over each print, by the print's key: where it lies, unrotated, and how. */
    private val covers = mutableStateMapOf<String, Pair<Rect, CoverLook>>()
    private val coverOwners = HashMap<String, Any>()
    private var aim by mutableStateOf<Triple<String, Any, Rect>?>(null)
    /** Where each pile's prints under the top one lie, unrotated, and their lean, by the pile's key then depth. */
    private val unders = HashMap<String, HashMap<Int, Pair<Rect, Float>>>()
    /** Each photo's place in the roll's grid while it is laid, for the prints under the top one. */
    private val places = mutableStateMapOf<Int, Rect>()
    private val placeOwners = HashMap<Int, Any>()
    /** The prints under the top one in the air, and the key of their pile. */
    private var mates by mutableStateOf<List<Mate>>(emptyList())
    private var matesOf: String? = null
    private var matesJob: Job? = null

    val rect = Animatable(Rect.Zero, Rect.VectorConverter, EDGE)
    /** How far the flight is, 0 to 1 and a hair past: its look follows it. */
    val share = Animatable(0f)
    private val chrome = Animatable(1f)
    private val veil = Animatable(1f)
    /** How far the print has turned into the photo's preview, 0 to 1. */
    private val turn = Animatable(0f)
    /** A print leaving its pile, lifted from 1 to `FlightStyle.lift`. */
    private val raised = Animatable(1f)
    /** Each print just landed, set down from 1 to 0 by its key. */
    private val downs = mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>()
    /** The air shadow's one blurred picture for this flight, with the box size it was made for. */
    private var air: Pair<IntSize, ImageBitmap>? = null

    /** A held back swipe: the photo scrubbed toward its pile at `scrub` of the gesture, and Home seen at `seen`. */
    var peeking by mutableStateOf(false)
        private set
    private var scrub by mutableFloatStateOf(0f)
    private var seen by mutableFloatStateOf(0f)
    private var scrubAt = 0L
    private var pace = 0f
    /** Bumped as a swipe ends: a copy read for an older swipe is let go. */
    internal var ticket = 0
        private set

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
     * Arms `bitmap`'s flight from roll `path`'s top print to its photo `index`: only for a prepared roll whose print
     * shows that photo, with motion on. Anything else disarms, and the screens change as they always do.
     */
    fun arm(
        path: String,
        prepared: Boolean,
        index: Int?,
        bitmap: ImageBitmap?,
        look: PrintLook,
        shade: Brush? = null,
        prints: List<ImageBitmap> = emptyList(),
    ): Boolean {
        armed = if (prepared && index != null && bitmap != null && able()) Armed(path, index, bitmap, look, shade, prints = prints) else null
        return armed != null
    }

    /** The photos roll `path`'s pile shows, top first, read: its prints under the top one fly to them as it opens. */
    fun spread(path: String, photos: List<Int>) {
        armed?.takeIf { it.path == path }?.let { armed = it.copy(photos = photos) }
    }

    /** Whether the print `k` deep in pile `key` is in the air. */
    fun spreads(key: String, k: Int): Boolean = matesOf == key && mates.any { it.k == k }

    /** Whether photo `index`'s place in pile `key`'s grid waits for a print in the air. */
    fun awaitedPlace(key: String, index: Int): Boolean = matesOf == key && mates.any { it.index == index }

    fun disarm() {
        armed = null
    }

    /** `full` in place of `rough`, the same picture read whole, wherever roll `path`'s flight still holds the rough one. */
    fun sharpen(path: String, rough: ImageBitmap, full: ImageBitmap) {
        armed?.takeIf { it.path == path && it.bitmap === rough }?.let { armed = it.copy(bitmap = full) }
        flown?.takeIf { it.bitmap === rough }?.let { flown = Flown(it.key, full, it.look, it.out, it.preview, it.from) }
    }

    /**
     * Photo `index`'s own preview, read: the print armed for it or flying to it turns into it, as the desktop's tile
     * does, so the picture landing is the one the stage shows until the photo's render.
     */
    fun develop(key: String, index: Int, preview: ImageBitmap) {
        armed?.takeIf { flightKey(it.path) == key && it.index == index && it.preview == null }?.let { armed = it.copy(preview = preview) }
        val flying = flown?.takeIf { it.key == key && it.out && it.preview == null } ?: return
        flown = Flown(flying.key, flying.bitmap, flying.look, true, preview, flying.from)
        scope?.launch { turnInto() }
    }

    /** The print turned into the preview on CROSS_FADE. */
    private suspend fun turnInto() {
        turn.snapTo(0f)
        turn.animateTo(1f, tween(FlightStyle.crossFadeMs, easing = LinearEasing))
    }

    /** Whether the armed flight leaves now that roll `folder` shows photo `index`: the one armed, its print still laid. */
    fun due(folder: String?, index: Int?): Boolean =
        armed?.let { it.path == folder && it.index == index && sources[flightKey(it.path)] != null } == true

    /** Whether the picture `key` is in the air: its print and its place leave it to the flight. */
    fun flies(key: String): Boolean = flown?.key == key || frozen != null && armed?.let { flightKey(it.path) } == key

    /** Whether the photo's place `key` is kept for a picture in the air or armed to come. */
    fun awaited(key: String): Boolean = flies(key) || armed?.let { flightKey(it.path) } == key

    /** The editor's bar and strip: unseen as a flight leaves, faded in just after; whole with no flight. */
    fun chromeShare(): Float = if (armed != null) 0f else chrome.value

    /** How much of Home a held back swipe shows over the editor, 0 to 1. */
    fun homeShare(): Float = if (peeking) min(1f, scrub / FlightStyle.peekChrome) else seen

    /** How far the print `key` still has to set down, 1 just landed to 0 at rest. */
    fun setDown(key: String): Float = downs[key]?.value ?: 0f

    /** The print `key` held `v` of the way from landed to rest, for a picture of it. */
    internal fun holdSetDown(key: String, v: Float) {
        downs[key] = Animatable(v)
    }

    /** Where the photo `key` lies in the editor, in the root's pixels, once laid. */
    fun target(key: String): Rect? = aim?.takeIf { it.first == key }?.third

    /** Where `key`'s photo stands when no place has told it, out of sight on a list: reckoned by its screen. */
    var reckon: ((String) -> Rect?)? = null

    internal fun lies(key: String, owner: Any, at: Rect, look: PrintLook, shade: Brush?) {
        owners[key] = owner
        looks[key] = Look(look, shade)
        if (sources[key] != at) sources[key] = at
    }

    /** A print gone: its place is forgotten unless another screen's print has since taken the key. */
    internal fun left(key: String, owner: Any) {
        if (owners[key] !== owner) return
        owners.remove(key)
        looks.remove(key)
        sources.remove(key)
    }

    internal fun covered(key: String, owner: Any, at: Rect, look: CoverLook) {
        coverOwners[key] = owner
        if (covers[key]?.let { it.first == at && it.second == look } != true) covers[key] = at to look
    }

    internal fun uncovered(key: String, owner: Any) {
        if (coverOwners[key] !== owner) return
        coverOwners.remove(key)
        covers.remove(key)
    }

    internal fun liesUnder(key: String, k: Int, at: Rect, lean: Float) {
        unders.getOrPut(key) { HashMap() }[k] = at to lean
    }

    internal fun placed(index: Int, owner: Any, at: Rect) {
        placeOwners[index] = owner
        if (places[index] != at) places[index] = at
    }

    internal fun unplaced(index: Int, owner: Any) {
        if (placeOwners[index] !== owner) return
        placeOwners.remove(index)
        places.remove(index)
    }

    /** The armed pile's prints under its top one leave too, each a beat after the one above, for its own photo's place. */
    private fun scatter(a: Armed, key: String, scope: CoroutineScope) {
        val under = unders[key].orEmpty()
        val flying = (1 until a.prints.size).mapNotNull { k ->
            val i = a.photos.getOrNull(k)?.takeIf { it != a.index } ?: return@mapNotNull null
            val (from, lean) = under[k] ?: return@mapNotNull null
            Mate(k, i, a.prints[k], from, lean, Animatable(0f))
        }
        matesJob?.cancel()
        matesOf = key
        mates = flying
        if (flying.isEmpty()) return
        matesJob = scope.launch {
            try {
                coroutineScope {
                    flying.forEach { mate ->
                        launch {
                            delay(FlightStyle.mateLagMs * mate.k)
                            mate.share.animateTo(1f, CHROME)
                        }
                    }
                }
            } finally {
                mates = emptyList()
                matesOf = null
            }
        }
    }

    /** The prints under the top one, in the air: drawn under it, deepest first, each shedding its print's look. */
    private fun DrawScope.drawMates(origin: Offset) {
        val p = PileStyle
        for (mate in mates.asReversed()) {
            val to = places[mate.index] ?: continue
            val q = mate.share.value
            // Along an arc, not a line: off the straight way at its middle, bowing up, as prints dealt across a table.
            val way = to.center - mate.from.center
            val bow = way.getDistance() * FlightStyle.arc * sin(PI.toFloat() * q.coerceIn(0f, 1f))
            val side = Offset(way.y, -way.x).let { n -> if (n.y > 0f) -n else n }.let { n -> if (n.getDistance() > 0f) n / n.getDistance() else n }
            val box = lerp(mate.from, to, q).translate(side * bow - origin)
            if (box.width <= 0f || box.height <= 0f) continue
            val w = 1f - q.coerceIn(0f, 1f)
            val radius = p.printRadius.toPx() * w
            val border = p.printBorder.toPx() * w
            rotate(mate.lean * w, box.center) {
                if (border > 0f) drawRoundRect(p.printEdge, box.topLeft, box.size, CornerRadius(radius))
                val inner = box.deflate(border)
                clipPath(Path().apply { addRoundRect(RoundRect(inner, CornerRadius((radius - border).coerceAtLeast(0f)))) }) {
                    val fill = max(inner.width / mate.bitmap.width, inner.height / mate.bitmap.height)
                    translate(inner.center.x - mate.bitmap.width * fill / 2, inner.center.y - mate.bitmap.height * fill / 2) {
                        scale(fill, fill, Offset.Zero) { drawImage(mate.bitmap) }
                    }
                }
            }
        }
    }

    internal fun aimed(key: String, owner: Any, at: Rect) {
        if (aim?.let { it.first == key && it.third == at } != true) aim = Triple(key, owner, at)
    }

    internal fun unaimed(owner: Any) {
        if (aim?.second === owner) aim = null
    }

    /** The armed picture lifts off its pile and flies to the photo's place; `landed` once it is down, however it ends. */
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
            raised.snapTo(1f)
            air = null
            flown = Flown(key, a.bitmap, Look(a.look, a.shade), out = true, a.preview, from)
            scatter(a, key, scope)
            armed = null
            phase = Phase.OUT
            turn.snapTo(0f)
            if (a.preview != null) launch { turnInto() }
            launch { raised.animateTo(FlightStyle.lift, CHROME) }
            fade?.cancel()
            fade = scope.launch {
                delay(FlightStyle.chromeDelayMs)
                chrome.animateTo(1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing))
            }
            travel(SHEET) { target(key) }
        }
        return true
    }

    /**
     * `bitmap`, the photo as the screen shows it at `from`, flies back onto its print `key` once that is laid, and sets
     * down; with no print to take it, it fades where it stands. `landed` once it is down.
     */
    fun back(key: String, bitmap: ImageBitmap, from: Rect, landed: () -> Unit = {}): Boolean {
        val scope = scope
        if (scope == null || !able()) return false
        fly(scope, landed) {
            rect.snapTo(from)
            share.snapTo(0f)
            veil.snapTo(1f)
            air = null
            flown = Flown(key, bitmap, null, out = false, from = from)
            armed = null
            phase = Phase.BACK
            home(key, SHEET, null)
        }
        return true
    }

    /** The rest of a flight back: onto the lifted print `key` on `spec`, leaving at `speed`, then the set-down. */
    private suspend fun CoroutineScope.home(key: String, spec: SpringSpec<Rect>, speed: Rect?) {
        repeat(FlightStyle.patience) { if (sources[key] == null) withFrameNanos {} }
        if (sources[key] == null) {
            veil.animateTo(0f, tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing))
            return
        }
        travel(spec, speed) { sources[key]?.let(::lifted) }
        // Touchdown: the pile's print takes the same pose this frame and sets down on CHROME.
        val settling = Animatable(1f)
        downs[key] = settling
        this@Flight.scope?.launch {
            settling.animateTo(0f, CHROME)
            if (downs[key] === settling) downs.remove(key)
        }
    }

    /** A back swipe's first progress: `bitmap`, the photo at `from`, is held over the stage to be scrubbed. */
    fun peek(key: String, bitmap: ImageBitmap, from: Rect, ticket: Int = this.ticket): Boolean {
        if (ticket != this.ticket || !able()) return false
        air = null
        flown = Flown(key, bitmap, null, out = false, from = from)
        armed = null
        phase = Phase.BACK
        peeking = true
        pace = 0f
        scrubAt = 0L
        return true
    }

    /** The swipe held at progress `p`: the photo follows it, no spring; its pace is kept for the release. */
    fun scrub(p: Float) {
        val now = System.nanoTime()
        if (scrubAt != 0L && now > scrubAt) pace = (p - scrub) * 1e9f / (now - scrubAt)
        scrubAt = now
        scrub = p
    }

    /** How far the picture in the air is, 0 to 1, as its look reads it: the one progress every screen around it follows. */
    fun progress(): Float = frozen?.takeIf { flown?.out == false || armed != null } ?: if (peeking) FlightStyle.peekReach * scrub else share.value.coerceIn(0f, 1f)

    /** The picture in the air (or held still for a shot): its key, and whether it leaves its pile. */
    fun aloft(): Pair<String, Boolean>? = flown?.let { it.key to it.out } ?: armed?.takeIf { frozen != null }?.let { flightKey(it.path) to true }

    /** Where the photo left the stage as it flies back, in the root's pixels: the stage's own picture is covered there. */
    internal fun vacated(): Rect? = flown?.takeIf { !it.out && !it.from.isEmpty }?.from

    /** The picture a held swipe scrubs for `key`, if one is held. */
    internal fun held(key: String): ImageBitmap? = flown?.takeIf { peeking && it.key == key }?.bitmap

    /** A copy asked for a swipe now beginning: the ticket its peek must bring. */
    internal fun ask(): Int = ++ticket

    /** The swipe let go: the photo goes on from where it is to its print on RELEASE, at the swipe's speed. */
    fun release(landed: () -> Unit = {}): Boolean {
        ticket++
        val flying = flown
        val scope = scope
        if (!peeking || flying == null || scope == null) return false
        peeking = false
        val p = scrub
        val key = flying.key
        val from = flying.from
        val target = sources[key]?.let(::lifted)
        val at = scrubbed(from, sources[key], p)
        // Each edge's speed in px/s: the swipe's pace along the scrub's way.
        val speed = target?.let { t ->
            val k = FlightStyle.peekReach * pace
            Rect((t.left - from.left) * k, (t.top - from.top) * k, (t.right - from.right) * k, (t.bottom - from.bottom) * k)
        }
        seen = min(1f, p / FlightStyle.peekChrome)
        fly(scope, landed) {
            rect.snapTo(at)
            share.snapTo(FlightStyle.peekReach * p)
            veil.snapTo(1f)
            home(key, LET_GO, speed)
        }
        return true
    }

    /** The swipe cancelled: the photo returns to the stage on RELEASE as Home fades off, then the stage shows again. */
    fun recall() {
        ticket++
        val flying = flown
        val scope = scope
        if (!peeking || flying == null || scope == null) return
        peeking = false
        val p = scrub
        seen = min(1f, p / FlightStyle.peekChrome)
        fly(scope, {}) {
            rect.snapTo(scrubbed(flying.from, sources[flying.key], p))
            share.snapTo(FlightStyle.peekReach * p)
            launch { animate(seen, 0f, animationSpec = tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing)) { v, _ -> seen = v } }
            launch { share.animateTo(0f, RELEASE) }
            rect.animateTo(flying.from, LET_GO)
        }
    }

    /** The flight ended where it is, at once: the screen it flew over turned, or went. */
    fun cut() {
        matesJob?.cancel()
        if (peeking) {
            peeking = false
            ticket++
            land()
            return
        }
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
        seen = 0f
        scrub = 0f
        phase = Phase.IDLE
        told?.invoke()
    }

    /** Flies on `spec` to wherever `place` says, each time it says another, and returns once down on the last. */
    private suspend fun travel(spec: SpringSpec<Rect>, speed: Rect? = null, place: () -> Rect?) = coroutineScope {
        launch { share.animateTo(1f, if (spec === LET_GO) RELEASE else CHROME) }
        val landed = CompletableDeferred<Unit>()
        var first = speed
        launch {
            snapshotFlow(place).filterNotNull().distinctUntilChanged().collect { to ->
                // Read before the leg under way is cut by the next: the picture turns at the speed it has.
                val v = first ?: rect.velocity
                first = null
                launch { if (rect.animateTo(to, spec, v).endReason == AnimationEndReason.Finished) landed.complete(Unit) }
            }
        }
        landed.await()
        coroutineContext.cancelChildren()
    }

    /** The air shadow's blurred picture for a box of `w` × `h` with corner `radius`, made once per flight. */
    private fun DrawScope.airFor(w: Float, h: Float, radius: Float): ImageBitmap {
        val size = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1))
        air?.let { return it.second }
        val blur = FlightStyle.airShadowBlur.toPx()
        val pad = blur.roundToInt()
        val bitmap = android.graphics.Bitmap.createBitmap(size.width + 2 * pad, size.height + 2 * pad, android.graphics.Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = FlightStyle.airShadow.toArgb()
            maskFilter = android.graphics.BlurMaskFilter(blur / 2, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        android.graphics.Canvas(bitmap).drawRoundRect(pad.toFloat(), pad.toFloat(), (pad + size.width).toFloat(), (pad + size.height).toFloat(), radius, radius, paint)
        return bitmap.asImageBitmap().also { air = size to it }
    }

    /** A print in the air's shadow under `box`, leaning `lean`, at `alpha`: one blurred picture stretched to the box. */
    internal fun DrawScope.drawAir(box: Rect, lean: Float, radius: Float, alpha: Float) {
        if (alpha <= 0f || box.isEmpty) return
        val shadow = airFor(box.width, box.height, radius)
        val pad = FlightStyle.airShadowBlur.toPx().roundToInt()
        val sx = box.width / (shadow.width - 2 * pad).coerceAtLeast(1)
        val sy = box.height / (shadow.height - 2 * pad).coerceAtLeast(1)
        rotate(lean, box.center) {
            drawImage(
                shadow,
                dstOffset = IntOffset((box.left - pad * sx).roundToInt(), (box.top - pad * sy + FlightStyle.airShadowY.toPx()).roundToInt()),
                dstSize = IntSize((shadow.width * sx).roundToInt(), (shadow.height * sy).roundToInt()),
                alpha = alpha,
            )
        }
    }

    /** The canister over the print `key`, drawn at its own place, lean and shadow, whole. */
    private fun DrawScope.drawCover(key: String, origin: Offset) {
        val (at, look) = covers[key] ?: return
        val box = at.translate(-origin)
        rotate(look.lean, box.center) {
            look.shadow?.let { drawImage(it, dstOffset = IntOffset(box.left.roundToInt() + look.shadowOffset.x, box.top.roundToInt() + look.shadowOffset.y)) }
            drawImage(
                look.image,
                dstOffset = IntOffset(box.left.roundToInt(), box.top.roundToInt()),
                dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt()),
            )
        }
    }

    /** The picture in the air, drawn in a layer whose top left lies at `origin` in the root. */
    internal fun DrawScope.drawFlight(origin: Offset) {
        if (mates.isNotEmpty()) drawMates(origin)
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
        val key: String
        val up: Float
        if (still != null && waiting != null) {
            key = flightKey(waiting.path)
            at = lerp(sources[key] ?: return, target(key) ?: return, still)
            bitmap = waiting.bitmap
            preview = waiting.preview
            turned = (still * FlightStyle.crossFadeShare).coerceIn(0f, 1f)
            t = still
            look = Look(waiting.look, waiting.shade)
            out = true
            up = 1f
        } else if (flying != null) {
            key = flying.key
            out = flying.out
            at = when {
                peeking -> scrubbed(flying.from, sources[key], scrub)
                still != null && !out -> lerp(flying.from, lifted(sources[key] ?: return), still)
                else -> rect.value
            }
            bitmap = flying.bitmap
            preview = flying.preview
            turned = turn.value
            t = when {
                peeking -> FlightStyle.peekReach * scrub
                still != null && !out -> still
                else -> share.value.coerceIn(0f, 1f)
            }
            look = flying.look ?: looks[key]
            up = if (out) ((raised.value - 1f) / (FlightStyle.lift - 1f)).coerceIn(0f, 1f) else 1f
        } else return
        if (at.width <= 0f || at.height <= 0f) return
        val w = worn(t, out)
        val print = look?.print ?: PrintLook.bare(Corners.Square)
        // Going out the print grows by its lift, gone again as it sheds; coming back its target is lifted already.
        val grow = if (out) 1f + (FlightStyle.lift - 1f) * up * w else 1f
        val box = lifted(at.translate(-origin), grow)
        val c = lerp(Corners.Square, print.corners, w)
        val lean = print.lean * w
        drawAir(box, lean, c.topLeft.toPx(), w * up)
        rotate(lean, box.center) {
            val outline = Path().apply { addRoundRect(rounded(box, c)) }
            if (w > 0f && print.border.value > 0f) drawPath(outline, print.edge, alpha = veil.value)
            val inset = print.border.toPx() * w
            val inner = box.deflate(inset)
            val ic = Corners(
                (c.topLeft - print.border * w).coerceAtLeast(Dp(0f)), (c.topRight - print.border * w).coerceAtLeast(Dp(0f)),
                (c.bottomRight - print.border * w).coerceAtLeast(Dp(0f)), (c.bottomLeft - print.border * w).coerceAtLeast(Dp(0f)),
            )
            // Each picture fills its box and is cut to it, as a print's picture is: whole once it has the photo's shape.
            fun filled(picture: ImageBitmap, alpha: Float) {
                val fill = max(inner.width / picture.width, inner.height / picture.height)
                translate(inner.center.x - picture.width * fill / 2, inner.center.y - picture.height * fill / 2) {
                    scale(fill, fill, Offset.Zero) { drawImage(picture, alpha = alpha) }
                }
            }
            clipPath(Path().apply { addRoundRect(rounded(inner, ic)) }) {
                // The preview laid over the print as it turns, never both half seen over the ground.
                if (turned < 1f || preview == null) filled(bitmap, veil.value)
                if (preview != null && turned > 0f) filled(preview, veil.value * turned)
                look?.shade?.let { shade -> translate(inner.left, inner.top) { drawRect(shade, size = inner.size, alpha = w * veil.value) } }
            }
        }
        // Near the pile the canister lies over the print: the print slides under it.
        if (w > 0f) drawCover(key, origin)
    }

    private companion object {
        val EDGE = Rect(FlightStyle.settled, FlightStyle.settled, FlightStyle.settled, FlightStyle.settled)
        val SHEET = spring(DS.Motion.chromeDamping, DS.Motion.chromeStiffness, EDGE)
        val LET_GO = spring(DS.Motion.releaseDamping, DS.Motion.releaseStiffness, EDGE)
        val CHROME = spring<Float>(DS.Motion.chromeDamping, DS.Motion.chromeStiffness)
        val RELEASE = spring<Float>(DS.Motion.releaseDamping, DS.Motion.releaseStiffness)
    }
}

private fun DrawScope.rounded(box: Rect, c: Corners) =
    RoundRect(box, CornerRadius(c.topLeft.toPx()), CornerRadius(c.topRight.toPx()), CornerRadius(c.bottomRight.toPx()), CornerRadius(c.bottomLeft.toPx()))

/** The app's one flight; a screen drawn alone holds one that never leaves. */
val LocalFlight = staticCompositionLocalOf { Flight { false } }

/** A layout that changes nothing: what precedes it reads the box before any layer laid after it. */
private fun Modifier.plain() = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    layout(p.width, p.height) { p.place(0, 0) }
}

/**
 * The top print of a pile under `key`: registers its unrotated rect and look, hides it while its picture flies, and
 * plays the set-down (scale 1.03 → 1, the air shadow fading) after a landing. Apply OUTERMOST on the print.
 */
@Composable
fun Modifier.flightSource(key: String, look: PrintLook): Modifier {
    val flight = LocalFlight.current
    val owner = remember { Any() }
    DisposableEffect(flight, key) { onDispose { flight.left(key, owner) } }
    return onGloballyPositioned { flight.lies(key, owner, it.wholeInRoot(), look, null) }
        .drawWithContent {
            if (flight.flies(key)) return@drawWithContent
            val d = flight.setDown(key)
            if (d <= 0f) return@drawWithContent drawContent()
            val s = 1f + (FlightStyle.lift - 1f) * d
            scale(s, s) {
                with(flight) { drawAir(Rect(Offset.Zero, size), look.lean, look.corners.topLeft.toPx(), d) }
                this@drawWithContent.drawContent()
            }
        }
        .plain()
}

/** A print `k` deep under a pile's top one, leaning `lean`: registers its unrotated rect, hidden while it flies. OUTERMOST. */
fun Modifier.flightUnder(flight: Flight, key: String, k: Int, lean: Float): Modifier =
    onGloballyPositioned { flight.liesUnder(key, k, it.wholeInRoot(), lean) }
        .drawWithContent { if (!flight.spreads(key, k)) drawContent() }
        .plain()

/** Photo `index`'s place in its roll's grid, told to the flight: a print under the top one lands on it. */
@Composable
fun Modifier.flightPlace(index: Int): Modifier {
    val flight = LocalFlight.current
    val owner = remember { Any() }
    DisposableEffect(flight, index) { onDispose { flight.unplaced(index, owner) } }
    return onGloballyPositioned { flight.placed(index, owner, it.wholeInRoot()) }
}

/** The canister over that print: registers its unrotated rect and look for the over-layer. Apply OUTERMOST. */
@Composable
fun Modifier.flightCover(key: String, look: CoverLook): Modifier {
    val flight = LocalFlight.current
    val owner = remember { Any() }
    DisposableEffect(flight, key) { onDispose { flight.uncovered(key, owner) } }
    return onGloballyPositioned { flight.covered(key, owner, it.wholeInRoot(), look) }.plain()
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

/** The editor under a photo flying back: the ground laid where the photo left, so the stage's picture is never seen twice. */
@Composable
fun Modifier.flightVacated(flight: Flight): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionInRoot() }.drawWithContent {
        drawContent()
        flight.vacated()?.let { drawRect(DS.Colour.ground, it.topLeft - origin, it.size) }
    }
}

/** The editor's bar and strip, let in just after the picture has left its print. */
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
