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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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

/** How a photo stands in the roll's work: untouched, retouched, exported as it stands, or changed since its export. */
enum class Work { NONE, EDITED, CURRENT, STALE }

/**
 * A photo's work mark in grey at its box's right, centred in its height: a dot once retouched, a check once exported as
 * it stands, a ring once changed since; `scale` pops it as an export writes it.
 */
fun Modifier.workMark(work: Work, scale: () -> Float = { 1f }): Modifier = drawWithContent {
    drawContent()
    if (work == Work.NONE) return@drawWithContent
    val s = DS.StripStyle
    val k = scale()
    val y = size.height / 2
    when (work) {
        Work.EDITED -> {
            val r = s.markDot.toPx() / 2
            drawCircle(s.markInk, r * k, Offset(size.width - r, y))
        }
        Work.STALE -> {
            val line = s.markRingStroke.toPx()
            val r = s.markRing.toPx() / 2
            drawCircle(s.markInk, (r - line / 2) * k, Offset(size.width - r, y), style = Stroke(line))
        }
        else -> {
            val line = s.markCheckStroke.toPx()
            val (w, h) = s.markCheckWidth.toPx() to s.markCheckHeight.toPx()
            // The check's box, its stroke inside it, scaled about its own centre.
            val c = Offset(size.width - w / 2, y)
            val (hw, hh) = (w - line) / 2 * k to (h - line) / 2 * k
            val tick = Path().apply {
                moveTo(c.x - hw, c.y)
                lineTo(c.x - hw + 2 * hw * 0.36f, c.y + hh)
                lineTo(c.x + hw, c.y - hh)
            }
            drawPath(tick, s.markInk, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
