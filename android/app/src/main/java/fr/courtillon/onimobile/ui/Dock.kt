package fr.courtillon.onimobile.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.zIndex
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.*
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** What the island holds on a phone on its side: the whole panel, Export, or the film base's request. */
internal enum class Dock { SETTINGS, EXPORT, BASE }

/** The island's mode: Export before Settings before the base's request, and none when nothing asks for it. */
internal fun dockMode(exporting: Boolean, listing: Boolean, awaitingBase: Boolean): Dock? = when {
    exporting -> Dock.EXPORT
    listing -> Dock.SETTINGS
    awaitingBase -> Dock.BASE
    else -> null
}

/** The island's width in a window `windowWidth` wide: the narrow one on a small phone, so the photo keeps its room. */
internal fun dockWidth(windowWidth: Dp): Dp = if (windowWidth < DockStyle.narrowBelow) DockStyle.narrowWidth else DockStyle.width

/** What of the stage the island covers, in pixels: from `gap` before its leading edge to the stage's far edge. */
internal fun dockInset(stageRight: Float, islandLeft: Float, gap: Float): Float = max(0f, stageRight - (islandLeft - gap))

/** What Export writes, chosen in its sheet or its island and kept across the phone's turn. */
@Stable
internal class ExportChoice {
    var jpeg by mutableStateOf(true)
    var roll by mutableStateOf(false)
}

/** What of the stage's end is covered, in pixels, read as the layout runs, and whether what covers it rests. */
@Stable
internal class Aside(val px: () -> Float, val settled: () -> Boolean)

/** Room kept at the end for what `aside` covers, taken as the layout runs: a moving island composes nothing again. */
internal fun Modifier.clear(aside: Aside?): Modifier = if (aside == null) this else layout { measurable, constraints ->
    val px = aside.px().roundToInt().coerceIn(0, constraints.maxWidth)
    val placeable = measurable.measure(constraints.offset(horizontal = -px))
    layout(constraints.constrainWidth(placeable.width + px), placeable.height) { placeable.placeRelative(0, 0) }
}

/** Every touch kept from what lies inside while `on`. */
internal fun Modifier.locked(on: Boolean): Modifier = if (!on) this else pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/**
 * Where the island stands: its lift from the screen's end and what of the stage it then covers. Its slot and the strip
 * tell their widths as they are measured, both before the stage, so the photo is laid right from the first frame.
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class DockPlace(open: Boolean, window: Dp, density: Density) {
    val width = dockWidth(window)
    private val row = with(density) { window.toPx() }
    private val gap = with(density) { DockStyle.photoGap.toPx() }
    /** How far it slides: closed, its leading edge stands on the screen's end. */
    val travel = with(density) { (width + DockStyle.margin).toPx() }
    val lift = Lift(if (open) Rest.OPEN else Rest.CLOSED, { with(density) { DockStyle.closeFling.toPx() } }, share = DockStyle.closeShare).apply {
        state.updateAnchors(DraggableAnchors {
            Rest.CLOSED at 0f
            Rest.OPEN at travel
        })
    }
    /** The title row's drags, and whether one moved the island since a key last did. */
    val drags = MutableInteractionSource()
    var dragged = false
    /** Bumped when a drag shut it, so a mode that could not be put away brings it back. */
    var shut by mutableIntStateOf(0)
    var room by mutableFloatStateOf(row)
    var strip by mutableFloatStateOf(0f)
    val aside = Aside({ dockInset(row - strip, room - lift.offset, gap) }, { lift.settled })
    /** Whether any of it is in view. */
    val out by derivedStateOf { lift.offset > 0f }
}

/**
 * The island's place in a window `window` wide, open at once when a mode is already on (the phone turned on its side).
 * Keys and a request's end move it on the sheet's spring; dragged shut, `shut` puts away what it showed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberDockPlace(open: Boolean, window: Dp, shut: () -> Unit): DockPlace {
    val density = LocalDensity.current
    val place = remember(density, window) { DockPlace(open, window, density) }
    val closed by rememberUpdatedState(shut)
    LaunchedEffect(place, open, place.shut) {
        place.dragged = false
        place.lift.state.animateTo(if (open) Rest.OPEN else Rest.CLOSED)
    }
    LaunchedEffect(place) {
        launch { place.drags.interactions.collect { if (it is DragInteraction.Start) place.dragged = true } }
        snapshotFlow { place.lift.state.settledValue }.collect { at ->
            if (at == Rest.CLOSED && place.dragged) {
                closed()
                place.shut++
            }
        }
    }
    return place
}

/**
 * The strip under the island: kept composed, so its gate holds, yet out of sight and out of the hand until the island
 * has left; its width told to `place`.
 */
@Composable
internal fun Modifier.under(place: DockPlace, open: Boolean): Modifier {
    val hidden = open || place.out
    val shown by animateFloatAsState(if (hidden) 0f else 1f, tween(if (hidden) DS.Motion.fadeOutMs else DS.Motion.fadeInMs), label = "strip")
    return onSizeChanged { place.strip = it.width.toFloat() }.graphicsLayer { alpha = shown }.locked(hidden)
}

/**
 * The island over the stage's end: the roll's frames along its top, then `mode`'s title and content, one fading into
 * the next. It slides in from the screen's end on `place`'s lift; `close` puts its mode away, when it can be.
 */
