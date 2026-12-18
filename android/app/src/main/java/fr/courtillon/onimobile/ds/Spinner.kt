package fr.courtillon.onimobile.ds

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

/** Whether the phone asks for no animation: loops then stand still, their drawing kept. */
@Composable
fun reducedMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** A wait on a key, in its glyph's box: an arc of `ink` turning once a `turnMs`, still where motion is reduced. */
@Composable
fun Spinner(modifier: Modifier = Modifier, ink: Color = DS.Ink.primary) {
    val still = reducedMotion()
    val turn = rememberInfiniteTransition(label = "spinner")
    val angle by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(DS.SpinnerStyle.turnMs, easing = LinearEasing), RepeatMode.Restart), label = "turn")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(DS.SpinnerStyle.size)) {
            val stroke = DS.SpinnerStyle.stroke.toPx()
            // The stroke's half inside the box, so the arc's outer edge is its size.
            val inset = stroke / 2
            drawArc(
                ink,
                startAngle = if (still) 0f else angle,
                sweepAngle = DS.SpinnerStyle.sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}
