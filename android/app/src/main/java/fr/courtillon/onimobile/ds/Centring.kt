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

/** Where an item's body rests on the viewport's middle by default: its own middle. */
internal val bodyMiddle: (Int, Int) -> Int = { _, body -> body / 2 }

/**
 * Where a list rests an item: its `anchor` (px into its body, the `lead` px before the body left out) on the viewport's
 * middle; the default anchor is the body's middle.
 */
internal class CentrePosition(private val lead: () -> (Int) -> Int, private val anchor: () -> (Int, Int) -> Int = { bodyMiddle }) : SnapPosition {
    override fun position(layoutSize: Int, itemSize: Int, beforeContentPadding: Int, afterContentPadding: Int, itemIndex: Int, itemCount: Int): Int {
        val before = lead()(itemIndex)
        return layoutSize / 2 - beforeContentPadding - before - anchor()(itemIndex, itemSize - before)
    }
}
