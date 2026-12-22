package fr.courtillon.onimobile.shots

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/** What lies on the ground: a pixel this many levels off it on some channel, as a disc's flat face or a key's dark rim is. */
private const val LAID = 3

private fun laid(rgb: Int, ground: Int): Boolean = listOf(0, 8, 16).any { abs((rgb shr it and 0xFF) - (ground shr it and 0xFF)) >= LAID }

/** Export's blue: far more blue than red. */
private fun blue(rgb: Int): Boolean = (rgb and 0xFF) - (rgb shr 16 and 0xFF) > 48

private fun shoot(paparazzi: Paparazzi, capture: Capture): BufferedImage {
    val m = model(paparazzi.context)
    paparazzi.snapshot { Screen { EditorScreen(m) } }
    return capture.image!!
}

private fun density(device: DeviceConfig) = device.density.dpiValue / 160f

/** The rows `rows` and columns `columns` where `hit` holds, as their first and last, or null for none. */
private fun span(image: BufferedImage, rows: IntRange, columns: IntRange, across: Boolean, hit: (Int) -> Boolean): IntRange? {
    val found = (if (across) columns else rows).filter { a -> (if (across) rows else columns).any { b -> hit(if (across) image.getRGB(a, b) else image.getRGB(b, a)) } }
    return if (found.isEmpty()) null else found.first()..found.last()
}

/** The bar upright: Back's disc and Export's face as far from either side, Export's centre on the glyphs' line. */
class BarEdgesTest {
    private val capture = Capture()
    private val device = phone("fr")

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = device, theme = "android:Theme.Material.NoActionBar", snapshotHandler = capture, useDeviceResolution = true)

    @After
    fun after() = done()

    @Test
    fun theBarsEndsAreMirroredAndExportSitsOnTheGlyphsLine() {
        val image = shoot(paparazzi, capture)
        val d = density(device)
        val ground = image.getRGB(0, 0)
        val band = 0 until ((DS.BarStyle.key + DS.BarStyle.lift * 2).value * d).toInt()
        val all = 0 until image.width
        val ends = span(image, band, all, across = true) { laid(it, ground) }!!
        val left = ends.first
        val right = image.width - 1 - ends.last
        val edge = DS.Touch.edge.value * d
        assertTrue("Back's disc $left px from the left, Export's face $right from the right", abs(left - right) <= 1)
        // The disc's round rim reaches full ink a pixel or two inside its laid edge.
        assertTrue("the ends $left px in, the edge $edge", abs(left - edge) <= 2)
        val back = span(image, band, 0 until ((DS.EditorStyle.barSide + DS.Touch.target).value * d).toInt(), across = false) { laid(it, ground) }!!
        val face = span(image, band, all, across = false) { blue(it) }!!
        val backCentre = (back.first + back.last) / 2f
        val faceCentre = (face.first + face.last) / 2f
        assertTrue("Export's centre at $faceCentre, the glyphs' at $backCentre", abs(backCentre - faceCentre) <= 1f)
    }
}
