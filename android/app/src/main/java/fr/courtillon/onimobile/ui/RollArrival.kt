package fr.courtillon.onimobile.ui

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.mutableStateListOf
import fr.courtillon.onimobile.ds.filmPull
import fr.courtillon.onimobile.ds.FilmGauge
import fr.courtillon.onimobile.ds.DarkroomStyle
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.ArrivalStyle
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The roll opening from Home, held at the app's root over every screen. */
internal val LocalArrival = staticCompositionLocalOf<Arrival?> { null }

/** The pile tapped as Home drew it, laid again over the screens as it leaves Home. */
internal class PileFace(val prints: List<PilePrint>, val seed: Int, val stock: String?, val film: Film?, val developed: Boolean, val name: String)

private enum class Act { IDLE, GATHER, DEAL }

/** Photo `i`, at place `k` of the grid, dealt as `picture` onto `to`: leaving `leaves` ms into the deal, leant, bowing one way. */
private class Dealt(val i: Int, val k: Int, val picture: ImageBitmap, val to: Rect, val leaves: Float, val lean: Float, val bow: Float)

/**
 * A roll opened from Home (owner, r31): its pile glides to the screen's middle over the ground, its name under it. While
 * the roll opens its film is drawn across the screen through a light, a frame for each tile there, a negative before it and
 * its photo after (owner, 2026-12-22). Then every print is dealt from the pile onto its own tile, in a
 * shuffled order, each bowing, leaning and shedding its border on the way, the grid showing as they land.
 */
@Stable
internal class Arrival {
    var path by mutableStateOf<String?>(null)
        private set
    private var act by mutableStateOf(Act.IDLE)
    var face: PileFace? = null
        private set
    /** The pile's box in the root as Home laid it, and its top print in that box as the pile lays it. */
    private var from = Rect.Zero
    internal var top = Rect.Zero
    internal var topLean = 0f
    internal val veil = motionShare(0f)
    internal val move = motionShare(0f)
    /** The deal's share of its whole run. */
    internal val deal = motionShare(0f)
    /** The band drawn in, in photos. */
    internal val pulled = motionShare(0f)
    /** The photos on the film, in the order they came: a frame drawn out never changes its picture. */
    internal val film = mutableStateListOf<ImageBitmap>()
    private val filmed = HashSet<Int>()
    var ticket by mutableIntStateOf(0)
        private set
    private var dropped = false
    private var dealt: List<Dealt> = emptyList()
    /** One path for every print's corner, drawn again each frame. */
    private val edge = Path()
    private var lands = HashMap<Int, Float>()
    /** The grid's tiles laid, by place, and its column count. */
    private val laid = HashMap<Int, LayoutCoordinates>()
    var columns = 1

    val active: Boolean get() = act != Act.IDLE
    val dealing: Boolean get() = act == Act.DEAL
    fun holds(p: String) = act != Act.IDLE && path == p

    /** Roll `p`'s pile tapped, `face` as drawn in `box` (root): it leaves Home for the screen's middle. */
    fun begin(p: String, face: PileFace, box: Rect) {
        if (act != Act.IDLE || box.isEmpty) return
        path = p
        this.face = face
        from = box
        dropped = false
        film.clear()
        filmed.clear()
        act = Act.GATHER
        ticket++
    }

    /** Back while it waits: the overlay goes, whatever is under it stays. */
    fun drop() {
        dropped = true
    }

    internal fun laidTile(k: Int, c: LayoutCoordinates) {
        laid[k] = c
    }

    internal fun goneTile(k: Int, c: LayoutCoordinates) {
        if (laid[k] === c) laid.remove(k)
    }

    /** Whether the tile at place `k` shows: hidden while the pile waits, and while dealt until its print lands. */
    fun shows(k: Int): Boolean = when (act) {
        Act.IDLE -> true
        Act.GATHER -> false
        Act.DEAL -> deal.value * total() >= (lands[k] ?: 0f)
    }

    private fun total() = (ArrivalStyle.spreadMs + ArrivalStyle.flyMs).toFloat()

    /** The pile's box in the root, `k` of the way from Home's place to the middle of a window `w` by `h`. */
    internal fun box(k: Float, w: Float, h: Float): Rect {
        val to = Offset((w - from.width) / 2, h * ArrivalStyle.centreY - from.height / 2)
        return Rect(Offset(lerp(from.left, to.x, k), lerp(from.top, to.y, k)), from.size)
    }

