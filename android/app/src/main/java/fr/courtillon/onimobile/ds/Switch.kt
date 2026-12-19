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
import androidx.compose.foundation.layout.defaultMinSize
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
 * `ds::switch` (direction §4.9) at the end of its words' first line, 52 × 32 in a 48 target: OFF the owner's hollow
 * ringed in `chosen` and a `chosen` disc, ON a lit neutral track and an `ink` cap, mixed a dash. Flipping it ticks. `on` null for photos apart; idle, it says its `reason`. With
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
    val along by animateChrome(when (if (peeked) on?.not() else on) { true -> 1f; false -> 0f; null -> 0.5f })
    // The slot's grey and the knob's face are inks: they fade as inks do, apart from the knob's spring.
    val fill by fade(on != false)
    val face by fade(on == true)
    val mixed by fade(on == null)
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
                    tween(if (peeked) DS.Motion.fadeInMs else DS.Motion.fadeOutMs),
                    label = "without",
                )
                Label(label, Modifier.struck { without }, tone = if (!enabled) Tone.OFF else if (peeked) Tone.INK2 else Tone.INK, wrap = true)
                if (!enabled && !reason.isNullOrEmpty()) {
                    BasicText(reason, style = textStyle(TextRole.CAPTION, Tone.INK2), maxLines = SwitchFeel.reasonLines, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(onFirstLine().alpha(dim).size(DS.SwitchStyle.width, DS.SwitchStyle.height).drawWithCache {
                val well = SlotInks(this, size)
                onDrawBehind { slot(well, along, fill, face, mixed, deep) }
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
        modifier.defaultMinSize(DS.Touch.target, DS.Touch.target).alpha(if (enabled) 1f else DS.State.disabled).triStateToggleable(state, interaction, null, enabled = enabled, role = Role.Switch) {
            haptics.tick()
            flipped(on != true)
        },
        contentAlignment = Alignment.Center,
    ) {
        val pressed by interaction.collectIsPressedAsState()
        val along by animateChrome(when (on) { true -> 1f; false -> 0f; null -> 0.5f })
        val fill by fade(on != false)
        val face by fade(on == true)
        val mixed by fade(on == null)
        val deep by pressDepth(enabled && pressed)
        Box(Modifier.size(DS.SwitchStyle.width, DS.SwitchStyle.height).drawWithCache {
            val well = SlotInks(this, size)
            onDrawBehind { slot(well, along, fill, face, mixed, deep) }
        })
    }
}
/** The slot's hollow, made once a size rather than at every frame drawn. */
private class SlotInks(density: Density, size: Size) {
    val well = density.hollow(Offset.Zero, size, size.height / 2, DS.HollowStyle.slot)
    /** The layer the ON thumb's cap fades in on. */
    val veil = Paint()
}

/**
 * The track: the owner's hollow ringed in `chosen`, `switchOn` over it by `fill`; then the thumb `along` its travel, a
 * 16 dp `chosen` disc OFF, a 24 dp `ink` `cap()` ON (`face`), 28 under the finger (`deep`); mixed, a dash instead.
 */
private fun DrawScope.slot(inks: SlotInks, along: Float, fill: Float, face: Float, mixed: Float, deep: Float) {
    val s = DS.SwitchStyle
    val tall = size.height
    inks.well.under(this, DS.HollowStyle.slot.floor)
    if (fill > 0f) drawRoundRect(s.onTrack, Offset.Zero, size, CornerRadius(tall / 2), alpha = fill)
    inks.well.over(this)
    if (fill < 1f) {
        val w = s.rimWidth.toPx()
        drawRoundRect(s.rim, Offset(w / 2, w / 2), Size(size.width - w, tall - w), CornerRadius((tall - w) / 2), alpha = 1f - fill, style = Stroke(w))
    }
    if (mixed > 0f) {
        val long = s.dash.toPx()
        val thick = s.dashThick.toPx()
        drawRoundRect(s.onThumb, Offset((size.width - long) / 2, (tall - thick) / 2), Size(long, thick), CornerRadius(thick / 2), alpha = mixed)
    }
    val shown = 1f - mixed
    if (shown <= 0f) return
    val rest = s.thumbOff.toPx() + (s.thumbOn.toPx() - s.thumbOff.toPx()) * face
    val d = rest + (s.thumbPressed.toPx() - rest) * deep
    val centre = Offset(tall / 2 + (size.width - tall) * along, tall / 2)
    // Held, the thumb stretches toward the side it would cross to, so the press already says where it will go.
    val extra = s.thumbStretch.toPx() * deep
    val origin = Offset(centre.x - d / 2 - if (along >= 0.5f) extra else 0f, centre.y - d / 2)
    val box = Size(d + extra, d)
    if (face < 1f) drawRoundRect(s.offThumb, origin, box, CornerRadius(d / 2), alpha = (1f - face) * shown)
    if (face <= 0f) return
    // At rest ON the cap is drawn straight, never through a layer: the same lit `ink` knob in every list and card.
    if (face >= 1f && shown >= 1f) return cap(s.onThumb, origin, box, d / 2)
    drawIntoCanvas { canvas ->
        inks.veil.alpha = face * shown
        canvas.saveLayer(Rect(origin, box), inks.veil)
        cap(s.onThumb, origin, box, d / 2)
        canvas.restore()
    }
}
