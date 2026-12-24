package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.SplashMark
import fr.courtillon.onimobile.ds.OpeningStyle
import fr.courtillon.onimobile.ds.Pace
import fr.courtillon.onimobile.ds.Plane
import fr.courtillon.onimobile.ds.PocketLayout
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.blended
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.hinged
import fr.courtillon.onimobile.ds.knocked
import fr.courtillon.onimobile.ds.pocketReady
import fr.courtillon.onimobile.ds.spined
import fr.courtillon.onimobile.ds.sprung
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** The app's opening onto Home, held at the app's root, handed the splash. */
internal val LocalOverture = staticCompositionLocalOf<Overture?> { null }

/**
 * The app opening on Home (owner, 2026-12-22): the splash's mark comes apart, each notch a roll's own canister, while the
 * pockets come up from under the screen; a canister lands on its pocket and the prints come out of it. It waits for no
 * roll: a pocket whose canister is not cut yet comes up without its flight. What moves is read as it is drawn.
 */
@Stable
internal class Overture {
    private val s = OpeningStyle
    /** Whether Home is still coming: its parts then stand where `t` puts them. */
    var active by mutableStateOf(false)
        private set
    /** Whether the splash is gone and the mark is this one's to move. */
    private var let by mutableStateOf(false)
    /** Seconds since the mark began to come apart. */
    private var t by mutableFloatStateOf(0f)
    private var hurried = false
    /** The window it plays in, none until it is laid. */
    var window by mutableStateOf(Size.Zero)
    /** The mark's middle in the window, and the pixels of one unit of the splash's picture. */
    private var middle = Offset.Zero
    private var scale = 1f

    /** Home's pockets as they lie, each told as it is laid. */
    private val stands = LinkedHashMap<String, () -> Pair<PocketFace, Rect>?>()
    /** The pockets in sight as it began, in their reading order, and those a canister flies to. */
    private var seen = emptyMap<String, Int>()
    private var flown = emptyList<String>()
    private var turn = s.landLag

    fun home(path: String, stands: () -> Pair<PocketFace, Rect>?) {
        this.stands[path] = stands
    }

    fun gone(path: String) {
        stands.remove(path)
    }

    /** The mark stands under the splash's own, its middle at `middle` of the window, `scale` pixels a unit; Home waits under the screen. */
    fun hold(middle: Offset, scale: Float) {
        this.middle = middle
        this.scale = scale
        t = 0f
        hurried = false
        let = false
        seen = emptyMap()
        flown = emptyList()
        active = true
    }

    /** The splash is gone: what follows is this one's. */
    fun begin() {
        let = true
    }

    /** A touch on Home while it comes: the rest is there in a moment. */
    fun hurry() {
        hurried = true
    }

    /** The pockets in the window, by row then along it. */
    private fun look() {
        val whole = Rect(Offset.Zero, window)
        val laid = stands.mapNotNull { (path, stand) -> stand()?.let { (face, box) -> Triple(path, face, box) } }
            .filter { it.third.overlaps(whole) }.sortedWith(compareBy({ it.third.top }, { it.third.left }))
        seen = laid.withIndex().associate { (i, it) -> it.first to i }
        flown = laid.filter { (_, face, box) -> face.sticker != null && whole.contains(box.topLeft + lands(face, box)) }.map { it.first }.take(s.from.size)
        turn = Pace.turn(flown.size, s.landWithin, s.landLag)
    }

    /** Where on its pocket's box the middle of `face`'s canister lies. */
    private fun lands(face: PocketFace, box: Rect): Offset =
        sits(PocketLayout(box.width, face.recipe.look.shape), face.tilt, face.open, Offset.Zero).map(Offset.Zero)

    /** Where a pocket's canister sits on it: on its front, or in its spine once it lies down. */
    private fun sits(l: PocketLayout, tilt: Tilt, open: Float, box: Offset) =
        if (tilt.lies > 0.5f) spined(l, tilt).slid(l.shape, box) else hinged(l, tilt, open).stuck(l.shape, box)

    /** Whether every pocket in sight is made, its canister cut. */
    private fun ready() = stands.values.mapNotNull { it() }.all { (face, _) -> (face.recipe.film == null || face.sticker != null) && pocketReady(face.recipe, face.tilt) }

