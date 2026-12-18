package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.max
import fr.courtillon.onimobile.ds.timed
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.paced
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Bound
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.UnmeasuredStyle
import fr.courtillon.onimobile.ds.Work
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.GateStyle
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.gate
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.unless
import fr.courtillon.onimobile.roll.ExportMark
import fr.courtillon.onimobile.ds.HoldCaption
import fr.courtillon.onimobile.roll.NoticeAction
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.work
import fr.courtillon.onimobile.roll.Whisper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Roll
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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

/** `gateSpan` read straight off a laid list, the frames in sight walked once and nothing built: it runs in draw. */
internal fun gateSpanOf(info: LazyListLayoutInfo, lay: Laying): Float? {
    val items = info.visibleItemsInfo
    if (items.isEmpty()) return null
    var before: LazyListItemInfo? = null
    for (k in 0 until items.size) {
        val item = items[k]
        val b = lay.past(item, info)
        if (b >= 0f) {
            val prior = before ?: return lay.tile(item).toFloat()
            val a = lay.past(prior, info)
            val t = (-a / (b - a)).coerceIn(0f, 1f)
            return lay.tile(prior) + (lay.tile(item) - lay.tile(prior)) * t
        }
        before = item
    }
    return lay.tile(items[items.size - 1]).toFloat()
}

/** The gate locks only while the roll is still and the frame it holds is the one on stage. */
internal fun gateLocked(moving: Boolean, gated: Int, stage: Int?): Boolean = !moving && stage != null && gated == stage

/**
 * How far a list scrolls to bring an item `start` px from its viewport's start, `size` px long, to the viewport's middle;
 * nothing when it is there within a pixel.
 */
internal fun gateDelta(start: Int, size: Int, viewport: Int): Float {
    val delta = start + size / 2f - viewport / 2f
    return if (abs(delta) < 1f) 0f else delta
}

/** The strip's measures in pixels: a tile's side across the run, and what an item holds past its tile along it. */
internal data class Laying(val vertical: Boolean, val across: Int, val extra: Int) {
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
    private val raws = aspects.toMutableList()
    private val glides = mutableMapOf<Int, Job>()

    operator fun get(i: Int): Float = shown[i] ?: tileAspect(null)

    /** The photos' shapes as they stand: a tile `glided` says is in sight goes to its new one on the reveal spring. */
    suspend fun follow(aspects: () -> List<Float>, glided: (Int) -> Boolean, held: () -> Unit) = kotlinx.coroutines.coroutineScope {
        // The raw shapes, compared per tile: only a tile whose photo turned is mapped and moved.
        snapshotFlow { aspects() }.collect { now ->
            now.forEachIndexed { i, raw ->
                val was = raws.getOrNull(i)
                if (was == raw) return@forEachIndexed
                val goal = tileAspect(raw)
                if (was != null && tileAspect(was) == goal) return@forEachIndexed
                glides.remove(i)?.cancel()
                val from = shown[i]
                if (from == null || !glided(i)) shown[i] = goal
                else glides[i] = launch {
                    animate(from, goal, animationSpec = DS.Spring.chrome) { v, _ ->
                        shown[i] = v
                        held()
                    }
                }
            }
            raws.clear()
            raws.addAll(now)
        }
    }
}

