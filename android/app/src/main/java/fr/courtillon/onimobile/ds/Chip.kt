package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * A state said beside what it is about (`ChipStyle`): one raised round shape lit at its top as a band is, a glyph and
 * `text` in the grey caption, no colour. With no `text` it is the glyph alone in a round, `help` its name.
 */
@Composable
fun Chip(icon: ImageVector, text: String, modifier: Modifier = Modifier, help: String = text, onClick: () -> Unit) {
    val s = DS.ChipStyle
    val face = modifier
        .clip(CircleShape)
        .raisedFace(s.fill)
        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = help }
    if (text.isEmpty()) {
        Box(face.size(s.round), contentAlignment = Alignment.Center) { Icon(icon, Modifier.size(s.roundGlyph), s.ink) }
        return
    }
    Row(
        face.height(s.height).padding(horizontal = s.padding),
        horizontalArrangement = Arrangement.spacedBy(s.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, Modifier.size(s.glyph), s.ink)
        Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY, weight = s.weight)
    }
}
