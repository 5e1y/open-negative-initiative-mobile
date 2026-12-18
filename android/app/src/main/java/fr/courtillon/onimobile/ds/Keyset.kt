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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer

/**
 * Choices as `Tabs` in one row while every name fits its segment at this width and type size; else as balanced rows
 * of tabs (five as three over two, never one alone while avoidable), the taken one's flat face in its row. Only when
 * even one a row cuts a name, chips wrapping on 8 dp gaps, each a hollow. A radio group to TalkBack either way.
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
        val group = Modifier.selectableGroup().semantics { collectionInfo = CollectionInfo(1, names.size) }
        if (rows != null) return@BoxWithConstraints Column(Modifier.fillMaxWidth().then(group), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            rows.forEach { row ->
                // Across rows the face fades out and in where it stands; it slides only within a row.
                Segments(row.map { names[it] }, row.indexOf(selected), enabled = enabled, grouped = false, first = row.first()) { picked(row[it]) }
            }
        }
        val haptics = LocalHaptics.current
        FlowRow(
            Modifier.fillMaxWidth().then(group),
            horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
            verticalArrangement = Arrangement.spacedBy(DS.Space.s),
        ) {
            names.forEachIndexed { i, name ->
                val chosen = i == selected
                // Every chip a hollow; the chosen one's flat face inset inside its own.
                val face = if (chosen) {
                    Modifier.padding(DS.TabsStyle.inset).drawBehind { segmentFace(0f, size.width, enabled, 1f) }
                        .padding(horizontal = DS.Space.m - DS.TabsStyle.inset)
                } else {
                    Modifier.padding(horizontal = DS.Space.m)
                }
                Box(
                    Modifier
                        .heightIn(min = DS.TabsStyle.height)
                        .hollow(DS.TabsStyle.radius)
                        .semantics {
                            role = Role.RadioButton
                            this.selected = chosen
                            collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                        }
                        .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) {
                            if (!chosen) haptics.tick()
                            picked(i)
                        }
                        .then(face),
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
