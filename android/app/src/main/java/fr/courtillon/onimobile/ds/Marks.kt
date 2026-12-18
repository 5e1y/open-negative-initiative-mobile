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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import androidx.compose.foundation.layout.Box

/**
 * `marks::tag`: a word pinned on the print, a capsule of the raised grey seen through, lit along its top: words written
 * in capitals by their source and spaced as capitals, or a `figure` such as a zoom's share.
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
        if (figure) Figure(text, text, role = FigureRole.MICRO, tone = Tone.SELECTED)
        else Label(text, role = TextRole.MICRO, tone = Tone.SELECTED, caps = true)
    }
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

