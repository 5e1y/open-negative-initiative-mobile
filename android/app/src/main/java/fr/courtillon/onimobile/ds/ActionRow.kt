package fr.courtillon.onimobile.ds

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role

/**
 * A row that does one thing, at a sheet's end: its `title` over a `note` saying what it does or why it cannot, a
 * `glyph` at its end; the whole row takes the tap, a fill rising under the finger. No haptic: what it starts says itself.
 */
@Composable
fun ActionRow(
    title: String,
    note: String,
    glyph: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: MutableInteractionSource = remember { MutableInteractionSource() },
    clicked: () -> Unit,
) {
    val st = DS.ActionRowStyle
    val pressed by interaction.collectIsPressedAsState()
    val fill by animateColorAsState(
        if (enabled && pressed) st.pressFill else Color.Transparent,
        tween(if (pressed) DS.Motion.fadeInMs else DS.Motion.fadeOutMs),
        label = "press",
    )
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = st.height)
            .background(fill, RoundedCornerShape(st.pressRadius))
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = clicked)
            .alpha(if (enabled) 1f else DS.State.disabled),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arranged.inline,
    ) {
        Column(Modifier.weight(1f).wrapContentHeight(), verticalArrangement = Arranged.lines) {
            Label(title)
            Label(note, role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
        Icon(glyph, Modifier.size(st.glyph), DS.Ink.tertiary)
    }
}
