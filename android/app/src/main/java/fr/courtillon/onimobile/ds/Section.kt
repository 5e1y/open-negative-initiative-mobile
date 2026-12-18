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
 * `section_head` in the panel: the block's title in the body's ink from the gutter, at most two lines, then its fold's
 * chevron at the end, pointing down while open and turning a quarter to fold; the whole row pressed to fold. Folded,
 * `teaser` says what the block holds in a line before the chevron (`faint` when nothing is moved), and `said` is read.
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
    val turn by animatePop(if (open) 90f else 0f)
    val state = stringResource(if (open) R.string.block_open else R.string.block_folded)
    // The teaser leaves faster than it comes, as every ink does.
    val tease by fade(!open)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.PanelStyle.head)
            .semantics {
                stateDescription = state
                if (!open && said != null) contentDescription = said
            }
            .clickable(role = Role.Button) {
                haptics.tick()
                folded()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arranged.inline,
    ) {
        // The title is laid whole first; the teaser takes what the row has left and cuts short before the title does.
        BasicText(title, Modifier.weight(1f, fill = teaser == null), textStyle(TextRole.BODY, emphasis = true), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (teaser != null) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Label(teaser, Modifier.graphicsLayer { alpha = tease }, role = TextRole.CAPTION, tone = if (faint) Tone.TERTIARY else Tone.SECONDARY)
        }
        Icon(Icons.chevronRight, Modifier.size(DS.PanelStyle.chevron).rotate(turn), DS.Ink.tertiary)
    }
}
