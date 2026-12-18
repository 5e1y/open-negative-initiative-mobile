package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * `ds::progress`: a groove pressed into the surface, the tabs' hollow, holding a keycap of the neutral face filled to
 * `fraction` as the work goes, or a short cap swinging while it is unknown. No blue: the hand-over is the next key's.
 */
@Composable
fun Progress(fraction: Float?, modifier: Modifier = Modifier) {
    val s = DS.ExportStyle
    val sweep = rememberInfiniteTransition(label = "sweep")
    val swing by sweep.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(DS.Motion.sweepMs.toInt(), easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "swing",
    )
    val filled by animateFloatAsState((fraction ?: 0f).coerceIn(0f, 1f), spring(s.fillDamping, s.fillStiffness), label = "filled")
    val r = s.groove / 2
    Box(
        modifier
            .fillMaxWidth()
            .height(s.groove)
            .hollow(r)
            .drawBehind {
                val h = size.height
                // Never shorter than its own height, so a cap just begun is round, not a sliver.
                val w = if (fraction != null) size.width * filled else size.width * DS.ProgressStyle.segment
                if (fraction != null && filled <= 0f) return@drawBehind
                val x = if (fraction != null) 0f else (size.width - w) * swing
                fill(x, w.coerceAtLeast(h), r.toPx())
            },
    )
}

/**
 * A cap from `x`, `w` wide, made once at the groove's whole width and laid in two parts, its start and its end, so
 * it grows without being made again or stretched: its walls along the length are the same everywhere.
 */
private fun DrawScope.fill(x: Float, w: Float, r: Float) {
    val whole = Size(size.width, size.height)
    val end = x + w - size.height / 2
    clipRect(left = x, right = end) { cap(DS.Colour.lifted, Offset(x, 0f), whole, r) }
    clipRect(left = end, right = x + w) { cap(DS.Colour.lifted, Offset(x + w - size.width, 0f), whole, r) }
}
