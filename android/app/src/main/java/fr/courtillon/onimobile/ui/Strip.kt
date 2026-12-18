package fr.courtillon.onimobile.ui

import android.animation.ValueAnimator
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import fr.courtillon.onimobile.roll.work
import fr.courtillon.onimobile.ds.workMark
import fr.courtillon.onimobile.ds.Work
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.UnmeasuredStyle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.SideEffect
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Print
import fr.courtillon.onimobile.ds.capSpan
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Roll
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * How a strip is laid: its tiles' side across the roll's run, in a row and in a column, and whether the edge print
 * runs under them.
 */
internal data class StripLook(val cross: Dp, val print: Boolean, val column: Dp = cross) {
    companion object {
        /** Under the editor's photo, beside it on a phone on its side. */
        val EDITOR = StripLook(DS.StripStyle.cross, print = true, column = DS.StripStyle.column)
    }
}

/** A frame's shape as a tile shows it: held between an upright and a wide frame, a 3:2 where none is known. */
internal fun tileAspect(aspect: Float?): Float =
    (aspect?.takeIf { it.isFinite() && it > 0f } ?: DS.StripStyle.aspectUnknown).coerceIn(DS.StripStyle.aspectMin, DS.StripStyle.aspectMax)

/** A tile's length along the roll's run, `across` its side the other way: longer with a wide frame in a row, shorter in a column. */
internal fun tileLength(across: Float, aspect: Float, vertical: Boolean): Float = if (vertical) across / aspect else across * aspect

/** Photo `i`'s number on the edge print, from 1 in the roll's order; the flat-field has none and takes none. */
internal fun frameNumber(i: Int, flat: Int?): Int? = when {
    i == flat -> null
    flat != null && flat < i -> i
    else -> i + 1
}

/** The roll's photos as the edge print counts them: every one but its flat-field. */
internal fun frameCount(photos: Int, flat: Int?): Int = if (flat != null && flat in 0 until photos) photos - 1 else photos

/**
 * How far the roll goes on to rest with a frame in the gate. `centres` are the frames in sight, each its middle's
 * distance past the gate; a flick goes to the nearest one `openable` ahead of it, else to the nearest either way.
 */
internal fun restTarget(centres: List<Float>, openable: List<Boolean>, velocity: Float, flick: Float = 0f): Float? {
    val open = centres.indices.filter { openable[it] }
    val ahead = when {
        velocity > flick -> open.filter { centres[it] >= 0f }
        velocity < -flick -> open.filter { centres[it] <= 0f }
        else -> emptyList()
    }
    return ahead.ifEmpty { open }.minByOrNull { abs(centres[it]) }?.let { centres[it] }
}

/**
 * The length of the tile the gate holds as the roll slides through it: between the two frames either side of the gate,
 * by how far the roll stands from one to the next. `centres` as `restTarget` reads them, `lengths` each tile's own.
 */
internal fun gateSpan(centres: List<Float>, lengths: List<Float>): Float? {
    if (centres.isEmpty()) return null
    val after = centres.indexOfFirst { it >= 0f }
    if (after < 0) return lengths.last()
    if (after == 0) return lengths.first()
    val (a, b) = centres[after - 1] to centres[after]
    val t = (-a / (b - a)).coerceIn(0f, 1f)
    return lengths[after - 1] + (lengths[after] - lengths[after - 1]) * t
}

/**
 * How far a list scrolls to bring an item `start` px from its viewport's start, `size` px long, to the viewport's middle;
 * nothing when it is there within a pixel.
 */
internal fun gateDelta(start: Int, size: Int, viewport: Int): Float {
    val delta = start + size / 2f - viewport / 2f
    return if (abs(delta) < 1f) 0f else delta
}

/** The strip's measures in pixels: a tile's side across the run, and what an item holds past its tile along it. */
private data class Laying(val vertical: Boolean, val across: Int, val extra: Int) {
    /** A tile's length, an even number of pixels: every tile's middle then falls on the gate's, none half a pixel off. */
    fun length(aspect: Float): Int = (tileLength(across.toFloat(), aspect, vertical) / 2f).roundToInt() * 2
    fun tile(item: LazyListItemInfo): Int = item.size - extra
    fun viewport(info: LazyListLayoutInfo): Int = if (vertical) info.viewportSize.height else info.viewportSize.width
    fun start(item: LazyListItemInfo, info: LazyListLayoutInfo): Int = item.offset - info.viewportStartOffset
    /** How far past the gate the item's tile has its middle. */
    fun past(item: LazyListItemInfo, info: LazyListLayoutInfo): Float = start(item, info) + tile(item) / 2f - viewport(info) / 2f
}

