package fr.courtillon.onimobile.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.FlatSource
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** The None tile's key among the frames' indices. */
private const val NONE = "none"

/** How far `unfold` has gone: 0 the found photo alone, 1 the whole strip. */
typealias Unfold = Animatable<Float, AnimationVector1D>

/** The strip's measures for one unfold, in pixels: the band the ring takes round a tile, and a number's line under it. */
internal class FlatGeometry(density: Density) {
    val room = with(density) { (DS.FlatStyle.ringGap + DS.FlatStyle.ring).toPx() }
    val tile = with(density) { DS.FlatStyle.tile.toPx() }
    val gap = with(density) { DS.FlatStyle.gap.toPx() }
    val number = with(density) { DS.FlatStyle.numberGap.toPx() + DS.FlatStyle.numberLine.toPx() }

    /** The strip's height, its chosen tile `found` across folded and the strip's tile unfolded, the numbers coming in. */
    fun height(found: Float, u: Float) = 2 * room + lerp(found, tile, u) + u * number

    /** The chosen tile's side in a strip `height` high. */
    fun chosen(height: Int, u: Float) = height - 2 * room - u * number
}

/** The strip at its own height for `unfold`, where no page measures it: in a sheet, its found photo at its large side. */
internal fun Modifier.ownHeight(unfold: Unfold): Modifier = layout { measurable, constraints ->
    val h = FlatGeometry(this).height(DS.PrepareStyle.foundTile.toPx(), unfold.value).roundToInt()
    val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
    layout(p.width, h) { p.place(0, 0) }
}

/** A held photo shown large, grown from where its tile lay in the window. */
class Peek(val index: Int, val from: Rect)

/** The peek under way, hoisted to the page that lays it over everything: `grow` 0 at the tile, 1 at its largest. */
class Peeking {
    var shown by mutableStateOf<Peek?>(null)
    val grow = Animatable(0f)
}

/** A file's name without its extension: what the person named it. */
internal fun bare(name: String) = name.substringBeforeLast('.')

/**
 * The flat-field picker as one morphing strip: folded, the photo ONI took alone and large with its words beside it;
 * unfolded, every frame and None grown out of it, square, numbered, the chosen one ringed. One `unfold` drives the
 * widths, so nothing cross-fades between two layouts, and one ring is drawn from the chosen tile's live bounds,
 * gliding to a new pick. A long press peeks without choosing. The page gives the strip its height.
 */
