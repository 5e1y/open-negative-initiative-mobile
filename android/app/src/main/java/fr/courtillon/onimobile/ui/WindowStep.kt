package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateSizeAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.centred
import fr.courtillon.onimobile.ds.filmRect
import fr.courtillon.onimobile.roll.Step
import uniffi.oni_mobile_ffi.Film
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.LocalContext
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.InlineNotice
import fr.courtillon.onimobile.roll.Ended
import uniffi.oni_mobile_ffi.PrepareFault
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.Counter
import fr.courtillon.onimobile.ds.counterHeight
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.StepHeader
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.Tweens
import fr.courtillon.onimobile.ds.WindowGeometry
import fr.courtillon.onimobile.ds.WindowGrips
import fr.courtillon.onimobile.ds.WindowLook
import fr.courtillon.onimobile.ds.WindowPaths
import fr.courtillon.onimobile.ds.Word
import fr.courtillon.onimobile.ds.fittingLabel
import fr.courtillon.onimobile.ds.measuringWindow
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.rememberWindowGrips
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.windowGrips
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.WindowSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Window
import kotlin.math.max
import kotlin.math.roundToInt

/** What the line under the note says of the window: where it came from, that the hand changed it, or nothing. */
internal enum class Line { ROLL, PREVIOUS, ADJUSTED, NONE }

private fun said(source: WindowSource) = when (source) {
    WindowSource.ROLL -> Line.ROLL
    WindowSource.PREVIOUS -> Line.PREVIOUS
    WindowSource.DEFAULT -> Line.NONE
}

/**
 * The window step's hand and words, shared by its stage and its column whatever their layout: the window's source line,
 * a reset and its undo, the grips. A glide of the window writes where it lands.
 */
@Stable
internal class WindowHand(val m: RollModel, val grips: WindowGrips, private val haptics: Grammar, private val scope: CoroutineScope, private val reduced: Boolean) {
    var line by mutableStateOf(said(m.windowSource))
    /** The window a reset left, offered back for a while. */
    var undo by mutableStateOf<Window?>(null)
    /** Whether a failure's details show over the step. */
    var detailing by mutableStateOf(false)
    private var gliding: Job? = null

    fun glide(to: Window, word: Word) {
        gliding?.cancel()
        gliding = scope.launch {
            val from = m.window
            if (!reduced) Animatable(0f).animateTo(1f, DS.Motion.REVEAL.spec()) { m.window = WindowGeometry.mix(from, to, value) }
            m.adjust(to)
            haptics.play(word)
        }
    }

    fun reset() {
        undo = m.window
        glide(WindowGeometry.default, Word.REST)
    }

    fun undone() {
        undo?.let { glide(it, Word.TICK) }
        undo = null
    }

    /** The first touch of the window is a choice: the line says so, a glide under way stops, the notice goes. */
    fun taken() {
        gliding?.cancel()
        m.notice = false
        line = when {
            undo != null -> Line.NONE
            line == Line.ROLL || line == Line.PREVIOUS -> Line.ADJUSTED
            else -> line
        }
        undo = null
    }
}

@Composable
internal fun rememberWindowHand(m: RollModel): WindowHand {
    val grips = rememberWindowGrips()
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val reduced = reducedMotion()
    val hand = remember(m, grips) { WindowHand(m, grips, haptics, scope, reduced) }
    LaunchedEffect(hand) { snapshotFlow { grips.grip != null }.collect { if (it) hand.taken() } }
    // A hand made on the first step learns where the window came from once the second opens it.
    LaunchedEffect(hand, m.windowSource) { if (hand.undo == null && hand.line != Line.ADJUSTED) hand.line = said(m.windowSource) }
    LaunchedEffect(hand.undo) {
        if (hand.undo == null) return@LaunchedEffect
        delay(DS.WindowStyle.undoMs)
        hand.undo = null
        hand.line = Line.NONE
    }
    return hand
}

/**
 * Prepare's second step, full screen: the measuring window laid on the roll's frames, which pass under it while it
 * stays; one key prepares the roll. `look` forces the window's held look, `detailed` a failure's details, for a picture.
 */
@Composable
fun WindowStep(m: RollModel, look: WindowLook? = null, detailed: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On its side the film and the column are Prepare's two panes, the film held across both steps.
        if (maxWidth > maxHeight) PrepareSide(m, look, detailed) else WindowPage(m, look, detailed)
    }
}

