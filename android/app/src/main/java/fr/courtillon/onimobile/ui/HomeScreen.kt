package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import androidx.compose.ui.draw.alpha
import java.io.File

/** The one key that opens a roll, then every roll opened before, the last first, each one press away. */
@Composable
fun HomeScreen(m: RollModel, pick: () -> Unit, resume: (String) -> Unit) {
    // A roll whose folder is gone, moved or its card out, is not offered.
    val rolls = remember(m.rolls) { m.rolls.filter { File(it).isDirectory } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DS.Touch.edge, vertical = DS.Space.l),
        verticalArrangement = Arrangement.spacedBy(DS.Space.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label("ONI", role = TextRole.HEADING)
        Button(stringResource(R.string.open_roll), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT, enabled = !m.busy) { pick() }
        Note(stringResource(R.string.open_roll_note))
        // Laid while idle too, so the column never jumps as a roll opens.
        Progress(null, Modifier.fillMaxWidth().alpha(if (m.busy) 1f else 0f))
        if (rolls.isNotEmpty()) {
            Label(stringResource(R.string.rolls_opened), Modifier.fillMaxWidth().padding(top = DS.Space.m), role = TextRole.SECTION, tone = Tone.SECONDARY)
            for (path in rolls) {
                val name = File(path).name
                // Two rolls of one name are told apart by the folder holding them.
                val twin = rolls.count { File(it).name == name } > 1
                val shown = if (twin) "${File(path).parentFile?.name ?: ""}/$name" else name
                Button(shown, Modifier.fillMaxWidth(), enabled = !m.busy) { resume(path) }
            }
        }
    }
}
