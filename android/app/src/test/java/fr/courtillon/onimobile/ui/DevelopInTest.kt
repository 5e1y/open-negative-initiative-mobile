package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** Where the stand-in lies: the engine's rect as told, cut to the stage, and the photo fitted where no stage was told. */
class DevelopInTest {
    private val box = Rect(0f, 0f, 1080f, 1400f)

    private fun displayed(photo: Bounds, stage: Bounds, fitted: Boolean = true) =
        Displayed(photo, stage, if (fitted) 0.18 else 1.0, 0.18, fitted, 6000.0, 4000.0, 0u, false, 4.0)

    private val whole = Bounds(0.0, 0.0, 1080.0, 1400.0)

    @Test
    fun thePhotoLiesWhereTheEngineSays() {
        val lay = lay(displayed(Bounds(24.0, 356.0, 1056.0, 1044.0), whole), Size(256f, 171f), box)!!
        assertEquals(Rect(24f, 356f, 1056f, 1044f), lay.photo)
        assertEquals(IntRect(24, 356, 1056, 1044), lay.seen())
        // Twin: the tile's own shape would have fitted it to the box's edges.
        assertNotEquals(lay.photo, lay(null, Size(256f, 171f), box)!!.photo)
    }

    @Test
    fun aKeptLoupeIsCutToTheStage() {
        val stage = Bounds(0.0, 0.0, 1080.0, 1100.0)
        val lay = lay(displayed(Bounds(-2460.0, -1450.0, 3540.0, 2550.0), stage, fitted = false), Size(256f, 171f), box)!!
        assertEquals(Rect(-2460f, -1450f, 3540f, 2550f), lay.photo)
        assertEquals(IntRect(0, 0, 1080, 1100), lay.seen())
        // A photo panned off one edge shows only what of it the stage holds.
        val off = lay(displayed(Bounds(300.0, -200.0, 6300.0, 3800.0), stage, fitted = false), null, box)!!
        assertEquals(IntRect(300, 0, 1080, 1100), off.seen())
        assertNull(lay(displayed(Bounds(2000.0, 0.0, 8000.0, 4000.0), stage, fitted = false), null, box)!!.seen())
    }

    @Test
    fun theStageNeverPassesTheBoxDrawnOn() {
        val lay = lay(displayed(Bounds(-500.0, -500.0, 5500.0, 3500.0), Bounds(0.0, 0.0, 4000.0, 4000.0), fitted = false), null, box)!!
        assertEquals(box, lay.stage)
        assertEquals(IntRect(0, 0, 1080, 1400), lay.seen())
    }

    @Test
    fun withNoStageToldThePhotosShapeIsFittedWhole() {
        val unstaged = displayed(Bounds(0.0, 0.0, 0.0, 0.0), Bounds(0.0, 0.0, 0.0, 0.0))
        val lay = lay(unstaged, Size(256f, 256f), box)!!
        // The photo's own three by two, not the tile's square.
        assertEquals(Rect(0f, 340f, 1080f, 1060f), lay.photo)
        assertEquals(box, lay.stage)
    }

    @Test
    fun withNothingSaidTheTileIsFittedAndNoShapeIsGuessed() {
        val tall = lay(null, Size(200f, 400f), box)!!
        assertEquals(Rect(190f, 0f, 890f, 1400f), tall.photo)
        assertNull(lay(null, null, box))
    }
}
