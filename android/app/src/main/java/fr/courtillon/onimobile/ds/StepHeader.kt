package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R

/**
 * A full-screen step's head (direction §3.4): a 56 bar with Back's glyph on the gutter and `end` at the bar's end, then
 * the title as a Headline and its one grey line 4 under it, both wrapping. `wide` (a phone on its side) keeps the height:
 * the title and its line beside Back, a little under the screen's top. Without `back`, no bar: the title alone, 24 under the top.
 * The head clears a cutout on its own.
 */
@Composable
fun StepHead(title: String, line: String, back: (() -> Unit)?, modifier: Modifier = Modifier, wide: Boolean = false, end: @Composable () -> Unit = {}) {
    val s = DS.StepHeadStyle
    val words = @Composable { m: Modifier ->
        Column(m) {
            Label(title, role = TextRole.HEADLINE, wrap = true)
            Label(line, Modifier.padding(top = DS.Rhythm.under), tone = Tone.INK2, wrap = true)
        }
    }
    if (wide || back == null) {
        Row(modifier.fillMaxWidth().clearsCutout().padding(top = if (wide) DS.PaneStyle.headTop else DS.Rhythm.content).padding(start = if (back == null) DS.Rhythm.gutter else s.keyEdge, end = s.keyEdge)) {
            if (back != null) IconButton(Icons.chevronLeft, stringResource(R.string.back), clicked = back)
            words(Modifier.weight(1f).padding(top = if (back == null) DS.Space.none else s.titleBeside))
            end()
        }
        return
    }
    Column(modifier.fillMaxWidth().clearsCutout()) {
        Row(Modifier.fillMaxWidth().heightIn(min = s.bar).padding(horizontal = s.keyEdge), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.chevronLeft, stringResource(R.string.back), clicked = back)
            Box(Modifier.weight(1f))
            end()
        }
        words(Modifier.padding(horizontal = DS.Rhythm.gutter))
    }
}