/** Where a list rests a frame: its tile's middle on the viewport's, whatever each end's padding and the print under it. */
private class GatePosition(private val extra: Int) : SnapPosition {
    override fun position(layoutSize: Int, itemSize: Int, beforeContentPadding: Int, afterContentPadding: Int, itemIndex: Int, itemCount: Int): Int =
        layoutSize / 2 - beforeContentPadding - (itemSize - extra) / 2
}

/** The shapes the tiles show, each its photo's, gliding to it when the photo turns under a tile in sight. */
@Stable
private class Shapes(aspects: List<Float>) {
    private val shown = mutableStateMapOf<Int, Float>().apply { aspects.forEachIndexed { i, a -> put(i, tileAspect(a)) } }
    private val goals = aspects.map(::tileAspect).toMutableList()
    private val glides = mutableMapOf<Int, Job>()

    operator fun get(i: Int): Float = shown[i] ?: tileAspect(null)

    /** The photos' shapes as they stand: a tile `glided` says is in sight goes to its new one on the reveal spring. */
    suspend fun follow(aspects: () -> List<Float>, glided: (Int) -> Boolean, held: () -> Unit) = kotlinx.coroutines.coroutineScope {
        snapshotFlow { aspects().map(::tileAspect) }.collect { now ->
            now.forEachIndexed { i, goal ->
                if (goals.getOrNull(i) == goal) return@forEachIndexed
                glides.remove(i)?.cancel()
                val from = shown[i]
                if (from == null || !glided(i)) shown[i] = goal
                else glides[i] = launch {
                    animate(from, goal, animationSpec = DS.Spring.reveal) { v, _ ->
                        shown[i] = v
                        held()
                    }
                }
            }
            goals.clear()
            goals.addAll(now)
        }
    }
}

/**
 * The roll's photos in a row, or a column beside a photo on its side, sliding through the gate, a keycap pad fixed in its
 * middle: the roll rests with a frame there and opens it, a tap opens one at once, neither while the hand turns a dial.
 */
