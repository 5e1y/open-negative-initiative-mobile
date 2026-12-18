package fr.courtillon.onimobile.shots

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.RecordingActuator
import fr.courtillon.onimobile.ds.Word
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ui.Compare
import fr.courtillon.onimobile.ui.Hand
import fr.courtillon.onimobile.ui.Span
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import uniffi.oni_mobile_ffi.Control
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The photo's hand as the fingers feel it, driven move by move on a clock moved by hand. */
class HandHapticsTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }
    private val heard = RecordingActuator()
    private val time = FakeTime()

    @After
    fun after() = done()

    /**
     * `body` in a snapshot of its own, dropped once it ends: written in the global one, its states would post their
     * news to the UI dispatcher of a session that renders no frame, and stall the next test's effects.
     */
    private fun alone(body: () -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter(body)
        } finally {
            own.dispose()
        }
    }

    /** A slow walk down the column, a row each quarter second, from the first row into the second block and on. */
    @Test
    fun aWalkAcrossTwoBlocksTicksEachRowAndChaptersTheBorder() = alone {
        val hand = Hand(m, recording(heard, time))
        val rows = hand.all()
        // The blocks by their index, the first row of the second block where the chapter falls.
        val blocks = rows.map { it.block }.distinct()
        val border = rows.indexOfFirst { it.block == blocks[1] }
        assertTrue(border > 1)
        val walk = border + 3
        hand.list()
        val row = DS.DialStyle.step.value * hand.density
        for (i in 1..walk) {
            time.advance(250)
            hand.walk(-i * row)
        }
        val expected = listOf(Word.TICK) + (1..walk).map { if (it == border) Word.CHAPTER else Word.TICK }
        assertEquals(expected, heard.words)
        // Walked slowly, each row's tick is the loudest.
        assertTrue(heard.heard.filter { it.first == Word.TICK }.drop(1).all { it.second == DS.HapticStyle.loud })
    }

    /** Pressed on past the column's first row, the edge is felt once. */
    @Test
    fun pressingPastTheFirstRowIsOneEdge() = alone {
        val hand = Hand(m, recording(heard, time))
        hand.list()
        assertEquals(0f, hand.at)
        val row = DS.DialStyle.step.value * hand.density
        for (i in 1..20) {
            time.advance(40)
            hand.walk(i * row)
        }
        assertEquals(1, heard.words.count { it == Word.EDGE })
    }

    /** Walked back up onto the first row, the edge is that row's arrival, and pressing on past it adds nothing. */
    @Test
    fun arrivingOnTheFirstRowIsItsEdgeAlone() = alone {
        val hand = Hand(m, recording(heard, time))
        hand.list()
        val row = DS.DialStyle.step.value * hand.density
        val down = 3
        for (i in 1..down) {
            time.advance(250)
            hand.walk(-i * row)
        }
        heard.heard.clear()
        // Back up a row at a time, then on past the first.
        for (i in down - 1 downTo -3) {
            time.advance(250)
            hand.walk(-i * row)
        }
        assertEquals(listOf(Word.TICK, Word.TICK, Word.EDGE), heard.words)
    }

    /** A sideways push on a dial the photo does not use is refused, once a push. */
    @Test
    fun aPushOnAnIdleDialIsRefused() = alone {
        // The first slider without keys of the first block, laid as a parameter the photo does not use.
        val first = m.blocks.first()
        val slider = first.controls.filterIsInstance<Control.Slider>().first { it.keys.isEmpty() }
        m.blocks = listOf(first.copy(controls = first.controls.map { if (it === slider) slider.copy(idle = true) else it })) + m.blocks.drop(1)
        val hand = Hand(m, recording(heard, time))
        m.pick(slider.id)
        hand.grab()
        for (i in 1..10) {
            time.advance(40)
            hand.turn(8f * hand.density, 40, 8f * i * hand.density)
        }
        assertEquals(listOf(Word.REFUSE), heard.words)
    }

    /** A row of keys with none pressed stands before its first: a push on toward them is no edge. */
    @Test
    fun aPushIntoARowOfKeysWithNonePressedIsNoEdge() = alone {
        val colour = m.blocks.first { b -> b.controls.any { it is Control.Keys && it.keys.size > 1 } }
        val keys = colour.controls.filterIsInstance<Control.Keys>().first { it.keys.size > 1 }
        val none = keys.copy(keys = keys.keys.map { it.copy(pressed = false) })
        m.blocks = m.blocks.map { b -> if (b === colour) b.copy(controls = b.controls.map { if (it === keys) none else it }) else b }
        val hand = Hand(m, recording(heard, time))
        m.pick(keys.id)
        hand.grab()
        for (i in 1..4) {
            time.advance(40)
            hand.turn(4f * hand.density, 40, 4f * i * hand.density)
        }
        assertTrue(heard.words.none { it == Word.EDGE })
        // Pushed back the other way past the first key, the rail's start is felt.
        for (i in 1..20) {
            time.advance(40)
            hand.turn(-8f * hand.density, 40, (16f - 8f * i) * hand.density)
        }
        assertEquals(1, heard.words.count { it == Word.EDGE })
    }

    /** Before held, then slid sideways: a tick as the split opens, an edge once at each side the seam arrives at. */
    @Test
    fun aSplitTicksAsItOpensAndFeelsEachSideOnce() = alone {
        val compare = Compare(m, recording(heard, time)) { Span(100f, 0f, 1100f, 800f) }
        compare.slop = 16f
        compare.onHeld(600f, 400f)
        // Upright, the hold stays whole.
        time.advance(40)
        compare.onHeldMove(604f, 440f)
        assertEquals(listOf(Word.HOLD), heard.words)
        time.advance(40)
        compare.onHeldMove(660f, 410f)
        assertEquals(660f, m.splitAt)
        for (x in listOf(400f, 200f, 100f, 60f, 20f, 100f, 300f, 1100f, 1200f)) {
            time.advance(40)
            compare.onHeldMove(x, 410f)
        }
        assertEquals(listOf(Word.HOLD, Word.TICK, Word.EDGE, Word.EDGE), heard.words)
        compare.onHeldEnd()
        assertNull(m.splitAt)
        assertEquals(false, m.comparing)
    }

    /** A column taken again while it lingers walks anew: a nudge of one row after a long walk does not land. */
    @Test
    fun aNudgeOnALingeringColumnDoesNotLand() = alone {
        runTest(Frames()) {
            val hand = Hand(m, recording(heard, time))
            hand.scope = this
            hand.list()
            val row = DS.DialStyle.step.value * hand.density
            for (i in 1..DS.HapticStyle.landRows) {
                time.advance(250)
                hand.walk(-i * row)
            }
            time.advance(250)
            hand.chosen(0f)
            advanceTimeBy(DS.DialStyle.lingerMs / 2)
            assertEquals(Word.LAND, heard.words.last())
            heard.heard.clear()
            assertTrue(hand.hold())
            hand.list()
            time.advance(250)
            hand.walk(-row)
            time.advance(250)
            hand.chosen(0f)
            advanceUntilIdle()
            assertEquals(1, heard.words.size)
            assertTrue(Word.LAND !in heard.words)
        }
    }
}

/** Frames a sixtieth of a second apart, on the test's own clock. */
private class Frames : MonotonicFrameClock {
    private var nanos = 0L

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        delay(FRAME_MS)
        nanos += FRAME_MS * NS_PER_MS
        return onFrame(nanos)
    }

    private companion object {
        const val FRAME_MS = 16L
        const val NS_PER_MS = 1_000_000L
    }
}