@Composable
internal fun FlatStrip(m: RollModel, unfold: Unfold, list: LazyListState, peeking: Peeking, inset: Dp, modifier: Modifier = Modifier) {
    val roll = m.roll ?: return
    val density = LocalDensity.current
    val geometry = remember(density) { FlatGeometry(density) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val chosenItem = (m.flat ?: -1) + 1
    val chosen by rememberUpdatedState(chosenItem)
    val open by remember { derivedStateOf { unfold.value > 0f } }
    val change: () -> Unit = {
        scope.launch {
            unfold.animateTo(1f, DS.Motion.SETTLE.spec())
            // Grown out round it, the chosen tile shows the frame before it too, so the strip reads as going on.
            if (list.firstVisibleItemIndex == chosen && chosen > 0) list.animateScrollBy(-(geometry.tile + geometry.gap), DS.Motion.REVEAL.spec())
        }
    }
    // While it unfolds the chosen tile stays where it was, its siblings growing out before and after it.
    LaunchedEffect(list) { snapshotFlow { unfold.value }.collect { if (unfold.isRunning) list.requestScrollToItem(chosen) } }
    // The ring: drawn round once a roll, then gliding from the last pick to the next.
    val reduced = reducedMotion()
    val drawOn = remember { Animatable(if (m.prep.drawn || reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (drawOn.value >= 1f) return@LaunchedEffect
        delay(DS.FlatStyle.drawDelayMs)
        drawOn.animateTo(1f, tween(DS.FlatStyle.drawMs, easing = FastOutSlowInEasing))
        haptics.tick()
        m.prep.drawnOnce()
    }
    val ring = remember { Ring() }
    val glide = remember { Animatable(1f) }
    LaunchedEffect(chosenItem) {
        if (ring.last == null) return@LaunchedEffect
        ring.from = ring.last
        glide.snapTo(0f)
        // A pick out of sight is brought in first, the ring gliding to it as it comes.
        if (list.layoutInfo.visibleItemsInfo.none { it.index == chosenItem }) launch { list.animateScrollToItem(max(0, chosenItem - 1)) }
        glide.animateTo(1f, DS.Motion.REVEAL.spec())
    }
    val textAlpha by animateFloatAsState(
        if (open || unfold.targetValue > 0f) 0f else 1f,
        tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing),
        label = "found",
    )
    val pick: (Int?) -> Unit = { i ->
        if (i != m.flat) {
            haptics.tick()
            m.chooseFlat(i)
        }
    }
    val end: () -> Unit = {
        if (peeking.shown != null) scope.launch {
            peeking.grow.animateTo(0f, DS.Motion.GRAB.spec())
            peeking.shown = null
        }
    }
    // Near the roll's end the list would clamp the chosen tile to the right as the strip unfolds: the run after it
    // keeps room for it to stay at the start, under its ring, the room it leaves at rest a scroll's end.
    val viewport = list.layoutInfo.viewportSize.width
    val after = roll.photos.size - chosenItem
    val trailing = with(density) {
        val edge = inset.toPx()
        val u = if (after * (geometry.tile + geometry.gap) >= viewport) 1f else unfold.value
        max(edge, viewport - edge - geometry.tile - u * geometry.gap - after * u * (geometry.tile + geometry.gap)).toDp()
    }
    Box(modifier) {
        LazyRow(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val geo = geometry
                val info = list.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.index == chosen } ?: return@drawWithContent
                val side = geo.chosen(size.height.roundToInt(), unfold.value)
                val live = Rect(Offset((item.offset - info.viewportStartOffset).toFloat(), geo.room), Size(side, side))
                val from = ring.from
                val at = if (from != null && glide.value < 1f) lerp(from, live, glide.value) else live
                ring.last = live
                ring.draw(this, at, drawOn.value)
            },
            state = list,
            contentPadding = PaddingValues(start = inset, end = trailing),
            userScrollEnabled = open,
        ) {
            item(key = NONE) {
                Tile(-1, chosenItem == 0, unfold, open, geometry, { pick(null) }, null, end) { None() }
            }
            items(roll.photos.size, key = { it }) { i ->
                LaunchedEffect(i) { m.load(i) }
                val name = roll.photos[i]
                val held: (Rect) -> Unit = { from ->
                    haptics.hold()
                    peeking.shown = Peek(i, from)
                    scope.launch { peeking.grow.animateTo(1f, DS.Motion.GRAB.spec()) }
                }
                Tile(i, i == m.flat, unfold, open, geometry, { if (open) pick(i) else change() }, held, end, name) { Photo(m, i) }
            }
        }
        // The found photo's words, beside it while it lies alone.
        if (textAlpha > 0f) m.flat?.let { i ->
            Found(m, i, roll.photos[i], change, Modifier.graphicsLayer { alpha = textAlpha }.layout { measurable, constraints ->
                val geo = geometry
                val info = list.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.index == chosen }
                val side = geo.chosen(constraints.maxHeight, unfold.value)
                val x = (item?.let { it.offset - info.viewportStartOffset } ?: inset.roundToPx()) + side + DS.FlatStyle.beside.toPx()
                val p = measurable.measure(Constraints(maxWidth = max(0, (constraints.maxWidth - x - inset.toPx()).roundToInt()), maxHeight = side.roundToInt()))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place(IntOffset(x.roundToInt(), (geo.room + (side - p.height) / 2).roundToInt())) }
            })
        }
    }
}

/** The ring's last place and the place a glide set out from, with the paths it is drawn with, made once. */
private class Ring {
    var last: Rect? = null
    var from: Rect? = null
    private val path = Path()
    private val part = Path()
    private val measure = PathMeasure()

    /** Round the tile at `tile`, `drawn` of its length from twelve o'clock, clockwise. */
    fun draw(scope: DrawScope, tile: Rect, drawn: Float) = with(scope) {
        val line = DS.FlatStyle.ring.toPx()
        val out = DS.FlatStyle.ringGap.toPx() + line / 2
        val r = DS.FlatStyle.radius.toPx() + out
        val box = tile.inflate(out)
        if (drawn >= 1f) {
            drawRoundRect(DS.FlatStyle.ringInk, box.topLeft, box.size, CornerRadius(r), style = Stroke(line))
            return
        }
        if (drawn <= 0f) return
        path.rewind()
        path.moveTo(box.center.x, box.top)
        path.lineTo(box.right - r, box.top)
        path.arcTo(Rect(box.right - 2 * r, box.top, box.right, box.top + 2 * r), -90f, 90f, false)
        path.lineTo(box.right, box.bottom - r)
        path.arcTo(Rect(box.right - 2 * r, box.bottom - 2 * r, box.right, box.bottom), 0f, 90f, false)
        path.lineTo(box.left + r, box.bottom)
        path.arcTo(Rect(box.left, box.bottom - 2 * r, box.left + 2 * r, box.bottom), 90f, 90f, false)
        path.lineTo(box.left, box.top + r)
        path.arcTo(Rect(box.left, box.top, box.left + 2 * r, box.top + 2 * r), 180f, 90f, false)
        path.close()
        measure.setPath(path, false)
        part.rewind()
        measure.getSegment(0f, measure.length * drawn, part, true)
        drawPath(part, DS.FlatStyle.ringInk, style = Stroke(line))
    }
}

