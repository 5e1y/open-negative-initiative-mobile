package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import fr.courtillon.onimobile.ds.ArrivalStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketSticker
import fr.courtillon.onimobile.ds.StepWords
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.saidLast
import fr.courtillon.onimobile.ds.saidLate
import fr.courtillon.onimobile.ds.waited
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlin.math.roundToInt

/** The roll opening from Home, held at the app's root over every screen. */
internal val LocalArrival = staticCompositionLocalOf<Arrival?> { null }

/** The pocket tapped as Home drew it: made as `recipe` says, its prints, and how it stood. */
internal class PocketFace(val recipe: PocketRecipe, val prints: List<PilePrint>, val sticker: PocketSticker?, val open: Float, val tilt: Tilt)

/** Where roll `path`'s pocket stands in its grid's head, in the root: `pose` for one made `wide` pixels across, the photos `up` in it. */
internal class HeadSeat(val path: String?, val pose: PocketPose, val wide: Float, val up: () -> List<Up> = { emptyList() })

/**
 * A roll opened from Home, or prepared, with its own pocket: it leaves its place for the foot of the screen, its photos
 * fly out of it onto the grid as each is ready, then it slides under them up to the grid's head. What it does each frame
 * is `Pouring`'s.
 */
@Stable
internal class Arrival {
    var path by mutableStateOf<String?>(null)
        private set
    var face: PocketFace? = null
        private set
    /** The pocket's box in the root as Home laid it. */
    private var from = Rect.Zero
    /** The frame last drawn: whatever moves reads it as it is drawn. */
    private var frame by mutableIntStateOf(0)
    internal var pouring: Pouring? = null
        private set
    var ticket by mutableIntStateOf(0)
        private set
    private var dropped = false
    private var hurried = false
    /** Whether it leaves Home, whose touches and Back it then keeps; a Prepare's keep their own. */
    var fromHome = true
        private set
    /** How far Home's other pockets have gone, 0 to 1. */
    private var parting by mutableFloatStateOf(0f)
    /** The grid's tiles laid, by place, and where the pocket stands in its head, asked anew as either moves. */
    private val laid = HashMap<Int, LayoutCoordinates>()
    private var head: (() -> HeadSeat?)? = null
    private var lately: Rect? = null

    val active: Boolean get() = path != null
    fun holds(p: String) = path == p

    /** Whether it draws `p`'s pocket itself: until the pocket is made, the screen left keeps its own on show. */
    fun carries(p: String) = holds(p) && frame.let { pouring != null }

    /** How far under its waiting place the pocket's foot stands, in pixels. */
    fun swing(): Float = frame.let { pouring?.swing } ?: 0f

    /** Whether Home's roll is still read, and the share of it read, told by the line under its pocket once that shows. */
    val waits: Boolean get() = active && fromHome && frame.let { pouring?.waits == true }
    var read: Float? = null

    /** Whether the photos have begun to land: too late to go back, a touch then lands the rest at once. */
    val landing: Boolean get() = active && frame.let { pouring?.began == true }

    /**
     * Roll `p`'s pocket leaves, `face` as drawn in `box` (root): asked in the same click as the roll's open, or as its
     * Prepare from the screen it stands on.
     */
    fun begin(p: String, face: PocketFace, box: Rect, fromHome: Boolean = true) {
        if (active || box.isEmpty) return
        this.fromHome = fromHome
        this.face = face
        from = box
        dropped = false
        hurried = false
        read = null
        parting = 0f
        path = p
        ticket++
    }

    /** Back while it waits: the pocket goes back where it lay. */
    fun drop() {
        dropped = true
    }

    fun hurry() {
        hurried = true
    }

    /** How far past the screen's edge Home's pocket `p`, laid at `y` in the root, has gone, in heights of the window. */
    fun parted(p: String, y: Float): Float = if (!active || holds(p)) 0f else parting * ArrivalStyle.partOver * if (y < from.center.y) -1f else 1f

    internal fun laidTile(k: Int, c: LayoutCoordinates) {
        laid[k] = c
    }

