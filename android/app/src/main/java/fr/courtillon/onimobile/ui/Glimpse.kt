package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import fr.courtillon.onimobile.ds.GlimpseStyle
import fr.courtillon.onimobile.ds.filmRect
import kotlin.math.abs

/**
 * The slot's shape for a picture `own` wide for one high after one `last`: the last's while the two lie within a
 * pixel, so the slot, and a hand on the window, hold as a frame lands on its glimpse.
 */
internal fun held(bw: Float, bh: Float, margin: Float, own: Float, last: Float): Float {
    val box = Size(bw, bh)
    val (now, before) = filmRect(box, own, margin / 2).size to filmRect(box, last, margin / 2).size
    return if (abs(now.width - before.width) < 1f && abs(now.height - before.height) < 1f) last else own
}

/**
 * A frame's glimpse laid over the frame's own rect, breathing dim on BREATH until the frame is read. With the
 * system's animations off Compose rests the loop on its high end: no breath.
 */
@Composable
internal fun Glimpse(picture: ImageBitmap, modifier: Modifier) {
    val breath = rememberInfiniteTransition(label = "glimpse").animateFloat(
        GlimpseStyle.low,
        GlimpseStyle.high,
        infiniteRepeatable(tween(GlimpseStyle.breathMs, easing = EaseInOut), RepeatMode.Reverse),
        label = "breath",
    )
    Image(picture, null, modifier.graphicsLayer { alpha = breath.value }, contentScale = ContentScale.FillBounds)
}

/**
 * A frame's opacity over what stood in for it: none while it is read, risen on HANDOVER as it lands, whole at once
 * for a frame already there. With the system's animations off the run is a cut.
 */
@Composable
internal fun frameRise(frame: ImageBitmap?): State<Float> {
    val rise = remember { Animatable(if (frame == null) 0f else 1f) }
    LaunchedEffect(frame) {
        if (frame == null) rise.snapTo(0f) else rise.animateTo(1f, tween(GlimpseStyle.handoverMs, easing = LinearOutSlowInEasing))
    }
    return rise.asState()
}