/**
 * One of the strip's items: its face square at the strip's tile, the chosen one at the side the strip's height leaves,
 * the others grown in from nothing as `unfold` rises, their number under them. Folded, the others take no room and say
 * nothing.
 */
@Composable
private fun Tile(
    i: Int,
    chosen: Boolean,
    unfold: Unfold,
    open: Boolean,
    geometry: FlatGeometry,
    tapped: () -> Unit,
    held: ((Rect) -> Unit)?,
    released: () -> Unit,
    name: String? = null,
    face: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(1f) }
    var placed by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val noneHelp = stringResource(R.string.flat_none_tile)
    val help = if (name == null) noneHelp else stringResource(R.string.photo_named, i + 1, bare(name))
    val said = if (open || chosen) Modifier.semantics {
        contentDescription = help
        selected = chosen
    } else Modifier.clearAndSetSemantics {}
    Layout(
        content = {
            Box(
                Modifier
                    .onPlaced { placed = it }
                    .graphicsLayer {
                        scaleX = press.value
                        scaleY = press.value
                    }
                    .pointerInput(i, held != null) {
                        detectTapGestures(
                            onPress = {
                                scope.launch { press.animateTo(DS.FlatStyle.pressed, DS.Motion.REVEAL.spec()) }
                                tryAwaitRelease()
                                scope.launch { press.animateTo(1f, DS.Motion.POP.spec()) }
                                // A peek ends where it began, as the finger lifts.
                                released()
                            },
                            onLongPress = held?.let { h ->
                                { _ ->
                                    val at = placed
                                    if (at != null) h(Rect(at.positionInWindow(), Size(at.size.width.toFloat(), at.size.height.toFloat())))
                                }
                            },
                            onTap = { tapped() },
                        )
                    }
                    .then(said),
            ) { face() }
            Label(if (name == null) "" else (i + 1).toString(), role = TextRole.MICRO, tone = if (chosen) Tone.PRIMARY else Tone.TERTIARY, centred = true)
        },
        modifier = Modifier.fillMaxHeight(),
    ) { measurables, constraints ->
        val geo = geometry
        val u = unfold.value
        val height = constraints.maxHeight
        val side = if (chosen) geo.chosen(height, u) else u * geo.tile
        val made = if (chosen) side else geo.tile
        val face = measurables[0].measure(Constraints.fixed(made.roundToInt(), made.roundToInt()))
        val number = measurables[1].measure(Constraints(maxWidth = max(0, side.roundToInt())))
        val width = (side + u * geo.gap).roundToInt()
        layout(width, height) {
            face.placeWithLayer(0, geo.room.roundToInt()) {
                if (!chosen) {
                    scaleX = u
                    scaleY = u
                    alpha = u
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
            val y = geo.room + side + DS.FlatStyle.numberGap.toPx()
            number.placeWithLayer(((side - number.width) / 2).roundToInt(), y.roundToInt()) { alpha = u }
        }
    }
}

/** A photo's tile: the frame whole on the well, its corners the thumbnail's, the well standing in until it is drawn. */
@Composable
private fun Photo(m: RollModel, i: Int) {
    val tile = m.tiles[i]
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(DS.FlatStyle.radius)).background(DS.FlatStyle.well)) {
        Crossfade(tile, Modifier.fillMaxSize(), tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing), label = "tile") { t ->
            if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else Box(Modifier.fillMaxSize().background(DS.Colour.skeleton))
        }
    }
}

/** None: a dashed outline round nothing, a slashed circle and the word. */
@Composable
private fun None() {
    Column(
        Modifier.fillMaxSize().drawBehind {
            val line = DS.FlatStyle.dashStroke.toPx()
            val r = DS.FlatStyle.radius.toPx()
            drawRoundRect(
                DS.FlatStyle.dashInk,
                Offset(line / 2, line / 2),
                Size(size.width - line, size.height - line),
                CornerRadius(r),
                style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DS.FlatStyle.dash.toPx(), DS.FlatStyle.dashGap.toPx()))),
            )
        },
        verticalArrangement = Arranged.linesCentred,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.none, Modifier.size(DS.FlatStyle.noneGlyph), DS.Ink.secondary)
        Label(stringResource(R.string.no_flat), role = TextRole.MICRO, tone = Tone.SECONDARY)
    }
}

