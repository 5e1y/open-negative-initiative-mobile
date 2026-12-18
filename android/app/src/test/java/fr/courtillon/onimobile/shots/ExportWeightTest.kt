package fr.courtillon.onimobile.shots

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.ExportOpening
import fr.courtillon.onimobile.ui.LocalExportOpening
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Weights
import java.io.File

/** A roll weighed: this photo's and the whole roll's exports in each format, and a phone with room for them. */
private fun weighed(context: Context): RollModel = model(context).apply {
    weights = mapOf(false to Weights(jpeg = 4_180_000uL, tiff = 138_400_000uL), true to Weights(jpeg = 41_234_567uL, tiff = 1_149_000_000uL))
    free = 24_000_000_000L
}

/** A roll's TIFFs as an export left them, the files there so the sheet offers to view and share them. */
private fun exportedTiffs(): Exported {
    val folder = File(exportsFolder()).apply { mkdirs() }
    val files = frames.dropLast(1).map { File(folder, it.replace(".CR3", ".tif")).apply { createNewFile() }.path }
    return exportedRoll().copy(folder = folder.path, files = files)
}

/** The whole roll written as TIFFs, the sheet at its end with Share's menu to ask. */
private fun tiffsDone(m: RollModel) = exports(m, "roll;tiff").apply {
    begin(exportable())
    exportable().forEach(::landed)
    finish(exportedTiffs(), 1_149_000_000L)
}

/** The export sheet's weight line and the TIFFs' share menu, in French. */
class ExportWeightTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    @After
    fun after() = done()

    @Test
    fun jpegWeight() {
        val m = weighed(paparazzi.context)
        paparazzi.snapshot("export_sheet_jpeg_weight") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun tiffWeight() {
        val m = weighed(paparazzi.context)
        paparazzi.snapshot("export_sheet_tiff_weight") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true)) { EditorScreen(m, export = true) } }
        }
    }

    @Test
    fun noRoom() {
        val m = weighed(paparazzi.context).apply { free = 100_000_000L }
        paparazzi.snapshot("export_sheet_no_room") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true)) { EditorScreen(m, export = true) } }
        }
    }

    @Test
    fun tiffShareMenu() {
        val m = weighed(paparazzi.context).also(::tiffsDone)
        paparazzi.snapshot("export_done_tiff_share_menu") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true, asked = true)) { EditorScreen(m, export = true) } }
        }
    }
}

/** The same on the phone's side. */
class ExportWeightLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun jpegWeight() {
        val m = weighed(paparazzi.context)
        paparazzi.snapshot("export_sheet_jpeg_weight_landscape") { Screen { EditorScreen(m, export = true) } }
    }

    @Test
    fun tiffWeight() {
        val m = weighed(paparazzi.context)
        paparazzi.snapshot("export_sheet_tiff_weight_landscape") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true)) { EditorScreen(m, export = true) } }
        }
    }

    @Test
    fun noRoom() {
        val m = weighed(paparazzi.context).apply { free = 100_000_000L }
        paparazzi.snapshot("export_sheet_no_room_landscape") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true)) { EditorScreen(m, export = true) } }
        }
    }

    @Test
    fun tiffShareMenu() {
        val m = weighed(paparazzi.context).also(::tiffsDone)
        paparazzi.snapshot("export_done_tiff_share_menu_landscape") {
            Screen { CompositionLocalProvider(LocalExportOpening provides ExportOpening(tiff = true, asked = true)) { EditorScreen(m, export = true) } }
        }
    }
}