/** The window step upright: its head, the frame under the window, the key at the foot. */
@Composable
internal fun WindowPage(m: RollModel, look: WindowLook? = null, detailed: Boolean = false) {
    val hand = rememberWindowHand(m)
    remember(hand) { hand.detailing = detailed }
    if (hand.detailing && m.ended == Ended.FAILED) EndDetails(m) { hand.detailing = false }
    Column(Modifier.fillMaxSize().safeVertical()) {
        WindowHead(hand, wide = false)
        WindowStage(hand, look, Modifier.weight(1f).fillMaxWidth())
        WindowCommit(m, Modifier.gutters().footKeys())
    }
}

/** The step's head at the gutters: Back and the step, the title, the one-line note, where the window came from. */
@Composable
internal fun WindowHead(hand: WindowHand, wide: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        StepHeader(2, 2, hand.m::backToFilm, Modifier.gutters())
        Label(
            stringResource(R.string.window_title),
            Modifier.gutters().semantics { heading() },
            role = if (wide) TextRole.SCREEN_WIDE else TextRole.SCREEN,
            wrap = true,
        )
        EndNotice(hand)
        Label(
            stringResource(R.string.window_note),
            Modifier.gutters().padding(top = DS.WindowStyle.noteTop),
            role = TextRole.BODY,
            tone = Tone.SECONDARY,
            lines = if (wide) 2 else 1,
        )
        SourceLine(hand.line, hand.undo != null, hand::reset, hand::undone)
    }
}

/**
 * How the last Prepare ended, between the title and the note: a stop leaves after a while, a failure stays until the
 * window is taken, a frame stepped or its close key.
 */
@Composable
private fun EndNotice(hand: WindowHand) {
    val m = hand.m
    var said by remember { mutableStateOf(m.ended) }
    var kind by remember { mutableStateOf(m.endedKind) }
    if (m.ended != null) {
        said = m.ended
        kind = m.endedKind
    }
    LaunchedEffect(m.notice, m.ended) {
        if (!m.notice || m.ended != Ended.STOPPED) return@LaunchedEffect
        delay(DS.InlineNoticeStyle.lifeMs)
        m.notice = false
    }
    val failed = said == Ended.FAILED
    val unwritten = kind == PrepareFault.UNWRITTEN
    InlineNotice(
        shown = m.notice && m.ended != null,
        text = stringResource(
            when {
                !failed -> R.string.prep_stopped
                unwritten -> R.string.prep_unwritten
                else -> R.string.prep_failed
            },
        ),
        onGone = { m.notice = false },
        modifier = Modifier.gutters(),
        padding = PaddingValues(top = DS.InlineNoticeStyle.above),
        hint = if (!failed) null else stringResource(if (unwritten) R.string.prep_unwritten_hint else R.string.prep_failed_hint),
        action = if (failed) stringResource(R.string.details) else null,
        onAction = { hand.detailing = true },
    )
}

/** A failure's details: the engine's own words, and its log to share; a stand-in for the trouble card. */
@Composable
internal fun EndDetails(m: RollModel, closed: () -> Unit) {
    val context = LocalContext.current
    val title = stringResource(if (m.endedKind == PrepareFault.UNWRITTEN) R.string.prep_unwritten else R.string.prep_failed)
    Dialog(title, m.endedWhy, closed) {
        Button(stringResource(R.string.share_log), kind = ButtonKind.KEYCAP) { shareLog(context) }
        Button(stringResource(R.string.close), clicked = closed)
    }
}

/** The step's words over its key, the column beside the film on a phone on its side. */
@Composable
internal fun WindowColumn(hand: WindowHand, modifier: Modifier = Modifier) {
    PaneColumn(
        head = {},
        foot = {
            Box(Modifier.fillMaxWidth().gutters().footKeys(under = true), contentAlignment = Alignment.CenterEnd) {
                WindowCommit(hand.m, Modifier.widthIn(max = DS.PaneStyle.keyMax))
            }
        },
        modifier = modifier,
    ) { WindowHead(hand, wide = true) }
}

/** The frame with the window over it, its counter under it, in the room given. */
@Composable
private fun FrameCounter(hand: WindowHand) {
    val m = hand.m
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(m.frameLoading) {
        slow = false
        if (!m.frameLoading) return@LaunchedEffect
        delay(DS.WindowStyle.readingMs)
        slow = true
    }
    val photos = m.roll?.photos?.indices?.filter { it != m.flat }.orEmpty()
    val caption = stringResource(
        when {
            m.frameFailed -> R.string.unreadable_frame
            slow -> R.string.reading
            else -> R.string.raw_preview
        },
    )
    Counter(max(1, photos.indexOf(m.shown) + 1), max(1, photos.size), caption, { m.showFrame(it) })
}

