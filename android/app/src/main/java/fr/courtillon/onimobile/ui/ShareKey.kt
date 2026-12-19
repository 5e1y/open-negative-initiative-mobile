package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Menu
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.roll.RollModel
import java.io.File

/** How the export sheet is first laid, its format and the Share key's menu: the shots show a state no tap led to. */
data class ExportOpening(val tiff: Boolean = false, val asked: Boolean = false)

val LocalExportOpening = staticCompositionLocalOf { ExportOpening() }

private fun tiff(path: String) = File(path).extension.lowercase().let { it == "tif" || it == "tiff" }

/**
 * An export's Share key, of `kind`. JPEGs go straight to the system's sheet; TIFFs, which few apps take, ask first in a
 * menu card: as they are, or as JPEG copies the engine makes in the cache, the key working while they are made.
 */
@Composable
internal fun ShareKey(m: RollModel, paths: List<String>, kind: ButtonKind, modifier: Modifier = Modifier, text: Boolean = false) {
    // The app's own context: the copies may land after the sheet that asked for them has closed.
    val context = LocalContext.current.applicationContext
    // The model's scope: a sheet closed while the copies are made would take its own scope, and the share, with it.
    val scope = m.viewModelScope
    val gone = stringResource(R.string.files_gone)
    val unlent = stringResource(R.string.cannot_lend)
    val hand = { which: List<String> -> lend(scope, context, m, which, gone, unlent, all = true) }
    val opened = LocalExportOpening.current.asked
    var asked by remember { mutableStateOf(opened) }
    val copying = m.copying
    val working = copying?.let { (done, of) -> stringResource(R.string.share_copying, done, of) }
    Box(modifier) {
        val share: () -> Unit = { if (paths.any(::tiff)) asked = true else hand(paths) }
        // As a text key in a sheet's foot row, its copies' count said in its words while they are made.
        if (text) TextKey(working ?: stringResource(R.string.share), icon = Icons.share) { share() }
        else Button(stringResource(R.string.share), Modifier.fillMaxWidth(), icon = Icons.share, kind = kind, working = working) { share() }
        if (asked) Menu({ asked = false }) {
            MenuRow(stringResource(R.string.share_tiffs)) {
                asked = false
                hand(paths)
            }
            MenuRow(stringResource(R.string.share_as_jpeg)) {
                asked = false
                m.shareAsJpeg(paths.map(::File)) { copies -> hand(copies.map { it.path }) }
            }
        }
    }
}