/**
 * The roll as a contact sheet's row (direction §4.10), each frame over its number, the open one held in the gate's fixed
 * brackets at the middle; a tick per frame crossed, the photo changed once the roll settles or on a tap.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Strip(m: RollModel, vertical: Boolean, modifier: Modifier = Modifier) {
    val roll = m.roll ?: return
    val s = DS.StripStyle
    // The photo last asked holds the gate while it opens, so an earlier open ending late never takes it back; a
    // restored roll has no photo open yet: its gate stands on the one awaited.
    val open = m.unmeasured ?: m.askedPhoto ?: m.photo?.index?.toInt() ?: m.waiting?.takeIf { it >= 0 }
    val opened by rememberUpdatedState(open)
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    // The number line grows with the font, never under 16; the stage above leaves it this height.
    val line = s.numberLineOf(density.fontScale)
    val across = if (vertical) s.columnTile else s.tile
    val lay = remember(density, vertical, line) {
        with(density) { Laying(vertical, across.roundToPx(), if (vertical) (s.under + line).roundToPx() else 0) }
    }
    val shapes = remember(roll) { Shapes(m.aspects.toList()) }
    // An item's offset from the list's start that rests its tile in the gate, each end padded for its own tile.
    val centred = { i: Int -> (lay.length(shapes[i]) - lay.length(shapes[0])) / 2 }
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
    // Dragged, flung or glided after a pick: the gate stands loose until the scroll ends.
    var moving by remember(list) { mutableStateOf(false) }
    // The strip asked for a photo: its lock is said aloud once.
    var asked by remember(list) { mutableStateOf(false) }
    var told by remember(roll) { mutableStateOf<Int?>(null) }
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) {
                moved.value = true
                moving = true
            }
        }
    }
    LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.collect { if (!it) moving = false } }
    StripEnds(list)
    LaunchedEffect(list, haptics, lay) {
        snapshotFlow { gated }.drop(1).collect { if (moved.value && openable(it)) haptics.tick() }
    }
    // As a finger moves the roll, the stage shows the preview of each frame passing the gate; back on the open one,
    // the photo itself.
    LaunchedEffect(list, m) {
        snapshotFlow { Triple(list.isScrollInProgress && moved.value, gated, opened) }.collect { (scrubbing, at, on) ->
            if (scrubbing && at != on && openable(at)) m.scrub(at) else if (scrubbing && at == on) m.scrub(null)
        }
    }
    DisposableEffect(m) { onDispose { m.scrub(null) } }
    // A frame only crossed is never asked for: the photo opens once the roll has rested on it.
    LaunchedEffect(list, m, lay) {
        snapshotFlow { list.isScrollInProgress to gated }.collectLatest { (moving, at) ->
            if (moving) return@collectLatest
            m.want(at, seen(list.layoutInfo))
            if (!moved.value || at == opened || !openable(at)) {
                m.scrub(null)
                return@collectLatest
            }
            delay(s.restMs)
            asked = true
            m.open(at)
        }
    }
    // A tile reshaped while the roll rests on the open frame leaves that frame in the gate.
    LaunchedEffect(shapes, list, lay) {
        shapes.follow({ m.aspects.toList() }, { i -> list.layoutInfo.visibleItemsInfo.any { it.index == i } }) {
            val at = opened
            if (at != null && gated == at && !list.isScrollInProgress) list.requestScrollToItem(at, centred(at))
        }
    }
    // The frame the stage draws: one still to measure, else the one awaited, else the open photo.
    val stage = { m.unmeasured ?: m.waiting?.takeIf { it >= 0 } ?: m.photo?.index?.toInt() }
    val target = { if (gateLocked(moving, gated, stage())) 1f else 0f }
    val lock = remember(roll) { motionShare(if (gateLocked(false, open ?: 0, stage())) 1f else 0f) }
    val reduced = reducedMotion()
    LaunchedEffect(lock, list, reduced) {
        snapshotFlow { gateLocked(moving, gated, stage()) to moving }.collectLatest { (locked, now) ->
            val spec = Motion.settle<Float>().unless(reduced)
            when {
                list.layoutInfo.totalItemsCount == 0 -> lock.snapTo(if (locked) 1f else 0f)
                locked -> {
                    if (asked) told = frameNumber(gated, m.flat)
                    asked = false
                    lock.animateTo(1f, spec)
                }
                now -> lock.animateTo(0f, spec)
                else -> {
                    // A re-lay passes in a frame or two: only a mismatch that holds loosens the gate at rest.
                    repeat(GateStyle.settleFrames) { withFrameNanos { } }
                    lock.animateTo(0f, spec)
                }
            }
        }
    }
    // The first roll that shows a warning names its marks once, as Before is whispered.
    val warns by remember(roll) {
        derivedStateOf { m.failed.isNotEmpty() || roll.prepared.indices.any { !roll.prepared[it] && it != m.flat && it != opened } }
    }
    LaunchedEffect(warns) { if (warns) m.whisper(Whisper.MARKS) }
    val path = remember { Path() }
    val count = frameCount(roll.photos.size, m.flat)
    val opens = stringResource(R.string.strip_open)
    val cell: @Composable (Int) -> Unit = { i ->
        val length = with(density) { lay.length(shapes[i]).toDp() }
        val rest = with(density) { lay.length(tileAspect(m.aspects.getOrNull(i))).toDp() }
        val number = frameNumber(i, m.flat)
        // A photo its roll never measured stands grey with its dot and opens as it is; the flat-field opens nothing.
        val todo = !roll.prepared.getOrElse(i) { true } && i != m.flat
        val work = m.marks.getOrNull(i)?.work() ?: Work.NONE
        val written = (m.export.running && m.export.marks.getOrNull(i) == ExportMark.WRITTEN) || work == Work.CURRENT
        val (wide, tall) = if (vertical) across to length else length to across
        val worn = mark(todo && i != open, i in m.failed, written, work)
        val legend = legendOf(worn, work)
        // A warned tile says why in its own words; any other its frame and its work.
        val said = number?.let { warned(it, worn) ?: described(stringResource(R.string.strip_frame, it), work) }
        val markSaid = if (m.export.running) markWords(m.export.marks.getOrNull(i)) else null
        var named by remember { mutableStateOf(false) }
        LaunchedEffect(named) {
            if (named) {
                delay(DS.ButtonStyle.tipMs)
                named = false
            }
        }
        val press = remember { MutableInteractionSource() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Tile(
                    m, i,
                    rest = if (vertical) across to rest else rest to across,
                    todo,
                    { list.firstVisibleItemIndex },
                    Modifier.size(wide, tall).cornerMark(worn).indication(press, LocalIndication.current),
                )
                // The finger's box: at least 48 each way round the drawn tile, spilling past it without moving it.
                Box(Modifier.matchParentSize()) {
                    Box(
                        Modifier.align(Alignment.Center).requiredSize(max(wide, DS.Touch.target), max(tall, DS.Touch.target))
                            .semantics {
                                if (said != null) contentDescription = said
                                markSaid?.let { stateDescription = it }
                                selected = i == open
                                // Counted as the edge print counts: the flat-field takes no place.
                                if (number != null) collectionItemInfo =
                                    if (vertical) CollectionItemInfo(number - 1, 1, 0, 1) else CollectionItemInfo(0, 1, number - 1, 1)
                            }
                            .combinedClickable(
                                interactionSource = press,
                                indication = null,
                                enabled = i != m.flat,
                                onClickLabel = opens,
                                onLongClickLabel = legend,
                                onLongClick = if (legend == null) null else ({ named = true }),
                            ) {
                                // The open tile tapped again says why it wears its mark.
                                if (i == open) {
                                    val on = (i + 1..roll.photos.lastIndex).firstOrNull { it != m.flat }
                                    if (worn == TileMark.UNREAD && said != null && on != null) {
                                        m.tell(said, NoticeAction.Act(R.string.trouble_open_photo_next) { m.open(on) })
                                    } else if (worn.warns && said != null) m.tell(said)
                                    return@combinedClickable
                                }
                                moved.value = false
                                asked = true
                                m.open(i)
                            },
                    )
                }
                if (legend != null) HoldCaption(legend, named)
            }
            Box(Modifier.padding(top = s.under).width(wide).heightIn(min = line), contentAlignment = Alignment.Center) {
                if (number != null) {
                    val here = i == gated
                    Label(number.toString(), role = TextRole.CAPTION, tone = if (here) Tone.INK else Tone.INK2, emphasis = here, figures = true)
                }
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
    // On its side the column runs the window's height, so both its ends always fade.
    val behind by paced(if (vertical || more.first) 1f else 0f, DS.Motion.fadeInMs)
    val ahead by paced(if (vertical || more.second) 1f else 0f, DS.Motion.fadeInMs)
    val top = if (vertical) s.columnSide else s.top
    val band = if (vertical) modifier.fillMaxHeight().width(s.column)
    else modifier.fillMaxWidth().height(s.bandOf(density.fontScale))
    // The roll's ends sit at the text's inset, never cut by the screen's edge.
    val inset = if (vertical) PaddingValues(vertical = DS.Rhythm.gutter) else PaddingValues(horizontal = DS.Rhythm.gutter)
    BoxWithConstraints(band.padding(inset)) {
        val viewport = if (vertical) constraints.maxHeight else constraints.maxWidth
        // Half the viewport less half its own tile at each end: the first frame and the last can rest in the gate too.
        val ends by remember(shapes, lay, roll) { derivedStateOf { lay.length(shapes[0]) to lay.length(shapes[roll.photos.lastIndex]) } }
        val lead = with(density) { ((viewport - ends.first) / 2).coerceAtLeast(0).toDp() }
        val trail = with(density) { ((viewport - ends.second) / 2 - lay.extra).coerceAtLeast(0).toDp() }
        Gate(list, roll, open, viewport, lay, centred, { dragged || m.scrubbing != null }, { moving = true }, {
            repeat(GateStyle.settleFrames) { withFrameNanos { } }
            lock.snapTo(target())
        }) { moved.value = false }
        val fling = gateFling(list, lay, openable)
        // Upright the fade takes the tiles only: the frame numbers under them stay legible.
        Box(Modifier.fillMaxSize().fadeEnds(vertical, behind, ahead, across = if (vertical) null else top + s.tile)) {
            val counted = Modifier.fillMaxSize().semantics {
                collectionInfo = if (vertical) CollectionInfo(count, 1) else CollectionInfo(1, count)
            }
            val key = { i: Int -> roll.photos.getOrElse(i) { i } }
            if (vertical) LazyColumn(
                counted,
                state = list,
                contentPadding = PaddingValues(top = lead, bottom = trail),
                verticalArrangement = Arrangement.spacedBy(s.columnGap),
                horizontalAlignment = Alignment.CenterHorizontally,
                flingBehavior = fling,
            ) { items(roll.photos.size, key, { TILE }) { cell(it) } }
            else LazyRow(
                counted,
                state = list,
                contentPadding = PaddingValues(start = lead, top = top, end = trail),
                horizontalArrangement = Arrangement.spacedBy(GateStyle.gap),
                flingBehavior = fling,
            ) { items(roll.photos.size, key, { TILE }) { cell(it) } }
        }
        // The gate, fixed at the middle over the fades; drawing only, it takes no touch and says nothing.
        Box(
            Modifier.matchParentSize().drawBehind {
                val span = gateSpanOf(list.layoutInfo, lay) ?: return@drawBehind
                val tile = if (vertical) {
                    val left = ((s.column - s.columnTile) / 2).toPx()
                    Rect(left, (size.height - span) / 2, left + s.columnTile.toPx(), (size.height + span) / 2)
                } else {
                    val top = s.top.toPx()
                    Rect((size.width - span) / 2, top, (size.width + span) / 2, top + s.tile.toPx())
                }
                gate(tile, lock.value, path)
            },
        )
        val said = told?.let { stringResource(R.string.strip_opened, it) } ?: ""
        Box(
            Modifier.requiredSize(DS.Stroke.hairline).clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = said
            },
        )
    }
}

/** The frames in sight, the first to the last. */
private fun seen(info: LazyListLayoutInfo): IntRange =
    info.visibleItemsInfo.let { if (it.isEmpty()) IntRange.EMPTY else it.first().index..it.last().index }

