package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.min

/** `marks::tag`: a word pinned on the print, a capsule of the raised grey seen through, lit along its top. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier
            .heightIn(min = DS.TagStyle.height)
            .tag()
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = DS.TagStyle.padding),
        style = TagSeat.text,
        maxLines = 1,
    )
}

/** A photo's tile in the strip: its corners rounded on the tile's dark, as the studio's column lays its photos. */
fun Modifier.tile(): Modifier = clip(RoundedCornerShape(DS.StripStyle.radius)).background(DS.Colour.ground)

/**
 * `marks::selected_round`: the open photo's ring on the ground a step out from its tile, covering none of the photo,
 * in the ground's own ink so it reads apart from a scan's white border; the tile's parent keeps `ringGap` free round it.
 */
fun Modifier.selectedRound(on: Boolean = true): Modifier = drawWithContent {
    drawContent()
    if (!on) return@drawWithContent
    val (gap, line) = DS.StripStyle.pickRingGap.toPx() to DS.StripStyle.pickRing.toPx()
    val out = gap + line / 2
    val r = DS.StripStyle.radius.toPx() + out
    drawRoundRect(DS.StripStyle.pickRingInk, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(r), style = Stroke(line))
}

/**
 * A list's two ends dissolved into what lies under it over `reach`, along its axis: `start` and `end` are each end's
 * strength, 0 drawing it whole, so an end with nothing more to scroll stays sharp; the content is masked, not painted over.
 */
fun Modifier.fadeEnds(vertical: Boolean, start: Float, end: Float, reach: Dp = DS.StripStyle.fade): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val far = reach.toPx()
        val length = if (vertical) size.height else size.width
        fade(vertical, start, 0f, far)
        fade(vertical, end, length, length - far)
    }

/** One end's mask, from `from` (kept at `1 - strength`) to `to` (kept whole): the content's alpha times the brush's. */
private fun DrawScope.fade(vertical: Boolean, strength: Float, from: Float, to: Float) {
    if (strength <= 0f) return
    val ramp = listOf(Color.Black.copy(alpha = 1f - strength.coerceAtMost(1f)), Color.Black)
    val lead = min(from, to)
    val reach = abs(to - from)
    if (vertical) drawRect(Brush.verticalGradient(ramp, from, to), Offset(0f, lead), Size(size.width, reach), blendMode = BlendMode.DstIn)
    else drawRect(Brush.horizontalGradient(ramp, from, to), Offset(lead, 0f), Size(reach, size.height), blendMode = BlendMode.DstIn)
}
