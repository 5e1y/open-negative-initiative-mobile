package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.HomeScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/**
 * Home laid over the open roll's live editor hides it whole, and as it fades off, the photo shows through at the rect
 * the editor alone gives it: the frame half way is Home and the editor alone, blended half and half.
 */
class PeekTest {
    private val capture = Capture()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = capture,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    /** Every pixel of the last frame, read before the next snapshot replaces it. */
    private fun pixels(): IntArray {
        val image = capture.image!!
        return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
    }

    private fun opaque(device: DeviceConfig) {
        paparazzi.unsafeUpdateConfig(device)
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot { Screen { HomeScreen(m, {}, { _, _ -> }) } }
        val alone = pixels()
        paparazzi.snapshot { Screen { RollScene(m) { HomeScreen(m, {}, { _, _ -> }) } } }
        val over = pixels()
        assertEquals(alone.size, over.size)
        assertEquals("pixels that differ from Home alone", 0, alone.indices.count { alone[it] != over[it] })
    }

    private fun blended(device: DeviceConfig) {
        paparazzi.unsafeUpdateConfig(device)
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot { Screen { HomeScreen(m, {}, { _, _ -> }) } }
        val home = pixels()
        m.step = Step.EDITOR
        paparazzi.snapshot { Screen { EditorScreen(m) } }
        val editor = pixels()
        paparazzi.snapshot { Leaving(m) }
        val frame = pixels()
        // Half way within the millisecond's step and rounding: a channel off by more is a pixel laid elsewhere.
        val off = frame.indices.count { i ->
            (0..16 step 8).any { sh ->
                val mix = ((home[i] shr sh and 0xFF) + (editor[i] shr sh and 0xFF)) / 2f
                abs((frame[i] shr sh and 0xFF) - mix) > TOLERANCE
            }
        }
        assertTrue("$off pixels are not Home and the editor half and half", off == 0)
        // And the frame is a real mid-way, not either end.
        assertTrue(frame.indices.count { frame[it] != home[it] } > frame.size / 10)
    }

    @Test
    fun homeHidesTheEditor() = opaque(phone("fr"))

    @Test
    fun homeHidesTheEditorOnItsSide() = opaque(phoneOnItsSide("fr"))

    @Test
    fun leavingShowsThePhotoInPlace() = blended(phone("fr"))

    @Test
    fun leavingShowsThePhotoInPlaceOnItsSide() = blended(phoneOnItsSide("fr"))

    private companion object {
        const val TOLERANCE = 6f
    }
}
