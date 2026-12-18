package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R

/**
 * A step's head: Back as a bare chevron at the start, its glyph on the gutter rather than its touch target, and where
 * the step stands among `of` said quietly on the chevron's line. Given a `title`, the head is a bar: the title beside
 * the chevron, the step at its end, as a phone on its side keeps its height for the step's controls.
 */
@Composable
fun StepHeader(step: Int, of: Int, back: () -> Unit, modifier: Modifier = Modifier, title: String? = null, end: @Composable () -> Unit = {}) {
    val chevron = Modifier.offset(x = -(DS.Touch.target - DS.ButtonStyle.icon) / 2)
    if (title != null) {
        Row(modifier.fillMaxWidth().height(DS.Touch.target), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.chevronLeft, stringResource(R.string.back), chevron, clicked = back)
            Label(title, Modifier.weight(1f).offset(x = -(DS.Touch.target - DS.ButtonStyle.icon) / 2).semantics { heading() }, role = TextRole.HEADING)
            end()
            // Short, so the title keeps its words; said whole to a screen reader.
            val whole = stringResource(R.string.step_of, step, of)
            Label(stringResource(R.string.step_short, step, of), Modifier.padding(start = DS.Rhythm.inline).semantics { contentDescription = whole }, role = TextRole.CAPTION, tone = Tone.TERTIARY)
        }
        return
    }
    Box(modifier.fillMaxWidth().height(DS.Touch.target)) {
        IconButton(Icons.chevronLeft, stringResource(R.string.back), Modifier.align(Alignment.CenterStart).then(chevron), clicked = back)
        Label(stringResource(R.string.step_of, step, of), Modifier.align(Alignment.Center), role = TextRole.CAPTION, tone = Tone.TERTIARY)
        Box(Modifier.align(Alignment.CenterEnd)) { end() }
    }
}
