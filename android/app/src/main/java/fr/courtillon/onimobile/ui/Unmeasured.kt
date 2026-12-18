package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.UnmeasuredStyle
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Bounds
import kotlin.math.roundToInt

/** A picture with its colour taken away: an unmeasured photo reads as still to do, not as a photo gone wrong. */
private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The stage while the photo on show was never measured: its tile over the last photo's surface, and the band at its
 * foot with the key that measures it. No gesture edits it; `close` is the open sheet's way out, as on any photo.
 */
@Composable
internal fun BoxScope.Unmeasured(m: RollModel, close: (() -> Unit)?) {
    val at = m.unmeasured
    val haptics = LocalHaptics.current
    // A photo that joined its roll is felt once, whichever way the band then leaves.
    LaunchedEffect(m, haptics) { snapshotFlow { m.joined }.drop(1).collect { haptics.tick() } }
    val nudge = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    if (at != null) StandIn(m, at, close) {
        haptics.refuse()
        scope.launch {
            nudge.animateTo(-1f, tween(DS.Motion.riseMs.toInt()))
            nudge.animateTo(0f, spring(UnmeasuredStyle.popDamping, UnmeasuredStyle.popStiffness))
        }
    }
    val rise = with(LocalDensity.current) { UnmeasuredStyle.rise.roundToPx() }
    AnimatedVisibility(
        at != null,
        Modifier.align(Alignment.BottomCenter),
        enter = fadeIn(tween(DS.Motion.fadeInMs)) + slideInVertically(spring(UnmeasuredStyle.settleDamping, UnmeasuredStyle.settleStiffness)) { rise },
        exit = fadeOut(tween(DS.Motion.fadeOutMs)),
    ) { Band(m) { nudge.value } }
}

/**
 * The unmeasured photo's tile, grey, fitted where the engine lays a photo, on the canvas's own ground: it hides the
 * surface, which still shows the photo left. A drag on it is `refused` once; a tap closes the open sheet.
 */
