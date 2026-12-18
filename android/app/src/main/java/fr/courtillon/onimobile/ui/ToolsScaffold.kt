package fr.courtillon.onimobile.ui

// Stand-ins for brief B's §12 seams (ToolsStyle side tokens, the vertical Carousel, anchored centring); delete at merge.
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel

internal val ToolsStyle.sideCompactBelow: Dp get() = DS.Space.xl * 12 + DS.Space.m
internal val ToolsStyle.headTall: Dp get() = DS.Touch.target
internal val ToolsStyle.headTop: Dp get() = DS.Space.s
internal val ToolsStyle.sideRowMost: Dp get() = DS.Space.xl * 20
internal val ToolsStyle.sideTrackLeast: Dp get() = DS.Space.xl * 5
internal val ToolsStyle.plateFill: Color get() = DS.Colour.ground.copy(alpha = 0.8f)
internal val ToolsStyle.plateHeight: Dp get() = DS.Space.xl
internal val ToolsStyle.platePad: Dp get() = DS.Space.m
internal val ToolsStyle.plateInset: Dp get() = DS.Space.sm
internal val ToolsStyle.plateGap: Dp get() = DS.Space.sm
internal val ToolsStyle.plateHoldMs: Long get() = 1200L

internal fun LazyListState.centred(gap: (Int) -> Float, anchor: ((Int, Int) -> Int)?): Int? = centred(gap)
internal fun LazyListState.toCentre(key: String, gap: (Int) -> Float, anchor: ((Int, Int) -> Int)?): Float? = toCentre(key, gap)
internal fun ringAnchor(size: ToolsSize, density: Density): (Int, Int) -> Int = { _, body -> body / 2 }

@Composable
internal fun Carousel(
    m: RollModel, effects: List<Effect>, centred: Int?, list: LazyListState, size: ToolsSize,
    tapped: (Effect) -> Unit, stepped: (Int) -> Unit, modifier: Modifier,
    vertical: Boolean, across: Dp, head: (@Composable () -> Unit)?,
) = Carousel(m, effects, centred, list, size, tapped, stepped, modifier)
