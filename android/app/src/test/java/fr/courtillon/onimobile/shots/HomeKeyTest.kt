package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** Home's one accent is its open key at the foot, its face the accent as the keycap lights it, its walls and words aside. */
class HomeKeyTest {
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

    @Test
    fun theKeyIsTheOneAccent() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot { Screen { Home(m) } }
        val image = capture.image!!
        val density = phone("fr").density.dpiValue / 160f
        val regions = AccentGuard.regions(image, density)
        assertEquals(1, regions.size)
        val key = regions.single()
        // Its face beside the glyph, at its middle's height: the accent itself, flat (owner, r28).
        val p = image.getRGB(key.x + (14 * density).toInt(), key.y + key.height / 2)
        val want = DS.Colour.accent
        val expected = Triple((want.red * 255).roundToInt(), (want.green * 255).roundToInt(), (want.blue * 255).roundToInt())
        val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
        assertTrue("key face #%06X, the accent's $expected".format(p and 0xFFFFFF), abs(r - expected.first) <= 1 && abs(g - expected.second) <= 1 && abs(b - expected.third) <= 1)
        // The key sits at the screen's foot, under the thumb.
        assertTrue(key.y > image.height * 3 / 4)
    }
}
