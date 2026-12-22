package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.min
import androidx.compose.foundation.layout.Box

/**
 * `marks::tag` (direction §4.12): "Avant", "100 %" on the photo, Caption Medium `ink` on the ground at 72 %, 24 tall,
 * full radius, not interactive; a `figure` such as a zoom's share in tabular figures.
 */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, figure: Boolean = false) {
    Box(
        modifier
            .heightIn(min = DS.TagStyle.height)
            .tag()
            .padding(horizontal = DS.TagStyle.padding),
        contentAlignment = Alignment.Center,
    ) {
        if (figure) Figure(text, text, role = FigureRole.CAPTION, tone = Tone.INK)
        else Label(text, role = TextRole.CAPTION, tone = Tone.INK, emphasis = true)
    }
}

/** A photo's tile in the strip: its corners rounded on the tile's dark, as the studio's column lays its photos. */
fun Modifier.tile(): Modifier = clip(RoundedCornerShape(DS.StripStyle.radius)).background(DS.Colour.ground)

/**
 * Whether a tile is picked, in its corner while some are being: a ring, then a disc in ink with its check once `picked`,
 * each on the badge's own dark rim so it reads on any photo.
 */
@Composable
fun PickMark(picking: Boolean, picked: Boolean, modifier: Modifier = Modifier) = Appear(picking, modifier) {
    val taken = fade(picked)
    Box(
        Modifier.size(DS.GridStyle.pick).drawBehind {
            val line = DS.GridStyle.pickRing.toPx()
            val r = size.minDimension / 2 - line
            drawCircle(DS.StripStyle.markRimInk, r + line)
            drawCircle(DS.Colour.ink, r - line / 2, style = Stroke(line))
            drawCircle(DS.Colour.ink, r, alpha = taken.value)
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.check, Modifier.size(DS.GridStyle.pickCheck).graphicsLayer { alpha = taken.value }, DS.Colour.ground) }
}

/**
 * A list's two ends dissolved into what lies under it over `reach`, along its axis: `start` and `end` are each end's
 * strength, 0 drawing it whole, so an end with nothing more to scroll stays sharp; the content is masked, not painted over.
 */
fun Modifier.fadeEnds(vertical: Boolean, start: Float, end: Float, reach: Dp = DS.StripStyle.fade, across: Dp? = null): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val far = reach.toPx()
        val length = if (vertical) size.height else size.width
        // `across` keeps the mask to the band's first `across`, leaving what lies past it whole.
        val band = across?.toPx() ?: (if (vertical) size.width else size.height)
        fade(vertical, start, 0f, far, band)
        fade(vertical, end, length, length - far, band)
    }

/** One end's mask, from `from` (kept at `1 - strength`) to `to` (kept whole): the content's alpha times the brush's. */
private fun DrawScope.fade(vertical: Boolean, strength: Float, from: Float, to: Float, band: Float) {
    if (strength <= 0f) return
    val ramp = listOf(Color.Black.copy(alpha = 1f - strength.coerceAtMost(1f)), Color.Black)
    val lead = min(from, to)
    val reach = abs(to - from)
    if (vertical) drawRect(Brush.verticalGradient(ramp, from, to), Offset(0f, lead), Size(band, reach), blendMode = BlendMode.DstIn)
    else drawRect(Brush.horizontalGradient(ramp, from, to), Offset(lead, 0f), Size(reach, band), blendMode = BlendMode.DstIn)
}