@Composable
internal fun Strip(m: RollModel, hand: Hand, vertical: Boolean, look: StripLook = StripLook.EDITOR) {
    val roll = m.roll ?: return
    val s = DS.StripStyle
    // The ring is on the photo on show, measured or not.
    val open = m.unmeasured ?: m.photo?.index?.toInt()
    val opened by rememberUpdatedState(open)
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val across = if (vertical) look.column else look.cross
    val lay = remember(density, vertical, look) {
        with(density) { Laying(vertical, across.roundToPx(), if (vertical && look.print) s.rim.roundToPx() + s.printLine.roundToPx() else 0) }
    }
    val shapes = remember(roll) { Shapes(m.aspects.toList()) }
    // An item's offset from the list's start that rests its tile in the gate, each end padded for its own tile.
    val centred = { i: Int -> (lay.length(shapes[i]) - lay.length(shapes[0])) / 2 }
    // The open photo is laid in the gate from the first frame, before any scroll can run.
    val list = rememberLazyListState(open ?: 0, open?.let(centred) ?: 0)
    val dragged by list.interactionSource.collectIsDraggedAsState()
    val openable by rememberUpdatedState({ i: Int -> roll.prepared.getOrElse(i) { false } && i != m.flat })
    val gated by remember(list, lay) {
        derivedStateOf {
            val info = list.layoutInfo
            info.visibleItemsInfo.minByOrNull { abs(lay.past(it, info)) }?.index ?: opened ?: 0
        }
    }
    // The roll moved by a finger, not gliding after a pick: only then does it tick and open where it rests.
    val moved = remember(list) { mutableStateOf(false) }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) moved.value = true } }
    StripEnds(list)
    LaunchedEffect(list, haptics, lay) {
        snapshotFlow { gated }.drop(1).collect { if (moved.value && openable(it)) haptics.tick() }
    }
    LaunchedEffect(list, m, hand, lay) {
        snapshotFlow { list.isScrollInProgress to gated }.collectLatest { (moving, at) ->
            if (moving || !moved.value || hand.turning || at == opened || !openable(at)) return@collectLatest
            m.want(at, seen(list.layoutInfo))
            delay(s.restMs)
            if (!hand.turning) m.open(at)
        }
    }
    LaunchedEffect(list, m, lay) { snapshotFlow { gated to seen(list.layoutInfo) }.collect { (at, seen) -> m.want(at, seen) } }
    // A tile reshaped while the roll rests on the open frame leaves that frame in the gate.
    LaunchedEffect(shapes, list, lay) {
        shapes.follow({ m.aspects.toList() }, { i -> list.layoutInfo.visibleItemsInfo.any { it.index == i } }) {
            val at = opened
            if (at != null && gated == at && !list.isScrollInProgress) list.requestScrollToItem(at, centred(at))
        }
    }
    // The pad swells once as a frame opens, the roll at rest; it thins while the roll moves under it.
    val swell = remember { Animatable(1f) }
    LaunchedEffect(roll, list) {
        snapshotFlow { opened }.drop(1).collectLatest {
            if (it == null || !ValueAnimator.areAnimatorsEnabled()) return@collectLatest
            withFrameNanos { }
            snapshotFlow { list.isScrollInProgress }.first { moving -> !moving }
            swell.animateTo(s.breath, DS.Spring.grab)
            swell.animateTo(1f, DS.Spring.grab)
        }
    }
    val moving = list.isScrollInProgress
    val pad by animateFloatAsState(if (moving) s.padMoving else 1f, tween(if (moving) DS.Motion.fadeOutMs else DS.Motion.fadeInMs), label = "pad")
    val rested = animateFloatAsState(if (moving) 0f else 1f, tween(if (moving) DS.Motion.fadeOutMs else DS.Motion.quickMs.toInt()), label = "rested")
    // One breath for every tile still to draw, and none once the roll is whole.
    val loading = roll.photos.indices.any { !m.tiles.containsKey(it) && it !in m.failed }
    val breath = if (!loading) null else rememberInfiniteTransition(label = "breath").animateFloat(
        0f, 1f, infiniteRepeatable(tween(s.breathMs, easing = EaseInOut), RepeatMode.Reverse), label = "breath",
    )
    // Stepped back while a dial turns or Before shows; it comes back a moment after a turn, at once after Before.
    val back = hand.turning || m.comparing
    var stepped by remember { mutableStateOf(back) }
    val turned = remember { booleanArrayOf(false) }
    LaunchedEffect(back) {
        if (back) turned[0] = turned[0] || hand.turning else if (turned[0]) delay(s.backHoldMs)
        if (!back) turned[0] = false
        stepped = back
    }
    val dim by animateFloatAsState(
        if (stepped) s.back else 1f,
        if (stepped) tween(s.backOutMs, easing = FastOutLinearInEasing) else tween(s.backInMs, easing = FastOutSlowInEasing),
        label = "dim",
    )
    val shift by animateFloatAsState(if (stepped) 1f else 0f, DS.Spring.reveal, label = "shift")
    val count = frameCount(roll.photos.size, m.flat)
    val adjusting = stringResource(R.string.strip_adjusting)
    val opens = stringResource(R.string.strip_open)
    val pops = rewarded(m, list, open)
    val cell: @Composable (Int) -> Unit = { i ->
        val length = with(density) { lay.length(shapes[i]).toDp() }
        val rest = with(density) { lay.length(tileAspect(m.aspects.getOrNull(i))).toDp() }
        val number = frameNumber(i, m.flat)
        // A photo its roll never measured stands grey over a hollow dot and opens as it is; the flat-field opens nothing.
        val todo = !roll.prepared.getOrElse(i) { true } && i != m.flat
        val work = m.marks.getOrNull(i)?.work() ?: Work.NONE
        val said = number?.let { described(stringResource(R.string.strip_frame, it, count), work) }
        val (wide, tall) = if (vertical) across to length else length to across
        val markSaid = if (m.export.running) markWords(m.export.marks.getOrNull(i)) else null
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Tile(
                m, i, breath,
                rest = if (vertical) across to rest else rest to across,
                dim = { (if (i != m.flat) 1f else DS.State.disabled) * (if (abs(i - gated) > 1) s.beyond else 1f) },
                todo,
                { list.firstVisibleItemIndex },
                // While an export runs its marks lie on the tile: waiting, traced as it is written, checked once written; after it
                // the work mark on the print says what was exported.
                Modifier.size(wide, tall).unmeasuredDot(vertical, dotShown(todo, i == open)).exportMark(i, m.export, ringed = false, running = m.export.running)
                    .semantics {
                        if (said != null) contentDescription = said
                        markSaid?.let { stateDescription = it }
                        if (back) stateDescription = adjusting
                    }
                    .clickable(enabled = i != open && i != m.flat, onClickLabel = opens) {
                        // A locked strip hears the tap and does nothing with it.
                        if (hand.turning || m.comparing) return@clickable
                        moved.value = false
                        m.open(i)
                    },
            )
            // The work mark on the print's line, at its right: never over the photo.
            if (look.print) Box(Modifier.padding(top = s.rim).size(wide, s.printLine).workMark(work) { pops[i]?.value ?: 1f }) {
                if (number != null) EdgeNumber(stringResource(R.string.strip_count, number, count), i == gated, rested)
            }
        }
    }
    // An end fades only while there is more of the roll past it; until the list is laid, the open frame in the gate says.
    val more by remember(list, open, roll) {
        derivedStateOf {
            if (list.layoutInfo.totalItemsCount == 0) (open ?: 0).let { (it > 0) to (it < roll.photos.lastIndex) }
            else list.canScrollBackward to list.canScrollForward
        }
    }
    val behind by animateFloatAsState(if (more.first) 1f else 0f, tween(DS.Motion.fadeInMs), label = "behind")
    val ahead by animateFloatAsState(if (more.second) 1f else 0f, tween(DS.Motion.fadeInMs), label = "ahead")
    // The air over the tiles, room for the pad's rim where no print runs, and what lies under them.
    val top = if (look.print) s.air else s.rim
    val foot = if (look.print) s.rim + s.printLine else s.rim
    // Upright, a band under the photo with air under it; on its side, a column its tile wide, kept off the cutout's side.
    val band = if (vertical) Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
        .width(if (look == StripLook.EDITOR) s.columnWidth else across + 2 * s.margin)
    else Modifier.fillMaxWidth().padding(bottom = s.margin).height(top + across + foot)
    val away = Modifier.graphicsLayer {
        alpha = dim
        val by = shift * s.backShift.toPx()
        if (vertical) translationX = by else translationY = by
    }
    // The gate's pad, drawn once behind the roll: it never moves, and takes the length of the tile sliding through it.
    val gate = Modifier.drawBehind {
        val info = list.layoutInfo
        val items = info.visibleItemsInfo
        val span = gateSpan(items.map { lay.past(it, info) }, items.map { lay.tile(it).toFloat() }) ?: return@drawBehind
        // Whole pixels, as the list lays its tiles: the rim is then as wide on every side.
        val rim = s.rim.roundToPx()
        val along = span + 2 * rim
        val wide = lay.across + 2f * rim
        val lead = (if (vertical) size.height else size.width) / 2f - along / 2f
        val side = (if (vertical) ((size.width - lay.across) / 2f).roundToInt() else top.roundToPx()) - rim.toFloat()
        val at = if (vertical) Offset(side, lead) else Offset(lead, side)
        val box = if (vertical) Size(wide, along) else Size(along, wide)
        scale(swell.value, Offset(at.x + box.width / 2f, at.y + box.height / 2f)) {
            capSpan(s.padFace, at, box, s.padRadius.toPx(), vertical, pad)
        }
    }
    BoxWithConstraints(band.then(away).then(gate)) {
        val viewport = if (vertical) constraints.maxHeight else constraints.maxWidth
        val breadth = constraints.maxWidth
        // Half the viewport less half its own tile at each end: the first frame and the last can rest in the gate too.
        val ends by remember(shapes, lay, roll) { derivedStateOf { lay.length(shapes[0]) to lay.length(shapes[roll.photos.lastIndex]) } }
        val lead = with(density) { ((viewport - ends.first) / 2).coerceAtLeast(0).toDp() }
        val trail = with(density) { ((viewport - ends.second) / 2 - lay.extra).coerceAtLeast(0).toDp() }
        Gate(list, roll, open, viewport, lay, centred, { dragged }) { moved.value = false }
        val fling = gateFling(list, lay, openable)
        Box(Modifier.fillMaxSize().fadeEnds(vertical, behind, ahead)) {
            if (vertical) LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(top = lead, bottom = trail),
                verticalArrangement = Arrangement.spacedBy(s.gap),
                horizontalAlignment = Alignment.CenterHorizontally,
                flingBehavior = fling,
                userScrollEnabled = !hand.turning,
            ) { items(roll.photos.size) { cell(it) } }
            else LazyRow(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = lead, top = top, end = trail),
                horizontalArrangement = Arrangement.spacedBy(s.gap),
                flingBehavior = fling,
                userScrollEnabled = !hand.turning,
            ) { items(roll.photos.size) { cell(it) } }
            if (look.print) {
                val (rim, line, gap) = with(density) { Triple(s.rim.roundToPx(), s.printLine.roundToPx(), s.gap.roundToPx()) }
                val row = with(density) { top.roundToPx() } + lay.across + rim
                // The film's leader before the first frame and its tail past the last, on the print's own line.
                val stock = roll.stockName ?: stringResource(if (roll.film == Film.MONOCHROME) R.string.strip_bw else R.string.strip_colour)
                Print(stringResource(R.string.strip_leader, stock, count), Modifier.printedAt { own ->
                    val info = list.layoutInfo
                    val first = info.visibleItemsInfo.firstOrNull()?.takeIf { it.index == 0 } ?: return@printedAt null
                    val start = lay.start(first, info)
                    if (vertical) IntOffset((breadth - own.width) / 2, start - rim - line + (line - own.height) / 2)
                    else IntOffset(min(start - (info.beforeContentPadding + own.width) / 2, start - gap - own.width), row + (line - own.height) / 2)
                }, ink = s.printFaint)
                Print(stringResource(R.string.strip_end), Modifier.printedAt { own ->
                    val info = list.layoutInfo
                    val last = info.visibleItemsInfo.lastOrNull()?.takeIf { it.index == info.totalItemsCount - 1 } ?: return@printedAt null
                    val end = lay.start(last, info) + last.size
                    if (vertical) IntOffset((breadth - own.width) / 2, end + gap + (line - own.height) / 2)
                    else IntOffset(max(end + (info.afterContentPadding - own.width) / 2, end + gap), row + (line - own.height) / 2)
                }, ink = s.printFaint)
            }
        }
    }
}

