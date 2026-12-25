package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.Grammar
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Loupe
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Where the loupe's centre stands for a finger at `finger` in `stage`: lifted above it, below it when the disc would
 * come within the margin of the stage's top, and kept the margin inside the stage's sides.
 */
internal fun loupeCentre(finger: Offset, stage: Rect, d: Density, diameter: Dp = DS.LoupeStyle.diameter, lift: Dp = DS.LoupeStyle.lift): Offset = with(d) {
    val (r, up, margin) = Triple(diameter.toPx() / 2, lift.toPx(), DS.LoupeStyle.margin.toPx())
    val above = finger.y - up
    val y = if (above - r < stage.top + margin) finger.y + up else above
    val (lo, hi) = stage.left + margin + r to stage.right - margin - r
    Offset(if (lo <= hi) finger.x.coerceIn(lo, hi) else stage.center.x, y)
}

/**
 * The film base picked by a press: `at` shows the loupe under the finger and answers whether it lies on the photo, a
 * lift there picks (`lift(true)`), off it or under two fingers nothing does; a quick second tap zooms by `zoom` instead.
 */
internal suspend fun PointerInputScope.pressToPick(haptics: Grammar, at: (Offset) -> Boolean, lift: (Boolean) -> Unit, zoom: (Offset) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var on = at(down.position)
        if (on) haptics.tick()
        try {
            var upAt = -1L
            while (true) {
                val event = awaitPointerEvent()
                // A second finger frames the photo: the loupe goes, the pinch left unconsumed to the hand's own.
                if (event.changes.count { it.pressed } > 1) break
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) {
                    upAt = c.uptimeMillis
                    break
                }
                if (on && c.positionChanged() && !at(c.position)) {
                    lift(false)
                    on = false
                }
            }
            if (upAt < 0) return@awaitEachGesture
            // A quick press waits on a second tap, which zooms; a held one picks as it lifts.
            if (upAt - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
                val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
                if (second != null) {
                    if (on) lift(false)
                    on = false
                    second.consume()
                    zoom(second.position)
                    return@awaitEachGesture
                }
            }
            if (on) {
                on = false
                lift(true)
                haptics.commit()
            }
        } finally {
            if (on) lift(false)
        }
    }
}

/** The film base's loupe over the photo while its point stands or a finger presses it to pick (see `Loupe`); nothing
 *  otherwise. `image` is the photo's rect in this box, which the loupe keeps inside; the whole box while unknown. */
@Composable
internal fun BaseLoupe(m: RollModel, pager: Pager, image: () -> Rect?) {
    BasePoint(m, pager, image)
    // A loupe already up as the stage is laid stands at rest; each press after it comes in.
    val laid = remember { m.loupe?.press }
    val l = m.loupe ?: return
    val st = DS.LoupeStyle
    val reduced = reducedMotion()
    val appear = remember(l.press) { motionShare(if (l.press == laid) 1f else 0f) }
    val leave = remember(l.press) { motionShare(0f) }
    LaunchedEffect(l.press) { appear.easeTo(1f, st.inMs, reduced) }
    LaunchedEffect(l.press, l.leaving) { if (l.leaving) leave.easeTo(1f, st.outMs, reduced) }
    val measurer = rememberTextMeasurer()
    val words = stringResource(R.string.base_uneven)
    val style = textStyle(TextRole.CAPTION).copy(color = st.captionInk, shadow = Shadow(st.captionHalo, Offset.Zero, st.captionBlur))
    val caption = if (l.probe?.uneven == true) remember(words, style) { measurer.measure(words, style) } else null
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value * (1f - leave.value) }
            .drawBehind {
                val box = Rect(Offset.Zero, size)
                val c = loupeCentre(l.finger, image()?.takeIf { it.overlaps(box) }?.intersect(box) ?: box, this)
                // Opacity alone with animations off; else it swells in round itself and a pick shrinks it into the point.
                val inScale = if (reduced) 1f else st.startScale + (1f - st.startScale) * appear.value
                val outScale = if (reduced || !l.committed) 1f else 1f - leave.value
                // The point, gone from the stage as it was let go, goes with its loupe.
                if (l.leaving) basePoint(l.finger)
                scale(outScale, l.finger) { scale(inScale, c) { loupe(l, c, caption) } }
            },
    )
}

