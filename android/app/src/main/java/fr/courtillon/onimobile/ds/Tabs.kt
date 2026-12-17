package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * `ds::segmented`: every choice among a few, a hollow sunk to the canvas with one raised pill under the tab taken,
 * sliding to the next on a lively spring; a tab not taken fades its words, so a choice never moves a word.
 */
@Composable
fun Tabs(names: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(DS.TabsStyle.height)
            .alpha(if (enabled) 1f else DS.State.disabled)
            .hollow(DS.TabsStyle.radius)
            .padding(DS.TabsStyle.inset),
    ) {
        val pitch = maxWidth / maxOf(1, names.size)
        val at by animateDpAsState(pitch * selected.coerceAtLeast(0), spring(DS.Motion.lively, 500f, Dp.VisibilityThreshold), label = "pill")
        if (selected >= 0) Box(Modifier.offset(x = at).width(pitch).fillMaxHeight().pill())
        Row(Modifier.fillMaxSize()) {
            names.forEachIndexed { i, name ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { role = Role.Tab; this.selected = i == selected }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) { picked(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Label(name, Modifier.padding(horizontal = DS.Space.xs).alpha(if (i == selected) 1f else DS.State.idle), centred = true)
                }
            }
        }
    }
}

/** The tabs' raised pill: its cast shadow, its face sheened at its top and shaded at its foot, its lit edge and light. */
private fun Modifier.pill(): Modifier = drawBehind {
    val r = size.height / 2
    castShadow(r, DS.RaiseStyle.drop.toPx(), DS.RaiseStyle.blur.toPx())
    raised(DS.TabsStyle.pill, Offset.Zero, size, r)
}