    internal fun goneTile(k: Int, c: LayoutCoordinates) {
        if (laid[k] === c) laid.remove(k)
    }

    internal fun heads(seat: () -> HeadSeat?) {
        head = seat
    }

    /** Where roll `p`'s pocket stands in the head of its grid, the last one laid; none if that is another's. */
    fun seat(p: String?): HeadSeat? = head?.invoke()?.takeIf { p != null && it.path == p }

    /** Whether the tile at place `k` shows: unseen until its photo lands on it. */
    fun shows(k: Int): Boolean = !active || frame.let { pouring?.landed(k) } ?: false

    /** How much the head shows of its own pocket, only once this one stands there, and of its keys. */
    fun pocketShown(): Float = if (!active) 1f else frame.let { pouring?.pocketShown } ?: 0f
    fun keysShown(): Float = if (!active) 1f else frame.let { pouring?.keysShown } ?: 0f

    /** Whether the photos are all out and the pocket goes to the head on its own: the grid answers to the hand. */
    val rising: Boolean get() = active && frame.let { pouring?.rising == true }

    /** The whole of it, from the tap to the grid left alone; `felt` as the first photo leaves. */
    suspend fun run(m: RollModel, cast: PocketCast, window: Size, density: Float, reduced: Boolean, felt: () -> Unit) {
        val p = path ?: return
        val face = face ?: return
        val pour = Pouring(cast, from, window, density, face.open, face.tilt, face.prints.map { p -> (p as? PilePrint.Photo)?.let { Picture(it.image) } }, windowed(face.prints), reduced, veils = fromHome || m.step != Step.PREPARING)
        pouring = pour
        frame++
        val start = withFrameNanos { it }
        var was = start
        var told = false
        var stood: Offset? = null
        while (!pour.over) {
            val now = withFrameNanos { it }
            val dt = (now - was) / 1e9f
            was = now
            val since = (now - start) / 1e9f
            val waits = if (fromHome) m.step == Step.HOME && m.opening?.path != p else m.step == Step.FILM || m.step == Step.WINDOW
            if (dropped || waits && !m.busy && since > ArrivalStyle.firstLeaves) pour.back()
            // Its roll went elsewhere, to a screen or a trouble of its own: that screen is left alone.
            val there = if (fromHome) m.step == Step.HOME || m.step == Step.EDITOR else waits || m.step == Step.PREPARING
            val seat = seat(p)?.let { it.pose.copy(scale = it.pose.scale * it.wide / cast.wide) }
            // The grid scrolled or left under it: the head has moved on, and its own pocket shows there at once.
            if (pour.rising) stood = stood ?: seat?.foot
            val away = fromHome && pour.began && (m.step != Step.EDITOR || !m.grid) || pour.rising && seat?.foot != stood
            if (!there || hurried || away) pour.leave()
            if (pour.places.isEmpty()) places(m, p)?.let { (places, pile) -> pour.laid(places, pile) }
            val picture: (Int) -> ImageBitmap? = if (fromHome) { i -> m.leftEditor[i] ?: m.tiles[i] } else m::asLaid
            pour.step(dt, picture, { it in m.failed }, seat, patient = !fromHome && m.finale == null, read = read)
            if (pour.began && !told) {
                told = true
                felt()
            }
            parting = pour.parting
            frame++
        }
        path = null
        pouring = null
        this.face = null
    }

    /** The grid's photos in sight and their places once it is laid, and the photos on the roll's pocket, top first. */
    private fun places(m: RollModel, p: String): Pair<List<Place>, List<Int>>? {
        val laying = if (fromHome) m.step == Step.EDITOR && m.grid else m.step == Step.PREPARING
        if (!laying || m.folder != p) return null
        val frames = m.roll?.photos?.indices?.filter { it != m.flat }.orEmpty()
        val places = laid.entries.filter { it.value.isAttached }.sortedBy { it.key }.mapNotNull { (k, c) -> frames.getOrNull(k)?.let { Place(k, it, c.wholeInRoot()) } }
        // The grid brings the photo left on to its middle once laid: its places count once they hold still.
        val still = places.isNotEmpty() && places.first().cell == lately
        lately = places.firstOrNull()?.cell
        return if (still) places to m.pile() else null
    }

