package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * One raised shape, its corners `radius` (half its height when null): `fill`, lit at its top alone by `light`, never a
 * line round it. A band and a chip are drawn so.
 */
fun Modifier.raisedFace(fill: Color, radius: Dp? = null, light: Color = DS.BandStyle.light): Modifier = drawWithCache {
    val r = radius?.toPx() ?: (size.height / 2)
    val top = TopLight(rounded(size, r), this, light)
    onDrawBehind {
        drawRoundRect(fill, cornerRadius = CornerRadius(r))
        top.draw(this)
    }
}

/**
 * A slip told where it happened (`BandStyle`): a warning dot on its first line, `text` in up to three lines, a quieter
 * `detail` under it, then `action`, its one text key in the accent. A tap elsewhere on it, `onBody`, puts it away.
 */
@Composable
fun Band(text: String, action: String, onAction: () -> Unit, onBody: () -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    val style = textStyle(TextRole.BODY, Tone.SECONDARY)
    // The dot centred on the first line, whatever the reader's text size.
    val line = with(LocalDensity.current) { style.lineHeight.toDp() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.BandStyle.minHeight)
            .raisedFace(DS.BandStyle.fill, DS.BandStyle.radius)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onBody)
            .padding(horizontal = DS.BandStyle.padX, vertical = DS.BandStyle.padY),
        horizontalArrangement = Arrangement.spacedBy(DS.BandStyle.gap),
    ) {
        Box(
            Modifier
                .padding(top = ((line - DS.BandStyle.dot) / 2).coerceAtLeast(0.dp))
                .size(DS.BandStyle.dot)
                .background(DS.Signal.warning, CircleShape),
        )
        Column(verticalArrangement = Arrangement.spacedBy(DS.BandStyle.actionGap)) {
            BasicText(text, style = style, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (detail != null) BasicText(detail, style = textStyle(TextRole.CAPTION, Tone.TERTIARY), maxLines = 3, overflow = TextOverflow.Ellipsis)
            TextKey(action, onAction)
        }
    }
}

/**
 * A key that is its words alone, in the accent: laid at its words' height, so a band stays compact, while its touch
 * reaches past them each way to a finger's whole target.
 */
@Composable
private fun TextKey(text: String, clicked: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .layout { measurable, constraints ->
                val reach = DS.BandStyle.reach.roundToPx()
                // Measured whole whatever room is left, so its reach never leaves it a negative height.
                val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                layout(p.width, (p.height - 2 * reach).coerceAtLeast(0)) { p.place(0, -reach) }
            }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = clicked)
            .padding(vertical = DS.BandStyle.reach),
    ) {
        Label(text, role = TextRole.KEY, tone = Tone.ACCENT)
    }
}
