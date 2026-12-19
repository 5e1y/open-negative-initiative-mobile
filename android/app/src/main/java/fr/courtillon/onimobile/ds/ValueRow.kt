package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape

/**
 * A row's fill (direction §2.4): inset `rowInset` from its parent's edges, its corners the parent's less that inset,
 * `fill` at `lit`, the press and the open state alike.
 */
internal fun Modifier.rowFill(lit: () -> Float, fill: Color, parent: Dp = DS.Corner.card): Modifier = drawBehind {
    val shown = lit()
    if (shown <= 0f) return@drawBehind
    val inset = DS.Rhythm.rowInset.toPx()
    drawRoundRect(
        fill,
        Offset(inset, 0f),
        Size(size.width - 2 * inset, size.height),
        CornerRadius(DS.Corner.inner(parent, DS.Rhythm.rowInset).toPx()),
        alpha = shown,
    )
}

/**
 * `ds::value_row` (direction §4.4): 56 tall, the whole row the target; `title` Body `ink2` at the left, `value` Body
 * Medium `ink` at the right, 8 before a 20 dp chevron. Under the finger the row fill, `surface` on the ground, `control`
 * on a surface (`raised`). `labelled` false where words over it already name it; `trailing`, a picture of the value;
 * `leading`, a picture before the words; `stacked`, the label over the value, both at the start.
 */
@Composable
fun ValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    labelled: Boolean = true,
    raised: Boolean = false,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    stacked: Boolean = false,
    note: String? = null,
    opened: () -> Unit,
) {
    val s = DS.ValueRowStyle
    val lit by fade(enabled && interaction.collectIsPressedAsState().value)
    val help = stringResource(R.string.value_change, title, value)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = s.height)
            .rowFill({ lit }, if (raised) DS.Colour.control else DS.Colour.surface)
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = opened)
            .semantics(mergeDescendants = true) { contentDescription = help }
            .padding(horizontal = s.inset + s.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.gap),
    ) {
        val off = if (enabled) null else Tone.OFF
        leading?.invoke()
        if (stacked) Column(Modifier.weight(1f).padding(vertical = s.stackedPad)) {
            // Its name over its value, each whole on its own line: a long label never squeezes a file's name.
            if (labelled) Label(title, Modifier.clearAndSetSemantics {}, tone = off ?: Tone.INK2, wrap = true)
            Label(value, Modifier.clearAndSetSemantics {}, tone = off ?: Tone.INK, emphasis = true, wrap = true)
            // Stacked only: one grey caption under the value saying what the row is for.
            if (note != null) Label(note, Modifier.clearAndSetSemantics {}, role = TextRole.CAPTION, tone = off ?: Tone.INK2, wrap = true)
        } else {
            if (labelled) Label(title, Modifier.clearAndSetSemantics {}, tone = off ?: Tone.INK2)
            Box(Modifier.weight(1f), contentAlignment = if (labelled) Alignment.CenterEnd else Alignment.CenterStart) {
                Label(value, Modifier.clearAndSetSemantics {}, tone = off ?: Tone.INK, emphasis = true)
            }
        }
        trailing?.invoke()
        Icon(Icons.chevronRight, Modifier.size(s.chevron), if (enabled) DS.Colour.ink2 else DS.Colour.inkOff)
    }
}

/**
 * An inline radio row (direction §4.4): the value row's anatomy with a 20 dp check in `ink` at the right of the one
 * chosen; `picture` before the words, a photo's tile. One of a radio group.
 */
@Composable
fun RadioRow(
    text: String,
    chosen: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    raised: Boolean = false,
    picture: (@Composable () -> Unit)? = null,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    picked: () -> Unit,
) {
    val s = DS.ValueRowStyle
    val haptics = LocalHaptics.current
    val lit by fade(enabled && interaction.collectIsPressedAsState().value)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = s.height)
            .rowFill({ lit }, if (raised) DS.Colour.control else DS.Colour.surface)
            .selectable(chosen, interaction, null, enabled = enabled, role = Role.RadioButton) {
                if (!chosen) haptics.tick()
                picked()
            }
            .padding(horizontal = s.inset + s.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Rhythm.rowText),
    ) {
        picture?.invoke()
        Label(text, Modifier.weight(1f), tone = if (enabled) Tone.INK else Tone.OFF, emphasis = chosen)
        Box(Modifier.size(s.chevron)) { if (chosen) Icon(Icons.check, Modifier.size(s.chevron), DS.Colour.ink) }
    }
}

/** A count pill (direction §4.6, §4.11): Caption Medium `ink2` on `control`, 24 tall, full radius. */
@Composable
fun CountPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = DS.PanelStyle.count)
            .background(DS.PanelStyle.countFill, CircleShape)
            .padding(horizontal = DS.PanelStyle.countPad),
        contentAlignment = Alignment.Center,
    ) { Label(text, role = TextRole.CAPTION, tone = Tone.INK2, emphasis = true) }
}
