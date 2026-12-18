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

/** A disc's face on the ground: a few levels off it. */
private const val DISC = 8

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
        // The disc's round rim reaches full ink a pixel or two inside its laid edge.
        assertTrue("the ends $left px in, the edge $edge", abs(left - edge) <= 2)
        // Back's disc, its face a few levels off the ground.
        val back = span(image, band, 0 until ((DS.EditorStyle.barSide + DS.Touch.target).value * d).toInt(), across = false) { rgb ->
            listOf(0, 8, 16).any { abs((rgb shr it and 0xFF) - (ground shr it and 0xFF)) >= DISC }
        }!!
        val face = span(image, band, all, across = false) { blue(it) }!!
        val backCentre = (back.first + back.last) / 2f
        val faceCentre = (face.first + face.last) / 2f
        assertTrue("Export's centre at $faceCentre, the glyphs' at $backCentre", abs(backCentre - faceCentre) <= 1f)
    }
}

/** The pixels the cap's wall darkens inside its box, at the foot of a face. */
private const val WALL = 2

