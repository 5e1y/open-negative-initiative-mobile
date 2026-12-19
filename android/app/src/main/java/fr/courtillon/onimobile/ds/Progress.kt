package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics

/**
 * `ds::progress`: a lit fill on a track of the ground's own light, filled to `fraction` as the work goes and never
 * back while it runs; unknown, a scanner's light passes along it, one way (`lightPass`). No blue: the hand-over is the next key's.
 */
@Composable
fun Progress(fraction: Float?, modifier: Modifier = Modifier) {
    val s = DS.ProgressStyle
    // The loop runs only while the work's length is unknown.
    val swing = if (fraction == null) sweep() else null
    val target = fraction?.coerceIn(0f, 1f)
    // Laid where the work stands as it first shows; only what moves after is animated.
    val filled = remember { motionShare(target ?: 0f) }
    LaunchedEffect(target) {
        when {
            target == null -> filled.snapTo(0f)
            // A stage read before its count moves would step back: held. Back at nought, a new run starts empty.
            target < filled.targetValue && target > 0f -> Unit
            target < filled.value -> filled.snapTo(target)
            else -> filled.settleOn(target)
        }
    }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(s.height)
            .semantics { progressBarRangeInfo = if (target == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(target, 0f..1f) }
            .drawBehind {
                val h = size.height
                val r = CornerRadius(h / 2)
                drawRoundRect(s.track, cornerRadius = r)
                if (target != null) {
                    // Never shorter than its own height, so a fill just begun is round, not a sliver.
                    val w = size.width * filled.value
                    if (w > 0f) drawRoundRect(s.fill, size = Size(w.coerceAtLeast(h), h), cornerRadius = r)
                    return@drawBehind
                }
                lightPass(0f, 0f, size.width, h, swing?.value ?: 0f)
            },
    )
}

/**
 * A scanner's light passing along `width` from `x`: a stretch of `ProgressStyle.segment` of it, soft at both ends, at
 * `phase` of its pass (0 enters at the start, 1 leaves at the end), `alpha` of its ink. Every wait with no count shows it.
 */
fun DrawScope.lightPass(x: Float, y: Float, width: Float, height: Float, phase: Float, alpha: Float = 1f) {
    val w = width * DS.ProgressStyle.segment
    val at = x - w + (width + w) * phase
    val ink = DS.ProgressStyle.fill
    val lit = ink.copy(alpha = ink.alpha * alpha)
    val light = Brush.horizontalGradient(0f to lit.copy(alpha = 0f), 0.5f to lit, 1f to lit.copy(alpha = 0f), startX = at, endX = at + w)
    clipRect(x, y, x + width, y + height) { drawRect(light, Offset(at, y), Size(w, height)) }
}
