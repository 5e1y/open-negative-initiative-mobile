package fr.courtillon.onimobile.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.PhotoFlightStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.crossfade
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** A still of the grid's flight for a shot: held at `progress`, photo `index` flying as `picture`, inward or not. */
internal class GridPin(val progress: Float, val index: Int, val picture: ImageBitmap?, val inward: Boolean)

/** A shot's pinned grid flight; none in the app. */
internal val LocalGridPin = staticCompositionLocalOf<GridPin?> { null }

/** The roll scene's grid flight, for the grid's tiles and the editor's chrome. */
internal val LocalGridFlight = staticCompositionLocalOf<GridFlight?> { null }

private fun share(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The grid and the editor as one progress, 0 the grid, 1 the editor: the tile tapped grows from its square into the
 * photo's place, uncropping on the way, and shrinks back into it; the rest fades and scales around it.
 */
@Stable
internal class GridFlight(private val reduced: () -> Boolean) {
    private var at by mutableFloatStateOf(1f)
    var pinned: Float? = null
    /** The photo in the air, from tap or Back to landing: the grid is laid meanwhile. */
    var index by mutableStateOf<Int?>(null)
        private set
    private var picture: ImageBitmap? = null
    /** Toward the editor: the flying picture hands off to the stage's own as it lands. */
    private var inward = true
    /** Where the photo left the stage on its way back; empty on the way in. */
    private var from = Rect.Zero
    /** The pictures the photos left the editor as, their tiles' until the roll changes. */
    var left: MutableMap<Int, ImageBitmap> = mutableStateMapOf()
    /** Each tile laid, in the grid's own unscaled box. */
    private val tiles = HashMap<Int, Rect>()
    private var gridBox: LayoutCoordinates? = null
    private var gridAt = Rect.Zero
    private var job: Job? = null
    /** Bumped by each tap and release: a copy read for an earlier one is dropped. */
    var asked = 0
    private var last = 0f
    private var lastAt = 0L
    private var pace = 0f
    var scope: CoroutineScope? = null

    fun p(): Float = pinned ?: at
    val flying: Boolean get() = index != null

    /** The editor's chrome: in after the photo is mostly there, out first. */
    fun chrome(): Float = if (reduced() || index == null && pinned == null) 1f else share(p(), PhotoFlightStyle.chromeFrom, 1f)
    /** The grid's ground over the editor. */
    fun backdrop(): Float = if (reduced()) 1f - p() else 1f - share(p(), PhotoFlightStyle.chromeFrom, 1f)
    fun tilesAlpha(): Float = if (reduced()) 1f - p() else 1f - share(p(), 0f, PhotoFlightStyle.gridGone)
    fun gridScale(): Float = if (reduced()) 1f else lerp(1f, PhotoFlightStyle.gridScale, p().coerceIn(0f, 1f))
    private fun hand(): Float = if (inward) share(p(), PhotoFlightStyle.handFrom, 1f) else 0f

    fun pin(pin: GridPin) {
        pinned = pin.progress
        index = pin.index
        picture = pin.picture
        inward = pin.inward
    }

    /** The tile `i` tapped, its picture `shown`: it grows into the editor. */
    fun open(i: Int, shown: ImageBitmap?) {
        asked++
        index = i
        picture = left[i] ?: shown
        inward = true
        from = Rect.Zero
        go(0f, 1f, 0f)
    }

    /** The open photo `i` leaves the stage at `rect` as `copy`, held for a back swipe to scrub. */
    fun lift(i: Int, copy: ImageBitmap?, rect: Rect) {
        job?.cancel()
        index = i
        picture = copy
        inward = false
        from = rect
        copy?.let { left[i] = it }
    }

    /** The back swipe at `progress`: the photo follows the finger toward its tile. */
    fun follow(progress: Float) {
        val now = System.nanoTime()
        val p = 1f - progress * PhotoFlightStyle.reach
        if (lastAt != 0L && now > lastAt) pace = (p - last) / ((now - lastAt) / 1e9f)
        last = p
        lastAt = now
        at = p
    }

    /** Let go: on to the grid at the finger's pace, or back onto the stage. */
    fun release(toGrid: Boolean) {
        asked++
        lastAt = 0L
        go(at, if (toGrid) 0f else 1f, pace)
    }

    private fun go(start: Float, to: Float, velocity: Float) {
        job?.cancel()
        at = start
        val s = scope ?: return land(to)
        job = s.launch {
            if (reduced()) crossfade(start, to) { at = it } else catchOn(start, to, velocity) { at = it }
            land(to)
        }
    }

    private fun land(to: Float) {
        at = to
        index = null
        picture = null
    }

    fun forget() {
        left.clear()
        tiles.clear()
    }

    /** The grid's box in the root, unscaled. */
    internal fun laidGrid(c: LayoutCoordinates) {
        gridAt = Rect(c.positionInRoot(), Size(c.size.width.toFloat(), c.size.height.toFloat()))
    }

    /** The grid's own box, inside its scale: what its tiles are measured in. */
    internal fun laidTiles(c: LayoutCoordinates) {
        gridBox = c
    }

    internal fun laidTile(i: Int, c: LayoutCoordinates) {
        val box = gridBox?.takeIf { it.isAttached } ?: return
        if (c.isAttached) tiles[i] = box.localBoundingBoxOf(c, clipBounds = false)
    }

    internal fun gone(i: Int) {
        tiles.remove(i)
    }

    /** Tile `i`'s square in the root, the grid sunk as it is now; none out of sight. */
    private fun tile(i: Int): Rect? {
        val r = tiles[i] ?: return null
        val s = gridScale()
        val c = Offset(gridAt.width / 2, gridAt.height / 2)
        fun x(v: Float) = gridAt.left + c.x + (v - c.x) * s
        fun y(v: Float) = gridAt.top + c.y + (v - c.y) * s
        return Rect(x(r.left), y(r.top), x(r.right), y(r.bottom))
    }

    /** Whether tile `i` is the picture in the air, unseen meanwhile. */
    fun hides(i: Int) = index == i && !reduced()

    /** The photo's place on the stage: where it left, the place the editor lays, else its aspect fitted in `stage`. */
    private fun place(m: RollModel, flight: Flight, aspect: Float, stage: Rect): Rect {
        if (!from.isEmpty) return from
        val aim = flight.target(flightKey(m.folder))?.takeIf { !it.isEmpty && abs(it.width / it.height - aspect) < 0.02f }
        return aim ?: fitted(flight.stage?.takeIf { !it.isEmpty } ?: stage, aspect)
    }

    /** The stage's own photo hidden till the flying one hands off to it: the ground where it will lie. */
    fun DrawScope.drawCover(m: RollModel, flight: Flight, origin: Offset) {
        val i = index ?: return
        if (reduced()) return
        val pic = m.preview(i) ?: picture ?: return
        val target = place(m, flight, pic.width.toFloat() / pic.height, Rect(origin, size))
        drawRect(DS.Colour.ground, target.topLeft - origin, target.size, alpha = 1f - hand())
    }

    /** The picture in the air: its square crop at the tile grown into the full photo at its place. */
    fun DrawScope.drawFlying(m: RollModel, flight: Flight, origin: Offset) {
        val i = index ?: return
        if (reduced()) return
        val pic = (if (inward) m.preview(i) else null) ?: picture ?: return
        val aspect = pic.width.toFloat() / pic.height
        val whole = place(m, flight, aspect, Rect(origin, size)).translate(-origin)
        val square = (tile(i) ?: Rect(gridAt.center, whole.minDimension / 3f)).translate(-origin)
        // The photo laid so its centred square is the tile: the crop opens out to the whole frame as it travels.
        val side = square.width
        val full = if (aspect >= 1f) Size(side * aspect, side) else Size(side, side / aspect)
        val cropped = Rect(square.center - Offset(full.width / 2, full.height / 2), full)
        // Inward, the picture is in place by the hand-off, which is a dissolve on the spot: no ghost of two rects.
        val p = if (inward) share(p(), 0f, PhotoFlightStyle.handFrom) else p()
        val photo = lerpRect(cropped, whole, p)
        val clip = lerpRect(square, whole, p)
        val alpha = 1f - hand()
        if (alpha <= 0f) return
        clipRect(clip.left, clip.top, clip.right, clip.bottom) {
            drawImage(
                pic, dstOffset = IntOffset(photo.left.roundToInt(), photo.top.roundToInt()),
                dstSize = IntSize(max(1, photo.width.roundToInt()), max(1, photo.height.roundToInt())), alpha = alpha,
            )
        }
    }
}

private fun lerpRect(a: Rect, b: Rect, t: Float) =
    Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

/** The roll scene's grid flight, a shot's pinned one when given. */
@Composable
internal fun rememberGridFlight(m: RollModel): GridFlight {
    val motion = rememberUpdatedState(LocalMotion.current)
    val gf = remember { GridFlight { motion.value.reduced } }
    gf.scope = rememberCoroutineScope()
    LocalGridPin.current?.let { pin -> remember(pin) { gf.pin(pin) } }
    remember(m.folder) { gf.forget() }
    gf.left = m.leftEditor
    return gf
}

/** Tile `i` of the grid: its square told to the flight, unseen while it is the picture in the air. */
@Composable
internal fun Modifier.gridTile(i: Int): Modifier {
    val gf = LocalGridFlight.current ?: return this
    DisposableEffect(gf, i) { onDispose { gf.gone(i) } }
    return onGloballyPositioned { gf.laidTile(i, it) }.graphicsLayer { alpha = if (gf.hides(i) && gf.p() < 1f) 0f else 1f }
}

/** The picture tile `i` shows: the photo as it last left the editor, else its own tile. */
@Composable
internal fun gridPicture(m: RollModel, i: Int): ImageBitmap? = LocalGridFlight.current?.left?.get(i) ?: m.tiles[i]

/** The editor's chrome as the grid flight lets it: rising in once the photo is mostly there, leaving first. */
internal fun Modifier.gridChrome(gf: GridFlight?): Modifier = if (gf == null) this else graphicsLayer {
    val c = gf.chrome()
    alpha = c
    translationY = (1f - c) * PhotoFlightStyle.rise.toPx()
}

/**
 * The grid over the editor, one progress between them: the ground and the stage's place covered, the tiles fading and
 * sinking, the picture in the air over them. `shown` is the grid's own fade, from Home.
 */
@Composable
internal fun GridLayers(m: RollModel, gf: GridFlight, shown: () -> Float, touches: Modifier, grid: @Composable () -> Unit) {
    val flight = LocalFlight.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind { with(gf) { drawCover(m, flight, origin) } },
    )
    val inFlight = gf.flying
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (gf.flying) 1f else shown() }.then(touches)) {
        Box(Modifier.fillMaxSize().drawBehind { drawRect(DS.Colour.ground, alpha = if (gf.flying) gf.backdrop() else 1f) })
        Box(Modifier.fillMaxSize().onGloballyPositioned { gf.laidGrid(it) }) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    if (!gf.flying) return@graphicsLayer
                    alpha = gf.tilesAlpha()
                    scaleX = gf.gridScale()
                    scaleY = gf.gridScale()
                }.onGloballyPositioned { gf.laidTiles(it) },
            ) { grid() }
        }
    }
    if (inFlight) Box(Modifier.fillMaxSize().drawBehind { with(gf) { drawFlying(m, flight, origin) } })
}

