package fr.courtillon.onimobile.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.LayoutDirection
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.opticalShift
import fr.courtillon.onimobile.ds.spine
import org.junit.Assert.assertFalse
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Readout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** The carousel's window: the rows it composes and the ink it gives them. */
class CarouselTest {
    private val st = DS.DialStyle

    @Test
    fun theWindowComposesOnlyTheRowsNearItClampedAtTheRollsEnds() {
        for (size in listOf(1, 2, 5, 9, 12, 41)) for (lit in 0 until size) {
            val rows = composed(lit, size)
            assertTrue(rows.count() <= st.window + 2 * st.spare)
            assertTrue(rows.first >= 0 && rows.last <= size - 1)
            assertTrue(lit in rows)
        }
        assertEquals(0..4, composed(0, 41))
        assertEquals(36..40, composed(40, 41))
        assertEquals(16..24, composed(20, 41))
        // Twin: a short roll composes all of it, none past its ends.
        assertEquals(0..2, composed(1, 3))
    }

    @Test
    fun everyRowWithInkIsComposedWhereverTheColumnStands() {
        val size = 41
        var at = 0f
        while (at <= size - 1) {
            val rows = composed(at.roundToInt(), size)
            for (i in 0 until size) if (inkAt(i - at) > 0f) assertTrue("row $i at $at", i in rows)
            at += 0.05f
        }
    }

    @Test
    fun theInkTableIsMetContinuouslyAndEndsAtNothing() {
        st.ink.forEachIndexed { i, v -> assertEquals(v, inkAt(i.toFloat()), 1e-6f) }
        assertEquals(inkAt(1.5f), inkAt(-1.5f), 0f)
        assertEquals((st.ink[0] + st.ink[1]) / 2, inkAt(0.5f), 1e-6f)
        assertEquals(0f, inkAt(st.ink.size.toFloat()), 0f)
        assertEquals(0f, inkAt(st.ink.size + 2.5f), 0f)
        // Continuous and falling: no step between two near distances, never darker further out.
        var f = 0f
        val d = 1e-3f
        while (f < st.ink.size + 1f) {
            assertTrue(abs(inkAt(f + d) - inkAt(f)) < 2e-3f)
            assertTrue(inkAt(f + d) <= inkAt(f))
            f += d
        }
    }

    @Test
    fun theLitWordsXHeightStandsOnTheOpticalCentre() {
        val row = 120f
        val xHeight = 26f
        val lift = 3f
        for (baseline in listOf(60f, 75f, 90f)) {
            val shifted = baseline + opticalShift(row, baseline, xHeight, lift)
            // The x-height's midline, half of it above the baseline drawn, lies `lift` above the row's middle.
            assertEquals(row / 2 - lift, shifted - xHeight / 2, 1e-4f)
        }
        // Twin: no lift and an x-height of nothing sets the baseline on the middle itself.
        assertEquals(0f, opticalShift(row, row / 2, 0f, 0f), 0f)
    }

    @Test
    fun theLabelLeansFromItsStartAndTheValueFromItsEndInEitherDirection() {
        val (label, value) = spine(LayoutDirection.Ltr)
        assertEquals(TransformOrigin(0f, 0.5f), label)
        assertEquals(TransformOrigin(1f, 0.5f), value)
        val (rtlLabel, rtlValue) = spine(LayoutDirection.Rtl)
        assertEquals(TransformOrigin(1f, 0.5f), rtlLabel)
        assertEquals(TransformOrigin(0f, 0.5f), rtlValue)
    }

    private fun key(id: String, departed: Boolean) = Key(id, id, false, departed)

    private fun slider(departed: Boolean, keys: List<Key>) = Control.Slider(
        "s", "S", 0.5f, 0.5f, emptyList(), Readout(null, "0", "", false, "0", true), Readout(null, "0", "", false, "0", true), false, null, keys, Lit.Level, null, !departed, departed,
    )

    @Test
    fun aDialIsChangedWhenTheEngineSaysSoOfItsOwnControlOrOfAKey() {
        // A slider moved, its keys untouched: the slider's dial is changed, its keys' dial not.
        val moved = slider(true, listOf(key("auto", false)))
        assertTrue(Dial("b", "B", moved).departed)
        assertFalse(Dial("b", "B", moved, keyed = true).departed)
        // A slider at rest whose key was pressed: the keys' dial alone is changed.
        val pressed = slider(false, listOf(key("auto", true)))
        assertFalse(Dial("b", "B", pressed).departed)
        assertTrue(Dial("b", "B", pressed, keyed = true).departed)
        // A row of keys: changed once one of its keys is, whatever the row says.
        assertTrue(Dial("b", "B", Control.Keys("k", "K", listOf(key("a", false), key("b", true)), true, false)).departed)
        assertFalse(Dial("b", "B", Control.Keys("k", "K", listOf(key("a", false), key("b", false)), true, false)).departed)
        // A choice and a switch carry their own.
        assertTrue(Dial("b", "B", Control.Choice("c", "C", emptyList(), null, false, null, false, true, false)).departed)
        assertFalse(Dial("b", "B", Control.Switch("w", "W", true, false, null, true, false)).departed)
    }
}
