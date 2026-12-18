package fr.courtillon.onimobile.ds

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.roll.Landing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cover's flight, off the phone: where it lands, what it wears, when it may leave and how it follows its place. */
class FlightTest {
    /** A picture no test draws. */
    private val picture = object : ImageBitmap {
        override val width = 300
        override val height = 200
        override val colorSpace get() = ColorSpaces.Srgb
        override val hasAlpha = false
        override val config get() = ImageBitmapConfig.Argb8888
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
        override fun prepareToDraw() = Unit
    }
    private val round = Corners(14.dp)
    private val roll = "/rolls/one"

    private fun near(want: Rect, got: Rect) {
        for ((w, g) in listOf(want.left to got.left, want.top to got.top, want.right to got.right, want.bottom to got.bottom)) assertEquals("$want, $got", w, g, 0.5f)
    }

    @Test
    fun aPhotoIsFittedWholeAndCentredInAnUprightStage() {
        val stage = Rect(0f, 100f, 1080f, 1700f)
        near(Rect(0f, 540f, 1080f, 1260f), fitted(stage, 3f / 2f))
        near(Rect(6.667f, 100f, 1073.333f, 1700f), fitted(stage, 2f / 3f))
        near(Rect(0f, 360f, 1080f, 1440f), fitted(stage, 1f))
        near(Rect(0f, 675f, 1080f, 1125f), fitted(stage, 2.4f))
    }

    @Test
    fun aPhotoIsFittedWholeAndCentredInAStageOnItsSide() {
        val stage = Rect(200f, 0f, 2000f, 1080f)
        near(Rect(290f, 0f, 1910f, 1080f), fitted(stage, 3f / 2f))
        near(Rect(740f, 0f, 1460f, 1080f), fitted(stage, 2f / 3f))
        near(Rect(560f, 0f, 1640f, 1080f), fitted(stage, 1f))
        near(Rect(200f, 165f, 2000f, 915f), fitted(stage, 2.4f))
    }

    @Test
    fun theCornersSquareAsThePictureFlies() {
        val worn = Corners.left(14.dp)
        assertEquals(worn, lerp(worn, Corners.Square, 0f))
        assertEquals(Corners(7.dp, 0.dp, 0.dp, 7.dp), lerp(worn, Corners.Square, 0.5f))
        assertEquals(Corners.Square, lerp(worn, Corners.Square, 1f))
        // The spring runs a hair past its end: the corners do not.
        assertEquals(Corners.Square, lerp(worn, Corners.Square, 1.02f))
    }

    @Test
    fun onlyAPreparedRollsCoverIsArmedAndOnlyForThePhotoItShows() {
        val flight = Flight { false }
        assertFalse(flight.arm(roll, prepared = false, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        assertFalse(flight.arm(roll, prepared = true, index = 3, bitmap = null, look = PrintLook.bare(round)))
        assertFalse(flight.arm(roll, prepared = true, index = null, bitmap = picture, look = PrintLook.bare(round)))
        assertFalse(Flight { true }.arm(roll, prepared = true, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        assertTrue(flight.arm(roll, prepared = true, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        flight.lies(flightKey(roll), this, Rect(0f, 0f, 300f, 200f), PrintLook.bare(round), null)
        assertTrue(flight.due(roll, 3))
        // Another photo than the cover's, or another roll, and no flight leaves.
        assertFalse(flight.due(roll, 4))
        assertFalse(flight.due("/rolls/two", 3))
        // A cover that cannot fly disarms the one armed before it.
        assertFalse(flight.arm(roll, prepared = false, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        assertNull(flight.armed)
        // Twin: with no cover laid there is nowhere to leave from.
        flight.left(flightKey(roll), this)
        assertTrue(flight.arm(roll, prepared = true, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        assertFalse(flight.due(roll, 3))
    }

    @Test
    fun aPlaceThatMovesIsFollowedAtTheSpeedTheFlightHas() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        var now = 0L
        fun frames(count: Int) = repeat(count) {
            now += 16_000_000L
            clock.sendFrame(now)
        }
        val flight = Flight { false }
        flight.scope = scope
        val key = flightKey(roll)
        val from = Rect(0f, 0f, 300f, 200f)
        flight.lies(key, this, from, PrintLook.bare(round), null)
        flight.aimed(key, this, Rect(1000f, 600f, 1900f, 1200f))
        assertTrue(flight.arm(roll, prepared = true, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        var landed = false
        assertTrue(flight.out { landed = true })
        assertEquals(Flight.Phase.OUT, flight.phase)
        assertEquals(from, flight.rect.value)
        assertTrue(flight.flies(key))
        frames(6)
        val mid = flight.rect.value
        assertTrue(mid.left > from.left)
        assertTrue(flight.rect.velocity.left > 0f)
        // The place moves to just behind the picture: it is carried on by its speed before it turns back.
        val moved = Rect(mid.left - 100f, mid.top - 60f, mid.left + 800f, mid.top + 540f)
        flight.aimed(key, this, moved)
        Snapshot.sendApplyNotifications()
        frames(2)
        assertTrue(flight.rect.value.left > mid.left)
        assertFalse(landed)
        frames(300)
        assertEquals(moved, flight.rect.value)
        assertTrue(landed)
        assertEquals(Flight.Phase.IDLE, flight.phase)
        assertFalse(flight.flies(key))
        scope.cancel()
    }

    @Test
    fun aFlightCutLandsAtOnce() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        val flight = Flight { false }
        flight.scope = scope
        flight.lies(flightKey(roll), this, Rect(0f, 0f, 300f, 200f), PrintLook.bare(round), null)
        assertTrue(flight.arm(roll, prepared = true, index = 3, bitmap = picture, look = PrintLook.bare(round)))
        var landed = 0
        assertTrue(flight.out { landed++ })
        flight.cut()
        assertEquals(1, landed)
        assertEquals(Flight.Phase.IDLE, flight.phase)
        scope.cancel()
    }

    @Test
    fun aFrameLandedUnderAFlightWaitsForItsTouchdown() {
        val landing = Landing()
        // With nothing in the air the stand-in goes as the frame lands.
        assertTrue(landing.landed(3))
        assertNull(landing.touchdown())
        landing.flying = true
        assertFalse(landing.landed(3))
        assertEquals(3, landing.touchdown())
        // Twin: a flight down before its frame keeps nothing, and the frame then lifts the stand-in itself.
        landing.flying = true
        assertNull(landing.touchdown())
        assertTrue(landing.landed(3))
    }
}
