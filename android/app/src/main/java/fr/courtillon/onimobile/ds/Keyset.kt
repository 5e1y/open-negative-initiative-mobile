package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

/**
 * Choices as `Tabs` in one row while every name fits its segment at this width and type size; else as balanced rows
 * of tabs (five as three over two, never one alone while avoidable), the taken one's `cap()` in its row. Only when even
 * one a row cuts a name, chips wrapping on 8 dp gaps. A radio group to TalkBack either way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Keyset(names: List<String>, selected: Int, modifier: Modifier = Modifier, enabled: Boolean = true, picked: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.BODY, Tone.INK, centred = true, emphasis = true)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = constraints.maxWidth
        val rows = remember(names, room, style, density) {
            val widths = names.map { measurer.measure(it, style, maxLines = 1).size.width }
            fun fits(row: List<Int>) = with(density) {
                val cell = (room - 2 * DS.TabsStyle.inset.roundToPx()) / maxOf(1, row.size) - 2 * DS.Space.xs.roundToPx()
                row.all { widths[it] <= cell }
            }
            (1..maxOf(1, names.size)).asSequence().map { balanced(names.size, it) }.firstOrNull { lines -> lines.all(::fits) }
        }
        if (rows != null) return@BoxWithConstraints Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            rows.forEach { row ->
                Tabs(row.map { names[it] }, row.indexOf(selected), enabled = enabled) { picked(row[it]) }
            }
        }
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

/** `n` indices in `lines` rows as even as can be, the longer rows first: five in two as three over two. */
private fun balanced(n: Int, lines: Int): List<List<Int>> {
    val base = n / lines
    val extra = n % lines
    var at = 0
    return List(lines) { line -> List(base + if (line < extra) 1 else 0) { at++ } }.filter { it.isNotEmpty() }
}
