package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Menu
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.ShareKeyStyle
import fr.courtillon.onimobile.roll.RollModel
import java.io.File

/** How the export sheet is first laid, its format and the Share key's menu: the shots show a state no tap led to. */
data class ExportOpening(val tiff: Boolean = false, val asked: Boolean = false)

val LocalExportOpening = staticCompositionLocalOf { ExportOpening() }

private fun tiff(file: File) = file.extension.lowercase().let { it == "tif" || it == "tiff" }

/**
 * An export's Share key. JPEGs go straight to the system's sheet; TIFFs, which few apps take, ask first: as they
 * are, or as JPEG copies the engine makes in the cache, the key filling as they are made.
 */
@Composable
internal fun ShareKey(m: RollModel, files: List<File>, modifier: Modifier = Modifier) {
    // The app's own context: the copies may land after the sheet that asked for them has closed.
    val context = LocalContext.current.applicationContext
    val unlent = stringResource(R.string.cannot_lend)
    val hand = { which: List<File> -> if (!share(context, which)) m.tell(unlent) }
    val opening = LocalExportOpening.current
    var asked by remember { mutableStateOf(opening.asked) }
    val copying = m.copying
    Box(modifier) {
        Button(stringResource(R.string.share), Modifier.fillMaxWidth(), icon = Icons.share, kind = ButtonKind.NEUTRAL, enabled = copying == null) {
            if (files.any(::tiff)) asked = true else hand(files)
        }
        if (copying != null) {
            val inside = Modifier.align(Alignment.BottomCenter).padding(start = ShareKeyStyle.grooveSide, end = ShareKeyStyle.grooveSide, bottom = ShareKeyStyle.grooveFoot)
            Progress(copying.first.toFloat() / copying.second, inside)
        }
        if (asked) Menu({ asked = false }) {
            MenuRow(stringResource(R.string.share_tiffs)) {
                asked = false
                hand(files)
            }
            MenuRow(stringResource(R.string.share_as_jpeg)) {
                asked = false
                m.shareAsJpeg(files, hand)
            }
        }
    }
}
