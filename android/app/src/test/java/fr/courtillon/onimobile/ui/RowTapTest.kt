package fr.courtillon.onimobile.ui

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A tap on the moving row goes to the item laid under it, read off the laid list from its viewport's start. */
class RowTapTest {
    private class Item(override val index: Int, override val offset: Int, override val size: Int) : LazyListItemInfo {
        override val key: Any = index
    }

    private fun laid(lead: Int, vararg sizes: Int) = object : LazyListLayoutInfo {
        override val visibleItemsInfo = sizes.toList().runningFold(0) { a, s -> a + s }.zip(sizes.toList()).mapIndexed { i, (at, s) -> Item(i, at, s) }
        override val viewportStartOffset = -lead
        override val viewportEndOffset = 1000
        override val totalItemsCount = sizes.size
    }

    @Test
    fun theItemUnderTheTapIsTheOneTapped() {
        val info = laid(100, 80, 60, 90)
        assertEquals(0, info.indexAt(100f))
        assertEquals(0, info.indexAt(179f))
        assertEquals(1, info.indexAt(180f))
        assertEquals(2, info.indexAt(300f))
    }

    @Test
    fun theLeadAndThePastEndHoldNone() {
        val info = laid(100, 80, 60)
        assertNull(info.indexAt(50f))
        assertNull(info.indexAt(400f))
    }
}
