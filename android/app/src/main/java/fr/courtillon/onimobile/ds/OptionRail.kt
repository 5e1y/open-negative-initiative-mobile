package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs

/** How far a rail leans to its next stop, −1 to 1: the finger's place past detent `seat`, whole where the next is crossed. */
fun railDrift(pos: Float, seat: Int, hold: Float): Float = ((pos - seat) / (0.5f + hold)).coerceIn(-1f, 1f)

/** How far a rail gives past its first or last stop, in dp, signed as the push: a share of it, capped. */
fun railOvershoot(pos: Float, lo: Float, hi: Float, detent: Float): Float {
    val past = when {
        pos > hi -> pos - hi
        pos < lo -> pos - lo
        else -> 0f
    }
    return (past * detent * RailStyle.rubber).coerceIn(-RailStyle.rubberMax.value, RailStyle.rubberMax.value)
}

/**
 * The row's shift under the well: against the lean, a share of the way to the neighbour `before` or `after` it (their
 * centres' distance, none at an end), then `give` past an end.
 */
fun railShift(drift: Float, before: Float, after: Float, give: Float): Float =
    -drift * (if (drift > 0f) after else before) * RailStyle.follow - give

/** How lit name `i` stands, 0 aside to 1 in the well: the one leaned to rises whole, the well's own gives a little. */
fun railLit(i: Int, at: Int, drift: Float): Float {
    val lean = abs(drift)
    return when {
        i == at -> 1f - lean * (1f - RailStyle.far) / (1f - RailStyle.near)
        lean > 0f && i == at + (if (drift > 0f) 1 else -1) -> lean
        else -> 0f
    }
}

/** Where the row was last drawn, so a stop crossed or picked is sprung to from there, never jumped to. */
private class Seat(var at: Int, count: Int) {
    /** The row's shift off its stop and each name's light as last drawn, and as they stood when the stop changed. */
    var shift = 0f
    val lit = FloatArray(count)
    val from = FloatArray(count)
    var jump = 0f
    /** The way from where the stop changed to its rest, 0 to 1, and each change counted. */
    val settle = mutableFloatStateOf(1f)
    val crossed = mutableIntStateOf(0)
}

/**
 * A choice among names as a picker: a well that stays put, the names sliding through it. Stop `at` lies in the well,
 * none before the first where it is negative; the row leans by `drift` and gives by `overshoot` dp under a hand
 * elsewhere, and springs to a stop as it changes. A tap on a neighbour picks it.
 */
@Composable
fun OptionRail(
    names: List<String>,
    at: Int,
    drift: () -> Float,
    overshoot: () -> Float,
    enabled: Boolean,
    picked: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHaptics.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.VALUE)
    val gap = with(density) { RailStyle.gap.toPx() }
    val pad = with(density) { RailStyle.wellPad.toPx() }
    // Each name at its own width, measured once: the well's width and the row's stops hang on them.
    val widths = remember(names, density, style) {
        val most = with(density) { RailStyle.maxName.roundToPx() }
        names.map { measurer.measure(it, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = most)).size.width }
    }
    val centres = remember(widths, gap) {
        var x = 0f
        FloatArray(widths.size) { i -> (x + (widths[i] + gap) / 2).also { x += widths[i] + gap } }
    }
    // The stop before the first name is an empty well's width away.
    val centre = { i: Int -> if (i < 0) -(pad + gap) / 2 else centres.getOrElse(i) { 0f } }
    val lead = { stop: Int ->
        val before = if (stop > 0) centre(stop) - centre(stop - 1) else 0f
        val after = if (stop < names.lastIndex) centre(stop + 1) - centre(stop) else 0f
        railShift(drift(), before, after, overshoot() * density.density)
    }
    val seat = remember(names) { Seat(at, names.size) }
    SideEffect {
        if (seat.at != at) {
            // Seen from the new stop the row still stands where it was drawn, and each name as lit.
            seat.jump = centre(at) - centre(seat.at) + seat.shift - lead(at)
            seat.lit.copyInto(seat.from)
            seat.at = at
            seat.settle.floatValue = 0f
            seat.crossed.intValue++
        }
    }
    val crossed = seat.crossed.intValue
    LaunchedEffect(seat, crossed) {
        if (crossed == 0) return@LaunchedEffect
        animate(seat.settle.floatValue, 1f, animationSpec = spring(TurnMotion.revealDamping, TurnMotion.revealStiffness)) { v, _ -> seat.settle.floatValue = v }
    }
    val wide by animateDpAsState(
        with(density) { ((widths.getOrNull(at) ?: 0) + pad).toDp() },
        spring(TurnMotion.revealDamping, TurnMotion.revealStiffness, Dp.VisibilityThreshold),
        label = "well",
    )
    // A name aside keeps the tertiary ink's share of the primary's.
    val dim = DS.Ink.tertiary.alpha / DS.Ink.primary.alpha
    Box(
        modifier
            .fillMaxWidth()
            .height(RailStyle.band)
            .alpha(if (enabled) 1f else DS.State.disabled)
            .drawBehind { if (names.size > 2) dots(names.size, at, rtl) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(wide).height(RailStyle.well).hollow(RailStyle.well / 2))
        Box(
            Modifier
                .matchParentSize()
                // The names fade out toward each end, never cut.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val edge = (RailStyle.fade.toPx() / size.width).coerceAtMost(0.5f)
                    val mask = Brush.horizontalGradient(0f to Color.Transparent, edge to Color.Black, 1f - edge to Color.Black, 1f to Color.Transparent)
                    onDrawWithContent {
                        drawContent()
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                },
        ) {
            Row(
                Modifier
                    .fillMaxSize()
                    // The row alone moves, in its layer: a lean redraws nothing.
                    .graphicsLayer {
                        val shift = seat.jump * (1f - seat.settle.floatValue) + lead(at)
                        seat.shift = shift
                        val x = size.width / 2 - centre(at) + shift
                        translationX = if (rtl) -x else x
                    }
                    .wrapContentWidth(Alignment.Start, unbounded = true),
            ) {
                names.forEachIndexed { i, name ->
                    Box(
                        Modifier
                            .width(with(density) { (widths[i] + gap).toDp() })
                            .fillMaxHeight()
                            .graphicsLayer {
                                val live = railLit(i, at, drift())
                                val lit = seat.from[i] + (live - seat.from[i]) * seat.settle.floatValue
                                seat.lit[i] = lit
                                val scale = RailStyle.near + (1f - RailStyle.near) * lit
                                scaleX = scale
                                scaleY = scale
                                alpha = dim + (1f - dim) * lit
                            }
                            .semantics {
                                role = Role.Tab
                                selected = i == at
                                contentDescription = name
                            }
                            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled && i != at) {
                                haptics.tick()
                                picked(i)
                            },
                        contentAlignment = Alignment.Center,
                    ) { Label(name, Modifier.widthIn(max = RailStyle.maxName), role = TextRole.VALUE) }
                }
            }
        }
    }
}

/** A dot a stop, centred under the well: the one taken in the primary ink. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.dots(count: Int, at: Int, rtl: Boolean) {
    val dot = RailStyle.dot.toPx()
    val pitch = dot + RailStyle.dotGap.toPx()
    val first = (size.width - (count - 1) * pitch) / 2
    val y = size.height - RailStyle.dotLift.toPx()
    for (i in 0 until count) {
        val place = if (rtl) count - 1 - i else i
        drawCircle(if (i == at) DS.Ink.primary else RailStyle.dotInk, dot / 2, Offset(first + place * pitch, y))
    }
}
