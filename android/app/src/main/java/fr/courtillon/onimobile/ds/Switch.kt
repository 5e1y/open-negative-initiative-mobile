package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/**
 * `ds::switch` at the end of its words' first line: the slider's knob in a slot sunk to the canvas, a lamp where it
 * leaves; on, the slot a calm grey and the knob's face lit. `on` null for photos apart; idle, it says its `reason`. With
 * `peek`, a finger held still on it shows the photo without it; `peeked`, its words are struck, its knob on the other side.
 */
@Composable
fun Switch(
    label: String,
    on: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    reason: String? = null,
    peek: ((Boolean) -> Unit)? = null,
    peeked: Boolean = false,
    flipped: (Boolean) -> Unit,
) {
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    // A switch is at rest on the side it does not stand on: without it, the knob crosses there.
    val along by animatePop(when (if (peeked) on?.not() else on) { true -> 1f; false -> 0f; null -> 0.5f })
    // The slot's grey and the knob's face are inks: they fade as inks do, apart from the knob's spring.
    val fill by fade(on != false)
    val face by fade(on == true)
    val deep by pressDepth(enabled && pressed)
    val state = when (on) { true -> ToggleableState.On; false -> ToggleableState.Off; null -> ToggleableState.Indeterminate }
    val said = stringResource(if (on == true) R.string.switch_on else R.string.switch_off)
    val dim = if (enabled) 1f else DS.State.disabled
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.Touch.target)
            .semantics { if (on != null) stateDescription = said }
            .triStateToggleable(state, interaction, null, enabled = enabled, role = Role.Switch) {
                haptics.tick()
                flipped(on != true)
            }
            .peekable(peek = peek),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Column(Modifier.weight(1f).alignByBaseline()) {
                val without by animateFloatAsState(
                    if (peeked) 1f else 0f,
                    tween(if (peeked) DS.Motion.strikeMs else DS.Motion.peekOutMs),
                    label = "without",
                )
                Label(label, Modifier.alpha(dim).struck { without }, tone = if (peeked) Tone.TERTIARY else Tone.PRIMARY, wrap = true)
                if (!enabled && !reason.isNullOrEmpty()) {
                    BasicText(reason, style = textStyle(TextRole.CAPTION, Tone.SECONDARY), maxLines = SwitchFeel.reasonLines, overflow = TextOverflow.Ellipsis)
                }
            }
            val knob = DS.SliderStyle.knobWidth
            val travel = DS.SwitchStyle.travel
            Box(onFirstLine().alpha(dim).size(knob + travel, DS.SliderStyle.knobHeight + DS.SliderStyle.knobGrow * 2).drawWithCache {
                val well = SlotInks(this, size)
                onDrawBehind { slot(well, along, fill, face, deep) }
            })
        }
    }
}

/** A switch's place beside words standing on their baseline in a row: centred on their first line, half a capital up. */
@Composable
internal fun RowScope.onFirstLine(): Modifier {
    val lift = with(LocalDensity.current) { (DS.Type.body.fontSize.toPx() * SwitchFeel.capHalf).roundToInt() }
    return Modifier.alignBy { it.measuredHeight / 2 + lift }
}

/** The switch bare, for a place whose own words name it: the whole of `modifier` takes the finger, the slot at its centre. */
@Composable
fun Switch(
    on: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    flipped: (Boolean) -> Unit,
) {
    val haptics = LocalHaptics.current
    val state = when (on) { true -> ToggleableState.On; false -> ToggleableState.Off; null -> ToggleableState.Indeterminate }
    Box(
        modifier.alpha(if (enabled) 1f else DS.State.disabled).triStateToggleable(state, interaction, null, enabled = enabled, role = Role.Switch) {
            haptics.tick()
            flipped(on != true)
        },
        contentAlignment = Alignment.Center,
    ) {
        val pressed by interaction.collectIsPressedAsState()
        val along by animatePop(when (on) { true -> 1f; false -> 0f; null -> 0.5f })
        val fill by fade(on != false)
        val face by fade(on == true)
        val deep by pressDepth(enabled && pressed)
        Box(Modifier.size(DS.SliderStyle.knobWidth + DS.SwitchStyle.travel, DS.SliderStyle.knobHeight + DS.SliderStyle.knobGrow * 2).drawWithCache {
            val well = SlotInks(this, size)
            onDrawBehind { slot(well, along, fill, face, deep) }
        })
    }
}
/** The slot's hollow and the lamp's ring, made once a size rather than at every frame drawn. */
private class SlotInks(density: Density, size: Size) {
    val tall = with(density) { DS.SwitchStyle.slot.toPx() }
    val top = (size.height - tall) / 2
    val well = density.hollow(Offset(0f, top), Size(size.width, tall), tall / 2, DS.HollowStyle.slot)
    val line = with(density) { DS.Stroke.hairline.toPx() }
    val ring = Stroke(line)
    /** The layer the knob's lit face fades in on. */
    val veil = Paint()
}

/** The slot, its stretch lit by `fill` and its lamp under its rim, then the knob `along` its travel, its face lit by `face`. */
private fun DrawScope.slot(inks: SlotInks, along: Float, fill: Float, face: Float, deep: Float) {
    val knob = DS.SliderStyle.knobWidth.toPx()
    val travel = DS.SwitchStyle.travel.toPx()
    val tall = inks.tall
    val x = knob / 2 + travel * along
    inks.well.under(this, DS.HollowStyle.slot.floor)
    if (fill > 0f) drawRoundRect(SwitchFeel.on, Offset(0f, inks.top), Size(x, tall), CornerRadius(tall / 2), alpha = fill)
    // The lamp the knob uncovers as it leaves: dark on its glass, its ring in the secondary ink.
    val lamp = DS.ButtonStyle.lamp.toPx()
    val lampAt = Offset(knob + (travel - lamp) / 2 + lamp / 2, size.height / 2)
    drawCircle(DS.Colour.screen, lamp / 2, lampAt)
    drawCircle(DS.Ink.secondary, lamp / 2 - inks.line / 2, lampAt, style = inks.ring)
    inks.well.over(this)
    val grow = DS.SliderStyle.knobGrow.toPx() * deep
    val (w, h) = (knob + 2 * grow) to (DS.SliderStyle.knobHeight.toPx() + 2 * grow)
    val origin = Offset(x - w / 2, (size.height - h) / 2)
    val box = Size(w, h)
    val made = Size(knob, DS.SliderStyle.knobHeight.toPx())
    // One keycap, in the knob's grey or the full ink; between the two the lit one fades in over the other.
    if (face < 1f) cap(DS.SliderStyle.knob, origin, box, minOf(w, h) / 2, made = made)
    if (face >= 1f) cap(SwitchFeel.knobOn, origin, box, minOf(w, h) / 2, made = made)
    else if (face > 0f) drawIntoCanvas { canvas ->
        inks.veil.alpha = face
        canvas.saveLayer(Rect(origin, box), inks.veil)
        cap(SwitchFeel.knobOn, origin, box, minOf(w, h) / 2, made = made)
        canvas.restore()
    }
}