/** Every strip item is one kind: a tile over its number. */
private const val TILE = 0

/** A tile's corner mark: one badge, one size, one glyph family weighed alike. */
private enum class TileMark(val warns: Boolean = false) { NONE, EDITED, EXPORTED, WARNING(true), UNREAD(true) }

/** The mark a tile wears: to measure first, then a picture never read, then written, then retouched. */
private fun mark(todo: Boolean, failed: Boolean, written: Boolean, work: Work): TileMark = when {
    todo -> TileMark.WARNING
    failed -> TileMark.UNREAD
    written -> TileMark.EXPORTED
    work == Work.EDITED || work == Work.STALE -> TileMark.EDITED
    else -> TileMark.NONE
}

/**
 * A tile's mark in its top-right corner, inside the gate (direction §4.10): an `ink` disc in a 1 ground rim, so it holds on
 * a dark frame and a light one; its glyph in ground: a dot retouched, a check written, a target to measure, '!' unread.
 */
private fun Modifier.cornerMark(mark: TileMark): Modifier = if (mark == TileMark.NONE) this else drawWithContent {
    drawContent()
    val s = DS.StripStyle
    val inset = s.markInset.toPx()
    val r = s.markDisc.toPx() / 2
    val c = Offset(size.width - inset - r, inset + r)
    drawCircle(s.markRimInk, r + s.markRim.toPx(), c)
    drawCircle(s.markFace, r, c)
    val line = Stroke(s.checkStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (mark) {
        TileMark.EDITED -> drawCircle(s.markGlyph, s.dot.toPx() / 2, c)
        TileMark.EXPORTED -> drawPath(checkIn(c, r), s.markGlyph, style = line)
        TileMark.WARNING -> {
            drawCircle(s.markGlyph, r * s.targetRing, c, style = Stroke(line.width * 0.6f))
            drawCircle(s.markGlyph, r * s.targetDot, c)
        }
        else -> {
            drawLine(s.markUnread, Offset(c.x, c.y - r * 0.5f), Offset(c.x, c.y + r * 0.1f), line.width, StrokeCap.Round)
            drawCircle(s.markUnread, line.width * 0.6f, Offset(c.x, c.y + r * 0.5f))
        }
    }
}

/** A check inside the disc of radius `r` about `c`. */
private fun DrawScope.checkIn(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x - r * 0.45f, c.y + r * 0.02f)
    lineTo(c.x - r * 0.12f, c.y + r * 0.35f)
    lineTo(c.x + r * 0.45f, c.y - r * 0.3f)
}

