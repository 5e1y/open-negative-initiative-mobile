package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bar key's grammar: what a tap says, when a hold raises its caption and takes the tap, how a refusal shakes. */
@OptIn(ExperimentalCoroutinesApi::class)
class BarKeyTest {
    @Test
    fun aTapLiftedBeforeTheCaptionActs() = runTest {
        var raised = 0
        val hold = Hold(backgroundScope) { raised++ }
        hold.press()
        advanceTimeBy(CaptionStyle.holdMs - 1)
        runCurrent()
        assertFalse(hold.shown)
        assertTrue(hold.release())
        // Twin: the caption's time passing after the lift raises nothing.
        advanceTimeBy(CaptionStyle.holdMs)
        runCurrent()
        assertFalse(hold.shown)
        assertEquals(0, raised)
    }

    @Test
    fun aHoldRaisesTheCaptionTakesTheTapAndLingers() = runTest {
        var raised = 0
        val hold = Hold(backgroundScope) { raised++ }
        hold.press()
        advanceTimeBy(CaptionStyle.holdMs)
        runCurrent()
        assertTrue(hold.shown)
        assertEquals(1, raised)
        // Held on, it stays.
        advanceTimeBy(5 * CaptionStyle.lingerMs)
        runCurrent()
        assertTrue(hold.shown)
        assertFalse("a lift after the caption is no tap", hold.release())
        advanceTimeBy(CaptionStyle.lingerMs - 1)
        runCurrent()
        assertTrue(hold.shown)
        advanceTimeBy(1)
        runCurrent()
        assertFalse(hold.shown)
    }

    @Test
    fun aFingerLeavingTheKeyIsNoTapAndAPressAnewHidesTheCaption() = runTest {
        val hold = Hold(backgroundScope)
        hold.press()
        assertFalse(hold.release(tapped = false))
        // A lift with no press before it acts on nothing.
        assertFalse(hold.release())
        hold.press()
        advanceTimeBy(CaptionStyle.holdMs)
        runCurrent()
        hold.release()
        hold.press()
        assertFalse(hold.shown)
        assertTrue(hold.release())
    }

    private fun said(enabled: Boolean, felt: Word?): Pair<Boolean, List<Word>> {
        val heard = RecordingActuator()
        return recording(heard).tap(enabled, felt) to heard.words
    }

    @Test
    fun eachKeySaysItsWordAsItsTapIsDone() {
        assertEquals(true to listOf(Word.TICK), said(enabled = true, felt = Word.TICK))
        // Back says nothing and still acts.
        assertEquals(true to emptyList<Word>(), said(enabled = true, felt = null))
        // A key that cannot act says nothing: an error is never felt.
        assertEquals(false to emptyList<Word>(), said(enabled = false, felt = Word.TICK))
        assertEquals(false to emptyList<Word>(), said(enabled = false, felt = null))
    }

    @Test
    fun aRefusalShakesThroughItsStopsAndComesBack() {
        val stops = BarKeyStyle.shake
        for ((i, stop) in stops.withIndex()) assertEquals(stop, shakeAt(i / (stops.size - 1f)), 1e-3f)
        assertEquals(0f, shakeAt(0f), 0f)
        assertEquals(0f, shakeAt(1f), 0f)
        // Between two stops it lies between them, and past its end it stands still.
        assertTrue(shakeAt(0.1f) in stops[1]..stops[0])
        assertEquals(0f, shakeAt(2f), 0f)
    }

    private val window = IntSize(1080, 2400)
    private val chip = IntSize(300, 120)

    private fun place(key: IntRect, aside: Boolean = false) = captionPlace(key, window, chip, aside, gap = 20, gutter = 50, room = 40)

    @Test
    fun theCaptionLiesUnderItsKeyKeptInsideTheGutters() {
        // Mid-bar: centred under the key, its chip (inside its room) the gap below.
        assertEquals(IntOffset(540 - 150, 200 + 20 - 40), place(IntRect(480, 80, 600, 200)))
        // By the left side the chip stops at the gutter, by the right side too: shifted along, never cut.
        assertEquals(50, place(IntRect(0, 80, 120, 200)).x + 40)
        assertEquals(1080 - 50, place(IntRect(960, 80, 1080, 200)).x + 300 - 40)
        // Down a rail: beside the key, centred on it.
        assertEquals(IntOffset(120 + 20 - 40, 1200 - 60), place(IntRect(0, 1140, 120, 1260), aside = true))
    }
}
