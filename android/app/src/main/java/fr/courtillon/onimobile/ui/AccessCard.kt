package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.Group
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.AccessState

/**
 * Access refused while rolls are kept: one card over them, why ONI asks, the system's switch drawn, and the key that
 * opens the system's page (`allow`), the screen's one accent; `had` when rolls are listed, so access was taken back.
 */
@Composable
fun AccessCard(state: AccessState, allow: () -> Unit, modifier: Modifier = Modifier, had: Boolean = false) {
    Group(Ground.GROUND, modifier) {
        Column(verticalArrangement = Arranged.steps) {
            // Rolls listed means access was had and taken back; none, that it was never given.
            Label(stringResource(if (had) R.string.access_lost_title else R.string.access_refused_title), role = TextRole.TITLE, wrap = true)
            Note(stringResource(R.string.step_allow_note))
            AccessPicture(state.listed, allow)
            Button(stringResource(R.string.open_settings), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) { allow() }
        }
    }
}

/**
 * The switch the system's page holds, drawn as ONI's own, on and still, on the canvas, then where to find it (in the
 * list of every app when the system showed that): one key the width of the card, which opens the page.
 */
@Composable
internal fun AccessPicture(listed: Boolean, allow: () -> Unit, modifier: Modifier = Modifier) {
    val help = stringResource(R.string.open_settings)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arranged.lines) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = DS.AccessStyle.picture)
                .clip(RoundedCornerShape(DS.AccessStyle.pictureRadius))
                .background(DS.Colour.ground)
                .padding(horizontal = DS.AccessStyle.pictureInset),
            contentAlignment = Alignment.CenterStart,
        ) {
            // A picture: the switch's own touch and words are the row's, so a tap on it is never dead.
            Box(Modifier.clearAndSetSemantics {}) { Switch(stringResource(R.string.access_switch), on = true) {} }
            Box(
                Modifier.matchParentSize()
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { allow() }
                    .semantics { contentDescription = help },
            )
        }
        Label(stringResource(if (listed) R.string.access_switch_list else R.string.access_switch_hint), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
    }
}
