package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** What is done kept: a check in the accent, a commit key's height, at a foot's end where its words would be one too many. */
@Composable
fun CheckDisc(help: String, modifier: Modifier = Modifier, clicked: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    Box(
        modifier
            .size(DS.Touch.commit)
            .clickable(interaction, null, role = Role.Button, onClick = clicked)
            .semantics { contentDescription = help }
            .graphicsLayer {
                scaleX = press.held
                scaleY = press.held
            }
            .background(DS.Colour.accent, DS.Corner.full),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.check, Modifier.size(DS.Touch.glyph), DS.Colour.onAccent) }
}
