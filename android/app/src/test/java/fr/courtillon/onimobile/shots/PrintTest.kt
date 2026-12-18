package fr.courtillon.onimobile.shots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Film
import fr.courtillon.onimobile.ds.Print
import fr.courtillon.onimobile.ds.PrintLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A print lights its edges as the keycap does and leaves its photo's middle alone; its film's holes keep off its corners. */
class PrintTest {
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

    private val density = phone("fr").density.dpiValue / 160f

    // Whole pixels at 2.625: 525 by 420.
    private val wide = 200.dp
    private val tall = 160.dp

    private fun grey(x: Int, y: Int): Int = capture.image!!.getRGB(x, y) and 0xFF

    @Test
    fun theMiddleIsTheSourceAndTheEdgesFallSoftly() {
        val tile = placeholder(400, 320, grey = 0x80, sky = false)
        paparazzi.snapshot { Screen { Box { Print(listOf(tile), DS.HomeStyle.cardRadius, PrintLayout.SINGLE, scrim = false, modifier = Modifier.size(wide, tall)) } } }
        val (w, h) = (wide.value * density).toInt() to (tall.value * density).toInt()
        assertEquals(0x808080, capture.image!!.getRGB(w / 2, h / 2) and 0xFFFFFF)
        val inch = density.toInt()
        // The foot's shade at 1 dp in: there, and at most a quarter; the top's light: there, and faint.
        val foot = grey(w / 2, h - 1 - inch)
        assertTrue("foot $foot", foot < 0x80 && foot >= 0x80 * 3 / 4)
        val top = grey(w / 2, inch)
        assertTrue("top $top", top > 0x80 && top <= 0x80 + 0x80 / 4)
        // The walls are gone a few dp in: a tenth of the height in, the photo is its own.
        assertEquals(0x80, grey(w / 2, h / 10))
        assertEquals(0x80, grey(w / 10, h / 2))
    }

    @Test
    fun noHoleIsCutByACorner() {
        val d = Density(density)
        val phone = 360f
        val gutter = DS.Touch.edge.value
        val card = (phone - 2 * gutter - DS.HomeStyle.columnGap.value) / 2
        for ((radius, width) in listOf(DS.HomeStyle.cardRadius to card, DS.HomeStyle.heroRadius to phone - 2 * gutter)) {
            val size = Size(width * density, width * density / DS.HomeStyle.coverRatio)
            val clear = radius.value * density
            val holes = Film.perforations(size, clear, d)
            assertTrue(holes.isNotEmpty())
            for (hole in holes) assertTrue("$radius: $hole", hole.left >= clear - 0.01f && hole.right <= size.width - clear + 0.01f)
            // The first and last stand alike from either corner.
            assertEquals(holes.first().left - clear, size.width - clear - holes.last().right, 0.5f)
        }
        // Two columns of cards on a 360 dp phone still show six holes a row.
        val size = Size(card * density, card * density / DS.HomeStyle.coverRatio)
        assertTrue(Film.perforations(size, DS.HomeStyle.cardRadius.value * density, d).size / 2 >= 6)
        // Twin: with no clear zone the run reaches into the corners.
        assertTrue(Film.perforations(size, 0f, d).first().left < DS.HomeStyle.cardRadius.value * density)
    }
}
