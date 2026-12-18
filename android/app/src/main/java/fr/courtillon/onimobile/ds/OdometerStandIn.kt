package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

// stand-in for w2-56
/** A figure that rolls to its next value: the new one rises into place as the old one leaves, both fading. */
@Composable
fun Odometer(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val travel = with(LocalDensity.current) { 8.dp.roundToPx() }
    val roll = tween<Float>(160, easing = FastOutSlowInEasing)
    AnimatedContent(
        text,
        modifier,
        transitionSpec = {
            val slide = tween<androidx.compose.ui.unit.IntOffset>(160, easing = FastOutSlowInEasing)
            (slideInVertically(slide) { travel } + fadeIn(roll) togetherWith slideOutVertically(slide) { -travel } + fadeOut(roll)) using SizeTransform(clip = false)
        },
        label = "odometer",
    ) { BasicText(it, style = style.copy(fontFeatureSettings = "tnum"), maxLines = 1) }
}
