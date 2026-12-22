package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay

/**
 * How far a run has gone, on one centred line, or `under` a name, small and from its start: a ring filled to `share` of the whole run, the `photo` in hand where there
 * are several, and what is done to it, one of `steps` rolling to the next. A screen reader is told each photo, never each step.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RunWords(photo: String?, steps: List<String>, at: Int, share: Float, modifier: Modifier = Modifier, under: Boolean = false) {
    val s = DS.RunStyle
    val step = steadied(at)
    val role = if (under) TextRole.CAPTION else TextRole.BODY
    FlowRow(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(if (under) s.underGap else s.gap, if (under) Alignment.Start else Alignment.CenterHorizontally)) {
        ShareRing(share, if (under) s.underRing else s.ring, if (under) s.underLine else s.line, Modifier.align(Alignment.CenterVertically))
        if (photo != null) Label(photo, Modifier.align(Alignment.CenterVertically).semantics { liveRegion = LiveRegionMode.Polite }, role = role, emphasis = true, figures = true)
        // As wide as the longest step, so nothing beside it moves as they roll.
        Box(Modifier.align(Alignment.CenterVertically)) {
            for (each in steps) Label(each, Modifier.alpha(0f).clearAndSetSemantics {}, role = role, tone = Tone.INK2)
            Handover(step, rise = { _, _ -> 1f }) { Label(steps[it.coerceIn(steps.indices)], role = role, tone = Tone.INK2) }
        }
    }
}

/** `at` as it stands now, a value held long enough to be read before the next one takes its place. */
@Composable
private fun steadied(at: Int): Int {
    val now by rememberUpdatedState(at)
    var told by remember { mutableStateOf(at) }
    LaunchedEffect(Unit) {
        // Only the latest is taken once the wait is over: those passed meanwhile are never told late.
        snapshotFlow { now }.collect {
            told = now
            delay(DS.RunStyle.readMs)
        }
    }
    return told
}

/** A ring filled clockwise from its top to `share` of the work, never back while it runs. */
@Composable
private fun ShareRing(share: Float, side: Dp, stroke: Dp, modifier: Modifier = Modifier) {
    val s = DS.RunStyle
    val target = share.coerceIn(0f, 1f)
    val filled = remember { motionShare(target) }
    LaunchedEffect(target) { if (target > filled.targetValue) filled.settleOn(target) }
    Spacer(
        modifier.size(side).semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }.drawBehind {
            val line = Stroke(stroke.toPx())
            val within = Size(size.width - line.width, size.height - line.width)
            drawCircle(s.track, within.width / 2, style = line)
            drawArc(s.fill, -90f, 360f * filled.value, false, Offset(line.width / 2, line.width / 2), within, style = line)
        },
    )
}
