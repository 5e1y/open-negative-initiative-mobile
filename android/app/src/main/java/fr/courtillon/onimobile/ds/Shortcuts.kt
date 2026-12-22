package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Short words that lead to places in the list under them, the one it stands at (`at`) on a pill sliding from word to
 * word on CHROME; the row brings that word to its middle by itself as the list scrolls. A tap says `picked`.
 */
@Composable
fun Shortcuts(names: List<String>, at: Int, modifier: Modifier = Modifier, picked: (Int) -> Unit) {
    val s = ShortcutStyle
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY)
    val (pad, side) = with(density) { s.pad.roundToPx() to s.side.roundToPx() }
    // Measured ahead of the layout: the pill lies under its word from the first frame.
    val wide = remember(names, style, density) { names.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width + 2 * pad } }
    val starts = remember(wide) { wide.runningFold(0, Int::plus) }
    val on = at.coerceIn(0, (names.size - 1).coerceAtLeast(0))
    if (names.isEmpty()) return
    val scroll = rememberScrollState()
    LaunchedEffect(on, wide) {
        val view = snapshotFlow { scroll.viewportSize }.first { it > 0 }
        val to = (side + starts[on] + wide[on] / 2 - view / 2).coerceIn(0, scroll.maxValue)
        if (to != scroll.value) scroll.revealBy((to - scroll.value).toFloat())
    }
    val left by animateChrome(starts[on].toFloat())
    val width by animateChrome(wide[on].toFloat())
    Box(modifier.fillMaxWidth().height(s.height).horizontalScroll(scroll).padding(horizontal = s.side), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier.layout { measurable, _ ->
                val pill = measurable.measure(Constraints.fixed(width.roundToInt().coerceAtLeast(0), s.pill.roundToPx()))
                layout(pill.width, pill.height) { pill.placeRelative(left.roundToInt(), 0) }
            }.background(DS.Colour.chosen, DS.Corner.full),
        )
        Row(Modifier.fillMaxHeight().selectableGroup()) {
            names.forEachIndexed { i, name ->
                Box(
                    Modifier
                        .width(with(density) { wide[i].toDp() })
                        .fillMaxHeight()
                        .semantics {
                            role = Role.Tab
                            selected = i == on
                        }
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptics.tick()
                            picked(i)
                        },
                    contentAlignment = Alignment.Center,
                ) { Label(name, tone = if (i == on) Tone.INK else Tone.INK2) }
            }
        }
    }
}
