package fr.courtillon.onimobile.shots

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.IdleStyle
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

    /** The first block's second slider, live rows either side of it, laid as a parameter the photo does not use. */
    private fun idleSlider(): Control.Slider {
        val first = m.blocks.first()
        val slider = first.controls.filterIsInstance<Control.Slider>().filter { it.keys.isEmpty() }[1]
        val idle = slider.copy(idle = true)
        m.blocks = listOf(first.copy(controls = first.controls.map { if (it === slider) idle else it })) + m.blocks.drop(1)
        return idle
    }

    /** A sideways push on a dial gone idle under its own readout is refused, once a push, and shakes it once. */
    @Test
    fun aPushOnAnIdleDialIsRefused() = alone {
        val slider = idleSlider()
        val hand = Hand(m, recording(heard, time))
        m.pick(slider.id)
        hand.shown = true
        hand.grab()
        for (i in 1..10) {
            time.advance(40)
            hand.turn(8f * hand.density, 40, 8f * i * hand.density)
        }
        assertEquals(listOf(Word.REFUSE), heard.words)
        assertEquals(1, hand.shook)
    }

    /** A hand come afresh on an idle dial takes the nearest row the photo uses, and turns it. */
    @Test
    fun aFreshHandOnAnIdleDialTurnsTheNearestLiveRow() = alone {
        val slider = idleSlider()
        val hand = Hand(m, recording(heard, time))
        m.pick(slider.id)
        hand.grab()
        val rows = hand.all()
        val picked = rows.indexOfFirst { it.id == m.dial }
        assertTrue(!rows[picked].idle)
        assertEquals(1, kotlin.math.abs(picked - rows.indexOfFirst { it.id == slider.id }))
        hand.turn(8f * hand.density, 40, 8f * hand.density)
        assertEquals(0, hand.shook)
        assertTrue(Word.REFUSE !in heard.words)
    }

    /** An idle row passes under the lens with a soft tick, no word of its own. */
    @Test
    fun anIdleRowTicksSoft() = alone {
        val slider = idleSlider()
        val hand = Hand(m, recording(heard, time))
        val rows = hand.all()
        val at = rows.indexOfFirst { it.id == slider.id }
        // Not an end and not a block's first row, whose words are their own.
        assertTrue(at in 1 until rows.lastIndex && rows[at - 1].block == rows[at].block)
        m.pick(rows[at - 1].id)
        hand.list()
        heard.heard.clear()
        time.advance(250)
        hand.walk(-DS.DialStyle.step.value * hand.density)
        assertEquals(listOf(Word.TICK to IdleStyle.tick), heard.heard)
    }

    /** A slider's keys are one row of the column, just after the slider's own: the carousel walks to them. */
    @Test
    fun aSlidersKeysAreOneRowBesideIt() = alone {
        val hand = Hand(m, recording(heard, time))
        val rows = hand.all()
        val keyed = m.blocks.sumOf { b -> b.controls.count { it is Control.Slider && it.keys.isNotEmpty() } }
        assertEquals(m.blocks.sumOf { it.controls.size } + keyed, rows.size)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
        assertTrue(rows.any { it.keyed && it.keys.isNotEmpty() })
    }

    /** A switch is a rail of two stops: a detent on flips it, the lean told on the way, its end felt past it. */
    @Test
    fun aSwitchIsARailOfTwoStops() = alone {
        val switch = m.blocks.flatMap { it.controls }.filterIsInstance<Control.Switch>().first()
        m.blocks = m.blocks.map { b -> b.copy(controls = b.controls.map { if (it === switch) switch.copy(on = false) else it }) }
        val hand = Hand(m, recording(heard, time))
        m.pick(switch.id)
        hand.grab()
        val detent = DS.DialStyle.detent.value * hand.density
        time.advance(40)
        hand.turn(detent / 4, 40, detent / 4)
        assertEquals(0, hand.aimed)
        assertTrue(hand.drift > 0f && hand.drift < 1f)
        time.advance(40)
        hand.turn(detent * 3 / 4, 40, detent)
        assertEquals(1, hand.aimed)
        assertEquals(listOf(Word.TICK), heard.words)
        // Pushed on past On, the rail gives and its end is felt once.
        for (i in 1..6) {
            time.advance(40)
            hand.turn(detent / 2, 40, detent + i * detent / 2)
        }
        assertTrue(hand.overshoot > 0f)
        assertEquals(listOf(Word.TICK, Word.EDGE), heard.words)
        hand.lift()
        assertEquals(0f, hand.drift)
        assertEquals(0f, hand.overshoot)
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

    /** Before held: `hold` once, on the first frame its blend shows, and nothing as it is let go. */
    @Test
    fun beforeIsFeltOnceAndLetGoInSilence() = alone {
        runTest(Frames()) {
            m.pictures = false
            val hand = Hand(m, recording(heard, time))
            hand.scope = this
            hand.compare(true)
            advanceUntilIdle()
            assertEquals(listOf(Word.HOLD), heard.words)
            assertEquals(1f, m.blend)
            assertTrue(hand.before)
            hand.compare(false)
            advanceUntilIdle()
            assertEquals(listOf(Word.HOLD), heard.words)
            assertEquals(0f, m.blend)
        }
    }

    /** A slow walk swells the lens at each row; a quick one, three rows a second or more, steps nothing. */
    @Test
    fun onlyASlowStepSwellsTheLens() = alone {
        val hand = Hand(m, recording(heard, time))
        hand.list()
        val row = DS.DialStyle.step.value * hand.density
        val slow = (2000 / DS.DialStyle.glideRows).toLong()
        for (i in 1..3) {
            time.advance(slow)
            hand.walk(-i * row)
        }
        assertEquals(3, hand.stepped)
        // Twin: a row every 100 ms is ten rows a second, a glide the lens holds still for.
        for (i in 4..6) {
            time.advance(100)
            hand.walk(-i * row)
        }
        assertEquals(3, hand.stepped)
    }

    /** The lens catches exactly when the grammar says LAND; a flick's glide crosses rows without one slow step. */
    @Test
    fun theLensCatchesExactlyWhenTheLandingIsFelt() = alone {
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
            assertEquals(1, heard.words.count { it == Word.LAND })
            assertEquals(1, hand.landed)
            advanceUntilIdle()
            // Twin: a nudge of one row lands nowhere, and the lens is still.
            hand.list()
            time.advance(250)
            hand.walk(-row)
            time.advance(250)
            hand.chosen(0f)
            advanceUntilIdle()
            assertEquals(1, heard.words.count { it == Word.LAND })
            assertEquals(1, hand.landed)
            // A flick: its glide passes rows, none of them a step.
            val steps = hand.stepped
            hand.list()
            time.advance(250)
            hand.chosen(row * 12f)
            advanceUntilIdle()
            assertEquals(steps, hand.stepped)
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