/** Back from the editor to the grid: the photo copied as it shows, shrinking back into its tile. */
internal fun GridFlight.back(m: RollModel, flight: Flight) {
    val going = lifting(m, flight) {
        m.grid = true
        release(true)
    }
    if (!going) m.grid = true
}

/** A back swipe's first progress: the photo copied, then held for the swipe to scrub; false when none can be. */
internal fun GridFlight.lifting(m: RollModel, flight: Flight, then: () -> Unit = {}): Boolean {
    val i = m.photo?.index?.toInt() ?: return false
    if (m.step != Step.EDITOR) return false
    val ticket = ++asked
    val leaving = flight.leavingPhoto(m)
    if (leaving == null) {
        lift(i, null, Rect.Zero)
        follow(0f)
        then()
        return true
    }
    flight.pictureOf(m, leaving) { copy ->
        if (m.step == Step.EDITOR && asked == ticket) {
            lift(i, copy, leaving.from)
            then()
        }
    }
    return true
}

/** The editor's Back, its swipe followed: the photo shrinks toward its tile, on to it once let go, else back. */
@Composable
internal fun GridBack(m: RollModel, gf: GridFlight, flight: Flight) {
    PredictiveBackHandler(m.live && m.step == Step.EDITOR && !m.grid) { progress ->
        var first = true
        try {
            progress.collect {
                if (first) gf.lifting(m, flight)
                first = false
                gf.follow(it.progress)
            }
            if (first) gf.back(m, flight)
            else {
                m.grid = true
                gf.release(true)
            }
        } catch (e: CancellationException) {
            gf.release(false)
            throw e
        }
    }
}
