package fr.courtillon.onimobile.shots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.ContactStyle
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ui.ExportRoom
import fr.courtillon.onimobile.ui.ExportScene
import fr.courtillon.onimobile.ui.rollPocket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The export closed on its end, then opened again: the choices, over a whole sheet and an open, empty pocket. */
class ExportReopenedTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    @Test
    fun closedOnAnEndToldItOpensOnTheChoices() {
        exportDoneRoll(m)
        m.ending = doneRoll()
        // A photo retouched since the export ended behind its closed screen.
        m.export.edited(3)
        m.export.open(3)
        val view = ComposeView(paparazzi.context)
        view.setContent {
            Screen {
                var shown by remember { mutableStateOf(true) }
                ExportRoom(m, shown, true, false, { null }, { null }) {}
                LaunchedEffect(Unit) {
                    repeat(3) { withFrameMillis { } }
                    shown = false
                }
            }
        }
        assertFalse(m.export.again)
        paparazzi.gif(view, "export_closed", 0, 600, 50)
        assertTrue(m.export.again)
    }

    @Test
    fun theSheetIsWholeAndThePocketOpenAgain() {
        exports(m)
        var stowed = listOf<Int>()
        var shut = listOf<Boolean>()
        paparazzi.snapshot("export_reopened") {
            Screen { Inspected {
                val density = LocalDensity.current
                val window = Size(1080f, 1900f)
                val wide = (window.width * ContactStyle.pocket).toInt()
                val pocket = rollPocket(m, m.folder!!, with(density) { wide.toDp() })
                val art = rememberPocketArt(pocket.recipe(wide, density.fontScale))
                Canvas(Modifier.fillMaxSize()) {
                    val cast = art?.let { PocketCast(it, pocket.sticker, wide.toFloat()) } ?: return@Canvas
                    for (paper in listOf(false, true)) {
                        val photos = m.export.exportable()
                        val scene = ExportScene(photos, 3, false)
                        val run = { s: Float -> repeat((s * 60).toInt()) { scene.step(1f / 60) } }
                        scene.lay(cast, window, 56.dp.toPx(), 1500f, density, m::standIn) { m.aspects[it] }
                        scene.choose(true, onPaper = paper) { true }
                        scene.show(true)
                        scene.begin(photos.size)
                        photos.forEach(scene::written)
                        scene.finish()
                        run(20f)
                        stowed = stowed + scene.stowed
                        shut = shut + scene.shut
                        scene.show(false)
                        run(2f)
                        scene.show(true)
                        run(2f)
                        stowed = stowed + scene.stowed
                        shut = shut + scene.shut
                        if (!paper) scene.run { draw() }
                    }
                }
            } }
        }
        // The photos one by one, then the contact sheet, one print.
        assertEquals(listOf(23, 0, 1, 0), stowed.take(4))
        assertEquals(listOf(true, false, true, false), shut.take(4))
    }
}
