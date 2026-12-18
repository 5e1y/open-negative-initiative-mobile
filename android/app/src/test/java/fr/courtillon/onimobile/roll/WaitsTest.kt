package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a wait shows: a glimpse only for the frame still on show. */
class WaitsTest {
    @Test
    fun aGlimpseForTheFrameShownIsKeptWithItsIndex() {
        assertEquals(4 to "glimpse", glimpseFor(4, 4, "glimpse"))
    }

    @Test
    fun aGlimpseForAFrameNoLongerShownIsDropped() {
        assertNull(glimpseFor(4, 5, "glimpse"))
    }

    @Test
    fun aFrameWithNoGlimpseKeptShowsNone() {
        assertNull(glimpseFor<String>(4, 4, null))
    }
}