/** The window step's frame, its window and its counter, in the room given. */
@Composable
internal fun WindowStage(hand: WindowHand, look: WindowLook?, modifier: Modifier = Modifier) {
    FilmStage(hand, look, 1f, true, modifier) { FrameCounter(hand) }
}

/**
 * Prepare's film on a phone on its side, alive across both steps: the frame stays where it is, the window fading onto
 * it on the second step, the roll's name and count under it on the first giving way to the counter.
 */
@Composable
internal fun PrepareFilm(hand: WindowHand, look: WindowLook? = null, modifier: Modifier = Modifier) {
    val m = hand.m
    val onWindow = m.step != Step.FILM
    val reduced = reducedMotion()
    val shown by animateFloatAsState(if (onWindow) 1f else 0f, if (reduced) snap() else tween(DS.PaneStyle.windowMs), label = "window")
    FilmStage(hand, look, shown, onWindow, modifier.fillMaxSize()) {
        Crossfade(onWindow, animationSpec = if (reduced) snap() else Tweens.handover(), label = "band") { window ->
            if (window) FrameCounter(hand) else RollLine(m)
        }
    }
}

/** The roll under its film on the first step: its folder's name, shortened first, and its count of photos kept. */
@Composable
private fun RollLine(m: RollModel) {
    val roll = m.roll ?: return
    val count = roll.photos.indices.count { it != m.flat }
    Row(Modifier.gutters(), verticalAlignment = Alignment.CenterVertically) {
        Label(roll.name, Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        Label(stringResource(R.string.dot_between) + pluralStringResource(R.plurals.photos, count, count), role = TextRole.CAPTION, tone = Tone.SECONDARY)
    }
}

/**
 * The frame and its band centred as one in the room given, the frame as large as the room allows at its shape; the
 * window over it at `window`'s opacity, taken anywhere in the room while `live`, so a handle on the edge is reached.
 */
@Composable
private fun FilmStage(hand: WindowHand, look: WindowLook?, window: Float, live: Boolean, modifier: Modifier, band: @Composable () -> Unit) {
    val m = hand.m
    val reduced = reducedMotion()
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val edge = with(density) { DS.Touch.edge.toPx() }
        val below = with(density) { (DS.Touch.edge + counterHeight()).toPx() }
        val pane = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val fit = filmRect(pane, m.frameAspect, 1f, edge, below).size
        val size by animateSizeAsState(fit, if (reduced) snap() else DS.Motion.REVEAL.spec(), label = "frame")
        // On whole pixels, so the frame, its veil and the window's border meet exactly.
        val picture = centred(pane, size, below)
        val bw = pane.width
        FrameStage(m.frame, m.film == Film.MONOCHROME, Modifier.placed(picture))
        if (window > 0f) WindowLayer(m, hand.grips, look, picture, hand::reset, window, live)
        Box(Modifier.placed(Rect(0f, picture.bottom + edge, bw, picture.bottom + below)), contentAlignment = Alignment.Center) { band() }
    }
}

/** Laid at `r` in its parent's pixels, at its size. */
private fun Modifier.placed(r: Rect) = layout { measurable, _ ->
    val w = max(0, r.width.roundToInt())
    val h = max(0, r.height.roundToInt())
    val p = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { p.place(r.left.roundToInt(), r.top.roundToInt()) }
}

/**
 * The window over `picture` at `shown`'s opacity and, while `live`, the hand on it and what it says to a screen reader
 * with its three actions.
 */
@Composable
private fun WindowLayer(m: RollModel, grips: WindowGrips, look: WindowLook?, picture: Rect, reset: () -> Unit, shown: Float, live: Boolean) {
    val paths = remember { WindowPaths() }
    val w = m.window
    val spoken = stringResource(R.string.window_desc, (w.width * 100).roundToInt(), (w.height * 100).roundToInt())
    val enlarge = stringResource(R.string.window_enlarge)
    val shrink = stringResource(R.string.window_shrink)
    val resetting = stringResource(R.string.window_reset)
    val hand = if (!live) Modifier else Modifier
        .windowGrips(grips, { m.window }, { picture }) { m.adjust(it) }
        .semantics {
                contentDescription = spoken
                customActions = listOf(
                    CustomAccessibilityAction(enlarge) { m.adjust(WindowGeometry.grown(m.window, DS.WindowStyle.nudge)); true },
                    CustomAccessibilityAction(shrink) { m.adjust(WindowGeometry.grown(m.window, -DS.WindowStyle.nudge)); true },
                    CustomAccessibilityAction(resetting) { reset(); true },
                )
            }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown }.then(hand)) {
        measuringWindow(picture, WindowGeometry.rect(picture, m.window), paths, look ?: grips.look)
    }
}