/** What ONI did with the flat-field, the file it took and where it lies in the roll, and the key to change it. */
@Composable
private fun Found(m: RollModel, i: Int, name: String, change: () -> Unit, modifier: Modifier) {
    val source = when (m.prep.choice.source) {
        FlatSource.NAME -> R.string.flat_found_name
        FlatSource.KEPT -> R.string.flat_found_kept
        FlatSource.USER -> R.string.flat_found_user
    }
    Column(modifier) {
        Label(stringResource(source), role = TextRole.BODY, weight = FontWeight.Medium)
        Row {
            Label(bare(name), Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            Label(" · " + stringResource(R.string.photo_n, i + 1), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        }
        Box(Modifier.heightIn(min = DS.FlatStyle.key).clickable(onClick = change), contentAlignment = Alignment.CenterStart) {
            Label(stringResource(R.string.flat_change), role = TextRole.BODY, weight = FontWeight.SemiBold)
        }
    }
}

/**
 * The line under the strip, which comes in with it: what leaving the flat-field out does, that none was found, or
 * the file taken. A new line hands over to the last.
 */
@Composable
internal fun FlatLine(m: RollModel, unfold: Unfold, modifier: Modifier = Modifier) {
    val flat = m.flat
    val text = when {
        flat == null && m.prep.choice.source == FlatSource.NAME -> stringResource(R.string.flat_none_found)
        flat == null -> stringResource(R.string.flat_without)
        else -> bare(m.roll?.photos?.getOrNull(flat) ?: "")
    }
    Crossfade(
        text,
        modifier.layout { measurable, constraints ->
            val u = unfold.value
            val p = measurable.measure(constraints)
            val top = DS.Space.xs.toPx()
            layout(p.width, ((p.height + top) * u).roundToInt()) { p.placeWithLayer(0, top.roundToInt()) { alpha = u } }
        },
        tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing),
        label = "line",
    ) { Label(it, role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true) }
}

/** The flat-field's caption in plain words, its trade name a quiet tag beside it. */
@Composable
internal fun FlatHead(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arranged.inline, verticalAlignment = Alignment.CenterVertically) {
        Label(stringResource(R.string.flat_caption), Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        Box(
            Modifier.height(DS.FlatStyle.tagHeight)
                .border(DS.Stroke.hairline, DS.FlatStyle.tagEdge, RoundedCornerShape(DS.FlatStyle.tagHeight / 2))
                .padding(horizontal = DS.FlatStyle.tagPad),
            contentAlignment = Alignment.Center,
        ) { Label(stringResource(R.string.flat_tag), role = TextRole.MICRO, tone = Tone.TERTIARY) }
    }
}

/**
 * A held photo over everything: the ground dimmed under it, the photo grown from its tile to most of the window, its
 * file and number under it; let go, it shrinks back. It never chooses.
 */
@Composable
internal fun PeekLayer(m: RollModel, peeking: Peeking) {
    val peek = peeking.shown ?: return
    val name = m.roll?.photos?.getOrNull(peek.index) ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    val grow = peeking.grow
    Box(Modifier.fillMaxSize().onPlaced { origin = it.positionInWindow() }) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = grow.value }.background(DS.FlatStyle.peekScrim))
        val tile = m.tiles[peek.index]
        Layout(
            content = {
                Box(
                    Modifier.graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(lerp(DS.FlatStyle.radius.toPx(), DS.FlatStyle.peekRadius.toPx(), grow.value))
                    }.background(DS.FlatStyle.well),
                ) { if (tile != null) Image(tile, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                Row(Modifier.graphicsLayer { alpha = grow.value }) {
                    Label(bare(name), Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.SECONDARY)
                    Label(" · " + stringResource(R.string.photo_n, peek.index + 1), role = TextRole.CAPTION, tone = Tone.SECONDARY)
                }
            },
        ) { measurables, constraints ->
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val aspect = tile?.let { it.width.toFloat() / it.height } ?: 1f
            var tw = w * DS.FlatStyle.peekWidth
            var th = tw / aspect
            if (th > h * DS.FlatStyle.peekHeight) {
                th = h * DS.FlatStyle.peekHeight
                tw = th * aspect
            }
            val target = Rect(Offset((w - tw) / 2, (h - th) / 2), Size(tw, th))
            val from = peek.from.translate(-origin)
            val at = lerp(from, target, grow.value)
            val image = measurables[0].measure(Constraints.fixed(at.width.roundToInt(), at.height.roundToInt()))
            val words = measurables[1].measure(Constraints(maxWidth = tw.roundToInt()))
            layout(constraints.maxWidth, constraints.maxHeight) {
                image.place(at.left.roundToInt(), at.top.roundToInt())
                words.place(((w - words.width) / 2).roundToInt(), (target.bottom + DS.Space.m.toPx()).roundToInt())
            }
        }
    }
}