/** The frames in sight, the first to the last. */
private fun seen(info: LazyListLayoutInfo): IntRange =
    info.visibleItemsInfo.let { if (it.isEmpty()) IntRange.EMPTY else it.first().index..it.last().index }

/** A word of the edge print laid where `at` says for its own size, in its parent's pixels; nowhere while it says none. */
private fun Modifier.printedAt(at: (IntSize) -> IntOffset?): Modifier = layout { measurable, _ ->
    val word = measurable.measure(Constraints())
    layout(0, 0) { at(IntSize(word.width, word.height))?.let { word.place(it) } }
}

/**
 * A frame's number under its tile; in the gate, the roll's count after it, `whole` reading "12 / 36": the count comes
 * as the roll rests, the pair then centred under the tile, and goes as it moves.
 */
@Composable
private fun EdgeNumber(whole: String, gated: Boolean, rested: State<Float>) {
    val split = whole.indexOfFirst { !it.isDigit() }.let { if (it < 0) whole.length else it }
    Layout({
        Print(whole.substring(0, split))
        if (gated) Print(whole.substring(split), Modifier.graphicsLayer { alpha = rested.value }, ink = DS.StripStyle.printFaint)
    }, Modifier.fillMaxSize()) { words, constraints ->
        val laid = words.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val (number, of) = laid[0] to laid.getOrNull(1)
            val x = (constraints.maxWidth - number.width - (of?.width ?: 0) * rested.value) / 2f
            val y = (constraints.maxHeight - number.height) / 2
            number.place(x.roundToInt(), y)
            of?.place(x.roundToInt() + number.width, y)
        }
    }
}

