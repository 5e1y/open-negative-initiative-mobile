package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.selection.triStateToggleable

/**
 * `ds::switch`, its words after it: the slider's knob sliding on a lively spring in a slot sunk to the canvas, the slot
 * lit up to it while on, a lamp where it leaves while off; `on` null for photos standing apart, the knob halfway.
 */
@Composable
fun Switch(
    label: String,
    on: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    flipped: (Boolean) -> Unit,
) {
    val pressed by interaction.collectIsPressedAsState()
    val along by animateFloatAsState(
        when (on) { true -> 1f; false -> 0f; null -> 0.5f },
        spring(DS.Motion.lively, 500f, 0.001f),
        label = "switch",
    )
    val deep by animateFloatAsState(if (enabled && pressed) 1f else 0f, tween(DS.Motion.riseMs.toInt()), label = "deep")
    val state = when (on) { true -> ToggleableState.On; false -> ToggleableState.Off; null -> ToggleableState.Indeterminate }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.Touch.target)
            .alpha(if (enabled) 1f else DS.State.disabled)
            .triStateToggleable(state, interaction, null, enabled = enabled, role = Role.Switch) { flipped(on != true) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
    ) {
        val knob = DS.SliderStyle.knobWidth
        val travel = DS.SwitchStyle.travel
        Box(Modifier.size(knob + travel, DS.SliderStyle.knobHeight + DS.SliderStyle.knobGrow * 2).drawBehind { slot(along, deep) })
        Label(label, Modifier.weight(1f), wrap = true)
    }
}

/** The slot, its lit stretch and its lamp under its rim, then the knob `along` its travel. */
private fun DrawScope.slot(along: Float, deep: Float) {
    val knob = DS.SliderStyle.knobWidth.toPx()
    val travel = DS.SwitchStyle.travel.toPx()
    val tall = DS.SwitchStyle.slot.toPx()
    val top = (size.height - tall) / 2
    val x = knob / 2 + travel * along
    drawHollow(Offset(0f, top), Size(size.width, tall), tall / 2, DS.HollowStyle.slot) {
        drawRoundRect(DS.Colour.latch, Offset(0f, top), Size(x, tall), CornerRadius(tall / 2))
        // The lamp the knob uncovers as it leaves: dark on its glass, its ring in the secondary ink.
        val line = DS.Stroke.hairline.toPx()
        val lamp = DS.ButtonStyle.lamp.toPx()
        val lampAt = Offset(knob + (travel - lamp) / 2 + lamp / 2, size.height / 2)
        drawCircle(DS.Colour.screen, lamp / 2, lampAt)
        drawCircle(DS.Ink.secondary, lamp / 2 - line / 2, lampAt, style = Stroke(line))
    }
    val grow = DS.SliderStyle.knobGrow.toPx() * deep
    val (w, h) = (knob + 2 * grow) to (DS.SliderStyle.knobHeight.toPx() + 2 * grow)
    val origin = Offset(x - w / 2, (size.height - h) / 2)
    cap(DS.SliderStyle.knob, origin, Size(w, h), minOf(w, h) / 2, made = Size(knob, DS.SliderStyle.knobHeight.toPx()))
}
