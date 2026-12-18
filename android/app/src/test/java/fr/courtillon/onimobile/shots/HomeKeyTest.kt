package fr.courtillon.onimobile.shots

import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Relief
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Home's one blue is its open key at the foot, its face the accent as the keycap lights it, its walls and words aside. */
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
    fun theKeyIsTheOneBlue() {
        val m = model(paparazzi.context, step = Step.HOME)
        paparazzi.snapshot { Screen { Home(m) } }
        val image = capture.image!!
        val density = phone("fr").density.dpiValue / 160f
        val regions = AccentGuard.regions(image, density)
        assertEquals(1, regions.size)
        val key = regions.single()
        // Its face between the start wall and the glyph, at its middle's height: the accent as the keycap's dish lights it.
        val y = key.y + key.height / 2
        val p = image.getRGB(key.x + (14 * density).toInt(), y)
        val points = key.height / density / DS.PHONE
        val ty = (y - key.y + 0.5f) / key.height
        val (top, foot) = Relief.lit(DS.Signal.accent, Relief.dish(0f, points)) to Relief.lit(DS.Signal.accent, Relief.dish(1f, points))
        val want = { a: Float, b: Float -> ((a + (b - a) * ty).coerceIn(0f, 1f) * 255).toInt() }
        val expected = Triple(want(top.red, foot.red), want(top.green, foot.green), want(top.blue, foot.blue))
        val (r, g, b) = Triple(p shr 16 and 0xFF, p shr 8 and 0xFF, p and 0xFF)
        assertTrue("key face #%06X, the cap's $expected".format(p and 0xFFFFFF), abs(r - expected.first) <= 1 && abs(g - expected.second) <= 1 && abs(b - expected.third) <= 1)
        // The key sits at the screen's foot, under the thumb.
        assertTrue(key.y > image.height * 3 / 4)
    }
}