/**
 * Photo `i`'s tile: its picture cut to the tile's shape, coming up once from a skeleton that breathes while it is
 * drawn, grey while it is `todo`. `rest` is the box it glides to; a picture its photo has turned past is turned with it
 * until the new one lands, and the roll's turn turns it in a wave from the `first` tile in view.
 */
@Composable
private fun Tile(m: RollModel, i: Int, breath: State<Float>?, rest: Pair<Dp, Dp>, dim: () -> Float, todo: Boolean, first: () -> Int, modifier: Modifier) {
    val s = DS.StripStyle
    val picture = m.tiles[i]
    // A photo still to measure is grey and faded, and so is its picture once measured, until its own tile lands over it.
    val unmeasured = remember { arrayOfNulls<ImageBitmap>(1) }
    SideEffect { if (todo) unmeasured[0] = picture }
    val develop = remember(i, picture != null) { Animatable(if (picture != null && i in m.revealed) 1f else 0f) }
    LaunchedEffect(develop) {
        if (picture == null || develop.value == 1f) return@LaunchedEffect
        // Shown once: scrolled away and back, it is there at once.
        m.revealed += i
        delay(((m.shownAt[i] ?: 0L) - SystemClock.uptimeMillis()).coerceAtLeast(0L))
        develop.animateTo(1f, tween(s.developMs, easing = FastOutSlowInEasing))
    }
    val lag = m.lagging[i] ?: 0
    Box(
        modifier
            .graphicsLayer {
                alpha = dim()
                shape = corners
                clip = true
            }
            .drawBehind { if (develop.value < 1f) drawRect(lerp(DS.Colour.skeleton, s.skeletonLit, breath?.value ?: 0f)) },
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) Turning(m, i, picture, first) {
            Crossfade(
                picture,
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = develop.value
                    val soft = s.developBlur.toPx() * (1f - develop.value)
                    renderEffect = if (soft > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurEffect(soft, soft) else null
                },
                tween(s.handoverMs, easing = LinearOutSlowInEasing),
                label = "tile",
            ) { shown ->
                // The picture leaving keeps the turn it had; the one landing is its photo as it stands.
                val turns = remember(shown) { IntArray(1) }
                if (shown === picture) turns[0] = lag
                val turn by animateFloatAsState(90f * turns[0], DS.Spring.reveal, label = "turn")
                // A quarter turn off, it is laid in the box it was drawn for, which the turn brings onto the tile's.
                val laid = if (turns[0] % 2 != 0) Modifier.requiredSize(rest.second, rest.first) else Modifier.fillMaxSize()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val stale = todo || shown === unmeasured[0]
                    Image(
                        shown,
                        if (todo) stringResource(R.string.photo_unmeasured, i + 1) else null,
                        laid.graphicsLayer {
                            rotationZ = turn
                            if (stale) alpha = UnmeasuredStyle.tileAlpha
                        },
                        contentScale = ContentScale.Crop,
                        colorFilter = if (stale) greyed else null,
                    )
                }
            }
        } else if (i in m.failed) Print(FAILED)
    }
}

