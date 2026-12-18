package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The editor at 1.3 and 2.0 times the type, upright and on its side, a long name open: one label line per item. */
class ToolsFontShots {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun upright13() = shot(1.3f, false, "tools_long_font13")

    @Test
    fun upright20() = shot(2f, false, "tools_long_font20")

    @Test
    fun side13() = shot(1.3f, true, "side_long_font13")

    @Test
    fun side20() = shot(2f, true, "side_long_font20")

    private fun shot(scale: Float, side: Boolean, name: String) {
        paparazzi.unsafeUpdateConfig((if (side) phoneOnItsSide("fr") else phone("fr")).copy(fontScale = scale))
        val m = model(paparazzi.context).apply { pick("camera_matrix") }
        paparazzi.snapshot(name) { Screen { EditorScreen(m) } }
    }
}
