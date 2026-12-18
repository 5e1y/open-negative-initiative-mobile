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

/** Ink: a pixel a level of `LEVELS` or more from the ground on some channel, the sockets' near-black left out. */
private const val LEVELS = 24

private fun ink(rgb: Int, ground: Int): Boolean = listOf(0, 8, 16).any { abs((rgb shr it and 0xFF) - (ground shr it and 0xFF)) >= LEVELS }

/** Export's blue: far more blue than red. */
private fun blue(rgb: Int): Boolean = (rgb and 0xFF) - (rgb shr 16 and 0xFF) > 2 * LEVELS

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

/** The bar upright: Back's ink and Export's face as far from either side, Export's centre on the glyphs' line. */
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
        val ends = span(image, band, all, across = true) { ink(it, ground) }!!
        val left = ends.first
        val right = image.width - 1 - ends.last
        val edge = DS.Touch.edge.value * d
        assertTrue("Back's ink $left px from the left, Export's face $right from the right", abs(left - right) <= 1)
        assertTrue("the ends $left px in, the edge $edge", abs(left - edge) <= 1)
        // Back's rows in the bar's first quarter, Export's in its blue.
        val back = span(image, band, 0 until image.width / 4, across = false) { ink(it, ground) }!!
        val face = span(image, band, all, across = false) { blue(it) }!!
        val backCentre = (back.first + back.last) / 2f
        val faceCentre = (face.first + face.last) / 2f
        assertTrue("Export's centre at $faceCentre, the glyphs' at $backCentre", abs(backCentre - faceCentre) <= 1f)
    }
}

/** The pixels the cap's wall darkens inside its box, at the foot of a face. */
private const val WALL = 2

/** The rail on its side: nothing of it past its 64 dp, Export centred across it and its foot's height above the foot. */
class RailEdgesTest {
    private val capture = Capture()
    private val device = phoneOnItsSide("fr")

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = device, theme = "android:Theme.Material.NoActionBar", snapshotHandler = capture, useDeviceResolution = true)

    @After
    fun after() = done()

    @Test
    fun theRailKeepsToItsWidthAndExportToItsFoot() {
        val image = shoot(paparazzi, capture)
        val d = density(device)
        val ground = image.getRGB(0, 0)
        val rail = (DS.BarStyle.rail.value * d).toInt()
        val rows = 0 until image.height
        // The rail's ink stops short of its width, and the photo begins at or past it.
        val inked = span(image, rows, 0 until rail + rail / 2, across = true) { ink(it, ground) }!!
        val railInk = span(image, rows, 0 until rail, across = true) { ink(it, ground) }!!
        assertTrue("ink at ${inked.first}..${inked.last}, the rail $rail px", railInk.last < rail - 1)
        val photo = (railInk.last + 1 until rail + rail / 2).firstOrNull { x -> rows.any { ink(image.getRGB(x, it), ground) } }
        assertTrue("the photo at $photo, inside the rail's $rail px", photo == null || photo >= rail)
        val face = span(image, rows, 0 until rail, across = true) { blue(it) }!!
        assertTrue("Export's face ${face.first}..${face.last} off the rail's middle", abs(face.first - (rail - 1 - face.last)) <= 1)
        val foot = span(image, rows, 0 until rail, across = false) { blue(it) }!!
        val above = image.height - 1 - foot.last
        // The cap's wall darkens the last two pixels of its box: its blue ends that far inside it.
        assertTrue("Export's face $above px above the foot", abs(above - DS.BarStyle.railFoot.value * d - WALL) <= 1)
    }
}