/**
 * Photo `i`'s tile: its picture at the tile's shape, up from a still skeleton, grey while `todo`; turned with its photo
 * until the new picture lands, and in a wave from the `first` tile in view as the roll turns.
 */
@Composable
private fun Tile(m: RollModel, i: Int, rest: Pair<Dp, Dp>, todo: Boolean, first: () -> Int, modifier: Modifier) {
    val s = DS.StripStyle
    val picture = m.tiles[i]
    // A photo still to measure is grey and faded, and so is its picture once measured, until its own tile lands over it.
    val unmeasured = remember { arrayOfNulls<ImageBitmap>(1) }
    SideEffect { if (todo) unmeasured[0] = picture }
    val calm = reducedMotion()
    val develop = remember(i, picture != null) { Animatable(if (picture != null && i in m.revealed) 1f else 0f) }
    LaunchedEffect(develop) {
        if (picture == null || develop.value == 1f) return@LaunchedEffect
        // Shown once: scrolled away and back, it is there at once.
        m.revealed += i
        delay(((m.shownAt[i] ?: 0L) - SystemClock.uptimeMillis()).coerceAtLeast(0L))
        develop.easeTo(1f, s.developMs, calm, Curve.DECELERATE)
    }
    val lag = m.lagging[i] ?: 0
    Box(
        modifier
            .graphicsLayer {
                shape = corners
                clip = true
            }
            .drawBehind {
                // A frame not yet drawn: quiet film base and its lit edge, nothing that reads as a broken picture.
                if (develop.value < 1f) {
                    drawRect(s.skeleton)
                    val w = s.skeletonEdgeWidth.toPx()
                    drawRect(s.skeletonEdge, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) Turning(m, i, picture, first) {
            Crossfade(
                picture,
                Modifier.fillMaxSize().graphicsLayer { alpha = develop.value },
                Motion.timed(s.handoverMs, calm, Curve.DECELERATE),
                label = "tile",
            ) { shown ->
                // The picture leaving keeps the turn it had; the one landing is its photo as it stands.
                val turns = remember(shown) { IntArray(1) }
                if (shown === picture) turns[0] = lag
                // The spring is made only once a turn is asked: a tile at rest composes none.
                val spin = remember(shown) { arrayOfNulls<Animatable<Float, AnimationVector1D>>(1) }
                if (turns[0] != 0 && spin[0] == null) spin[0] = Animatable(0f)
                spin[0]?.let { a -> LaunchedEffect(a, turns[0]) { a.animateTo(90f * turns[0], DS.Spring.chrome) } }
                // A quarter turn off, it is laid in the box it was drawn for, which the turn brings onto the tile's.
                val laid = if (turns[0] % 2 != 0) Modifier.requiredSize(rest.second, rest.first) else Modifier.fillMaxSize()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val stale = todo || shown === unmeasured[0]
                    Image(
                        shown,
                        if (todo) stringResource(R.string.photo_unmeasured, i + 1) else null,
                        laid.graphicsLayer {
                            rotationZ = spin[0]?.value ?: 0f
                            if (stale) alpha = UnmeasuredStyle.tileAlpha
                        },
                        contentScale = ContentScale.Crop,
                        colorFilter = if (stale) greyed else null,
                    )
                }
            }
        }
    }
}

private val corners = RoundedCornerShape(DS.StripStyle.radius)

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
private fun Gate(
    list: LazyListState,
    roll: Roll,
    open: Int?,
    viewport: Int,
    lay: Laying,
    centred: (Int) -> Int,
    dragged: () -> Boolean,
    glide: () -> Unit,
    laid: suspend () -> Unit,
    glided: () -> Unit,
) {
    var placed by remember(roll) { mutableIntStateOf(-1) }
    LaunchedEffect(roll, open, viewport) {
        if (open == null) return@LaunchedEffect
        if (placed != viewport) {
            placed = viewport
            list.scrollToItem(open, centred(open))
            laid()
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
            laid()
            return@LaunchedEffect
        }
        val delta = gateDelta(lay.start(item, layout), lay.tile(item), lay.viewport(layout))
        if (delta == 0f) return@LaunchedEffect
        glide()
        list.animateScrollBy(delta, DS.Spring.chrome)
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

/** A corner mark's name, shown on a long press: retouched, exported, to measure, or changed since its export. */
@Composable
private fun legendOf(mark: TileMark, work: Work): String? = when (mark) {
    TileMark.NONE -> null
    TileMark.WARNING -> stringResource(R.string.tile_mark_todo)
    TileMark.UNREAD -> stringResource(R.string.tile_mark_unread)
    TileMark.EXPORTED -> stringResource(R.string.tile_mark_exported)
    TileMark.EDITED -> stringResource(if (work == Work.STALE) R.string.tile_mark_stale else R.string.tile_mark_edited)
}

/** A warned tile's words: its frame and why it wears its '!'. */
@Composable
private fun warned(number: Int, mark: TileMark): String? = when (mark) {
    TileMark.WARNING -> stringResource(R.string.tile_why_todo, number)
    TileMark.UNREAD -> stringResource(R.string.tile_why_unread, number)
    else -> null
}

/** A tile's words: its frame, then whether it was retouched, exported, or changed since its export. */
@Composable
private fun described(name: String, work: Work): String = when (work) {
    Work.NONE -> name
    Work.EDITED -> stringResource(R.string.tile_edited, name)
    Work.CURRENT -> stringResource(R.string.tile_exported, name)
    Work.STALE -> stringResource(R.string.tile_stale, name)
}

