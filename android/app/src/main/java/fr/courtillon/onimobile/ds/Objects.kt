package fr.courtillon.onimobile.ds

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R

/** The line of a wait that lasts, by whatever shows the work: `words` at the left, `time` at the right, or under them where both do not fit. */
@Composable
fun ProgressWords(words: String, time: String? = null, modifier: Modifier = Modifier) {
    Layout({
        Label(words, emphasis = true, wrap = true, figures = true)
        if (time != null) Label(time, tone = Tone.INK2, wrap = true, figures = true)
        // The words told politely as they change.
    }, modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { parts, c ->
        val gap = DS.Space.s.roundToPx()
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val said = parts.getOrNull(1)
        val beside = said != null && parts[0].maxIntrinsicWidth(c.maxHeight) + gap + said.maxIntrinsicWidth(c.maxHeight) <= c.maxWidth
        val first = parts[0].measure(loose)
        val second = said?.measure(loose)
        val tall = if (second == null) first.height else if (beside) maxOf(first.height, second.height) else first.height + second.height
        layout(c.maxWidth, tall) {
            first.placeRelative(0, 0)
            if (second != null) {
                if (beside) second.placeRelative(c.maxWidth - second.width, 0) else second.placeRelative(0, first.height)
            }
        }
    }
}