/**
 * The frame shown, the one before kept under it while the new one fades in, so the picture is never emptied; before any
 * frame is read, the raised ground at the frame's place.
 */
@Composable
private fun FrameStage(frame: ImageBitmap?, grey: Boolean, modifier: Modifier) {
    val reduced = reducedMotion()
    // A black-and-white film is felt at once: the frame loses its colour, and finds it again, the same in both steps.
    val saturation by animateFloatAsState(if (grey) 0f else 1f, if (reduced) snap() else tween(DS.PaneStyle.tintMs), label = "tint")
    val tint = if (saturation >= 1f) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
    var shown by remember { mutableStateOf(frame) }
    var leaving by remember { mutableStateOf<ImageBitmap?>(null) }
    val arriving = remember { Animatable(1f) }
    LaunchedEffect(frame) {
        if (frame == null || frame === shown) return@LaunchedEffect
        if (reduced || shown == null) {
            shown = frame
            return@LaunchedEffect
        }
        arriving.snapTo(0f)
        leaving = shown
        shown = frame
        arriving.animateTo(1f, Tweens.handover())
        leaving = null
    }
    Box(modifier) {
        val now = shown
        if (now == null) {
            Box(Modifier.fillMaxSize().background(DS.Colour.raised))
        } else {
            leaving?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = tint) }
            Image(now, null, Modifier.fillMaxSize().graphicsLayer { alpha = arriving.value }, contentScale = ContentScale.Fit, colorFilter = tint)
        }
    }
}

/** Where the window came from, with a key to reset it, or that the hand changed it; an undo for a while after a reset. */
@Composable
private fun SourceLine(line: Line, undoing: Boolean, reset: () -> Unit, undo: () -> Unit) {
    val reduced = reducedMotion()
    var said by remember { mutableStateOf(line) }
    if (line != Line.NONE) said = line
    AnimatedVisibility(
        line != Line.NONE,
        enter = if (reduced) EnterTransition.None else fadeIn(Tweens.fadeIn()) + expandVertically(DS.Motion.SETTLE.spec()),
        exit = if (reduced) ExitTransition.None else fadeOut(Tweens.fadeOut()) + shrinkVertically(DS.Motion.SETTLE.spec()),
    ) {
        Row(Modifier.gutters().height(DS.WindowStyle.sourceLine), verticalAlignment = Alignment.CenterVertically) {
            val words = when (said) {
                Line.ROLL -> R.string.window_from_roll
                Line.PREVIOUS -> R.string.window_from_previous
                else -> R.string.window_adjusted
            }
            Label(stringResource(words), role = TextRole.VALUE, tone = Tone.TERTIARY)
            if (said != Line.ADJUSTED) {
                Label(stringResource(R.string.dot_between), role = TextRole.VALUE, tone = Tone.TERTIARY)
                ResetKey(undoing, reset, undo)
            }
        }
    }
}

/** The line's key: Reset, then Undo while a reset can still be taken back; its touch a thumb's height over the line's. */
@Composable
private fun ResetKey(undoing: Boolean, reset: () -> Unit, undo: () -> Unit) {
    AnimatedContent(undoing, transitionSpec = { fadeIn(Tweens.handover()) togetherWith fadeOut(Tweens.handover()) }, label = "key") { back ->
        Box(
            Modifier
                .requiredHeight(DS.Touch.target)
                .clickable(remember { MutableInteractionSource() }, null) { if (back) undo() else reset() },
            contentAlignment = Alignment.Center,
        ) {
            Label(stringResource(if (back) R.string.undo else R.string.reset), role = TextRole.VALUE, weight = DS.Type.strong)
        }
    }
}

/**
 * The step's one key: Prepare and the count of photos, the short verb where those words would not fit, Try again after a
 * failure; the same key as the first step's Continuer. Before any frame is read it waits faint and takes no press.
 */
@Composable
internal fun WindowCommit(m: RollModel, modifier: Modifier = Modifier) {
    val count = m.roll?.photos?.indices?.count { it != m.flat } ?: 0
    val ready = m.frame != null
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val long = pluralStringResource(R.plurals.prepare_photos, count, count)
        val fitted = fittingLabel(long, stringResource(R.string.prepare_short), textStyle(TextRole.BUTTON), maxWidth - DS.ButtonStyle.padding * 2)
        val label = if (m.retrying) stringResource(R.string.try_again) else fitted
        Button(
            label,
            Modifier.fillMaxWidth().alpha(if (ready) 1f else DS.WindowStyle.waiting),
            kind = ButtonKind.ACCENT,
            working = m.busy,
        ) { if (ready) m.prepare() }
    }
}
