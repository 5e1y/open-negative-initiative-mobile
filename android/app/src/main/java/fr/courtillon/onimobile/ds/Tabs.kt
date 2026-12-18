package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/**
 * `ds::segmented` (direction §4.3): two to four equal choices in the owner's hollow, 48 tall, a `cap()` of `chosen`
 * under the one taken, moving on CHROME; its words Body Medium `ink`, the others Body `ink2`. A radio group to TalkBack.
 */
@Composable
fun Tabs(names: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.TabsStyle.height)
            .height(DS.TabsStyle.height)
            .selectableGroup()
            .hollow(DS.TabsStyle.radius)
            .padding(DS.TabsStyle.inset),
    ) {
        val haptics = LocalHaptics.current
        val pitch = maxWidth / maxOf(1, names.size)
        val at by animateChrome(pitch * selected.coerceAtLeast(0))
        // Idle, the chosen cap dims and the names read in `inkOff`: one dimming, so they hold the idle floor.
        if (selected >= 0) Box(Modifier.offset(x = at).width(pitch).fillMaxHeight().alpha(if (enabled) 1f else DS.State.disabled).pill())
        Row(Modifier.fillMaxSize()) {
            names.forEachIndexed { i, name ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { role = Role.RadioButton; this.selected = i == selected }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            // Another tab taken is a step of the option; the one taken already says nothing.
                            if (i != selected) haptics.tick()
                            picked(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val chosen = i == selected
                    Label(name, Modifier.padding(horizontal = DS.Space.xs), tone = if (!enabled) Tone.OFF else if (chosen) Tone.INK else Tone.INK2, centred = true, emphasis = chosen)
                }
            }
        }
    }
}

/** The tabs' chosen pill: a keycap in the hollow, its corners the hollow's less the inset. */
internal fun Modifier.pill(): Modifier = drawBehind { cap(DS.TabsStyle.pill, Offset.Zero, size, size.height / 2) }
