package fr.courtillon.onimobile.roll

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a wait shows: a glimpse only for the frame still on show, a stand-in from the first source at hand. */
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

    @Test
    fun theTileStandsInFirstAndTheCoverIsNotRead() = runTest {
        var read = 0
        assertEquals("tile", standInOf(3, "tile", 3) { read++; "cover" })
        assertEquals(0, read)
    }

    @Test
    fun theCoverStandsInForThePhotoTheRollWasLeftOn() = runTest {
        assertEquals("cover", standInOf<String>(3, null, 3) { "cover" })
    }

    @Test
    fun theCoverNeverStandsInForAnotherPhoto() = runTest {
        var read = 0
        assertNull(standInOf<String>(4, null, 3) { read++; "cover" })
        assertNull(standInOf<String>(4, null, null) { read++; "cover" })
        assertEquals(0, read)
    }

    @Test
    fun aCoverNeverWrittenLeavesNoStandIn() = runTest {
        assertNull(standInOf<String>(3, null, 3) { null })
    }

    @Test
    fun aPictureIsHalvedOnlyWhileItStaysAsLongAsTheScreen() {
        assertEquals(1, sampleFor(1024, 2400))
        assertEquals(1, sampleFor(2400, 2400))
        assertEquals(2, sampleFor(4800, 2400))
        assertEquals(2, sampleFor(4096, 1025))
        assertEquals(4, sampleFor(4096, 1024))
        assertEquals(1, sampleFor(0, 2400))
        assertEquals(1, sampleFor(1024, 0))
    }
}