/** The loupe drawn round `c`: the magnified photo in its disc, the crosshair, the rim, the swatch and the caption. */
private fun DrawScope.loupe(l: Loupe, c: Offset, caption: TextLayoutResult?) {
    val st = DS.LoupeStyle
    val r = st.diameter.toPx() / 2
    val uneven = l.probe?.uneven == true
    // The photo in an antialiased disc: the picture laid only where the ground's disc is, its point under the finger centred.
    drawContext.canvas.saveLayer(Rect(c, r), Paint())
    drawCircle(DS.Colour.ground, r, c)
    l.picture?.let { p ->
        val shift = Offset(((l.seen.x - l.fx) * l.shown.width).toFloat(), ((l.seen.y - l.fy) * l.shown.height).toFloat()) * st.magnify
        val at = c + shift - Offset(p.width / 2f, p.height / 2f)
        drawImage(p, IntOffset.Zero, IntSize(p.width, p.height), IntOffset(at.x.roundToInt(), at.y.roundToInt()), IntSize(p.width, p.height), blendMode = BlendMode.SrcAtop)
    }
    drawContext.canvas.restore()
    cross(c, l)
    // The rim's dashes divide its round evenly, so no seam shows where it closes.
    val ring = r - st.rim.toPx() / 2
    val dashed = if (uneven) {
        val period = (st.dash + st.dashGap).toPx()
        val k = (2 * PI.toFloat() * ring) / (period * max(1, (2 * PI * ring / period).roundToInt()))
        PathEffect.dashPathEffect(floatArrayOf(st.dash.toPx() * k, st.dashGap.toPx() * k))
    } else null
    drawCircle(st.rimInk, ring, c, style = Stroke(st.rim.toPx(), pathEffect = dashed))
    l.probe?.let { probe ->
        val a = st.swatchAngle * PI.toFloat() / 180f
        val s = c + Offset(sin(a), -cos(a)) * ring
        val (red, green, blue) = probe.swatch.map { it.toInt() and 0xFF }
        drawCircle(Color(red, green, blue), st.swatch.toPx() / 2, s)
        drawCircle(st.swatchRing, st.swatch.toPx() / 2 - st.crossPx / 2, s, style = Stroke(st.crossPx))
    }
    caption?.let { words(it, c, l.finger, r) }
}

/**
 * Four arms round the gap the base is read in, the disc the engine reads drawn to the loupe's scale (at least `gap`):
 * a pixel of white on a pixel of black either side, on whole pixels.
 */
private fun DrawScope.cross(c: Offset, l: Loupe) {
    val st = DS.LoupeStyle
    val px = st.crossPx
    val read = (l.probe?.radius ?: 0.0) * l.shown.width * st.magnify
    val half = max(st.gap.toPx(), (2 * read).toFloat()) / 2
    val arm = st.arm.toPx()
    val o = Offset(floor(c.x / px) * px + px / 2, floor(c.y / px) * px + px / 2)
    val arms = listOf(
        Rect(o.x - px / 2, o.y - half - arm, o.x + px / 2, o.y - half),
        Rect(o.x - px / 2, o.y + half, o.x + px / 2, o.y + half + arm),
        Rect(o.x - half - arm, o.y - px / 2, o.x - half, o.y + px / 2),
        Rect(o.x + half, o.y - px / 2, o.x + half + arm, o.y + px / 2),
    )
    for (a in arms) drawRect(st.haloInk, Offset(a.left - px, a.top - px), Size(a.width + 2 * px, a.height + 2 * px))
    for (a in arms) drawRect(st.crossInk, a.topLeft, a.size)
}

/**
 * The caption on the loupe's side away from the finger, which would hide it, or on the finger's when the stage ends;
 * kept within the screen's text edge on either side, as every other line of words is.
 */
private fun DrawScope.words(t: TextLayoutResult, c: Offset, finger: Offset, r: Float) {
    val st = DS.LoupeStyle
    val (gap, margin, edge) = Triple(st.captionGap.toPx(), st.margin.toPx(), DS.Touch.edge.toPx())
    val (w, h) = t.size.width.toFloat() to t.size.height.toFloat()
    val over = c.y - r - gap - h
    val under = c.y + r + gap
    val y = if (c.y < finger.y) (if (over >= margin) over else under) else (if (under + h <= size.height - margin) under else over)
    val x = (c.x - w / 2).coerceIn(edge, max(edge, size.width - edge - w))
    // On an ink plate, so the words read over any film.
    val pad = DS.Space.xs.toPx()
    drawRoundRect(st.captionHalo, Offset(x - 2 * pad, y - pad), Size(w + 4 * pad, h + 2 * pad), CornerRadius(h / 2 + pad))
    drawText(t, topLeft = Offset(x.roundToInt().toFloat(), y.roundToInt().toFloat()))
}