@Composable
private fun StandIn(m: RollModel, at: Int, close: (() -> Unit)?, refused: () -> Unit) {
    LaunchedEffect(at) { m.load(at) }
    val closing by rememberUpdatedState(close)
    val refuse by rememberUpdatedState(refused)
    val tile = m.tiles[at]
    Box(
        Modifier
            .fillMaxSize()
            .background(DS.Colour.ground)
            .pointerInput(Unit) { detectTapGestures { closing?.invoke() } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var travel = Offset.Zero
                    var told = false
                    do {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull { it.id == down.id }?.let { travel += it.positionChange() }
                        // One drag or one pinch is refused once, however long it goes on.
                        if (!told && (travel.getDistance() > viewConfiguration.touchSlop || event.changes.count { it.pressed } > 1)) {
                            told = true
                            refuse()
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Box(Modifier.within(m.displayed?.stage), contentAlignment = Alignment.Center) {
            if (tile != null) Image(tile, stringResource(R.string.photo_unmeasured, at + 1), Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = grey)
            else Surface(Modifier.fillMaxSize().aspectRatio(UnmeasuredStyle.skeletonAspect), ground = Ground.SKELETON)
        }
    }
}

/** Laid in `stage`, the surface's rectangle the engine fits a photo in, in pixels; the whole box while none is told. */
private fun Modifier.within(stage: Bounds?): Modifier = layout { measurable, constraints ->
    val (w, h) = constraints.maxWidth to constraints.maxHeight
    val left = (stage?.left ?: 0.0).roundToInt().coerceIn(0, w)
    val top = (stage?.top ?: 0.0).roundToInt().coerceIn(0, h)
    val right = (stage?.right ?: w.toDouble()).roundToInt().coerceIn(left, w)
    val bottom = (stage?.bottom ?: h.toDouble()).roundToInt().coerceIn(top, h)
    // A stage told for another surface, with no room in this one, is no stage.
    val whole = right == left || bottom == top
    val placeable = measurable.measure(if (whole) Constraints.fixed(w, h) else Constraints.fixed(right - left, bottom - top))
    layout(w, h) { if (whole) placeable.place(0, 0) else placeable.place(left, top) }
}

/**
 * The band in the readout's place: what the photo is and its one blue key, which measures it with the roll's
 * preparation, or prepares the roll again when it holds no measured photo to take it from. `nudge` lifts it, 0 to -1.
 */
@Composable
private fun Band(m: RollModel, nudge: () -> Float) {
    val donor = m.roll?.prepared?.withIndex()?.any { (i, measured) -> measured && i != m.flat } == true
    // The ring comes only for a measure that lasts: a quick one shows the photo itself first.
    var spinning by remember { mutableStateOf(false) }
    LaunchedEffect(m.measuring) {
        spinning = false
        if (m.measuring) {
            delay(UnmeasuredStyle.spinnerAfterMs)
            spinning = true
        }
    }
    Row(
        Modifier
            .padding(start = UnmeasuredStyle.margin, end = UnmeasuredStyle.margin, bottom = UnmeasuredStyle.lift)
            .graphicsLayer { translationY = nudge() * UnmeasuredStyle.nudge.toPx() }
            .widthIn(max = UnmeasuredStyle.maxWidth)
            .fillMaxWidth()
            .heightIn(min = UnmeasuredStyle.minHeight)
            .veil(UnmeasuredStyle.radius, over = true, float = true)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = UnmeasuredStyle.padding, vertical = UnmeasuredStyle.inset),
        horizontalArrangement = Arrangement.spacedBy(UnmeasuredStyle.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(stringResource(R.string.not_measured_yet), Modifier.weight(1f), role = TextRole.LABEL, wrap = true)
        Box(contentAlignment = Alignment.CenterStart) {
            Button(
                stringResource(if (donor) R.string.measure_photo else R.string.prepare_again),
                icon = if (spinning) blank else null,
                kind = ButtonKind.ACCENT,
                size = ButtonSize.SMALL,
            ) { if (donor) m.measure() else m.startPrepare() }
            // The ring turns in the glyph's place, the key's words unmoved beside it.
            if (spinning) Spinner(Modifier.padding(start = DS.ButtonStyle.smallPadding + (DS.ButtonStyle.icon - UnmeasuredStyle.spinner) / 2))
        }
    }
}

/** A glyph that draws nothing: it keeps a key's glyph room for the ring laid over it. */
private val blank = ImageVector.Builder(defaultWidth = DS.ButtonStyle.icon, defaultHeight = DS.ButtonStyle.icon, viewportWidth = 1f, viewportHeight = 1f).build()

/** An open ring turning while the engine measures, in the ink of a filled key's words. */
@Composable
private fun Spinner(modifier: Modifier) {
    val turn by rememberInfiniteTransition(label = "measuring")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(UnmeasuredStyle.spinnerTurnMs, easing = LinearEasing)), label = "turn")
    Canvas(modifier.size(UnmeasuredStyle.spinner)) {
        val line = UnmeasuredStyle.spinnerStroke.toPx()
        drawArc(
            DS.Ink.onFill, turn, UnmeasuredStyle.spinnerSweep, useCenter = false,
            topLeft = Offset(line / 2, line / 2),
            size = androidx.compose.ui.geometry.Size(size.width - line, size.height - line),
            style = Stroke(line, cap = StrokeCap.Round),
        )
    }
}

/**
 * A strip tile's picture: grey and faded while its photo is `todo`, and kept so once it is measured until its own tile
 * lands, which then crossfades over it.
 */
@Composable
internal fun StripPicture(tile: ImageBitmap, todo: Boolean, index: Int) {
    val last = remember { arrayOfNulls<ImageBitmap>(1) }
    SideEffect { if (todo) last[0] = tile }
    val stale = todo || tile === last[0]
    val faded by animateFloatAsState(if (stale) 1f else 0f, tween(UnmeasuredStyle.tileInMs), label = "measured")
    if (faded < 1f) Image(tile, null, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - faded }, contentScale = ContentScale.Fit)
    if (faded > 0f) Image(
        last[0] ?: tile,
        if (todo) stringResource(R.string.photo_unmeasured, index + 1) else null,
        Modifier.fillMaxSize().graphicsLayer { alpha = faded * UnmeasuredStyle.tileAlpha },
        contentScale = ContentScale.Fit,
        colorFilter = grey,
    )
}

/**
 * The hollow dot of a photo still to measure, a step out from its tile: under it in the strip's row, on the photo's
 * side in its column, inside the room the strip keeps free. `shown` is its opacity as it comes and goes.
 */
internal fun Modifier.unmeasuredDot(vertical: Boolean, shown: () -> Float): Modifier = drawWithContent {
    drawContent()
    val alpha = shown()
    if (alpha <= 0f) return@drawWithContent
    val line = UnmeasuredStyle.dotRing.toPx()
    val out = UnmeasuredStyle.dotGap.toPx() + UnmeasuredStyle.dot.toPx() / 2
    val centre = if (vertical) Offset(-out, size.height / 2) else Offset(size.width / 2, size.height + out)
    drawCircle(UnmeasuredStyle.dotInk, (UnmeasuredStyle.dot.toPx() - line) / 2, centre, alpha, Stroke(line))
}

/** How much of its dot a strip tile shows: whole while its photo is to measure and not the one ringed, gone in a fade. */
@Composable
internal fun dotShown(todo: Boolean, ringed: Boolean): () -> Float {
    val shown = animateFloatAsState(if (todo && !ringed) 1f else 0f, tween(UnmeasuredStyle.dotOutMs), label = "dot")
    return { shown.value }
}
