package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/** A rule across the panel, between two blocks. */
@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(DS.Stroke.line).background(DS.Colour.separator))
}

/**
 * `block_frame`: a rule above the block, its engraved title, then its controls a step apart; 16 all round. A title of
 * another `role` is set plain in the secondary ink, `end` beside it on its line.
 */
@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    separated: Boolean = true,
    role: TextRole = TextRole.SECTION,
    end: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (separated) Divider()
        Column(
            Modifier.padding(
                start = DS.SectionStyle.inset,
                end = DS.SectionStyle.inset,
                top = DS.SectionStyle.before,
                bottom = DS.SectionStyle.after,
            ),
            verticalArrangement = Arrangement.spacedBy(DS.SectionStyle.gap),
        ) {
            val head: @Composable (Modifier) -> Unit = { m ->
                if (role == TextRole.SECTION) Engraved(title, m) else Label(title, m, role = role, tone = Tone.SECONDARY)
            }
            if (end != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                head(Modifier)
                end()
            } else if (title.isNotEmpty()) head(Modifier)
            content()
        }
    }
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
