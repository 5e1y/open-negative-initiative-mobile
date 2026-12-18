package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * `ds::segmented`: every choice among a few, a hollow sunk to the canvas with a keycap pill under the tab taken,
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
        val haptics = LocalHaptics.current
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
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            // Another tab taken is a step of the option; the one taken already says nothing.
                            if (i != selected) haptics.tick()
                            picked(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // The chosen tab's words in the selection's white, the others faded to the unchosen ink, both ways alike.
                    val ink by animateFloatAsState(
                        if (i == selected) 1f else DS.TabsStyle.unchosen.alpha / DS.Ink.selected.alpha,
                        tween(DS.Motion.fadeInMs),
                        label = "ink",
                    )
                    Label(name, Modifier.padding(horizontal = DS.Space.xs).graphicsLayer { alpha = ink }, tone = Tone.SELECTED, centred = true)
                }
            }
        }
    }
}

/** The tabs' chosen pill: a keycap in the hollow, its corners the hollow's less the inset. */
internal fun Modifier.pill(): Modifier = drawBehind { cap(DS.TabsStyle.pill, Offset.Zero, size, size.height / 2) }
