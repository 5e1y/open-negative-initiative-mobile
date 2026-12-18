package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.blocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Change
import uniffi.oni_mobile_ffi.Control

/** What an undo or a redo took back, read from the engine's changes against the panel before and after it. */
class ToldTest {
    private val was = ordered(blocks(french = false))

    /** The panel with control `id` changed by `f`. */
    private fun with(id: String, f: (Control) -> Control): List<Block> =
        was.map { b -> b.copy(controls = b.controls.map { if (it.id() == id) f(it) else it }) }

    private fun control(id: String) = was.flatMap { it.controls }.first { it.id() == id }

    @Test
    fun oneSliderMovedIsSaidWithWhereItStood() = alone {
        val now = with("exposure") { (it as Control.Slider).copy(position = 0.5f) }
        assertEquals(Told.Moved("exposure", false, control("exposure"), false, 0), told(listOf(Change("exposure", "Exposure")), was, now, redo = false))
    }

    @Test
    fun aSlidersKeysAloneAreItsKeysDial() = alone {
        val now = with("exposure") { c -> (c as Control.Slider).copy(keys = c.keys.map { it.copy(pressed = !it.pressed) }) }
        val t = told(listOf(Change("exposure", "Exposure")), was, now, redo = false) as Told.Moved
        assertEquals(true, t.keys)
        assertEquals("exposure$KEYED", t.dial)
        // Twin: its place moved too, it is the slider's.
        val both = with("exposure") { c -> (c as Control.Slider).copy(position = 0.5f, keys = c.keys.map { it.copy(pressed = !it.pressed) }) }
        assertEquals(false, (told(listOf(Change("exposure", "Exposure")), was, both, redo = false) as Told.Moved).keys)
    }

    @Test
    fun aChoiceIsSaid() = alone {
        val now = with("profile") { (it as Control.Choice).copy(chosen = "soft") }
        assertEquals("profile", (told(listOf(Change("profile", "Output profile")), was, now, redo = false) as Told.Moved).id)
    }

    @Test
    fun severalSayTheFirstInThePanelsOrder() = alone {
        val changes = listOf(Change("contrast", "Contrast"), Change("filtration.red", "Red"), Change("temperature", "Temperature"))
        val t = told(changes, was, was, redo = false) as Told.Moved
        // The colour's blocks lead the panel: Temperature comes before Contrast and the filtration.
        assertEquals("temperature", t.id)
        assertEquals(2, t.more)
    }

    @Test
    fun aStepOffThePanelIsNamedByTheEngine() = alone {
        assertEquals(Told.Named("Rotation", false, 0), told(listOf(Change(null, "Rotation")), was, was, redo = false))
        assertEquals(Told.Named("Crop", false, 1), told(listOf(Change("crop.left", "Crop"), Change(null, "Mirror")), was, was, redo = false))
    }

    @Test
    fun aRedoIsCarried() = alone {
        assertEquals(true, told(listOf(Change(null, "Rotation")), was, was, redo = true)?.redo)
    }

    @Test
    fun nothingChangedSaysNothing() = assertNull(told(emptyList(), was, was, redo = false))
}
