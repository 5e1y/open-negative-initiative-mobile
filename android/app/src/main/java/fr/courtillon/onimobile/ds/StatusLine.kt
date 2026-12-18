package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** The status line: one quiet line in a caption's size, after a latch's lamp, lit while all is well. */
@Composable
fun StatusLine(text: String, lit: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = DS.StatusStyle.height),
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Lamp(lit)
        Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY)
    }
}
