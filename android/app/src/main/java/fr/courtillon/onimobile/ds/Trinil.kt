package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Trinil's grid and line, the tools' and the desktop's family. */
object TrinilStyle {
    const val view = 24f
    val stroke = 1.5.dp
}

// Built on the main thread only, as every composable caller is.
private val trinilCache = HashMap<Triple<String, Dp, Dp>, ImageVector>()

/** Trinil `path` drawn `size` square with a `stroke` line at any size (Trinil's own SVGs keep a non-scaling stroke). */
internal fun trinilAt(path: String, size: Dp, stroke: Dp = TrinilStyle.stroke): ImageVector =
    trinilCache.getOrPut(Triple(path, size, stroke)) {
        ImageVector.Builder(
            defaultWidth = size, defaultHeight = size, viewportWidth = TrinilStyle.view, viewportHeight = TrinilStyle.view,
        )
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke.value * TrinilStyle.view / size.value,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
