package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * A roll still to prepare, opened cold: the bare ground, then, once the wait outlasts its grace, the roll's name a
 * little above the middle with a sweep under it, until Prepare's first step comes in.
 */
@Composable
internal fun OpeningScreen(m: RollModel, said: Boolean = false) {
    var late by remember { mutableStateOf(said) }
    LaunchedEffect(Unit) {
        delay(DS.Motion.graceMs)
        late = true
    }
    val shown by animateFloatAsState(if (late) 1f else 0f, tween(DS.Motion.slideMs.toInt()), label = "opening")
    val name = m.roll?.name.orEmpty()
    Layout(
        content = {
            Label(name, role = TextRole.CAPTION, tone = Tone.TERTIARY)
            Progress(null, Modifier.width(DS.OpeningStyle.sweep), ink = DS.ProgressStyle.waiting)
        },
        modifier = Modifier.fillMaxSize().alpha(shown),
    ) { parts, room ->
        val loose = room.copy(minWidth = 0, minHeight = 0)
        val (words, sweep) = parts.map { it.measure(loose) }
        val gap = DS.OpeningStyle.gap.roundToPx()
        layout(room.maxWidth, room.maxHeight) {
            // The name's middle on its line, the sweep its gap under it, both centred across.
            val top = (room.maxHeight * DS.OpeningStyle.at).roundToInt() - words.height / 2
            words.place((room.maxWidth - words.width) / 2, top)
            sweep.place((room.maxWidth - sweep.width) / 2, top + words.height + gap)
        }
    }
}