    /** Place `k`'s tile in the root: laid, or reckoned from those laid on the grid's pitch, out of sight included. */
    private fun laidRects(): Map<Int, Rect> =
        laid.filterValues { it.isAttached }.mapValues { (_, c) -> c.findRootCoordinates().localBoundingBoxOf(c, clipBounds = false) }

    private fun tileRect(k: Int, seen: Map<Int, Rect>): Rect? {
        seen[k]?.let { return it }
        val (k0, r0) = seen.entries.minByOrNull { it.key } ?: return null
        val cols = columns.coerceAtLeast(1)
        val across = seen.entries.firstNotNullOfOrNull { (a, r) -> seen[a + 1]?.takeIf { (a + 1) % cols != 0 }?.let { it.left - r.left } } ?: r0.width
        val down = seen.entries.firstNotNullOfOrNull { (a, r) -> seen[a + cols]?.let { it.top - r.top } } ?: r0.height
        return r0.translate((k % cols - k0 % cols) * across, (k / cols - k0 / cols) * down)
    }

    /** The whole of it: the pile led to the middle, the roll awaited, then the deal; `felt` as the deal starts. */
    suspend fun run(m: RollModel, w: Float, h: Float, reduced: Boolean, felt: () -> Unit) = coroutineScope {
        val p = path ?: return@coroutineScope
        launch { veil.easeTo(1f, ArrivalStyle.veilInMs, reduced) }
        val led = launch { move.settleOn(1f, reduced) }
        val began = SystemClock.uptimeMillis()
        var gridSince: Long? = null
        var filmSince: Long? = null
        var ready = false
        while (!ready) {
            withFrameNanos {}
            val now = SystemClock.uptimeMillis()
            val elsewhere = m.step != Step.HOME && m.step != Step.EDITOR
            val refused = m.step == Step.HOME && m.opening?.path != p && !m.busy && now - began > ArrivalStyle.veilInMs * 2
            if (dropped || elsewhere || refused) return@coroutineScope leave(reduced)
            val frames = m.roll?.photos?.indices?.filter { it != m.flat }.orEmpty()
            val there = m.step == Step.EDITOR && m.grid && m.folder == p && m.waiting == null && laid.isNotEmpty() && frames.isNotEmpty()
            // The band's wait begins once the pile has settled.
            if (filmSince == null && !led.isActive && now - began > ArrivalStyle.filmAfterMs) filmSince = now
            if (!there) continue
            val since = gridSince ?: now.also { gridSince = it }
            for (i in frames) if (i !in filmed) m.tiles[i]?.let {
                filmed.add(i)
                film.add(it)
            }
            // Each photo there draws the band on by its own width, through the light.
            if (filmSince != null && pulled.targetValue < film.size) {
                val to = film.size.toFloat()
                launch { pulled.settleOn(to, reduced) }
            }
            val done = frames.count { m.tiles[it] != null || it in m.failed }
            val seen = filmSince?.let { now - it >= ArrivalStyle.filmHeldMs } ?: true
            ready = (done == frames.size || now - since > ArrivalStyle.loadMostMs) && !led.isActive && seen
        }
        val frames = m.roll?.photos?.indices?.filter { it != m.flat }.orEmpty()
        dealt = dealOf(m, p, frames).sortedByDescending { it.leaves }
        lands = HashMap(dealt.associate { it.k to it.leaves + ArrivalStyle.flyMs })
        deal.snapTo(0f)
        act = Act.DEAL
        felt()
        if (reduced) deal.snapTo(1f)
        deal.easeTo(1f, total().roundToInt(), reduced, Curve.LINEAR)
        end()
    }

    /** The prints of `frames` that have a picture and a place, in a shuffled order led by the pile's top photo. */
    private fun dealOf(m: RollModel, p: String, frames: List<Int>): List<Dealt> {
        val random = Random(p.hashCode())
        val first = m.pileTop()?.takeIf { it in frames }
        val order = frames.shuffled(random).let { if (first == null) it else listOf(first) + (it - first) }
        val turn = ArrivalStyle.spreadMs / max(1, order.size - 1).toFloat()
        // The tiles laid read once, not once a print.
        val seen = laidRects()
        val place = frames.withIndex().associate { (k, i) -> i to k }
        return order.mapIndexedNotNull { rank, i ->
            val picture = m.leftEditor[i] ?: m.tiles[i] ?: return@mapIndexedNotNull null
            val k = place[i] ?: return@mapIndexedNotNull null
            val to = tileRect(k, seen) ?: return@mapIndexedNotNull null
            val wobble = if (rank == 0) 0f else (random.nextFloat() * 2f - 1f) * ArrivalStyle.jitter * turn
            val leaves = (rank * turn + wobble).coerceIn(0f, ArrivalStyle.spreadMs.toFloat())
            val lean = if (i == first) topLean else (random.nextFloat() * 2f - 1f) * ArrivalStyle.lean
            Dealt(i, k, picture, to, leaves, lean, if (random.nextBoolean()) 1f else -1f)
        }
    }

