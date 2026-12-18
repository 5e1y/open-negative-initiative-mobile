package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Box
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
 * the step stands among `of` said quietly on the chevron's line. The step's one commit lives at its foot.
 */
@Composable
fun StepHeader(step: Int, of: Int, back: () -> Unit, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    Box(modifier.fillMaxWidth().height(DS.Touch.target)) {
        IconButton(
            Icons.chevronLeft,
            stringResource(R.string.back),
            Modifier.align(Alignment.CenterStart).offset(x = -(DS.Touch.target - DS.ButtonStyle.icon) / 2),
            clicked = back,
        )
        Label(stringResource(R.string.step_of, step, of), Modifier.align(Alignment.Center), role = TextRole.CAPTION, tone = Tone.TERTIARY)
        Box(Modifier.align(Alignment.CenterEnd)) { end() }
    }
}
