package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.AccessState

/**
 * Access refused while rolls are kept: one card over them, why ONI asks, and the key that
 * opens the system's page (`allow`), the screen's one accent; `had` when rolls are listed, so access was taken back.
 */
@Composable
fun AccessCard(state: AccessState, allow: () -> Unit, modifier: Modifier = Modifier, had: Boolean = false) {
    Group(Ground.GROUND, modifier) {
        Column(verticalArrangement = Arranged.steps) {
            // Rolls listed means access was had and taken back; none, that it was never given.
            Label(stringResource(if (had) R.string.access_lost_title else R.string.access_refused_title), role = TextRole.TITLE, wrap = true)
            Note(stringResource(R.string.step_allow_note))
            Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() }
            AccessHint(state.listed)
        }
    }
}

/** The system's own name for the switch its page holds, and where it is: in the list of every app when it showed that. */
@Composable
internal fun AccessHint(listed: Boolean, modifier: Modifier = Modifier, centred: Boolean = false) =
    Label(stringResource(if (listed) R.string.access_switch_list else R.string.access_switch_hint), modifier, role = TextRole.CAPTION, tone = Tone.INK2, centred = centred, wrap = true)