private val corners = RoundedCornerShape(DS.StripStyle.radius)

/** A tile that could not be drawn says so by this mark alone. */
private const val FAILED = "!"

/** The strip's fling: the roll runs on as it was thrown, then rests with a frame that opens in the gate. */
@Composable
private fun gateFling(list: LazyListState, lay: Laying, openable: (Int) -> Boolean): FlingBehavior {
    val opens by rememberUpdatedState(openable)
    val flick = with(LocalDensity.current) { DS.StripStyle.flick.toPx() }
    val provider = remember(list, lay, flick) {
        val base = SnapLayoutInfoProvider(list, GatePosition(lay.extra))
        object : SnapLayoutInfoProvider {
            override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float = base.calculateApproachOffset(velocity, decayOffset)

            override fun calculateSnapOffset(velocity: Float): Float {
                val info = list.layoutInfo
                val items = info.visibleItemsInfo
                return restTarget(items.map { lay.past(it, info) }, items.map { opens(it.index) }, velocity, flick) ?: base.calculateSnapOffset(velocity)
            }
        }
    }
    return rememberSnapFlingBehavior(provider)
}

/**
 * Keeps the open photo in the strip's gate: laid there at once when the strip is first laid or its viewport changes
 * (a turn, a sheet docking), glided there when another opens, left alone while a finger drags the roll.
 */
