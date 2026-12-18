package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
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
 * `section_head` in the panel: a row the sheet's whole width, the block's title from the gutter, at most two lines, its
 * fold's chevron on the far edge, down while folded and up while open; the whole row takes the finger and lights under
 * it. Folded, `teaser` says what the block holds before the chevron (`faint` when nothing is moved); `said` is read.
 */
@Composable
fun BlockHead(
    title: String,
    open: Boolean,
    modifier: Modifier = Modifier,
    teaser: String? = null,
    faint: Boolean = false,
    said: String? = null,
    folded: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val st = DS.PanelStyle
    val turn by animatePop(if (open) 180f else 0f)
    val state = stringResource(if (open) R.string.block_open else R.string.block_folded)
    // The teaser leaves faster than it comes, as every ink does.
    val tease by fade(!open)
    val interaction = remember { MutableInteractionSource() }
    val lit by fade(interaction.collectIsPressedAsState().value)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = st.head)
            // The press lights a pill a step past the gutters, so the row reads as one target edge to edge.
            .drawBehind {
                if (lit <= 0f) return@drawBehind
                val bleed = st.pressBleed.toPx()
                drawRoundRect(
                    st.pressFill.copy(alpha = st.pressFill.alpha * lit),
                    Offset(-bleed, 0f),
                    Size(size.width + 2 * bleed, size.height),
                    CornerRadius(st.pressRadius.toPx()),
                )
            }
            .semantics {
                stateDescription = state
                if (!open && said != null) contentDescription = said
            }
            .clickable(interaction, null, role = Role.Button) {
                haptics.tick()
                folded()
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The title is laid whole first; the teaser takes what is left and cuts short before the title does.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, style = textStyle(TextRole.KEY), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (teaser != null) Box(Modifier.weight(1f).padding(start = DS.Rhythm.inline), contentAlignment = Alignment.CenterEnd) {
                Label(teaser, Modifier.graphicsLayer { alpha = tease }, role = TextRole.CAPTION, tone = if (faint) Tone.TERTIARY else Tone.SECONDARY)
            }
        }
        Icon(Icons.chevronRight, Modifier.padding(start = DS.Rhythm.inline).size(st.chevron).rotate(90f + turn), DS.Ink.secondary)
    }
}