    /** The whole of it, once let go: cut at once when Home is left; `landed` as the last canister lands. */
    suspend fun run(left: () -> Boolean, landed: () -> Unit) {
        var was = withFrameNanos { it }
        var held = 0f
        suspend fun frame(): Float {
            val now = withFrameNanos { it }
            return ((now - was) / 1e9f).coerceIn(0f, LONGEST).also { was = now } * if (hurried) s.hurried else 1f
        }
        while (!ready() && held < s.readyMost && !left()) held += frame()
        look()
        val last = if (flown.isEmpty()) 0f else landing(flown.lastIndex)
        while (t < ends() && !left()) {
            val before = t
            t += frame()
            if (last > 0f && before < last && t >= last) landed()
        }
        end()
    }

    /** Home stands as it is, wherever its parts were. */
    fun end() {
        active = false
    }

    private fun landing(k: Int) = s.lands + turn * k
    private fun ends() = maxOf(s.footAt + s.footFor, s.riseFor + s.riseLag * (seen.size - 1), if (flown.isEmpty()) 0f else landing(flown.lastIndex) + s.outAfter + s.outFor)

    /** How far under its place Home's part `i` still is, 1 to 0. */
    private fun rising(i: Int) = (1f - ((t - i * s.riseLag) / s.riseFor).coerceIn(0f, 1f)).pow(4)

    private fun rising(path: String) = seen[path]?.let(::rising) ?: if (t <= 0f) 1f else 0f

    /** Seconds since `path`'s canister landed on it, negative before; none when no canister flies there. */
    private fun since(path: String): Float? = flown.indexOf(path).takeIf { it >= 0 }?.let { t - landing(it) }

    /** How far under its place `path`'s pocket lies, in pixels; struck, it gives. */
    fun drop(path: String, density: Float): Float {
        if (!active) return 0f
        val under = rising(path) * (window.height * s.riseOver + (seen[path] ?: 0) * s.riseEach.value * density)
        return under + (since(path)?.let(::knocked) ?: 0f) * s.knock.value * density
    }

    fun tilt(path: String, rest: Tilt): Tilt = if (!active) rest else rest.copy(rise = rest.rise + s.riseTilt * rising(path))

    /** How far out `path`'s prints have sprung, 1 once out. */
    private fun out(path: String): Float = if (!active) 1f else sprung((since(path) ?: (t - s.lands)) - s.outAfter, s.outSwings, s.outDamping)

    fun fan(path: String): Float = lerp(s.fanFrom, 1f, out(path))

    /** How many units over its place a print of `path` stands in its pocket of `shape`: just under the edge while it waits. */
    fun away(path: String, shape: PocketShape): Float =
        if (!active) 0f else -(1f - out(path)) * (PocketStyle.out - shape.sunk - lerp(PocketStyle.sunk, 0f, s.fanFrom) + s.under)

    /** Whether `path`'s canister is on it: until it lands, it is in the air. */
    fun stuck(path: String): Boolean = !active || (since(path) ?: if (t <= 0f) -1f else 0f) >= 0f

    /** How far the foot has come, and with it whatever words Home holds. */
    fun foot(): Float = if (!active) 1f else 1f - (1f - ((t - s.footAt) / s.footFor).coerceIn(0f, 1f)).pow(3)

    /** How far under its place a page with no pocket still is, in pixels. */
    fun page(): Float = if (!active) 0f else rising(0) * window.height

    /** The mark coming apart and the canisters in the air, drawn from the corner `window` lies at in the window and `root` in the root. */
    fun DrawScope.draw(mark: SplashMark, window: Offset, root: Offset) {
        if (!active) return
        mark.run { draw(middle - window, scale, t) }
        for ((k, path) in flown.withIndex()) if (t < landing(k)) stands[path]?.invoke()?.let { (face, box) -> fly(k, path, face, box.translate(-root), middle - window) }
    }

