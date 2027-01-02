package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.ds.CropStyle
import fr.courtillon.onimobile.ds.Grip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.CropFormat
import uniffi.oni_mobile_ffi.Cropping as Opened
import uniffi.oni_mobile_ffi.Framed
import kotlin.math.roundToInt

/** The engine and the photo as the crop's tool asks them; `lay` is one undo step and all that follows a new frame. */
internal interface CropWork {
    fun open(): Int?
    suspend fun opened(): Opened?
    suspend fun picture(index: Int, side: Int): ImageBitmap?
    fun lay(to: Framed): Job
}

/** How the tool was left: on the frame it laid, once `laying` is done, or on the photo as it was. */
class Left(val laying: Job?)

/**
 * The open photo's crop while its tool is `up`: the photo whole under a frame that stands upright, both moved here with no
 * word to the engine, which lays the frame, the angle, the turns and the mirror in one step as the tool is done with.
 */
@Stable
class Cropping internal constructor(private val scope: CoroutineScope, private val work: CropWork) {
    var up by mutableStateOf(false)
        private set
    /** What the engine opened the tool on; none until it answers. */
    var opened by mutableStateOf<Opened?>(null)
        private set
    /** The photo whole as it stood when the tool came, `side` on its long side; a sharper one takes its place. */
    var picture by mutableStateOf<ImageBitmap?>(null)
        private set
    /** Whether the hand has turned the photo over, left to right, before its `quarters`. */
    var mirrored by mutableStateOf(false)
        private set
    var quarters by mutableStateOf(0)
        private set
    var angle by mutableStateOf(0.0)
        private set
    var cut by mutableStateOf(Cut(0.0, 0.0, 0.0, 0.0))
        private set
    /** The format the frame is held to, none for a free one, and whether it stands upright. */
    var format by mutableStateOf<CropFormat?>(null)
        private set
    var upright by mutableStateOf(false)
        private set
    var left by mutableStateOf<Left?>(null)
        private set

    /** A finger turns the angle: the frame draws its fine grid to judge a line by. */
    var straightening by mutableStateOf(false)
    /**
     * Told before a frame moves by other than a finger, with whether it turns over, then the quarters clockwise it turns by,
     * so it is glided to.
     */
    var glided: (over: Boolean, turns: Int) -> Unit = { _, _ -> }

    private var on: Int? = null
    private var asked = 0
    private var side = 0
    /** The frame an angle turns from and the one a format cuts, so neither shrinks on what it already shrank. */
    private var turnedFrom: Cut? = null
    private var shapedFrom: Cut? = null

    /** The photo as the hand has turned it. */
    val leaning: Leaning get() {
        val o = opened ?: return Leaning(1.0, 1.0, 0.0)
        return if (quarters % 2 == 0) Leaning(o.width, o.height, angle) else Leaning(o.height, o.width, angle)
    }

    /** Width over height of the format chosen, none for a free frame. */
    val ratio: Double? get() = format?.let { (it.long.toDouble() / it.short.toDouble()).let { r -> if (upright) 1 / r else r } }

    /** Whether the photo is cut, turned, mirrored or straightened at all. */
    val changed: Boolean get() = opened != null && (mirrored || quarters != 0 || angle != 0.0 || !CropGeometry.same(cut, leaning.whole))

    /** The tool taken up on the open photo; up there already, as after a turn of the phone, it stays as the hand has it. */
    fun start() {
        val here = work.open()
        if (up && here == on) return
        on = here
        up = true
        opened = null
        picture = null
        left = null
        side = 0
        forget()
        val round = ++asked
        scope.launch {
            val o = work.opened()
            if (round != asked) return@launch
            if (o == null || here == null) return@launch cancel()
            opened = o
            stood(o)
            seen(CropStyle.first)
            // Nothing to crop under the finger: the tool goes rather than frame a photo unseen.
            if (picture == null && round == asked) cancel()
        }
    }

    /** The frame as the engine opened the tool on it. */
    private fun stood(o: Opened) {
        mirrored = false
        quarters = 0
        angle = o.framed.angle.toDouble()
        format = o.formats.firstOrNull { it.key == o.framed.format }
        upright = o.framed.upright
        cut = CropGeometry.cut(o.framed.frame, leaning)
        forget()
    }

    /** The tool up on `o`, its photo `picture`, with no engine to ask: what a test draws. */
    internal fun stand(o: Opened, picture: ImageBitmap) {
        on = work.open()
        up = true
        opened = o
        this.picture = picture
        side = CropStyle.sharp
        stood(o)
    }

    /** The photo wanted `side` pixels on its long side at least, as it stands magnified. */
    fun sharper(side: Int) {
        if (side <= this.side || this.side != CropStyle.first) return
        this.side = CropStyle.sharp
        scope.launch { seen(CropStyle.sharp) }
    }

