package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer

/** The most choices laid as segments; past it, or when a name would be cut, they wrap as chips. */
private const val SEGMENTS = 4

/**
 * Choices as `Tabs` while they are four at most and every name fits its segment; else as chips wrapping on 8 dp gaps,
 * the one taken in the segments' chosen `cap()`, the others in a hollow. A radio group to TalkBack either way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Keyset(names: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY, Tone.INK, centred = true, emphasis = true)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = constraints.maxWidth
        val fits = names.size <= SEGMENTS && remember(names, room, style, density) {
            val cell = with(density) { (room - 2 * DS.TabsStyle.inset.roundToPx()) / maxOf(1, names.size) - 2 * DS.Space.xs.roundToPx() }
            names.all { measurer.measure(it, style, maxLines = 1).size.width <= cell }
        }
        if (fits) return@BoxWithConstraints Tabs(names, selected, enabled = enabled, picked = picked)
        val haptics = LocalHaptics.current
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
            verticalArrangement = Arrangement.spacedBy(DS.Space.s),
        ) {
            names.forEachIndexed { i, name ->
                val chosen = i == selected
                val face = if (chosen) Modifier.alpha(if (enabled) 1f else DS.State.disabled).pill() else Modifier.hollow(DS.TabsStyle.radius)
                Box(
                    Modifier
                        .heightIn(min = DS.TabsStyle.height)
                        .then(face)
                        .semantics { role = Role.RadioButton; this.selected = chosen }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            if (!chosen) haptics.tick()
                            picked(i)
                        }
                        .padding(horizontal = DS.Space.m),
                    contentAlignment = Alignment.Center,
                ) {
                    Label(name, tone = if (!enabled) Tone.OFF else if (chosen) Tone.INK else Tone.INK2, centred = true, emphasis = chosen, wrap = true)
                }
            }
        }
    }
}
