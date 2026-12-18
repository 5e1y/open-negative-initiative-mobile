package fr.courtillon.onimobile.ds

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** The right column's width on a screen `width` wide: its share, held between its least and its most; larger at large text. */
fun paneColumn(width: Dp, fontScale: Float = 1f): Dp {
    val large = fontScale >= DS.PaneStyle.largeScale
    val share = if (large) DS.PaneStyle.largeFraction else DS.PaneStyle.columnFraction
    return (width.value * share).roundToInt().dp.coerceIn(DS.PaneStyle.columnMin, if (large) DS.PaneStyle.largeMax else DS.PaneStyle.columnMax)
}

/**
 * Where a frame `frameW` by `frameH` lies in a pane: as large as its shape allows with `reach` kept clear round it and
 * a `band` kept under it, centred in what is left, on whole pixels. The same inputs give the same place in every step.
 */
fun filmRect(pane: Size, frameW: Float, frameH: Float, reach: Float, band: Float): Rect {
    val aspect = if (frameW > 0f && frameH > 0f) frameW / frameH else DS.PaneStyle.blankAspect
    val roomW = max(1f, pane.width - 2 * reach)
    val roomH = max(1f, pane.height - 2 * reach - band)
    val fit = if (roomW / roomH > aspect) Size(roomH * aspect, roomH) else Size(roomW, roomW / aspect)
    return centred(pane, fit, band)
}

/** A frame of `size` centred in `pane` above a `band` kept under it, on whole pixels. */
fun centred(pane: Size, size: Size, band: Float): Rect = Rect(
    Offset(((pane.width - size.width) / 2).roundToInt().toFloat(), ((pane.height - size.height - band) / 2).roundToInt().toFloat()),
    Size(size.width.roundToInt().toFloat(), size.height.roundToInt().toFloat()),
)

/**
 * A phone on its side in two panes: `film` on the left, never moved by what the column shows, and `column` on the
 * right at `paneColumn`'s width, a gap between them.
 */
@Composable
fun TwoPane(film: @Composable () -> Unit, column: @Composable () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = paneColumn(maxWidth, LocalDensity.current.fontScale)
        Box(Modifier.fillMaxHeight().width(maxWidth - side - DS.PaneStyle.gap)) { film() }
        Box(Modifier.fillMaxHeight().width(side).align(Alignment.TopEnd)) { column() }
    }
}

/**
 * A step's column: its body taking what the foot leaves, scrolling only when it overflows and fading under the foot
 * while there is more; the foot laid first, so its key is always whole and never covers a row. `arranged` spreads the
 * body over the whole room when it is shorter (its head at the top, its controls down by the foot).
 */
@Composable
fun PaneColumn(
    foot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    arranged: Arrangement.Vertical = Arrangement.Top,
    body: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    Column(modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().fadingFoot(scroll)) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight), verticalArrangement = arranged, content = body)
        }
        foot()
    }
}

/** The last stretch faded out while the scroll can still go on, so words under the foot read as more. */
private fun Modifier.fadingFoot(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        if (!scroll.canScrollForward) return@drawWithContent
        val fade = DS.PaneStyle.fade.toPx()
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height),
            topLeft = Offset(0f, size.height - fade),
            size = Size(size.width, fade),
            blendMode = BlendMode.DstIn,
        )
    }
