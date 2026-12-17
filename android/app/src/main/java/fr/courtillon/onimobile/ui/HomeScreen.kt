package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.roll.RollModel
import java.io.File

/** The one key that opens a roll, and the roll open last. */
@Composable
fun HomeScreen(m: RollModel, pick: () -> Unit, resume: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = DS.Touch.edge, vertical = DS.Space.l),
        verticalArrangement = Arrangement.spacedBy(DS.Space.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label("ONI", role = TextRole.TITLE)
        Button(stringResource(R.string.open_roll), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, enabled = !m.busy) { pick() }
        val last = m.folder
        if (last != null && File(last).isDirectory) {
            Button(stringResource(R.string.resume, File(last).name), Modifier.fillMaxWidth(), enabled = !m.busy) { resume(last) }
        }
        Note(stringResource(R.string.open_roll_note))
        if (m.busy) Progress(null, Modifier.fillMaxWidth())
    }
}