    private suspend fun leave(reduced: Boolean) {
        veil.easeTo(0f, DS.Motion.fadeOutMs.toInt(), reduced)
        end()
    }

    private suspend fun end() {
        act = Act.IDLE
        path = null
        face = null
        dealt = emptyList()
        lands = HashMap()
        veil.snapTo(0f)
        move.snapTo(0f)
        deal.snapTo(0f)
        pulled.snapTo(0f)
        film.clear()
        filmed.clear()
    }

    /** The prints at the deal's time, those still in the deck under those in the air, the first gone on top. */
    internal fun DrawScope.drawDeal(origin: Offset, pileTop: Rect) {
        val t = deal.value * total()
        val deck = (t / (ArrivalStyle.pileOut * total())).coerceIn(0f, 1f)
        // Dealt latest first: those still in the deck come before those in the air, in one pass, nothing sorted per frame.
        for (d in dealt) {
            if (t < d.leaves) print(d, 0f, pileTop, origin, deck)
            else {
                val q = ((t - d.leaves) / ArrivalStyle.flyMs).coerceIn(0f, 1f)
                if (q < 1f) print(d, Curve.STANDARD.easing.transform(q), pileTop, origin, 1f)
            }
        }
    }

    /** Print `d` `e` of its way from the pile's top print to its tile: the whole photo opening to its square, bowed and leant. */
    private fun DrawScope.print(d: Dealt, e: Float, pileTop: Rect, origin: Offset, alpha: Float) {
        val aspect = d.picture.width.toFloat() / d.picture.height.coerceAtLeast(1)
        val start = fit(pileTop, aspect)
        val tile = d.to.translate(-origin)
        val side = tile.width
        val full = if (aspect >= 1f) Size(side * aspect, side) else Size(side, side / aspect)
        val cropped = Rect(tile.center - Offset(full.width / 2, full.height / 2), full)
        val arc = sin(PI.toFloat() * e)
        val way = tile.center - start.center
        val bow = Offset(-way.y, way.x) * (ArrivalStyle.arc * arc * d.bow)
        val photo = lerpRect(start, cropped, e).translate(bow)
        val clip = lerpRect(start, tile, e).translate(bow)
        val grow = 1f + ArrivalStyle.rise * arc
        val border = PileStyle.printBorder.toPx() * (1f - e)
        val corner = PileStyle.printRadius.toPx() * (1f - e)
        withTransform({
            rotate(d.lean * (1f - e), clip.center)
            scale(grow, grow, clip.center)
        }) {
            edge.rewind()
            edge.addRoundRect(androidx.compose.ui.geometry.RoundRect(clip, CornerRadius(corner)))
            clipPath(edge) {
                drawRect(PileStyle.printEdge, clip.topLeft, clip.size, alpha = alpha * (1f - e))
                clipRect(clip.left + border, clip.top + border, clip.right - border, clip.bottom - border) {
                    drawImage(
                        d.picture, dstOffset = IntOffset(photo.left.roundToInt(), photo.top.roundToInt()),
                        dstSize = IntSize(max(1, photo.width.roundToInt()), max(1, photo.height.roundToInt())), alpha = alpha,
                    )
                }
            }
        }
    }
}

/** A photo of `aspect` as large as fits in `box`, centred on it. */
private fun fit(box: Rect, aspect: Float): Rect {
    val size = if (aspect >= box.width / box.height) Size(box.width, box.width / aspect) else Size(box.height * aspect, box.height)
    return Rect(box.center - Offset(size.width / 2, size.height / 2), size)
}

private fun lerpRect(a: Rect, b: Rect, t: Float) =
    Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

/** A grid tile at place `k` of a grid `columns` wide: told to the arrival, unseen until its print is dealt onto it. */
@Composable
internal fun Modifier.arrivalTile(k: Int, columns: Int): Modifier {
    val a = LocalArrival.current ?: return this
    a.columns = columns
    val held = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(a, k) { onDispose { held[0]?.let { a.goneTile(k, it) } } }
    return onGloballyPositioned {
        held[0] = it
        a.laidTile(k, it)
    }.graphicsLayer { alpha = if (a.shows(k)) 1f else 0f }
}

