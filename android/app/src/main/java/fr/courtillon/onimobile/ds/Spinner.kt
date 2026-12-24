package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** How lit dash `i` of the mark's ring is once `filled` of the work is done: each in its turn, the last at the very end. */
internal fun dashLit(i: Int, filled: Float): Float = (filled * DS.SpinnerStyle.dashes - i).coerceIn(0f, 1f)

/** How large the mark is `age` seconds after it came, passing its size before it lies at it. */
internal fun markCome(age: Float): Float = DS.SpinnerStyle.run { comeFrom + (1f - comeFrom) * landed(age, comeSwing, comeDamp) }

/**
 * The one small wait, in a glyph's box: ONI's mark in `ink`, moving as what is being done (`move`), still when motion is
 * reduced. With a `fraction` its dashes hold their place and light one after the other as the work goes, never back while it runs.
 */
@Composable
fun Spinner(modifier: Modifier = Modifier, fraction: Float? = null, ink: Color = DS.Colour.ink, move: MarkMove = MarkMove.LEVER, side: Dp = DS.SpinnerStyle.size) {
    val s = DS.SpinnerStyle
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
    val pen = remember { MarkPen() }
    val clock = remember { MarkClock(move, fraction != null) }
    val frame = remember { mutableFloatStateOf(0f) }
    val asked = rememberUpdatedState(move to (fraction != null))
    // A shot draws one frame: the mark whole.
    val still = LocalMotion.current.reduced || LocalInspectionMode.current
    val counts = target != null
    LaunchedEffect(still) {
        if (!still) eachFrame { dt ->
            clock.step(dt.coerceAtMost(s.longest), asked.value.first, asked.value.second)
            frame.floatValue = clock.age
        }
    }
    Box(modifier.semantics { progressBarRangeInfo = if (target == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(target, 0f..1f) }, contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.size(side).drawBehind {
                val age = frame.floatValue
                val come = if (still) 1f else markCome(age)
                withTransform({
                    scale(come, come, center)
                    rotate((come - 1f) * s.comeTurn, center)
                }) {
                    val counted = if (still) counts else clock.counted
                    with(pen) { mark(clock.move, if (still) 0f else clock.at, if (counted) filled.value else null, ink, if (still) 1f else clock.dimmed) }
                }
            },
        )
    }
}
