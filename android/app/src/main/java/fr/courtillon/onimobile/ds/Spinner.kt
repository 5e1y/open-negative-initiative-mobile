package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlin.math.floor

/** How many notches an even turn's `angle` has wound: one at a time, resting between two, as a lever winds a film. */
internal fun wound(angle: Float): Float {
    val at = angle / 360f * DS.SpinnerStyle.notches
    val whole = floor(at)
    val x = ((at - whole) / DS.SpinnerStyle.moving).coerceIn(0f, 1f)
    return whole + x * x * (3 - 2 * x)
}

/** How lit dash `i` of the mark's ring is once `filled` of the work is done: each in its turn, the last at the very end. */
internal fun dashLit(i: Int, filled: Float): Float = (filled * DS.SpinnerStyle.dashes - i).coerceIn(0f, 1f)

/**
 * The one small wait, in a glyph's box: ONI's mark in `ink`, its ring wound on a dash a notch as its half disc turns over,
 * still when motion is reduced. With a `fraction` its dashes light one after the other as the work goes, never back while it runs.
 */
@Composable
fun Spinner(modifier: Modifier = Modifier, fraction: Float? = null, ink: Color = DS.Colour.ink) {
    val s = DS.SpinnerStyle
    val angle by turn(s.turnMs)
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
    Box(modifier.semantics { progressBarRangeInfo = if (target == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(target, 0f..1f) }, contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.size(s.size).drawWithCache {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                val ring = r * s.ringAt
                val stroke = Stroke(r * s.ringStroke, cap = StrokeCap.Round)
                val step = 360f / s.dashes
                onDrawBehind {
                    val on = wound(angle)
                    for (k in 0 until s.dashes) {
                        // A count is read from the ring's top round, so its dashes hold their place while it runs.
                        if (target != null) {
                            val lit = s.unlit + (1f - s.unlit) * dashLit(k, filled.value)
                            drawArc(ink, k * step - 90f - s.dash / 2, s.dash, false, c - Offset(ring, ring), Size(ring * 2, ring * 2), alpha = lit, style = stroke)
                        } else drawArc(ink, (k + on) * step - s.dash / 2, s.dash, false, c - Offset(ring, ring), Size(ring * 2, ring * 2), style = stroke)
                    }
                    rotate(on * 180f, c) { drawArc(ink, -90f, 180f, true, c - Offset(r, r) * s.disc, Size(r, r) * (s.disc * 2)) }
                }
            },
        )
    }
}
