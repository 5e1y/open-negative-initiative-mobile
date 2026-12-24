package fr.courtillon.onimobile.shots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.ContactStyle
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.ExportScene
import fr.courtillon.onimobile.ui.rollPocket
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The contact sheet chosen and done where the line is short: large words upright, and a phone on its side. */
class ContactSheetLargeTextTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.3f))

    @After
    fun after() = done()

    @Test
    fun chosen() = paparazzi.snapshot("contact_sheet_large_text") { Screen { ExportOpen(model(paparazzi.context).also { exports(it, "sheet;jpeg") }) } }

    @Test
    fun printed() = paparazzi.snapshot("contact_sheet_done_large_text") { Screen { ExportOpen(model(paparazzi.context).also(::sheetDone)) } }
}

class ContactSheetLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun chosen() = paparazzi.snapshot("contact_sheet_landscape") { Screen { ExportOpen(model(paparazzi.context).also { exports(it, "sheet;jpeg") }) } }

    @Test
    fun printed() = paparazzi.snapshot("contact_sheet_done_landscape") { Screen { ExportOpen(model(paparazzi.context).also(::sheetDone)) } }
}

/** The roll exported as one contact sheet: chosen, being printed, put away, and on its way in. */
class ContactSheetShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    private fun shot(name: String, set: (RollModel) -> Unit) {
        set(m)
        paparazzi.snapshot(name) { Screen { ExportOpen(m) } }
    }

    @Test
    fun chosen() = shot("contact_sheet_chosen") { exports(it, "sheet;tiff") }

    @Test
    fun printing() = shot("contact_sheet_printing") { sheetRunning(it) }

    @Test
    fun printed() = shot("contact_sheet_done") { sheetDone(it) }

    /** Twelve moments, four to a row: the photos gather on the paper, come to light, and it goes in whole. */
    @Test
    fun onItsWay() {
        exports(m)
        paparazzi.snapshot("contact_sheet_motion") {
            Screen {
                val density = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val window = Size(1080f, 1900f)
                val wide = (window.width * ContactStyle.pocket).toInt()
                val pocket = rollPocket(m, m.folder!!, with(density) { wide.toDp() })
                val art = rememberPocketArt(pocket.recipe(wide, density.fontScale))
                Canvas(Modifier.fillMaxSize()) {
                    val cast = art?.let { PocketCast(it, pocket.sticker, wide.toFloat()) } ?: return@Canvas
                    val photos = m.export.exportable()
                    val scene = ExportScene(photos, 3, false)
                    fun lay() = scene.lay(cast, window, 56.dp.toPx(), 1500f, density, m::standIn, { it.inks(photos.map { i -> i + 1 }, density, measurer) }) { m.aspects[it] }
                    lay()
                    scene.choose(true) { true }
                    scene.show(true)
                    scene.settle()
                    val run = { s: Float -> repeat((s * 60).toInt()) { scene.step(1f / 60) } }
                    val moments = listOf<() -> Unit>(
                        {}, { scene.choose(true, onPaper = true) { true }; run(0.2f) }, { run(0.15f) }, { run(0.6f) },
                        { scene.begin(photos.size); photos.take(5).forEach(scene::written); run(0.4f) }, { photos.take(15).forEach(scene::written); run(0.5f) },
                        { photos.forEach(scene::written); scene.finish(); run(1.0f) }, { run(0.15f) }, { run(0.2f) }, { run(0.2f) }, { run(0.35f) }, { run(2.5f) },
                    )
                    val k = size.width / 4 / window.width
                    moments.forEachIndexed { i, go ->
                        go()
                        lay()
                        translate(i % 4 * window.width * k, i / 4 * window.height * k) {
                            scale(k, k, Offset.Zero) { clipRect(0f, 0f, window.width, window.height) { scene.run { draw() } } }
                        }
                    }
                }
            }
        }
    }
}
