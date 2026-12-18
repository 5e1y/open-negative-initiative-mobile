package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.RecordingActuator
import fr.courtillon.onimobile.ds.Word
import fr.courtillon.onimobile.ds.recording
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Detent
import uniffi.oni_mobile_ffi.Felt

/** A pinch as the hand feels what the engine says of it. */
class FeltHapticsTest {
    private val heard = RecordingActuator()
    private val time = FakeTime()
    private val haptics = recording(heard, time)

    private fun felt(caught: Detent? = null, bound: Boolean = false) = Felt(fitted = caught == Detent.FIT, scale = 1.0, caught = caught, bound = bound, loose = false)

    /** Each detent the engine says was caught is one tick, and a pinch that catches none says nothing. */
    @Test
    fun aDetentCaughtIsATick() {
        haptics.felt(felt())
        assertEquals(emptyList<Word>(), heard.words)
        haptics.felt(felt(caught = Detent.FIT))
        time.advance(200)
        haptics.felt(felt(caught = Detent.HUNDRED))
        assertEquals(listOf(Word.TICK, Word.TICK), heard.words)
    }

    /** The hard stop is the firm word, said as often as the engine reports it: once a contact. */
    @Test
    fun aHardStopIsTheEdge() {
        haptics.felt(felt(bound = true))
        time.advance(200)
        // Held on the stop, the engine reports nothing more.
        repeat(5) { haptics.felt(felt()) }
        assertEquals(listOf(Word.EDGE), heard.words)
        // Twin: a second contact is a second edge.
        time.advance(200)
        haptics.felt(felt(bound = true))
        assertEquals(listOf(Word.EDGE, Word.EDGE), heard.words)
    }
}
