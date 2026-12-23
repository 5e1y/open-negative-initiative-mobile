package fr.courtillon.onimobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.roll.RollInfos
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.shareDir
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The clipboard goes through the system's one-megabyte hand-over, two bytes a character: past this, a file goes instead. */
private const val COPIED = 250_000

/** Whether roll `path` has settings to tell: prepared, and its folder in reach. */
internal fun RollModel.tells(path: String): Boolean = gone(path) == null && (meta(path)?.ready ?: 0) > 0

/** Roll `path`'s settings on the clipboard as one text, or sent as a file when too long for it. */
internal fun RollModel.copyInfos(context: Context, path: String) = viewModelScope.launch {
    val infos = infos(listOf(path), versionOf(context)) ?: return@launch tell(context.getString(R.string.infos_none))
    if (infos.text.length > COPIED) return@launch hand(context, infos, File(path).name)
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(File(path).name, infos.text))
    tell(context.resources.getQuantityString(R.plurals.infos_copied, infos.photos, infos.photos))
}

/** The settings of the rolls at `paths` in one file, handed to the app picked in the system's share sheet. */
internal fun RollModel.sendInfos(context: Context, paths: List<String>) = viewModelScope.launch {
    val infos = infos(paths, versionOf(context)) ?: return@launch tell(context.getString(R.string.infos_none))
    val name = paths.singleOrNull()?.let { File(it).name } ?: context.resources.getQuantityString(R.plurals.infos_rolls, paths.size, paths.size)
    hand(context, infos, name)
}

/** `infos` written as `name` in the cache's shared folder, as plain text, which every app takes, then lent. */
private suspend fun RollModel.hand(context: Context, infos: RollInfos, name: String) {
    val file = withContext(Dispatchers.IO) {
        runCatching { File(shareDir(context).apply { mkdirs() }, "ONI - $name.txt").apply { writeText(infos.text) } }.getOrNull()
    }
    if (file == null || !share(context, listOf(file))) tell(context.getString(R.string.cannot_lend))
}

/**
 * The rows of roll `path`'s menu, `rows`, the one of its infos unfolding its own in their place: copied, sent as a file, or
 * sent with every other prepared roll's. `done` as one is taken.
 */
@Composable
internal fun RollRows(m: RollModel, path: String?, done: () -> Unit, infos: Boolean = false, rows: @Composable (more: () -> Unit) -> Unit) {
    var more by remember { mutableStateOf(infos) }
    Fold(!more) { Column { rows { more = true } } }
    if (path == null) return
    Fold(more) {
        val context = LocalContext.current
        val every = remember(m.rolls, m.presence) { m.rolls.filter(m::tells) }
        Column {
            PopoverRow(stringResource(R.string.infos_copy), Icons.copy) { done(); m.copyInfos(context, path) }
            PopoverRow(stringResource(R.string.infos_send), Icons.share) { done(); m.sendInfos(context, listOf(path)) }
            if (every.size > 1) PopoverRow(pluralStringResource(R.plurals.infos_send_all, every.size, every.size), Icons.roll) { done(); m.sendInfos(context, every) }
        }
    }
}
