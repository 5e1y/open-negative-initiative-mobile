package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.roundToInt

/**
 * The stage while a finger scrubs the strip: the preview of the frame under the gate, fitted in `stage`, each next one
 * crossfaded over the last; nothing is opened for it. It fades out once the roll rests and the photo's own open lands.
 */
@Composable
internal fun Scrub(m: RollModel, modifier: Modifier = Modifier, stage: Rect? = null) {
    val shot = m.scrubShot?.takeIf { it.first == m.scrubbing }?.second
    val on = fade(m.scrubbing != null && shot != null)
    var front by remember { mutableStateOf<ImageBitmap?>(null) }
    var back by remember { mutableStateOf<ImageBitmap?>(null) }
    val share = remember { motionShare(1f) }
    val reduced = reducedMotion()
    LaunchedEffect(shot) {
        if (shot == null || shot === front) return@LaunchedEffect
        back = front.takeIf { on.value > 0f }
        front = shot
        share.snapTo(if (back == null || reduced) 1f else 0f)
        share.runTo(1f, DS.Motion.scrubMs)
        back = null
    }
    if (on.value == 0f && m.scrubbing == null) return
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = on.value }) {
        val box = Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val room = stage?.takeUnless { it.isEmpty } ?: box
        Box(
            Modifier.matchParentSize().drawBehind {
                // The ground over the whole stage, so no wider photo behind shows round a narrower preview.
                drawRect(DS.Colour.ground, room.topLeft, room.size)
                back?.let { picture(it, box, room, 1f - share.value) }
                front?.let { picture(it, box, room, if (back == null) 1f else share.value) }
            },
        )
    }
}

/** `b` fitted whole in `room` at `alpha`. */
private fun DrawScope.picture(b: ImageBitmap, box: Rect, room: Rect, alpha: Float) {
    val at = lay(null, Size(b.width.toFloat(), b.height.toFloat()), box, room)?.photo ?: return
    drawImage(
        b,
        dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
        dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
        alpha = alpha,
    )
}
