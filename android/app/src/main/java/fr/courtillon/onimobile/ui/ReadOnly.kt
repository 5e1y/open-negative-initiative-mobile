package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Chip
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icons

/**
 * The open roll's folder cannot be written (`reason`, the system's words, kept in the log), said in a grey chip, its
 * glyph alone when `bare`; a tap says what it means. Nothing while the roll can keep its edits.
 */
@Composable
fun ReadOnlyChip(reason: String?, modifier: Modifier = Modifier, bare: Boolean = false, told: Boolean = false) {
    if (reason == null) return
    var telling by rememberSaveable { mutableStateOf(told) }
    val words = stringResource(R.string.read_only)
    Chip(Icons.lock, if (bare) "" else words, modifier, help = words) { telling = true }
    if (telling) Dialog(stringResource(R.string.read_only_title), stringResource(R.string.read_only_note), { telling = false }) {
        Key(stringResource(R.string.got_it)) { telling = false }
    }
}
