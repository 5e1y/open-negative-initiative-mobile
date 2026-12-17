package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** `marks::tag`: a few words over the photo, white on black at 60 %, so they read over any picture. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Label(
        text,
        modifier
            .heightIn(min = DS.TagStyle.height)
            .background(DS.TagStyle.fill, RoundedCornerShape(DS.Radius.badge))
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = DS.TagStyle.padding),
        role = TextRole.VALUE,
        tone = Tone.SELECTED,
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
    val (gap, line) = DS.StripStyle.ringGap.toPx() to DS.StripStyle.ring.toPx()
    val out = gap + line / 2
    val r = DS.StripStyle.radius.toPx() + out
    drawRoundRect(DS.StripStyle.ringInk, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(r), style = Stroke(line))
}
