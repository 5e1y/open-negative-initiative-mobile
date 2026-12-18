package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Where a list rests an item: its body's middle on the viewport's, the `lead` px before its body left out. */
private class CentrePosition(private val lead: () -> (Int) -> Int) : SnapPosition {
    override fun position(layoutSize: Int, itemSize: Int, beforeContentPadding: Int, afterContentPadding: Int, itemIndex: Int, itemCount: Int): Int {
        val before = lead()(itemIndex)
        return layoutSize / 2 - beforeContentPadding - before - (itemSize - before) / 2
    }
}

/** A row's fling resting an item's middle on the viewport's, as the strip rests a frame in its gate. */
@Composable
fun centreFling(list: LazyListState, lead: (Int) -> Int): FlingBehavior {
    val leads by rememberUpdatedState(lead)
    val provider = remember(list) { SnapLayoutInfoProvider(list, CentrePosition { leads }) }
    return rememberSnapFlingBehavior(provider)
}
