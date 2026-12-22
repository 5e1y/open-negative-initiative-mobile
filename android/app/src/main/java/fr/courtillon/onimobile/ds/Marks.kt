package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.lerp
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
 * The strip's gate (`GateStyle`): four corner brackets round `tile`, `clear` outside it, on a ground halo; `lock` 1 long
 * and in `ink`, 0 short and in `ink2`. `path` is the caller's own, rewound here: no allocation per frame.
 */
fun DrawScope.gate(tile: Rect, lock: Float, path: Path) {
    val g = GateStyle
    val box = tile.inflate((g.clear + g.stroke / 2).toPx())
    // Arms never join on a small frame: each stops a dp short of its side's middle.
    val reach = min(lerp(g.armLoose, g.arm, lock).toPx(), min(box.width, box.height) / 2 - DS.Stroke.hairline.toPx())
    val r = min(g.radius.toPx(), reach)
    val (l, t, rt, b) = box
    path.rewind()
    path.moveTo(l, t + reach)
    path.lineTo(l, t + r)
    path.arcTo(Rect(l, t, l + 2 * r, t + 2 * r), 180f, 90f, false)
    path.lineTo(l + reach, t)
    path.moveTo(rt - reach, t)
    path.lineTo(rt - r, t)
    path.arcTo(Rect(rt - 2 * r, t, rt, t + 2 * r), 270f, 90f, false)
    path.lineTo(rt, t + reach)
    path.moveTo(rt, b - reach)
    path.lineTo(rt, b - r)
    path.arcTo(Rect(rt - 2 * r, b - 2 * r, rt, b), 0f, 90f, false)
    path.lineTo(rt - reach, b)
    path.moveTo(l + reach, b)
    path.lineTo(l + r, b)
    path.arcTo(Rect(l, b - 2 * r, l + 2 * r, b), 90f, 90f, false)
    path.lineTo(l, b - reach)
    val line = g.stroke.toPx()
    drawPath(path, g.haloInk, style = Stroke(line + 2 * g.halo.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, lerp(g.looseInk, g.ink, lock.coerceIn(0f, 1f)), style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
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