@Composable
private fun Gate(list: LazyListState, roll: Roll, open: Int?, viewport: Int, lay: Laying, centred: (Int) -> Int, dragged: () -> Boolean, glided: () -> Unit) {
    var placed by remember(roll) { mutableIntStateOf(-1) }
    LaunchedEffect(roll, open, viewport) {
        if (open == null) return@LaunchedEffect
        if (placed != viewport) {
            placed = viewport
            list.scrollToItem(open, centred(open))
            return@LaunchedEffect
        }
        if (dragged()) return@LaunchedEffect
        // From here the roll follows a pick, not a finger: it neither ticks nor opens where it comes to rest.
        glided()
        val layout = list.layoutInfo
        // Off the screen, it is laid in the gate at once: a glide across the roll would only blur it.
        val item = layout.visibleItemsInfo.firstOrNull { it.index == open }
        if (item == null) {
            list.scrollToItem(open, centred(open))
            return@LaunchedEffect
        }
        val delta = gateDelta(lay.start(item, layout), lay.tile(item), lay.viewport(layout))
        if (delta != 0f) list.animateScrollBy(delta, DS.Spring.reveal)
    }
}

/** The strip's ends, felt as a drag or its fling runs into the roll's first or last photo, not as it follows a pick. */
@Composable
private fun StripEnds(list: LazyListState) {
    val haptics = LocalHaptics.current
    val end = remember(haptics) { Bound(haptics) }
    var handled by remember { mutableStateOf(false) }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) handled = true } }
    LaunchedEffect(list) {
        snapshotFlow { if (list.isScrollInProgress) along(list) else null }.collect { at ->
            if (at == null) handled = false else if (handled) end.within(at, 0f, 1f)
        }
    }
}

/** How far along the roll the strip stands, 0 at its first photo, 1 at its last. */
private fun along(list: LazyListState): Float {
    if (!list.canScrollBackward) return 0f
    if (!list.canScrollForward) return 1f
    val info = list.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
    val room = max(1, info.totalItemsCount - info.visibleItemsInfo.size)
    val inside = -first.offset.toFloat() / max(1, first.size)
    // Short of an end it never reads as on it: only the list's own ends are.
    return ((first.index + inside) / room).coerceIn(DS.HapticStyle.rearm, 1f - DS.HapticStyle.rearm)
}

/** A tile's words: its frame, then whether it was retouched, exported, or changed since its export. */
@Composable
private fun described(name: String, work: Work): String = when (work) {
    Work.NONE -> name
    Work.EDITED -> stringResource(R.string.tile_edited, name)
    Work.CURRENT -> stringResource(R.string.tile_exported, name)
    Work.STALE -> stringResource(R.string.tile_stale, name)
}

/**
 * The marks an export just wrote, popping in from the open tile outwards, one after another; a tile out of view
 * just shows its new mark. The reward is taken once, so a strip laid again never plays it twice.
 */
@Composable
private fun rewarded(m: RollModel, list: LazyListState, open: Int?): Map<Int, Animatable<Float, AnimationVector1D>> {
    val pops = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val scope = rememberCoroutineScope()
    val s = DS.StripStyle
    LaunchedEffect(m.reward) {
        val r = m.reward ?: return@LaunchedEffect
        m.reward = null
        val seen = list.layoutInfo.visibleItemsInfo.map { it.index }.toSet()
        val order = r.photos.filter { it in seen }.sortedBy { abs(it - (open ?: it)) }
        val springs = order.associateWith { Animatable(s.markFrom) }
        pops.putAll(springs)
        order.forEachIndexed { k, i ->
            scope.launch {
                delay(k * s.markStaggerMs)
                springs.getValue(i).animateTo(1f, spring(s.markDamping, s.markStiffness))
                pops.remove(i)
            }
        }
    }
    return pops
}
