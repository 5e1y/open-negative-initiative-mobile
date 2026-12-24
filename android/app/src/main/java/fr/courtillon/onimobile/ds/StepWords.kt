package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

/**
 * A step of the engine's as a wait says it: its `name`, and where it goes over several photos, `count` ("3 of 6") and the
 * `share` of them done, lit on the mark's own ring; the mark moves as `move`.
 */
data class StepSaid(val name: String, val count: String? = null, val share: Float? = null, val move: MarkMove = MarkMove.LEVER)

/** `step`, or the last one said while its line leaves: what is read never empties as it goes. */
@Composable
fun saidLast(step: StepSaid?): StepSaid? {
    val last = remember { arrayOfNulls<StepSaid>(1) }
    if (step != null) last[0] = step
    return last[0]
}

/** `step` once the wait has shown `wordMs`: a shorter one is the mark alone. */
@Composable
fun saidLate(waiting: Boolean, step: StepSaid?): StepSaid? {
    // A shot draws one frame: the words there at once.
    var late by remember { mutableStateOf(false) }
    val inShot = LocalInspectionMode.current
    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        delay(DS.Motion.wordMs)
        late = true
    }
    val said = saidLast(step.takeIf { waiting })
    return said.takeIf { late || inShot }
}

/**
 * A wait on one line: ONI's mark, then `step` rolled out beside it, each next one rolling over the last, the line as wide as
 * what it says; `under` a name, small. `move` is the mark's before the word comes. A screen reader hears each step, never each photo.
 */
@Composable
fun StepWords(step: StepSaid?, modifier: Modifier = Modifier, under: Boolean = false, move: MarkMove = step?.move ?: MarkMove.LEVER) {
    val s = DS.RunStyle
    val role = if (under) TextRole.CAPTION else TextRole.BODY
    val shown = steadied(step?.name)
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Spinner(fraction = step?.share, move = move, side = if (under) DS.SpinnerStyle.underSize else DS.SpinnerStyle.size)
        Row(Modifier.settleSize(), verticalAlignment = Alignment.CenterVertically) {
            Handover(shown, rise = { from, to -> if (from == null || to == null) 0f else 1f }) { name ->
                // Its count beside its own name alone: the one before leaves without it.
                val count = step?.count?.takeIf { name == step.name }
                if (name != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(
                        name,
                        Modifier.padding(start = if (under) s.underGap else s.gap).semantics { liveRegion = LiveRegionMode.Polite },
                        role = role, tone = if (count != null) Tone.INK else Tone.INK2, emphasis = count != null,
                    )
                    count?.let { Label(" · $it", role = role, tone = Tone.INK2, figures = true) }
                }
            }
        }
    }
}

/** `StepWords` in a capsule: `clear` of the photo under it, denser once it holds words, or on the surface of what it stands in for. */
@Composable
fun StepCapsule(step: StepSaid?, modifier: Modifier = Modifier, clear: Boolean = true, move: MarkMove = step?.move ?: MarkMove.LEVER) {
    val s = DS.SpinnerStyle
    val worded = fade(step != null)
    Box(
        modifier.height(s.plate).defaultMinSize(minWidth = s.plate).drawBehind {
            val fill = if (clear) DS.Colour.ground else DS.Colour.surface
            val dense = if (clear) s.plateInk + (s.plateSaid - s.plateInk) * worded.value else 1f
            drawRoundRect(fill, cornerRadius = CornerRadius(size.height / 2), alpha = dense)
        }.padding(horizontal = (s.plate - s.size) / 2),
        contentAlignment = Alignment.Center,
    ) { StepWords(step, move = move) }
}