    /** Read by what draws, so it draws anew each frame. */
    internal fun seen() = frame
}

/** A grid tile at place `k`: told to the arrival, unseen until its photo lands on it. */
@Composable
internal fun Modifier.arrivalTile(k: Int): Modifier {
    val a = LocalArrival.current ?: return this
    val held = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(a, k) { onDispose { held[0]?.let { a.goneTile(k, it) } } }
    return onGloballyPositioned {
        held[0] = it
        a.laidTile(k, it)
    }.graphicsLayer { alpha = if (a.shows(k)) 1f else 0f }
}

/** Home's pocket `path` while another's roll opens or is dressed: it leaves past the near edge, and the one taken, or on its way back, is drawn over it. */
@Composable
internal fun Modifier.arrivalParts(path: String): Modifier {
    val a = LocalArrival.current ?: return this
    val shop = LocalWorkshop.current
    val home = LocalHomeward.current
    val y = remember { floatArrayOf(0f) }
    val window = remember { floatArrayOf(0f) }
    return onGloballyPositioned {
        y[0] = it.wholeInRoot().center.y
        window[0] = it.findRootCoordinates().size.height.toFloat()
    }.graphicsLayer {
        translationY = (a.parted(path, y[0]) + (shop?.parted(path, y[0]) ?: 0f)) * window[0]
        alpha = if (a.carries(path) || shop?.holds(path) == true || home?.holds(path) == true) 0f else 1f
    }
}

/** The arrival over every screen. Every touch under it is its own while it lasts: one while the photos land ends it. */
@Composable
internal fun ArrivalLayer(m: RollModel) {
    val a = LocalArrival.current ?: return
    val reduced = reducedMotion()
    val haptics = LocalHaptics.current
    val density = LocalDensity.current.density
    val face = a.face.takeIf { a.active }
    val art = face?.let { rememberPocketArt(it.recipe) }
    var window by remember { mutableStateOf(Size.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val still by rememberUpdatedState(reduced)
    // The photos all out, a touch is the grid's.
    val keeps by remember(a) { derivedStateOf { a.active && a.fromHome && !a.rising } }
    LaunchedEffect(a.ticket, art != null, window.isEmpty()) {
        if (face == null || art == null || window.isEmpty()) return@LaunchedEffect
        a.run(m, PocketCast(art, face.sticker, face.recipe.wide.toFloat()), window, density, still) { haptics.tick() }
    }
    BackHandler(a.active && a.fromHome && !a.landing) {
        a.drop()
        m.cancelOpen()
    }
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned {
                origin = it.positionInRoot()
                window = Size(it.size.width.toFloat(), it.size.height.toFloat())
            }
            .then(
                if (keeps) Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown().consume()
                        if (a.landing) a.hurry()
                    }
                } else Modifier,
            )
            .drawBehind {
                if (!a.active) return@drawBehind
                a.seen()
                a.pouring?.run { draw(origin) }
            },
    )
    Reading(m, a)
}

/** Under Home's pocket while its roll is read: the mark once the wait is worth saying, then what the engine does, gone as the grid is laid. */
@Composable
private fun Reading(m: RollModel, a: Arrival) {
    val waits by remember(a) { derivedStateOf { a.waits } }
    val on = waited(waits)
    val shown = fade(on)
    val now = said(m)
    SideEffect { a.read = if (on) now?.share ?: 0f else null }
    if (!on && shown.value == 0f) return
    val step = saidLate(on, now)
    val under = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    // Halfway from the pocket's foot to the bar under it.
    // It lies under the pocket, and goes with it while that swings to its place.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value; translationY = a.swing() }.layout { line, c ->
        val laid = line.measure(c.copy(minWidth = 0, minHeight = 0))
        val foot = c.maxHeight * ArrivalStyle.dockAt
        layout(c.maxWidth, c.maxHeight) { laid.place((c.maxWidth - laid.width) / 2, ((foot + c.maxHeight - under - laid.height) / 2).roundToInt()) }
    }) { StepWords(step, move = moveOf(saidLast(now))) }
}
