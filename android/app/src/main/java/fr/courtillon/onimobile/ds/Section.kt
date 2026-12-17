package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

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
 * `section_head`: the fold's chevron first, turning a quarter down as the block opens, then the engraved title, then
 * what `end` holds at the right (a Reset key); the whole row a finger's height and pressed to fold.
 */
@Composable
fun BlockHead(
    title: String,
    open: Boolean,
    modifier: Modifier = Modifier,
    end: @Composable RowScope.() -> Unit = {},
    folded: () -> Unit,
) {
    val turn by animateFloatAsState(if (open) 90f else 0f, tween(DS.Motion.quickMs.toInt()), label = "fold")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DS.Touch.target)
            .semantics { stateDescription = if (open) "open" else "folded" }
            .clickable(role = Role.Button, onClick = folded),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.s),
    ) {
        Icon(Icons.chevronRight, Modifier.size(DS.SectionStyle.chevron).rotate(turn), DS.Ink.primary)
        Engraved(title, Modifier.weight(1f))
        end()
    }
}
