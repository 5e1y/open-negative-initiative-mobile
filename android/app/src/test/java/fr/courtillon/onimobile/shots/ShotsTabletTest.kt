package fr.courtillon.onimobile.shots

import com.android.resources.Density
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** A tablet upright, 840 by 1200 dp: wide enough that the editor lays its column beside the stage. */
class ShotsTabletTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 1680, screenHeight = 2400, xdpi = 320, ydpi = 320, density = Density.XHIGH))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun editorPortrait() {
        paparazzi.snapshot("tablet_editor_portrait") { Screen { EditorScreen(m) } }
    }
}