    private fun DrawScope.fly(k: Int, path: String, face: PocketFace, box: Rect, centre: Offset) {
        val sticker = face.sticker ?: return
        val shape = face.recipe.look.shape
        val l = PocketLayout(box.width, shape)
        val at = box.topLeft + Offset(0f, drop(path, density))
        val end = sits(l, tilt(path, face.tilt), face.open * fan(path), at)
        // Out of its notch, stepping off the ring, upright.
        val a = Math.toRadians(s.from[k].toDouble())
        val away = s.ring * s.markUnit * scale * lerp(1f, s.off, 1f - (1f - (t / s.offFor).coerceIn(0f, 1f)).pow(3))
        val start = Matrix().apply {
            translate(centre.x + (sin(a) * away).toFloat(), centre.y - (cos(a) * away).toFloat())
            (l.unit * s.bornScale * born(t / s.bornFor)).let { scale(it, it) }
        }
        val u = ((t - s.leaves) / (landing(k) - s.leaves)).coerceIn(0f, 1f)
        val way = eased((1f - (1f - u).pow(2.2f)) * lerp(u, 1f, 0.35f))
        val arc = sin(PI * u).toFloat()
        val tip = Plane(Offset.Zero, 1f).move(0f, 0f, s.near * sin(PI * u.toDouble().pow(0.8)).toFloat())
            .pitch(s.tipRise * arc).yaw(s.tipTurn * arc * if (k % 2 == 0) 1f else -1f).roll(s.tipLean * arc).grow(1f + s.swell * arc)
        val by = shape.stickerTall / sticker.art.height
        withTransform({
            transform(blended(start, end, way))
            transform(tip.seen())
            scale(by, by, Offset.Zero)
            translate(-sticker.art.center.x, -sticker.art.center.y)
        }) { drawImage(sticker.image) }
    }

    /** A canister's size as it comes out, 0 to 1, past it once. */
    private fun born(x: Float): Float {
        val y = x.coerceIn(0f, 1f) - 1f
        return y * y * ((s.bornOver + 1f) * y + s.bornOver) + 1f
    }

    /** Waits for the splash to be gone. */
    val going: Boolean get() = active && let

    private companion object {
        /** A frame late moves it no further than this, in seconds: the start's own work never eats it. */
        const val LONGEST = 1f / 30f
    }
}

/** Pocket `path` where the opening has it, or at its place. */
@Composable
internal fun Modifier.risen(path: String): Modifier {
    val o = LocalOverture.current ?: return this
    return graphicsLayer { translationY = o.drop(path, density) }
}

/** What comes in with Home's foot: its words, its update key. */
@Composable
internal fun Modifier.withFoot(): Modifier {
    val o = LocalOverture.current ?: return this
    return graphicsLayer { alpha = o.foot() }
}

/** A page of Home with no pocket, come up whole. */
@Composable
internal fun Modifier.risenPage(): Modifier {
    val o = LocalOverture.current ?: return this
    return graphicsLayer { translationY = o.page() }
}

/** Every touch under this one hurries the opening, and still does what it is meant to. */
@Composable
internal fun Modifier.hurries(o: Overture): Modifier = if (!o.active) this else pointerInput(o) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        o.hurry()
    }
}

/** The opening over Home's pages and under its foot, never in the way of a touch; it ends with Home, however that goes. */
@Composable
internal fun OvertureLayer(m: RollModel) {
    val o = LocalOverture.current ?: return
    if (!o.active) return
    val arrival = LocalArrival.current
    val haptics = LocalHaptics.current
    val mark = remember { SplashMark() }
    // This layer's corner in the window, where the splash told its mark, and in the root, where the pockets are told.
    var at by remember { mutableStateOf(Offset.Zero to Offset.Zero) }
    DisposableEffect(o) { onDispose { o.end() } }
    LaunchedEffect(o.going, o.window.isEmpty()) {
        if (o.going && !o.window.isEmpty()) o.run({ m.step != Step.HOME || arrival?.active == true }) { haptics.tick() }
    }
    Spacer(
        Modifier.fillMaxSize().onGloballyPositioned {
            at = it.positionInWindow() to it.positionInRoot()
            o.window = it.findRootCoordinates().size.toSize()
        }.drawBehind { o.run { draw(mark, at.first, at.second) } },
    )
}
