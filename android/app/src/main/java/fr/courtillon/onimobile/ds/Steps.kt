package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** A stepped slider: the blob's face, its steps as evenly spaced dots along its foot, the one it stands on a pill. */
object StepsStyle {
    val dot = 6.dp
    val restRing = 12.dp
    val ring = 2.dp
    val pill = 20.dp
    val pillTall = 8.dp
    /** The dots' line above the face's foot, the value standing over it. */
    val line = 14.dp
    val ink = DS.Colour.ink2
    val on = DS.Colour.ink
}

/** The step nearest `position` among `steps`, sorted left to right. */
fun nearestStep(steps: List<Float>, position: Float): Int =
    steps.indices.minByOrNull { abs(steps[it] - position) } ?: 0

/**
 * A slider that stands on steps alone (the engine's notches, `steps` its slider positions): a drag moves one step per
 * dot's spacing of travel, ticking on each; a tap lands on the dot under it; `less` and `more` step one at the ends.
 */
@Composable
internal fun Steps(
    label: String,
    said: String,
    fraction: Float,
    steps: List<Float>,
    hand: SliderHand,
    less: StepHand,
    more: StepHand,
    lessHelp: String,
    moreHelp: String,
    lessGlyph: ImageVector,
    moreGlyph: ImageVector,
    modifier: Modifier = Modifier,
    rest: Float? = null,
    value: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val owner by rememberUpdatedState(hand)
    val marks by rememberUpdatedState(steps)
    val stood = nearestStep(steps, fraction)
    val home = rest?.let { nearestStep(steps, it) }
    val homeNow by rememberUpdatedState(home)
    val standing by rememberUpdatedState(stood)
    var held by remember { mutableStateOf(false) }
    var dragged by remember { mutableIntStateOf(stood) }
    val shown = if (held) dragged else stood
    val face = LocalControlFace.current ?: BlobStyle.face
    // A step chosen by the hand: laid in one gesture, a tick, a firmer one on the rest.
    val land = { i: Int ->
        if (i != dragged) {
            dragged = i
            if (i == homeNow) haptics.rest() else haptics.tick()
            owner.slide(marks[i])
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = BlobStyle.tall)
            .semantics {
                contentDescription = label
                stateDescription = said
                progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), 0f..(steps.size - 1).coerceAtLeast(1).toFloat(), (steps.size - 2).coerceAtLeast(0))
                setProgress { target ->
                    val i = target.roundToInt().coerceIn(0, steps.lastIndex)
                    owner.grab()
                    owner.slide(steps[i])
                    owner.release()
                    true
                }
            }
            .drawBehind { drawSteps(face, steps.size, shown, home) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val inner = (size.width - 2 * BlobStyle.end.toPx()).coerceAtLeast(1f)
                    val count = marks.size
                    val pitch = if (count > 1) inner / (count - 1) else inner
                    var dx = 0f
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); dx = over }
                    // No slop and no lift of its own: another hand took the touch, nothing is laid.
                    val lifted = currentEvent.changes.firstOrNull { it.id == down.id }?.let { it.changedToUpIgnoreConsumed() && !it.isConsumed } == true
                    if (slop == null && !lifted) return@awaitEachGesture
                    held = true
                    dragged = standing
                    owner.grab()
                    try {
                        if (slop == null) {
                            // A tap: the dot under the finger, if it lifted where it pressed.
                            val x = down.position.x - BlobStyle.end.toPx()
                            if (count > 1) land((x / pitch).roundToInt().coerceIn(0, count - 1))
                        } else {
                            val start = standing
                            val step = { (start + (dx / pitch).roundToInt()).coerceIn(0, count - 1) }
                            land(step())
                            var bound = false
                            horizontalDrag(slop.id) { change ->
                                dx += change.positionChange().x
                                change.consume()
                                val raw = start + dx / pitch
                                val past = raw < -0.5f || raw > count - 0.5f
                                if (past != bound) {
                                    bound = past
                                    if (past) haptics.edge()
                                }
                                land(step())
                            }
                        }
                    } finally {
                        held = false
                        owner.release()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(start = BlobStyle.end, end = BlobStyle.end, bottom = StepsStyle.line), contentAlignment = Alignment.Center) { value() }
        Row(Modifier.matchParentSize(), verticalAlignment = Alignment.CenterVertically) {
            BlobEnd(lessGlyph, lessHelp, steps.size > 1, less)
            Box(Modifier.weight(1f))
            BlobEnd(moreGlyph, moreHelp, steps.size > 1, more)
        }
    }
}

/** The face, its fill from the rest's dot to the one stood on, every dot, the rest's ringed, the one stood on a pill. */
private fun DrawScope.drawSteps(face: androidx.compose.ui.graphics.Color, count: Int, at: Int, rest: Int?) {
    val clip = squircle(Rect(Offset.Zero, size), min(BlobStyle.radius.toPx(), size.height / 2))
    val end = BlobStyle.end.toPx()
    val inner = size.width - 2 * end
    val x = { i: Int -> end + if (count > 1) inner * i / (count - 1) else inner / 2 }
    val y = size.height - StepsStyle.line.toPx()
    clipPath(clip) {
        drawRect(face)
        val from = x(rest ?: 0)
        drawRect(BlobStyle.fill, Offset(min(from, x(at)), 0f), Size(abs(x(at) - from), size.height))
    }
    for (i in 0 until count) {
        if (i == at) continue
        drawCircle(StepsStyle.ink, StepsStyle.dot.toPx() / 2, Offset(x(i), y))
    }
    rest?.takeIf { it != at }?.let { drawCircle(StepsStyle.ink, StepsStyle.restRing.toPx() / 2, Offset(x(it), y), style = Stroke(StepsStyle.ring.toPx())) }
    val w = StepsStyle.pill.toPx()
    val h = StepsStyle.pillTall.toPx()
    drawRoundRect(StepsStyle.on, Offset(x(at) - w / 2, y - h / 2), Size(w, h), CornerRadius(h / 2))
}
