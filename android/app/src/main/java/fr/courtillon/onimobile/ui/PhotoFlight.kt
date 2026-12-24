package fr.courtillon.onimobile.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.PhotoFlightStyle
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.Plane
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.StepWords
import fr.courtillon.onimobile.ds.saidLate
import fr.courtillon.onimobile.ds.carryIn
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.crossfade
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.saidLast
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A still of the grid's flight for a shot: held at `progress`, photo `index` flying as `picture`, inward or not. */
internal class GridPin(val progress: Float, val index: Int, val picture: ImageBitmap?, val inward: Boolean, val waiting: Boolean = false)

/** A shot's pinned grid flight; none in the app. */
internal val LocalGridPin = staticCompositionLocalOf<GridPin?> { null }

/** The roll scene's grid flight, for the grid's tiles and the editor's chrome. */
internal val LocalGridFlight = staticCompositionLocalOf<GridFlight?> { null }

private fun share(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** A photo fit to be shown whole: its picture, and where the engine lays it, empty while it has not said. */
internal class Sharp(val picture: ImageBitmap?, val at: Rect = Rect.Zero)

/** Photo `index` still on its way home as another is tapped: its picture and where it was in the air, in the root. */
private class Homing(val index: Int, val picture: ImageBitmap, val photo: Rect, val clip: Rect, val ticket: Int)

/**
 * The grid and the editor as one progress, 0 the grid, 1 the editor: the tile tapped grows from its square into the
 * photo's place, uncropping on the way, and shrinks back into it; the rest fades and scales around it. A photo not yet
 * sharp leaves at once too, but rests in the editor no larger than the grid drew it, and grows once it is.
 */
@Stable
internal class GridFlight(
    private val reduced: () -> Boolean,
    /** What each photo left the editor as, its tile's picture until it is drawn again; `leave` with none, its own tile. */
    val left: (Int) -> ImageBitmap? = { null },
    private val leave: (Int, ImageBitmap?) -> Unit = { _, _ -> },
) {
    private var at by mutableFloatStateOf(1f)
    var pinned: Float? = null
    /** The photo in the air, from tap or Back to landing: the grid is laid meanwhile. */
    var index by mutableStateOf<Int?>(null)
        private set
    private var picture by mutableStateOf<ImageBitmap?>(null)
    /** Toward the editor: the flying picture hands off to the stage's own as it lands. */
    private var inward = true
    /** Where the photo left the stage on its way back, and what of it the stage showed; empty on the way in. */
    private var from = Rect.Zero
    private var seen = Rect.Zero
    /** A swipe down holding the photo: the finger's travel, and the share of the way it has gone (r29). */
    private var following by mutableStateOf(false)
    private var held by mutableStateOf(Offset.Zero)
    private var drawn by mutableFloatStateOf(0f)
    /** Where the photo was let go, in the root, and the progress then: the flight goes on from there. */
    private var letGo = Rect.Zero
    private var letAt = 1f
    private var homing = true
    /** The photo's rect as last drawn on its way back, in the root, and the whole of it that rect clips. */
    private var carried = Rect.Zero
    private var carriedWhole = Rect.Zero
    /** The photo a second tap left in the air, `homed` from there to its tile, and how far in the grid was then. */
    private var late by mutableStateOf<Homing?>(null)
    private var homed by mutableFloatStateOf(1f)
    private var sunk = 0f
    private var lateJob: Job? = null
    /** Bumped by each lift: a copy of the screen read for an earlier one is dropped. */
    private var lifts = 0
    /** Each tile laid, in the grid's own unscaled box. */
    private val tiles = HashMap<Int, Rect>()
    private var gridBox: LayoutCoordinates? = null
    /** The editor's stage in the root: where the photo lies at fit, whatever the engine has told yet. */
    var stageAt = Rect.Zero
        private set
    private var gridAt = Rect.Zero
    private var job: Job? = null
    /** The photo tapped rests in the editor until it can be shown sharp; `grown` from its rest, 0, to its place, 1. */
    var waiting by mutableStateOf(false)
        private set
    private var grown by mutableFloatStateOf(1f)
    /** The resting picture gone on the spot, 0 to 1: with nothing sharp to grow into, or with the animations off. */
    private var gone by mutableFloatStateOf(0f)
    /** Where it rests, in the root, as last drawn: it grows from there wherever the engine then lays it. */
    private var rest = Rect.Zero
    /** Its tile's square as it was tapped, in the root: it leaves from there, whatever the grid under it does since. */
    private var tapped = Rect.Zero
    /** Each part of the editor's chrome as it comes in on a spring of its own; read only while `settling`. */
    private val parts = List(PhotoFlightStyle.parts) { mutableFloatStateOf(0f) }
    private var settling by mutableStateOf(false)
    private var chromeJob: Job? = null
    /** Bumped by each tap and release: a copy read for an earlier one is dropped. */
    var asked = 0
    private var last = 0f
    private var lastAt = 0L
    private var pace = 0f
    var scope: CoroutineScope? = null
    /** The editor's paging set down at once, before a photo is lifted. */
    var settle: () -> Unit = {}

    fun p(): Float = pinned ?: at
    val flying: Boolean get() = index != null
    /** A tile still growing into the editor: no swipe lifts it back meanwhile, but one at rest there goes back as any. */
    fun arriving(): Boolean = index != null && inward && pinned == null && !(waiting && at >= 1f)
    /** A photo let go toward its tile, not landed yet: another tile can be tapped meanwhile. */
    fun homebound(): Boolean = index != null && !inward && !following && homing && pinned == null
    /** The editor is the hand's, a photo still resting in it: the grid is no longer under the finger. */
    fun arrived(): Boolean = index != null && inward && pinned == null && at >= 1f

    /** The editor's chrome: in after the photo is mostly there, `part` after part from the bar down, out first and as one. */
    fun chrome(part: Int = 0): Float = when {
        reduced() -> 1f
        settling -> parts[part].floatValue
        index == null && pinned == null -> 1f
        else -> share(p(), PhotoFlightStyle.chromeFrom, 1f)
    }
    /** The grid's own progress: a photo tapped before the last one landed finds it as that one left it, not sprung back. */
    private fun g(): Float = max(p(), sunk * (1f - homed))
    /** The grid's ground over the editor. */
    fun backdrop(): Float = if (reduced()) 1f - g() else 1f - share(g(), PhotoFlightStyle.chromeFrom, 1f)
    fun tilesAlpha(): Float = if (reduced()) 1f - g() else 1f - share(g(), 0f, PhotoFlightStyle.gridGone)
    fun gridScale(): Float = if (reduced()) 1f else lerp(1f, PhotoFlightStyle.gridScale, g().coerceIn(0f, 1f))
    private fun hand(): Float = if (inward) max(gone, share(min(p(), grown), PhotoFlightStyle.handFrom, 1f)) else 0f

    /** The flying picture once a copy of the screen has come for lift `ticket`; the grid's tile shows it after. */
    fun sharpen(ticket: Int, i: Int, copy: ImageBitmap) {
        if (late?.ticket == ticket) return leave(i, copy)
        if (ticket != lifts || index != i || inward) return
        leave(i, copy)
        picture = copy
    }

    internal fun laidStage(c: LayoutCoordinates) {
        if (c.isAttached) stageAt = c.boundsInRoot()
    }

    fun pin(pin: GridPin) {
        pinned = pin.progress
        index = pin.index
        picture = pin.picture
        inward = pin.inward
        waiting = pin.waiting
        tapped = Rect.Zero
        grown = if (pin.waiting) 0f else 1f
    }

    /** The tile `i` tapped, its picture `shown`: it leaves for the editor at once, and is whole there when `sharp` has it. */
    fun open(i: Int, shown: ImageBitmap?, sharp: suspend () -> Sharp? = { null }) {
        if (index == i && !inward) {
            // Tapped again on its way home, it turns back from where it is.
            pace = 0f
            return release(false)
        }
        goesOn()
        asked++
        lifts++
        still()
        index = i
        picture = left(i) ?: shown
        inward = true
        from = Rect.Zero
        seen = Rect.Zero
        letGo = Rect.Zero
        following = false
        val s = scope ?: return land(1f)
        chromeJob?.cancel()
        settling = !reduced()
        for (p in parts) p.floatValue = 0f
        job?.cancel()
        at = 0f
        gone = 0f
        rest = Rect.Zero
        tapped = tile(i) ?: Rect.Zero
        waiting = picture?.let(::whole) != true
        grown = if (waiting) 0f else 1f
        job = s.launch {
            val way = launch { if (reduced()) crossfade(0f, 1f) { at = it } else carryIn { came(it) } }
            if (waiting) {
                val photo = sharp()
                if (photo?.picture != null) {
                    picture = photo.picture
                    from = photo.at
                }
                waiting = false
                if (photo?.picture == null || reduced()) crossfade(0f, 1f) { gone = it } else carryIn { grown = it }
            }
            way.join()
            land(1f)
        }
    }

    /** The photo in the air as another is tapped keeps on to its tile, beside the new one's flight. */
    private fun goesOn() {
        lateJob?.cancel()
        val i = index
        val pic = picture
        val s = scope
        sunk = if (i != null && !inward) at else 0f
        late = if (sunk > 0f && pic != null && !carried.isEmpty && !reduced()) Homing(i!!, pic, carriedWhole, carried, lifts) else null
        homed = 1f
        if (sunk == 0f || s == null) return
        homed = 0f
        lateJob = s.launch {
            if (reduced()) crossfade(0f, 1f) { homed = it } else catchOn(0f, 1f, 0f) { homed = it }
            homed = 1f
            late = null
        }
    }

    /** A photo comes to the editor by a way of its own: the chrome waits off the screen for it. */
    fun comingBack() {
        chromeJob?.cancel()
        for (p in parts) p.floatValue = 0f
        settling = true
    }

    /** That photo lies at its place: the chrome comes in around it. */
    fun cameBack() {
        if (settling && index == null) comeIn()
    }

    /** The chrome's parts coming in one after the other, once the photo is mostly there. */
    private fun comeIn() {
        val s = scope ?: return
        chromeJob = s.launch {
            parts.mapIndexed { k, part ->
                launch {
                    delay(k * PhotoFlightStyle.partMs)
                    catchOn(0f, 1f, 0f) { part.floatValue = it }
                }
            }.joinAll()
            settling = false
        }
    }

    /**
     * The open photo `i` leaves the stage at `rect` as `stand`, held for a swipe to carry, the stage's `shown` part of it
     * covered meanwhile; the lift's ticket.
     */
    fun lift(i: Int, stand: ImageBitmap?, rect: Rect, shown: Rect = rect): Int {
        job?.cancel()
        chromeJob?.cancel()
        lateJob?.cancel()
        late = null
        homed = 1f
        settling = false
        settled()
        // The grid shows the tile until a fresher copy comes: no older copy of the photo flashes in its place.
        leave(i, null)
        index = i
        picture = stand
        inward = false
        from = rect
        seen = shown
        letGo = Rect.Zero
        carried = Rect.Zero
        following = false
        held = Offset.Zero
        still()
        return ++lifts
    }

    /** With the animations off nothing flies: only a photo still being read stands at its rest. */
    private fun calm() = reduced() && (!inward || grown >= 1f)

    /** No pace or let-go carried from the last gesture into this one. */
    private fun still() {
        last = 0f
        lastAt = 0L
        pace = 0f
        letAt = 1f
        homing = true
    }

    /** The swipe at `progress`, the finger `moved` so far: the photo goes with it, smaller as it goes, and the grid comes. */
    fun follow(progress: Float, moved: Offset = Offset.Zero) {
        val now = System.nanoTime()
        val p = 1f - progress * PhotoFlightStyle.reach
        if (lastAt != 0L && now > lastAt) pace = (p - last) / ((now - lastAt) / 1e9f)
        last = p
        lastAt = now
        at = p
        drawn = progress
        held = moved
        following = true
    }

    /** Let go: on to the grid at the finger's pace from where the photo is, or back onto the stage. */
    fun release(toGrid: Boolean) {
        asked++
        lastAt = 0L
        letGo = carried
        letAt = at
        homing = toGrid
        following = false
        go(at, if (toGrid) 0f else 1f, pace)
    }

    private fun go(start: Float, to: Float, velocity: Float) {
        job?.cancel()
        at = start
        val s = scope ?: return land(to)
        job = s.launch {
            fly(start, to, velocity)
            land(to)
        }
    }

    /** No photo rests in the editor any more. */
    private fun settled() {
        waiting = false
        grown = 1f
        gone = 0f
    }

    private suspend fun fly(start: Float, to: Float, velocity: Float) {
        if (reduced()) crossfade(start, to) { at = it }
        else catchOn(start, to, velocity) { at = it }
    }

    /** The photo tapped is `share` of its way in: the chrome follows once it is mostly there. */
    private fun came(share: Float) {
        at = share
        if (settling && chromeJob?.isActive != true && share >= PhotoFlightStyle.chromeFrom) comeIn()
    }

    private fun land(to: Float) {
        settled()
        at = to
        index = null
        picture = null
        following = false
        held = Offset.Zero
        letGo = Rect.Zero
    }

    /** The roll left for another: a copy of the screen still to come is not this one's. */
    fun forget() {
        lifts++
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

    /** The square photo `i` leaves the grid from, where the finger found it, or goes home to, wherever its tile now lies. */
    internal fun square(i: Int): Rect? = tapped.takeIf { inward && !it.isEmpty } ?: tile(i)

    /**
     * Photo `i`'s tile in the root, the grid's places in `frames`: laid, else reckoned on the pitch of those laid and
     * brought within them, so a tile out of sight leaves from the edge of the grid nearest its place.
     */
    fun reckoned(i: Int, frames: List<Int>): Rect? {
        tile(i)?.let { return it }
        val place = frames.withIndex().associate { (k, j) -> j to k }
        val laid = tiles.entries.mapNotNull { (j, r) -> place[j]?.let { it to r } }.sortedBy { it.first }
        val (k0, r0) = laid.firstOrNull() ?: return null
        val k = place[i] ?: return null
        val cols = laid.count { abs(it.second.top - r0.top) < 1f }.coerceAtLeast(1)
        val across = laid.getOrNull(1)?.takeIf { abs(it.second.top - r0.top) < 1f }?.let { it.second.left - r0.left } ?: r0.width
        val down = laid.firstOrNull { it.first == k0 + cols }?.let { it.second.top - r0.top } ?: r0.height
        val r = r0.translate((k % cols - k0 % cols) * across, (k / cols - k0 / cols) * down)
        val top = laid.minOf { it.second.top }
        val bottom = laid.maxOf { it.second.bottom }
        val dy = when {
            r.top < top -> top - r.top
            r.bottom > bottom -> bottom - r.bottom
            else -> 0f
        }
        return r.translate(gridAt.left, gridAt.top + dy)
    }

    /** Where the photo rests, in the root, read as it is drawn; none while it is on its way there. */
    fun resting(): Rect? = p().let { rest }.takeUnless { it.isEmpty }

    /** Where photo `i` stands while it still comes in, in the root: a Back then takes it from there. */
    fun aloft(i: Int): Rect? = carried.takeIf { index == i && inward && pinned == null && !reduced() && !it.isEmpty }

    /** Whether tile `i` is the picture in the air, unseen meanwhile; with no picture to fly it stays. */
    fun hides(i: Int) = !reduced() && (index == i && picture != null || late?.index == i)

    /** The photo's place on the stage: where it left, the place the editor lays, else its aspect fitted in `stage`. */
    private fun place(m: RollModel, flight: Flight, aspect: Float, stage: Rect): Rect {
        if (!from.isEmpty) return from
        val aim = flight.target(flightKey(m.folder))?.takeIf { !it.isEmpty && abs(it.width / it.height - aspect) < 0.02f }
        return aim ?: fitted(stageAt.takeUnless { it.isEmpty } ?: flight.stage?.takeIf { !it.isEmpty } ?: stage, aspect)
    }

    /** The stage's own photo hidden till the flying one hands off to it: the ground where it will lie. */
    fun DrawScope.drawCover(m: RollModel, flight: Flight, origin: Offset) {
        val i = index ?: return
        if (calm()) return
        val pic = picture ?: m.tiles[i] ?: return
        // Leaving, the whole of what the stage shows is covered, wherever it lay; arriving, the place it will lie.
        val target = if (inward) place(m, flight, pic.width.toFloat() / pic.height, Rect(origin, size)) else seen.takeUnless { it.isEmpty } ?: return
        drawRect(DS.Colour.ground, target.topLeft - origin, target.size, alpha = 1f - hand())
    }

    /** `picture` as a sheet, the same one while it is the same picture. */
    private fun sheet(picture: ImageBitmap) = lastSheet?.takeIf { it.image === picture } ?: Picture(picture).also { lastSheet = it }
    private var lastSheet: Picture? = null

    /** The picture in the air: its square crop at the tile grown into the full photo at its place. */
    fun DrawScope.drawFlying(m: RollModel, flight: Flight, origin: Offset) {
        late?.let { drawLate(it, origin) }
        val i = index ?: return
        if (calm()) return
        val pic = picture ?: return
        val aspect = pic.width.toFloat() / pic.height
        val whole = place(m, flight, aspect, Rect(origin, size)).translate(-origin)
        val square = (square(i) ?: Rect(gridAt.center, whole.minDimension / 3f)).translate(-origin)
        val cropped = uncropped(square, aspect)
        val (photo, clip) = when {
            // Inward, the picture is in place by the hand-off, which is a dissolve on the spot: no ghost of two rects.
            inward -> {
                val goal = if (grown >= 1f) whole else {
                    // As large as the grid drew it, so no more blurred than there, in the middle of its place.
                    if (waiting || rest.isEmpty) rest = rested(cropped.size, whole).translate(origin)
                    lerpRect(rest.translate(-origin), whole, share(grown, 0f, PhotoFlightStyle.handFrom))
                }
                if (reduced()) goal to goal else share(p(), 0f, PhotoFlightStyle.handFrom).let { lerpRect(cropped, goal, it) to lerpRect(square, goal, it) }
            }
            // Held, it goes with the finger, smaller the further down.
            following -> {
                val s = lerp(1f, PhotoFlightStyle.held, drawn)
                val r = Rect(whole.center + held - Offset(whole.width * s / 2, whole.height * s / 2), Size(whole.width * s, whole.height * s))
                r to r
            }
            else -> {
                // Let go, from where it was: into its tile, or back onto the stage.
                val gone = letGo.takeUnless { it.isEmpty }?.translate(-origin) ?: whole
                if (homing) {
                    val t = if (letAt > 0f) (p() / letAt).coerceIn(0f, 1f) else 0f
                    lerpRect(cropped, gone, t) to lerpRect(square, gone, t)
                } else {
                    val t = if (letAt < 1f) ((1f - p()) / (1f - letAt)).coerceIn(0f, 1f) else 0f
                    lerpRect(whole, gone, t).let { it to it }
                }
            }
        }
        carried = clip.translate(origin)
        carriedWhole = photo.translate(origin)
        val alpha = (1f - hand()) * if (reduced()) p().coerceIn(0f, 1f) else 1f
        if (alpha <= 0f) return
        val air = if (inward && !reduced()) sin(PI.toFloat() * share(p(), 0f, PhotoFlightStyle.handFrom)) else 0f
        if (air > 0f) return lifted(sheet(pic), photo, clip, air, ((square.center.x + origin.x) / gridAt.width.coerceAtLeast(1f) * 2 - 1f).coerceIn(-1f, 1f), alpha)
        clipped(pic, photo, clip, alpha)
    }

    /** The photo left in the air by a second tap, on to its tile and gone with the grid. */
    private fun DrawScope.drawLate(h: Homing, origin: Offset) {
        val square = tile(h.index) ?: return
        val home = uncropped(square, h.picture.width.toFloat() / h.picture.height)
        clipped(h.picture, lerpRect(h.photo, home, homed).translate(-origin), lerpRect(h.clip, square, homed).translate(-origin), tilesAlpha())
    }
}

/** The photo laid so its centred square is the tile `square`: the crop opens out to the whole frame as it travels. */
private fun uncropped(square: Rect, aspect: Float): Rect {
    val side = square.width
    val full = if (aspect >= 1f) Size(side * aspect, side) else Size(side, side / aspect)
    return Rect(square.center - Offset(full.width / 2, full.height / 2), full)
}

/** `picture` laid at `photo`, what `clip` shows of it. */
private fun DrawScope.clipped(picture: ImageBitmap, photo: Rect, clip: Rect, alpha: Float) = clipRect(clip.left, clip.top, clip.right, clip.bottom) {
    drawImage(
        picture, dstOffset = IntOffset(photo.left.roundToInt(), photo.top.roundToInt()),
        dstSize = IntSize(max(1, photo.width.roundToInt()), max(1, photo.height.roundToInt())), alpha = alpha,
    )
}

/** `clip` of a photo laid at `photo`, come up off the screen by `air`, 0 to 1, and turned toward its `side`, -1 to 1. */
internal fun DrawScope.lifted(sheet: Picture, photo: Rect, clip: Rect, air: Float, side: Float, alpha: Float) {
    val s = PhotoFlightStyle
    val unit = size.width / PocketStyle.wide
    val by = (1f + s.nears * air) / unit
    val at = clip.center
    val pixel = Size(photo.width / sheet.image.width, photo.height / sheet.image.height)
    withTransform({
        transform(Plane(at, unit).yaw(side * s.turns * air).pitch(s.tips * air).seen())
        scale(by, by, Offset.Zero)
        translate(photo.left - at.x, photo.top - at.y)
        scale(pixel.width, pixel.height, Offset.Zero)
    }) {
        val from = Offset((clip.left - photo.left) / pixel.width, (clip.top - photo.top) / pixel.height)
        drawRect(sheet.brush, from, Size(clip.width / pixel.width, clip.height / pixel.height), alpha)
    }
}

/** A photo drawn `size` large on the grid, at rest in the middle of its `place`, never past it. */
internal fun rested(size: Size, place: Rect): Rect {
    val k = minOf(1f, place.width / size.width, place.height / size.height)
    return Rect(place.center - Offset(size.width * k / 2, size.height * k / 2), size * k)
}

/** Whether `picture` holds a photo sharp at its place: a grid tile, a quarter of that, blurs there. */
private fun whole(picture: ImageBitmap) = max(picture.width, picture.height) >= SHARP_SIDE

internal fun lerpRect(a: Rect, b: Rect, t: Float) =
    Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

/** The roll scene's grid flight, for the roll's grid and the single photos' alike, a shot's pinned one when given. */
@Composable
internal fun rememberGridFlight(m: RollModel): GridFlight {
    val motion = rememberUpdatedState(LocalMotion.current)
    val gf = remember(m) { GridFlight({ motion.value.reduced }, m::leftAs, m::leave) }
    gf.scope = rememberCoroutineScope()
    LocalGridPin.current?.let { pin -> remember(pin) { gf.pin(pin) } }
    remember(m.folder) { gf.forget() }
    return gf
}

/** Tile `i` of the grid: its square told to the flight, unseen while it is the picture in the air. */
@Composable
internal fun Modifier.gridTile(i: Int): Modifier {
    val gf = LocalGridFlight.current ?: return this
    DisposableEffect(gf, i) { onDispose { gf.gone(i) } }
    return onGloballyPositioned { gf.laidTile(i, it) }.graphicsLayer { alpha = if (gf.hides(i) && gf.p() < 1f) 0f else 1f }
}

/** Tile `i`'s photo fit to fly: a picture of it large enough, else what the stage draws of it; none if it will not open. */
internal suspend fun RollModel.sharp(i: Int, flight: Flight): Sharp? {
    fun held() = (leftAs(i) ?: standIn(i))?.takeIf(::whole)
    fun drawn() = onStage() == i && askedPhoto == null && waiting == null && photo?.index?.toInt() == i && pictured()
    fun refused() = unmeasured == i || step != Step.EDITOR || onStage().let { it != null && it != i }
    snapshotFlow { held() != null || drawn() || refused() }.first { it }
    held()?.let { return Sharp(it) }
    if (!drawn()) return null
    val at = displayed?.takeIf { it.fitted }?.photo?.rect()?.takeUnless { it.isEmpty } ?: return null
    val copy = withTimeoutOrNull(PhotoFlightStyle.copyMs) {
        suspendCancellableCoroutine { c -> flight.pictureOf(this@sharp, Leaving(flightKey(folder), at, i, null, at)) { if (c.isActive) c.resume(it) } }
    }
    return copy?.let { Sharp(it, at) }
}

/** The least long side of a picture shown whole: a grid tile's is a quarter of it, and blurs. */
private const val SHARP_SIDE = 800

/** Under the photo at rest in the editor while it is read: the small mark once the wait is worth saying, then what is done. */
@Composable
private fun RestMark(m: RollModel, gf: GridFlight, origin: () -> Offset) {
    // A shot draws one frame: the mark there at once.
    val on by produceState(LocalInspectionMode.current && gf.waiting, gf.waiting) {
        if (value) return@produceState
        if (gf.waiting) {
            delay(DS.Motion.waitMs)
            value = true
        }
    }
    // Never ahead of its photo, still on its way.
    val there by remember(gf) { derivedStateOf { gf.p() >= 1f } }
    val shown = fade(on && there)
    if (!(on && there) && shown.value == 0f) return
    val doing = said(m)
    val step = saidLate(on && there, doing)
    // Placed as it is drawn, after the photo it stands under: where that rests is known only then.
    StepWords(
        step,
        Modifier.drawWithContent {
            val r = gf.resting()?.translate(-origin()) ?: return@drawWithContent
            translate(r.center.x - size.width / 2, r.bottom + PhotoFlightStyle.markGap.toPx()) { this@drawWithContent.drawContent() }
        }.graphicsLayer {
            alpha = shown.value
            // Not cut to its box as it fades: the mark opens past it.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        move = moveOf(saidLast(doing)),
    )
}

/** A part of the chrome coming in after the one it lies in, `part` places from the bar: it follows from further off. */
@Composable
internal fun Modifier.gridFollows(part: Int): Modifier {
    val gf = LocalGridFlight.current ?: return this
    return graphicsLayer {
        val (first, mine) = gf.chrome(1) to gf.chrome(part)
        if (first == mine) return@graphicsLayer
        translationY = (first - mine) * PhotoFlightStyle.partTravel.toPx()
        alpha = (mine / first.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
    }
}

/**
 * The editor's chrome as the grid flight lets it: leaving first, off the screen `away` (a unit step: up for the bar, down
 * for the tools), and coming back from there once the photo is mostly in, `part` places after the bar.
 */
internal fun Modifier.gridChrome(gf: GridFlight?, away: Offset, part: Int = 0): Modifier = if (gf == null) this else graphicsLayer {
    val c = gf.chrome(part)
    alpha = c
    val off = 1f - c
    val clear = PhotoFlightStyle.clear.toPx()
    translationX = off * away.x * (size.width + clear)
    translationY = off * away.y * (size.height + clear)
}

/**
 * A grid over the editor, one progress between them: the ground and the stage's place covered, the tiles fading and
 * sinking, the picture in the air over them. `shown` is the grid's own fade; `mine` whether the photo flies from this
 * grid, the roll's or Home's.
 */
@Composable
internal fun GridLayers(m: RollModel, gf: GridFlight, shown: () -> Float, touches: Modifier, mine: Boolean = true, grid: @Composable () -> Unit) {
    val flight = LocalFlight.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    // One tree whether the photo flies from here or not: a tile keeps its place as the first photo is taken off it.
    val flying = { mine && gf.flying }
    val arrived by remember(mine, gf) { derivedStateOf { mine && gf.arrived() } }
    if (mine) Box(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind { with(gf) { drawCover(m, flight, origin) } },
    )
    if (!arrived) Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (flying()) 1f else shown() }.then(touches)) {
        Box(Modifier.fillMaxSize().drawBehind { drawRect(DS.Colour.ground, alpha = if (flying()) gf.backdrop() else 1f) })
        Box(Modifier.fillMaxSize().onGloballyPositioned { gf.laidGrid(it) }) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    if (!flying()) return@graphicsLayer
                    alpha = gf.tilesAlpha()
                    scaleX = gf.gridScale()
                    scaleY = gf.gridScale()
                }.onGloballyPositioned { gf.laidTiles(it) },
            ) { grid() }
        }
    }
    if (flying()) {
        Box(Modifier.fillMaxSize().drawBehind { with(gf) { drawFlying(m, flight, origin) } })
        RestMark(m, gf) { origin }
    }
}