    private suspend fun seen(side: Int) {
        val here = on ?: return
        val round = asked
        this.side = side
        val drawn = work.picture(here, side) ?: return
        if (round == asked) picture = drawn
    }

    /** The tool done with: the frame laid, one step, where the hand moved it. */
    fun done() {
        if (!up) return
        val o = opened
        val to = o?.let { Framed(mirrored, quarters, angle.toFloat(), CropGeometry.window(cut, leaning), format?.key, upright) }
        up = false
        straightening = false
        left = Left(if (to == null || still(o, to)) null else work.lay(to))
    }

    /** The tool put down, the photo as it was. */
    fun cancel() {
        if (!up) return
        opened?.let {
            glided(mirrored, home())
            stood(it)
        }
        up = false
        straightening = false
        left = Left(null)
    }

    /** What the tool showed let go, once the photo stands in its place. */
    fun gone() {
        if (up) return
        asked++
        opened = null
        picture = null
        left = null
    }

    /** The shortest way back to how the photo stood as the tool came, in quarters clockwise, a mirror undone first. */
    private fun home(): Int = (if (mirrored) -quarters else quarters).mod(4).let { if (it == 3) 1 else -it }

    private fun still(o: Opened, to: Framed): Boolean =
        !to.mirrored && to.quarters == 0 && to.angle == o.framed.angle && to.format == o.framed.format && to.upright == o.framed.upright &&
            CropGeometry.same(cut, CropGeometry.cut(o.framed.frame, leaning))

    private fun forget() {
        turnedFrom = null
        shapedFrom = null
    }

    /** The frame `from` drawn by a handle, the finger having gone `dx`, `dy` in the photo's pixels; whether an edge held it. */
    fun draw(from: Cut, grip: Grip, dx: Double, dy: Double): Boolean {
        val to = CropGeometry.drawn(from, grip, dx, dy, ratio, leaning)
        forget()
        cut = to
        return (grip.across != 0 && to.w < from.w + grip.across * dx - HELD) || (grip.down != 0 && to.h < from.h + grip.down * dy - HELD)
    }

    /** The photo slid under its frame by `dx`, `dy`; whether an edge held it. */
    fun slide(dx: Double, dy: Double): Boolean {
        val to = CropGeometry.slid(cut, dx, dy, leaning)
        val held = kotlin.math.abs(to.x - cut.x - dx) > HELD || kotlin.math.abs(to.y - cut.y - dy) > HELD
        forget()
        cut = to
        return held
    }

    fun pinch(zoom: Double, at: Pair<Double, Double>, pan: Pair<Double, Double>) {
        cut = CropGeometry.pinched(cut, zoom, at, pan, leaning)
        forget()
    }

    /** The photo leant to `degrees`, a tenth at a time, its frame shrunk to stay in it and grown back as it straightens. */
    fun lean(degrees: Double) {
        val o = opened ?: return
        val from = turnedFrom ?: (if (CropGeometry.same(cut, CropGeometry.within(leaning.whole, leaning))) leaning.whole else cut).also { turnedFrom = it }
        shapedFrom = null
        angle = ((degrees * 10).roundToInt() / 10.0).coerceIn(-o.widest.toDouble(), o.widest.toDouble())
        cut = CropGeometry.within(from, leaning)
    }

    /** The photo and its frame turned a quarter clockwise. */
    fun quarter() {
        if (opened == null) return
        glided(false, 1)
        quarters = (quarters + 1) % 4
        cut = CropGeometry.turned(cut)
        upright = !upright
        forget()
    }

    /** The photo turned over, left to right, its frame and its angle with it. */
    fun mirror() {
        if (opened == null) return
        glided(true, 0)
        mirrored = !mirrored
        quarters = (-quarters).mod(4)
        angle = 0.0 - angle
        cut = cut.mirrored()
        forget()
    }

    /** `to` taken, none for a free frame: cut standing as the frame does, or the other way up where it is the one held already. */
    fun choose(to: CropFormat?) {
        if (opened == null) return
        glided(false, 0)
        if (to != null && to == format) upright = !upright
        else {
            if (to != null && format == null) upright = cut.h > cut.w
            format = to
        }
        val r = ratio ?: return
        val from = shapedFrom ?: cut.also { shapedFrom = it }
        turnedFrom = null
        cut = CropGeometry.shaped(from, r, leaning)
    }

    /** The photo straight again. */
    fun straight() {
        glided(false, 0)
        lean(0.0)
    }

    /** The photo whole again, straight and as it stood when the tool came. */
    fun reset() {
        if (opened == null) return
        glided(mirrored, home())
        mirrored = false
        quarters = 0
        angle = 0.0
        format = null
        cut = leaning.whole
        forget()
    }

    private companion object {
        /** A frame short of the finger by more than this many of the photo's pixels is held. */
        const val HELD = 0.5
    }
}