@Composable
internal fun DockIsland(m: RollModel, hand: Hand, place: DockPlace, mode: Dock?, panel: LazyListState, choice: ExportChoice, close: (() -> Unit)?) {
    // What it last showed stays in it while it slides away.
    var last by remember { mutableStateOf(mode) }
    SideEffect { if (mode != null) last = mode }
    val shown = mode ?: last
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Laid before the row it lies over, so the stage knows the island's room as it is measured.
    Box(
        Modifier
            .zIndex(1f)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
            .onSizeChanged { place.room = it.width.toFloat() },
        contentAlignment = Alignment.TopEnd,
    ) {
        if (shown == null || (mode == null && !place.out)) return@Box
        Column(
            Modifier
                .padding(top = DockStyle.margin, end = DockStyle.margin, bottom = DockStyle.margin)
                .width(place.width)
                .fillMaxHeight()
                .graphicsLayer { translationX = (place.travel - place.lift.offset) * if (rtl) -1f else 1f }
                .veil(DockStyle.radius)
                .clip(RoundedCornerShape(DockStyle.radius))
                // Nothing under the island takes a touch through it.
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            // The island is a raised surface: what it holds lies a step above it, as in a sheet.
            CompositionLocalProvider(LocalGround provides Ground.RAISED) {
                RollRow(m, hand)
                Crossfade(shown, Modifier.weight(1f), tween(DockStyle.modeFadeMs), label = "dock") { at ->
                    Column(Modifier.fillMaxSize()) {
                        TitleRow(m, place, at, live = at == mode, close)
                        when (at) {
                            Dock.SETTINGS -> {
                                // The base's request leads the list while it stands, so the panel never hides it.
                                val base: (@Composable () -> Unit)? = if (m.photo?.awaitingBase == true) ({ BaseCard(m) }) else null
                                PanelBody(m, panel, Modifier.weight(1f), base)
                            }
                            // Its keys pinned under the body that scrolls: the blue one is never below the fold.
                            Dock.EXPORT -> ExportPane(m, Modifier.weight(1f)) { close?.invoke() }
                            Dock.BASE -> BaseCard(m, Modifier.padding(horizontal = DS.SectionStyle.inset))
                        }
                    }
                }
            }
        }
    }
}

/**
 * The roll along the island's top: a frame opens from here and the island stays. No frame changes while an export
 * writes the roll; under a turning hand the strip holds itself.
 */
@Composable
private fun RollRow(m: RollModel, hand: Hand) {
    val held = m.exporting
    val shown by animateFloatAsState(if (held) DS.State.disabled else 1f, tween(if (held) DS.Motion.fadeOutMs else DS.Motion.fadeInMs), label = "roll")
    val look = remember { StripLook(cross = DockStyle.rollTile, print = false) }
    Box(Modifier.fillMaxWidth().height(DockStyle.rollRow).graphicsLayer { alpha = shown }.locked(held), contentAlignment = Alignment.Center) {
        Strip(m, hand, vertical = false, look = look)
    }
}

/**
 * The mode's name and its close key, none for the base's request, which only its own keys end. A drag toward the
 * screen's end follows the finger and shuts the island; nothing else in it moves it, so no slider ever does.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleRow(m: RollModel, place: DockPlace, mode: Dock, live: Boolean, close: (() -> Unit)?) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val loose = live && close != null && m.photo?.awaitingBase != true
    Row(
        Modifier
            .fillMaxWidth()
            .height(DockStyle.titleRow)
            .anchoredDraggable(place.lift.state, reverseDirection = !rtl, orientation = Orientation.Horizontal, enabled = loose, interactionSource = place.drags)
            .padding(start = DS.SectionStyle.inset, end = DS.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val title = when (mode) {
            Dock.SETTINGS -> R.string.settings
            Dock.EXPORT -> R.string.export
            Dock.BASE -> R.string.base_title
        }
        Label(stringResource(title), Modifier.weight(1f), role = TextRole.TITLE)
        if (mode != Dock.BASE) {
            IconButton(Icons.cross, stringResource(R.string.close), Modifier.size(DockStyle.close), size = ButtonSize.SMALL, enabled = live && close != null) { close?.invoke() }
        }
    }
}

/** The film base asked for: what it is for, the key that arms the pick and Skip under it. */
@Composable
internal fun BaseCard(m: RollModel, modifier: Modifier = Modifier) {
    Group(Ground.RAISED, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note))
            Button(stringResource(R.string.pick_base), Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), Modifier.align(Alignment.CenterHorizontally), size = ButtonSize.SMALL) { m.skipBase() }
        }
    }
}

/** A slider's place and the frame it was last shown for, gliding from one frame's value to the next's. */
private class Glide(position: Float, var frame: Int?) {
    val at = Animatable(position)
    var running by mutableStateOf(false)
}

/**
 * A slider's place as the panel shows it: `position` itself, but glided to from the last frame's when `frame`, the
 * photo the panel was laid for, changes. A held knob shows the finger's own place, so no glide runs under a hand.
 */
@Composable
internal fun glided(position: Float, frame: Int?): Float {
    val glide = remember { Glide(position, frame) }
    LaunchedEffect(position, frame) {
        if (frame == glide.frame) glide.at.snapTo(position) else {
            glide.frame = frame
            glide.running = true
            try {
                glide.at.animateTo(position, DS.Spring.chrome)
            } finally {
                glide.running = false
            }
        }
    }
    return if (glide.running || frame != glide.frame) glide.at.value else position
}
