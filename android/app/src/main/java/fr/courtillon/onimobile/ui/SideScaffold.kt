package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.ceil

// Scaffold for briefs B and C's seams (landscape §12): the integrator deletes this file once theirs are merged.

internal var ToolsState.sliding: Boolean
    get() = false
    set(@Suppress("UNUSED_PARAMETER") v) {}

@Stable internal class ToolsLogic(
    val list: List<Effect>, val open: Effect?, val centred: Int?, val over: Effect?,
    val tapped: (Effect) -> Unit, val stepped: (Int) -> Unit, val gap: (Int) -> Float,
)

@Composable
internal fun rememberToolsLogic(m: RollModel, state: ToolsState, zone: Dp, side: Boolean): ToolsLogic =
    ToolsLogic(emptyList(), null, null, null, {}, {}, { 0f })

@Composable
internal fun SideRow(m: RollModel, logic: ToolsLogic, state: ToolsState, height: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height))
}

@Composable
internal fun SideColumn(m: RollModel, logic: ToolsLogic, state: ToolsState, size: ToolsSize, across: Dp, asks: ToolsAsks, modifier: Modifier = Modifier) {
    Box(modifier.width(across).fillMaxHeight())
}

@Composable
internal fun SidePlate(m: RollModel, logic: ToolsLogic, state: ToolsState, sheeted: Boolean, modifier: Modifier = Modifier) {
    Box(modifier)
}

internal val ToolsStyle.sideCompactBelow: Dp get() = DS.EditorStyle.columnMost
internal val ToolsStyle.sideRowMost: Dp get() = DS.EditorStyle.columnMost * 1.6f

internal fun ToolsStyle.sideColumn(fontScale: Float): Dp {
    val step = DS.Space.s.value
    val least = DS.Touch.target * 2 + DS.Space.s
    val most = DS.Touch.target * 3 + DS.Space.m
    return (least * (ceil(least.value * fontScale / step) * step / least.value)).coerceIn(least, most)
}

internal fun ToolsStyle.sideRowOf(compact: Boolean, fontScale: Float): Dp {
    val floor = (if (compact) zoneBandCompact else zoneBand) + DS.Space.s
    val line = DS.Space.ml + DS.Space.xs / 2
    return maxOf(floor, line * fontScale + DS.Space.l + DS.Space.s)
}
