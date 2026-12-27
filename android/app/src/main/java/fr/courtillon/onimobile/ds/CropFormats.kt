package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.flow.first
import kotlin.math.max
import kotlin.math.roundToInt

/** One format of the crop: its `name`, and width over height as its frame would stand, none where it is free. */
data class FormatFace(val name: String, val ratio: Float?)

/**
 * The crop's formats side by side, each its shape and its name, the one held on a pill sliding to it on CHROME; a tap says
 * `picked`, the one held included, which turns it the other way up. Longer than its room, the row brings that one to its middle.
 */
@Composable
fun Formats(faces: List<FormatFace>, at: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) {
    val s = ShortcutStyle
    val c = CropStyle
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY)
    val extra = with(density) { (s.pad * 2 + c.glyph + c.glyphGap).roundToPx() }
    val side = with(density) { s.side.roundToPx() }
    // Measured ahead of the layout, so the pill lies under its format from the first frame.
    val wide = remember(faces, style, density) { faces.map { measurer.measure(it.name, style, maxLines = 1, softWrap = false).size.width + extra } }
    val starts = remember(wide) { wide.runningFold(0, Int::plus) }
    if (faces.isEmpty()) return
    val on = at.coerceIn(faces.indices)
    val scroll = rememberScrollState()
    LaunchedEffect(on, wide) {
        val view = snapshotFlow { scroll.viewportSize }.first { it > 0 }
        val to = (side + starts[on] + wide[on] / 2 - view / 2).coerceIn(0, scroll.maxValue)
        if (to != scroll.value) scroll.revealBy((to - scroll.value).toFloat())
    }
    val left by animateChrome(starts[on].toFloat())
    val width by animateChrome(wide[on].toFloat())
    Box(modifier.height(s.height).horizontalScroll(scroll).padding(horizontal = s.side), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier.layout { measurable, _ ->
                val pill = measurable.measure(Constraints.fixed(width.roundToInt().coerceAtLeast(0), s.pill.roundToPx()))
                layout(pill.width, pill.height) { pill.placeRelative(left.roundToInt(), 0) }
            }.background(DS.Colour.chosen, DS.Corner.full),
        )
        Row(Modifier.fillMaxHeight().selectableGroup()) {
            faces.forEachIndexed { i, f ->
                val lit = i == on
                Row(
                    Modifier
                        .width(with(density) { wide[i].toDp() })
                        .fillMaxHeight()
                        .semantics(mergeDescendants = true) {
                            role = Role.RadioButton
                            selected = lit
                            contentDescription = f.name
                        }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            haptics.tick()
                            picked(i)
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(f.ratio, if (lit) DS.Colour.ink else DS.Colour.ink2)
                    Label(f.name, Modifier.padding(start = c.glyphGap), tone = if (lit) Tone.INK else Tone.INK2)
                }
            }
        }
    }
}

/** A format's shape, turning into the other way up on CHROME; a free one is four corners. */
@Composable
private fun Glyph(ratio: Float?, ink: Color) {
    val r = ratio ?: 1f
    val w by animateChrome(if (r >= 1f) 1f else r)
    val h by animateChrome(if (r >= 1f) 1 / r else 1f)
    Box(Modifier.size(CropStyle.glyph).drawBehind {
        val line = CropStyle.glyphLine.toPx()
        val room = size.minDimension - line
        val box = Size(room * w, room * h)
        val from = Offset((size.width - box.width) / 2, (size.height - box.height) / 2)
        if (ratio == null) corners(from, box, line, ink) else drawRoundRect(ink, from, box, CornerRadius(line), Stroke(line))
    })
}

private fun DrawScope.corners(from: Offset, box: Size, line: Float, ink: Color) {
    val arm = max(line, box.width * CropStyle.glyphArm)
    for (right in listOf(false, true)) for (foot in listOf(false, true)) {
        val c = Offset(from.x + if (right) box.width else 0f, from.y + if (foot) box.height else 0f)
        drawLine(ink, c, c + Offset(if (right) -arm else arm, 0f), line, StrokeCap.Round)
        drawLine(ink, c, c + Offset(0f, if (foot) -arm else arm), line, StrokeCap.Round)
    }
}
