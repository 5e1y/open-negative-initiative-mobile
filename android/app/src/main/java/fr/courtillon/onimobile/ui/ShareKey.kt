package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.ds.gallery
import fr.courtillon.onimobile.roll.RollModel
import java.io.File

/** How the export sheet is first laid, its format and the Share key's menu: the shots show a state no tap led to. */
data class ExportOpening(val tiff: Boolean = false, val asked: Boolean = false)

val LocalExportOpening = staticCompositionLocalOf { ExportOpening() }

private fun tiff(path: String) = File(path).extension.lowercase().let { it == "tif" || it == "tiff" }

/** The Share key's question over the export: the files it is about, and where the key lies, its menu grown from there. */
@Stable
internal class Sharing(asked: Boolean) {
    var asked by mutableStateOf(asked)
    var paths by mutableStateOf(emptyList<String>())
    val at = KeyAt()
}

/** What hands files to the system's sheet, saying so when they are gone or cannot be lent. */
@Composable
private fun rememberHand(m: RollModel): (List<String>) -> Unit {
    // The app's own context: the copies may land after the sheet that asked for them has closed.
    val context = LocalContext.current.applicationContext
    // The model's scope: a sheet closed while the copies are made would take its own scope, and the share, with it.
    val scope = m.viewModelScope
    val gone = stringResource(R.string.files_gone)
    val unlent = stringResource(R.string.cannot_lend)
    return { which -> lend(scope, context, m, which, gone, unlent, all = true) }
}

/** What the Share key asks of TIFFs, which few apps take: as they are, or as JPEG copies the engine makes in the cache. */
@Composable
internal fun ShareMenu(m: RollModel, sharing: Sharing) {
    val hand = rememberHand(m)
    val close = { sharing.asked = false }
    Popover(sharing.asked, stringResource(R.string.share), close, anchor = { sharing.at.rect }) {
        PopoverRow(stringResource(R.string.share_tiffs), Icons.share) {
            close()
            hand(sharing.paths)
        }
        PopoverRow(stringResource(R.string.share_as_jpeg), Icons.gallery) {
            close()
            m.shareAsJpeg(sharing.paths.map(::File)) { copies -> hand(copies.map { it.path }) }
        }
    }
}

/**
 * An export's Share key, of `kind`. JPEGs go straight to the system's sheet; TIFFs ask first in the menu `sharing` lays
 * over the export, the key working while their copies are made.
 */
@Composable
internal fun ShareKey(m: RollModel, paths: List<String>, sharing: Sharing, kind: ButtonKind, modifier: Modifier = Modifier) {
    val hand = rememberHand(m)
    SideEffect { sharing.paths = paths }
    val copying = m.copying
    val working = copying?.let { (done, of) -> stringResource(R.string.share_copying, done, of) }
    Button(stringResource(R.string.share), modifier.onGloballyPositioned { sharing.at.rect = it.boundsInWindow() }, icon = Icons.share, kind = kind, working = working) {
        if (paths.any(::tiff)) sharing.asked = true else hand(paths)
    }
}
