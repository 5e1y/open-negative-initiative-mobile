package fr.courtillon.onimobile.ds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import fr.courtillon.onimobile.R

/**
 * A value that opens its picker: the value in a control's hollow, a chevron at its right; under the finger the floor
 * lifts a step and a detent ticks, and a new value crossfades in. `title` names what the value is, for the screen reader;
 * `trailing` shows beside the chevron, a picture of the value.
 */
@Composable
fun ValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    trailing: (@Composable () -> Unit)? = null,
    opened: () -> Unit,
) {
    val touched by interaction.collectIsPressedAsState()
    val pressed = enabled && touched
    val floor by animateColorAsState(
        if (pressed) DS.HollowStyle.pressedFloor else DS.HollowStyle.control.floor,
        tween(DS.Motion.fadeInMs),
        label = "floor",
    )
    // The detent, felt as the floor lifts.
    val haptics = LocalHaptics.current
    LaunchedEffect(touched) { if (touched && enabled) haptics.tick() }
    val help = stringResource(R.string.value_change, title, value)
    Row(
        modifier
            .fillMaxWidth()
            .height(DS.ValueRowStyle.height)
            .alpha(if (enabled) 1f else DS.State.disabled)
            .drawWithCache {
                val well = hollow(Offset.Zero, size, size.height / 2, DS.HollowStyle.control)
                onDrawBehind {
                    well.under(this, floor)
                    well.over(this)
                }
            }
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = opened)
            .semantics { contentDescription = help }
            .padding(horizontal = DS.ValueRowStyle.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
    ) {
        // A new value hands over to the last where it stands, so the row never moves.
        Crossfade(value, Modifier.weight(1f), tween(DS.Motion.handoverMs, easing = LinearOutSlowInEasing), label = "value") {
            Label(it, Modifier.clearAndSetSemantics {}, weight = FontWeight.Medium)
        }
        trailing?.invoke()
        Icon(Icons.chevronRight, Modifier.size(DS.ValueRowStyle.chevron), DS.Ink.secondary)
    }
}