/**
 * The arrival over every screen: the ground, the pile on its way to the middle with its name, its film, then the deal.
 * Every touch under it is its own while it lasts.
 */
@Composable
internal fun ArrivalLayer(m: RollModel) {
    val a = LocalArrival.current ?: return
    val reduced = reducedMotion()
    val haptics = LocalHaptics.current
    var window by remember { mutableStateOf(Size.Zero) }
    LaunchedEffect(a.ticket) {
        if (a.ticket == 0) return@LaunchedEffect
        snapshotWindow { window }.let { (w, h) -> a.run(m, w, h, reduced) { haptics.tick() } }
    }
    BackHandler(a.active && !a.dealing) { a.drop() }
    val face = a.face
    var origin by remember { mutableStateOf(Offset.Zero) }
    val words = fade(a.active && !a.dealing && a.move.value >= 1f)
    val count = m.roll?.photos?.size ?: 0
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned {
                origin = it.positionInRoot()
                window = Size(it.size.width.toFloat(), it.size.height.toFloat())
            }
            .then(if (a.active) Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } } else Modifier)
            .drawBehind {
                if (!a.active) return@drawBehind
                val ground = if (a.dealing) 1f - (a.deal.value / ArrivalStyle.groundOut).coerceIn(0f, 1f) else a.veil.value
                drawRect(DS.Colour.ground, alpha = ground)
            },
    ) {
        if (!a.active || face == null) return@Box
        val density = LocalDensity.current
        val box = a.box(a.move.value, window.width, window.height).translate(-origin)
        // The film's line: under the name, kept whole on the window, from one side of it to the other.
        val nameTop = box.bottom + with(density) { ArrivalStyle.nameGap.toPx() }
        val filmTall = with(density) { DarkroomStyle.film.toPx() }
        val under = nameTop + with(density) { (DS.Type.bodyMedium.lineHeight.toDp() + ArrivalStyle.filmGap).toPx() } + filmTall / 2
        val filmY = min(under, window.height - filmTall / 2 - with(density) { ArrivalStyle.filmFoot.toPx() })
        val gauge = remember(filmTall) { FilmGauge(filmTall) }
        val gate = window.width * DarkroomStyle.gateAt
        Box(
            Modifier.fillMaxSize()
                .semantics { progressBarRangeInfo = if (count == 0) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(min(1f, a.film.size.toFloat() / count), 0f..1f) }
                .drawBehind {
                    val out = a.pulled.value
                    // It runs off by its end as the prints are dealt, faster as it goes.
                    val off = if (a.dealing) (a.deal.value / ArrivalStyle.filmOut).coerceIn(0f, 1f).let { it * it } * size.width else 0f
                    if (out <= 0f || off >= size.width) return@drawBehind
                    translate(off) { filmPull(gauge, Offset(0f, filmY), size.width, gate, out, count, face.film == Film.MONOCHROME) { a.film.getOrNull(it) } }
                },
        )
        val pileOut = if (a.dealing) 1f - (a.deal.value / ArrivalStyle.pileOut).coerceIn(0f, 1f) else 1f
        if (pileOut > 0f) Box(
            Modifier.offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                .width(with(density) { box.width.toDp() })
                .graphicsLayer { alpha = pileOut },
        ) {
            RollPile(face.prints, face.seed, face.stock, face.film, face.developed, after = { laid ->
                a.top = laid.prints.first().rect
                a.topLean = laid.prints.first().lean
            })
        }
        if (words.value > 0f) {
            Box(
                Modifier.offset { IntOffset(box.left.roundToInt(), nameTop.roundToInt()) }
                    .width(with(density) { box.width.toDp() })
                    .graphicsLayer { alpha = words.value },
            ) {
                Label(face.name, Modifier.fillMaxWidth(), emphasis = true, centred = true)
            }
        }
        if (a.dealing) Box(
            Modifier.fillMaxSize().drawBehind {
                val pileBox = a.box(1f, window.width, window.height).translate(-origin)
                with(a) { drawDeal(origin, a.top.translate(pileBox.topLeft)) }
            },
        )
    }
}

/** The window's size once laid: the arrival's middle is reckoned on it. */
private suspend fun snapshotWindow(read: () -> Size): Pair<Float, Float> {
    var s = read()
    while (s.width <= 0f) {
        withFrameNanos {}
        s = read()
    }
    return s.width to s.height
}
