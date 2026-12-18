package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A rail under the finger: what it says as the knob goes, and when a hand let go is caught on the rest. */
class DetentsTest {
    private val heard = RecordingActuator()
    private val time = FakeTime()
    private val rail = Detents(recording(heard, time))
    private val reach = 0.02f

    @Test
    fun aNotchCrossedTicksAndOneOnlyReachedDoesNot() {
        rail.start()
        assertFalse(rail.move(0.20f, 0.24f, 0.5f, listOf(0.25f)))
        assertEquals(emptyList<Word>(), heard.words)
        assertFalse(rail.move(0.24f, 0.26f, 0.5f, listOf(0.25f)))
        assertEquals(listOf(Word.TICK), heard.words)
        assertFalse(rail.crossed)
    }

    @Test
    fun theRestCrossedIsItsOwnWordInTheTicksPlaceWhereBothCoincide() {
        rail.start()
        assertTrue(rail.move(0.48f, 0.52f, 0.5f, listOf(0.25f, 0.5f)))
        assertEquals(listOf(Word.REST), heard.words)
        assertTrue(rail.crossed)
    }

    @Test
    fun theRestLandedOnIsSpokenOnceAndNotWhileTheKnobStaysThere() {
        rail.start()
        assertTrue(rail.move(0.1f, 0f, 0f, emptyList()))
        assertFalse(rail.move(0f, 0f, 0f, emptyList()))
        assertEquals(listOf(Word.REST), heard.words)
    }

    @Test
    fun wordsInsideTheGrammarsGapWaitForItsEnd() {
        rail.start()
        rail.move(0.20f, 0.30f, 0.5f, listOf(0.25f))
        time.advance(DS.HapticStyle.gapMs - 1)
        rail.move(0.30f, 0.40f, 0.5f, listOf(0.35f))
        assertEquals(listOf(Word.TICK), heard.words)
        time.advance(DS.HapticStyle.gapMs)
        rail.move(0.40f, 0.60f, 0.5f, emptyList())
        time.advance(DS.HapticStyle.gapMs)
        assertEquals(listOf(Word.TICK, Word.TICK, Word.REST), heard.words)
    }

    @Test
    fun aHandLetGoIsCaughtOnlyBesideTheRestItCrossed() {
        // A fine move near the rest that never crossed it is left where the hand put it.
        rail.start()
        rail.move(0.40f, 0.49f, 0.5f, emptyList())
        assertFalse(rail.catches(0.49f, 0.5f, reach))
        // Crossed and let go beside it: caught. Crossed and let go far from it, or on it: not.
        rail.move(0.49f, 0.51f, 0.5f, emptyList())
        assertTrue(rail.catches(0.51f, 0.5f, reach))
        assertFalse(rail.catches(0.60f, 0.5f, reach))
        assertFalse(rail.catches(0.5f, 0.5f, reach))
        // The next gesture starts with nothing crossed, and a rail with no rest catches nothing.
        rail.start()
        assertFalse(rail.catches(0.51f, 0.5f, reach))
        assertFalse(rail.catches(0.51f, null, reach))
    }
}
