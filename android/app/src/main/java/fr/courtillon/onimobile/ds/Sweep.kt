package fr.courtillon.onimobile.ds

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The picture filling the node, cropped to its middle as the grid's own tiles are. */
internal fun DrawScope.filled(picture: Picture, alpha: Float = 1f) {
    val c = picture.crop(size.width / size.height)
    drawImage(
        picture.image,
        IntOffset(c.left.roundToInt(), c.top.roundToInt()), IntSize(c.width.roundToInt(), c.height.roundToInt()),
        IntOffset.Zero, IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha,
    )
}

/** The picture laid over what is there from its left side, `share` of the way across behind a soft edge. */
internal fun DrawScope.swept(picture: Picture, share: Float) {
    val soft = ConversionStyle.edge * size.width
    val lead = eased(share) * (size.width + soft)
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    filled(picture)
    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), lead - soft, lead), Offset.Zero, Size(size.width, size.height), blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

/** A tile taken off its grid and laid back as it turns, by `share` of the way. */
fun Modifier.turned(share: () -> Float): Modifier = graphicsLayer {
    val x = share()
    if (x <= 0f || x >= 1f) return@graphicsLayer
    val up = sin(PI * eased(x)).toFloat()
    scaleX = 1f + ConversionStyle.lifts * up
    scaleY = scaleX
    rotationX = ConversionStyle.tips * up
    cameraDistance = ConversionStyle.eye * density
}
