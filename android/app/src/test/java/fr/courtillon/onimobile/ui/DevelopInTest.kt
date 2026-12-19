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

/** Where the preview lies: the engine's rect as told, cut to the stage, and the photo fitted where no stage was told. */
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
    fun thePreviewLiesOnTheRendersOwnRect() {
        // The render's rect as the engine lays it, inside its mat; the RAW's JPEG smaller and a hair wider than the photo.
        val stage = Bounds(0.0, 168.0, 1080.0, 1112.0)
        val render = displayed(Bounds(48.0, 312.0, 1032.0, 968.0), stage)
        val jpeg = Size(1620f, 1076f)
        val room = Rect(0f, 168f, 1080f, 1112f)
        assertEquals(Rect(48f, 312f, 1032f, 968f), lay(render, jpeg, box, room)!!.photo)
        // Zoomed, it lies on the render's rect past the stage too, cut to it.
        val zoomed = displayed(Bounds(-2460.0, -1300.0, 3540.0, 2700.0), stage, fitted = false)
        assertEquals(Rect(-2460f, -1300f, 3540f, 2700f), lay(zoomed, jpeg, box, room)!!.photo)
        // Twin: the JPEG fitted to the stage on its own shape, as nothing told, lands off the render's rect.
        assertNotEquals(Rect(48f, 312f, 1032f, 968f), lay(null, jpeg, box, room)!!.photo)
    }

    @Test
    fun withNothingSaidThePreviewIsFittedInTheStageNotTheBox() {
        val room = Rect(0f, 168f, 1080f, 1112f)
        val lay = lay(null, Size(300f, 200f), box, room)!!
        assertEquals(room.center, lay.photo.center)
        assertEquals(room, lay.stage)
        // Twin: fitted in the whole box it sits lower, under the bar and over the strip.
        assertNotEquals(lay.photo, lay(null, Size(300f, 200f), box)!!.photo)
    }

    @Test
    fun aKeptLoupeRunsUnderTheChromeToTheBoxEdge() {
        val stage = Bounds(0.0, 168.0, 1080.0, 1100.0)
        val lay = lay(displayed(Bounds(-2460.0, -1450.0, 3540.0, 2550.0), stage, fitted = false), Size(256f, 171f), box)!!
        assertEquals(Rect(-2460f, -1450f, 3540f, 2550f), lay.photo)
        assertEquals(IntRect(0, 0, 1080, 1400), lay.seen())
        // Twin: fitted, the same stage cuts it, as the engine draws it there.
        assertEquals(IntRect(0, 168, 1080, 1100), lay(displayed(Bounds(-2460.0, -1450.0, 3540.0, 2550.0), stage), null, box)!!.seen())
        // A photo panned off one edge shows only what of it the box holds.
        val off = lay(displayed(Bounds(300.0, -200.0, 6300.0, 3800.0), stage, fitted = false), null, box)!!
        assertEquals(IntRect(300, 0, 1080, 1400), off.seen())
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
