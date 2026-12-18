package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Size
import fr.courtillon.onimobile.ds.GlimpseStyle
import fr.courtillon.onimobile.ds.filmRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The window lies on a glimpse where it lies on the frame read: one rect for both, in both of the phone's turns. */
class GlimpseFitTest {
    /** The picture slot of a phone upright and on its side, in pixels, and the clear margin around the picture. */
    private val slots = listOf(1080f to 1400f, 1560f to 1080f)
    private val margin = 84f

    /** A 384 px glimpse and the 1600 px frame of the same scan: their rounded sizes differ by a hair. */
    private val glimpse = 384f / 256f
    private val frame = 1600f / 1067f

    @Test
    fun aPictureIsFittedWholeInsideTheMargin() {
        for ((bw, bh) in slots) {
            val size = filmRect(Size(bw, bh), frame, margin / 2).size
            assertTrue(size.width <= bw - margin + 0.001f && size.height <= bh - margin + 0.001f)
            assertTrue(abs(size.width - (bw - margin)) < 0.001f || abs(size.height - (bh - margin)) < 0.001f)
            assertEquals(frame, size.width / size.height, 0.0001f)
        }
    }

    @Test
    fun aGlimpseAloneLiesWithinAPixelOfItsFrame() {
        for ((bw, bh) in slots) {
            val (small, read) = filmRect(Size(bw, bh), glimpse, margin / 2).size to filmRect(Size(bw, bh), frame, margin / 2).size
            assertTrue(abs(small.width - read.width) < 1f && abs(small.height - read.height) < 1f)
        }
    }

    @Test
    fun theFrameLandsInItsGlimpsesRect() {
        for ((bw, bh) in slots) {
            val first = held(bw, bh, margin, glimpse, GlimpseStyle.aspect)
            assertEquals(first, held(bw, bh, margin, frame, first), 0f)
        }
    }

    @Test
    fun aFrameOfAnotherShapeTakesItsOwn() {
        for ((bw, bh) in slots) assertEquals(1067f / 1600f, held(bw, bh, margin, 1067f / 1600f, glimpse), 0f)
    }
}
