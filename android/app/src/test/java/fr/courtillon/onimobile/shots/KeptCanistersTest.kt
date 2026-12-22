package fr.courtillon.onimobile.shots

import android.graphics.Bitmap
import fr.courtillon.onimobile.ui.KeptCanisters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A canister drawn once is read back at the next launch, by the app that drew it alone; its pixels need the layout library. */
class KeptCanistersTest {
    @get:Rule
    val paparazzi = paparazzi("en")

    @get:Rule
    val disk = TemporaryFolder()

    private val folder by lazy { File(disk.root, "canisters") }
    private var drawings = 0
    private val draw = {
        drawings++
        Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFC83C14.toInt()) }
    }

    @Test
    fun aCanIsDrawnOnceAcrossLaunches() {
        KeptCanisters(folder, 1).of("kodak-gold200", "COLOUR", 4, draw)
        val back = KeptCanisters(folder, 1).of("kodak-gold200", "COLOUR", 4, draw)!!
        assertEquals(1, drawings)
        assertEquals(0xFFC83C14.toInt(), back.getPixel(2, 2))
        // Twin: another stock, or another side, is another can.
        KeptCanisters(folder, 1).of("kodak-gold200", "COLOUR", 5, draw)
        KeptCanisters(folder, 1).of("kodak-portra400", "COLOUR", 4, draw)
        assertEquals(3, drawings)
    }

    @Test
    fun anotherVersionDrawsItsOwnAndDropsTheLast() {
        KeptCanisters(folder, 1).of("kodak-gold200", "COLOUR", 4, draw)
        KeptCanisters(folder, 2).of("kodak-gold200", "COLOUR", 4, draw)
        assertEquals(2, drawings)
        assertFalse(File(folder, "1").exists())
        assertTrue(File(folder, "2").list()!!.single().endsWith(".png"))
    }

    @Test
    fun nothingDrawnKeepsNothing() {
        assertEquals(null, KeptCanisters(folder, 1).of("gone", null, 4) { null })
        assertFalse(folder.exists())
    }
}
