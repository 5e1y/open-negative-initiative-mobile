package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.BasicText
import fr.courtillon.onimobile.R

/**
 * A titled part of a page, laid into the `Stack` round it a group's air apart: its engraved `title` (if any), then what
 * it holds. Rows, two or more, lie in a `Group` a step above the page's ground; a single control lies bare under it.
 */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, rows: Boolean = false, content: @Composable () -> Unit) {
    if (title.isNotEmpty()) Engraved(title, Modifier.part(Part.SECTION))
    if (rows) Group(modifier = modifier.part(Part.GROUP), content = content)
    else Stack(modifier.fillMaxWidth().part(Part.CONTROL), content)
}

/**
 * `ds::disclosure_row` (direction §4.6): the value row's anatomy, 56 tall, the whole row the target; `title` Body Medium
 * `ink`, a caption in `ink2` counting the values off rest before the chevron (none at 0), the chevron turning 180° on CHROME. Open
 * or pressed, the row fill. `said` is what TalkBack reads folded. With `reset`, a small key after the count puts the
 * values back on rest; `role` sets the title's weight (a panel's block heads lead in Title).
 */
@Composable
fun BlockHead(
    title: String,
    open: Boolean,
    modifier: Modifier = Modifier,
    moved: Int = 0,
    said: String? = null,
    fill: Color = DS.PanelStyle.pressFill,
    joined: Boolean = false,
    role: TextRole = TextRole.LABEL,
    reset: (() -> Unit)? = null,
    folded: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val st = DS.PanelStyle
    val turn = animateChrome(if (open) 180f else 0f)
    val state = stringResource(if (open) R.string.block_open else R.string.block_folded)
    val interaction = remember { MutableInteractionSource() }
    val lit by fade(open || interaction.collectIsPressedAsState().value)
    val count = if (moved > 0) pluralStringResource(R.plurals.block_moved, moved, moved) else null
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = st.head)
            .then(
                // Open and `joined`, its fill is the top of one card with its rows under it.
                if (joined && open) Modifier.cardFill({ lit }, fill, top = true, bottom = false)
                else Modifier.rowFill({ lit }, fill, st.pressRadius + DS.Rhythm.rowInset),
            )
            .semantics {
                stateDescription = listOfNotNull(state, count).joinToString(", ")
                if (!open && said != null) contentDescription = said
            }
            .clickable(interaction, null, role = Role.Button) {
                haptics.tick()
                folded()
            }
            .padding(horizontal = DS.ValueRowStyle.inset + DS.ValueRowStyle.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.ValueRowStyle.gap),
    ) {
        BasicText(title, Modifier.weight(1f), style = textStyle(role), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (moved > 0) BasicText(
            pluralStringResource(R.plurals.block_changed, moved, moved),
            Modifier.clearAndSetSemantics {},
            style = textStyle(TextRole.CAPTION, Tone.INK2),
            maxLines = 1,
        )
        if (moved > 0 && reset != null) GlyphKey(Icons.restore, stringResource(R.string.block_reset)) {
            haptics.tick()
            reset()
        }
        Icon(Icons.chevronRight, Modifier.size(st.chevron).graphicsLayer { rotationZ = 90f + turn.value }, DS.Colour.ink2)
    }
}

/** A share of one card laid across list rows, inset as the row fill: its `top` and `bottom` corners rounded. */
internal fun Modifier.cardFill(lit: () -> Float, fill: Color, top: Boolean, bottom: Boolean): Modifier = drawBehind {
    val shown = lit()
    if (shown <= 0f) return@drawBehind
    val inset = DS.Rhythm.rowInset.toPx()
    val r = CornerRadius(DS.PanelStyle.pressRadius.toPx())
    val box = Rect(inset, 0f, size.width - inset, size.height)
    val shape = RoundRect(
        box,
        topLeft = if (top) r else CornerRadius.Zero,
        topRight = if (top) r else CornerRadius.Zero,
        bottomRight = if (bottom) r else CornerRadius.Zero,
        bottomLeft = if (bottom) r else CornerRadius.Zero,
    )
    drawPath(Path().apply { addRoundRect(shape) }, fill, alpha = shown)
}
