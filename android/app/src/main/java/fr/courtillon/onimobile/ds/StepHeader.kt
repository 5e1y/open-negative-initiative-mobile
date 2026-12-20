package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R

/**
 * A full-screen step's head (direction §3.4): a 56 bar with Back's disc on the gutter, the title beside it as a
 * Headline and `end` at the bar's end, then its one grey line under the title. `wide` (a phone on its side) keeps the
 * height: Back in its own gutter, the title beside it on the column's content edge (`StepHeadStyle.besideBack` in from
 * the gutter). Without `back`, no bar: the title alone, 24 under the top. A step alone has no `line`.
 */
@Composable
fun StepHead(title: String, line: String?, back: (() -> Unit)?, modifier: Modifier = Modifier, wide: Boolean = false, end: @Composable () -> Unit = {}) {
    val s = DS.StepHeadStyle
    val words = @Composable { m: Modifier ->
        Column(m) {
            Label(title, role = TextRole.HEADLINE, wrap = true)
            if (line != null) BasicText(line, Modifier.padding(top = DS.Rhythm.under), style = textStyle(TextRole.BODY, Tone.INK2))
        }
    }
    if (wide || back == null) {
        Row(modifier.fillMaxWidth().clearsCutout().padding(top = if (wide) DS.PaneStyle.headTop else DS.Rhythm.content).padding(start = if (back == null) DS.Rhythm.gutter else s.keyEdge, end = s.keyEdge)) {
            if (back != null) BackKey(back)
            words(Modifier.weight(1f).padding(start = if (back == null) DS.Space.none else s.titleGap, top = if (back == null) DS.Space.none else s.titleBeside))
            end()
        }
        return
    }
    Column(modifier.fillMaxWidth().clearsCutout()) {
        Row(Modifier.fillMaxWidth().heightIn(min = s.bar).padding(horizontal = s.keyEdge), verticalAlignment = Alignment.CenterVertically) {
            BackKey(back)
            Label(title, Modifier.weight(1f).padding(start = s.titleGap), role = TextRole.HEADLINE, wrap = true)
            end()
        }
        if (line != null) BasicText(line, Modifier.padding(start = DS.Rhythm.gutter + s.besideBack, end = DS.Rhythm.gutter), style = textStyle(TextRole.BODY, Tone.INK2))
    }
}

/**
 * A step's head as one bar: Back's disc on the gutter, the title right of it as a Headline, wrapping rather than cut.
 * Without `back` its room is kept, so the title never moves.
 */
@Composable
fun BarHead(title: String, back: (() -> Unit)?, modifier: Modifier = Modifier) {
    val s = DS.StepHeadStyle
    Row(
        modifier.fillMaxWidth().clearsCutout().heightIn(min = s.bar).padding(horizontal = s.keyEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) BackKey(back) else Box(Modifier.size(DS.Touch.target))
        Label(title, Modifier.weight(1f).padding(start = s.titleGap), role = TextRole.HEADLINE, wrap = true)
    }
}

/** Back as the editor draws it: the arrow in a `surface` disc, in a 48 target. */
@Composable
fun BackKey(back: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val said = stringResource(R.string.back)
    Box(
        modifier.size(DS.Touch.target).clickable(interaction, null, role = Role.Button, onClick = back).semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(DS.StepHeadStyle.disc).veil(DS.StepHeadStyle.disc / 2), contentAlignment = Alignment.Center) {
            Icon(Icons.arrowLeft, Modifier.size(DS.Touch.glyph), if (pressed) DS.Colour.ink else DS.Colour.ink2)
        }
    }
}
