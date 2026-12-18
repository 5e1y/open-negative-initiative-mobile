package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.DockStyle
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.ds.selectedRound
import fr.courtillon.onimobile.ds.tile
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.max

// stand-in for w2-38: ui/Sheet.kt's `Rest`.
internal enum class Rest { CLOSED, OPEN }

// stand-in for w2-38: ui/Sheet.kt's `Lift`; the island asks for its own `share` and `fling`, in pixels a second.
@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class Lift(initial: Rest, share: Float, fling: () -> Float) {
    val state = AnchoredDraggableState(initial, { distance: Float -> distance * share }, fling, DS.Spring.sheet, exponentialDecay())

    /** How far it stands from its closed place. */
    val offset: Float get() = state.offset.takeUnless { it.isNaN() } ?: 0f

    /** At rest on an anchor, no spring running and no finger holding it between two. */
    val settled: Boolean
        get() = !state.isAnimationRunning && (state.offset.isNaN() || state.offset == state.anchors.minAnchor() || state.offset == state.anchors.maxAnchor())
}
