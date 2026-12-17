package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * `ds::progress`: a thin round track filled to `fraction` as the work goes, or a segment sweeping while it is unknown;
 * `vertical` runs it top to bottom, down a rail's edge.
 */
@Composable
fun Progress(
    fraction: Float?,
    modifier: Modifier = Modifier,
    ink: Color = DS.Ink.selected,
    track: Color = DS.Colour.track,
    vertical: Boolean = false,
) {
    val sweep = rememberInfiniteTransition(label = "sweep")
    val swing by sweep.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(DS.Motion.sweepMs.toInt(), easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "swing",
    )
    val across = if (vertical) modifier.fillMaxHeight().width(DS.ProgressStyle.height) else modifier.fillMaxWidth().height(DS.ProgressStyle.height)
    BoxWithConstraints(across.background(track, RoundedCornerShape(DS.ProgressStyle.height))) {
        val eased by animateFloatAsState((fraction ?: 0f).coerceIn(0f, 1f), tween(240, easing = FastOutSlowInEasing), label = "done")
        val length = if (vertical) maxHeight else maxWidth
        val run = if (fraction != null) length * eased else length * DS.ProgressStyle.segment
        val at = if (fraction != null) length * 0f else (length - run) * swing
        val bar = if (vertical) Modifier.offset(y = at).height(run).fillMaxWidth() else Modifier.offset(x = at).width(run).fillMaxHeight()
        Box(bar.background(ink, RoundedCornerShape(DS.ProgressStyle.height)))
    }
}