/** Back from the editor to the grid the photo came from: copied as it shows, it shrinks back into its tile. */
internal fun GridFlight.back(m: RollModel, flight: Flight) {
    val going = lifting(m, flight) {
        m.leaveEditor()
        release(true)
    }
    if (!going) m.leaveEditor()
}

/**
 * A back swipe's first progress: the photo the stage stands on lifted at once on its tile, held for the swipe to carry,
 * a copy of the screen sharpening it when it comes; false when no photo is open. The engine's own rects, never a guess.
 */
internal fun GridFlight.lifting(m: RollModel, flight: Flight, then: () -> Unit = {}): Boolean {
    if (m.step != Step.EDITOR) return false
    settle()
    val i = m.onStage() ?: return false
    val aloft = aloft(i)
    val stand = m.tiles[i]
    // Landed and drawn: the stage shows this photo where the engine says. Else its tile stands where its render will lie.
    val settled = m.photo?.index?.toInt() == i && m.askedPhoto == null && m.unmeasured == null && m.waiting == null
    val d = m.displayed?.takeIf { settled }
    val stage = stageAt.takeUnless { it.isEmpty }
    val placed = m.laid?.takeIf { it.photo == i }?.at?.photo?.rect()?.takeUnless { it.isEmpty }
    val fit = settled && atFit(m.zoom?.fitted, m.magnified())
    val aspect = stand?.let { it.width.toFloat() / it.height }
    val from = aloft ?: d?.photo?.rect()?.takeUnless { it.isEmpty || !fit } ?: placed?.takeUnless { settled }
        ?: aspect?.let { a -> stage?.let { fitted(it, a) } } ?: Rect.Zero
    // The ground covers the whole stage and what of the photo lies beyond it, so no band of it is left behind.
    val shown = d?.let { it.photo.rect().intersect(it.stage.rect()) }?.takeUnless { it.isEmpty }
    val cover = listOfNotNull(stage, shown, placed, from.takeUnless { it.isEmpty })
        .reduceOrNull { u, r -> Rect(minOf(u.left, r.left), minOf(u.top, r.top), maxOf(u.right, r.right), maxOf(u.bottom, r.bottom)) } ?: Rect.Zero
    val ticket = lift(i, stand, from, cover)
    // The tile drawn again as the photo now stands, an edit made zoomed included.
    m.tile(i, true)
    then()
    if (aloft != null || !fit || from.isEmpty || m.roll?.prepared?.getOrNull(i) != true) return true
    val asks = m.photoAsks
    flight.pictureOf(m, Leaving(flightKey(m.folder), from, i, null, cover)) { copy ->
        // A copy read once another photo was asked is not this one's.
        if (copy != null && m.photoAsks == asks && m.onStage() == i) sharpen(ticket, i, copy)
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
                m.leaveEditor()
                gf.release(true)
            }
        } catch (e: CancellationException) {
            gf.release(false)
            throw e
        }
    }
}
