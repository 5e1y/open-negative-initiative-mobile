package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Told
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** What `told` says to the person, in the words of the screen that tells it. */
@Composable
fun toldWords(told: Told, prepared: Boolean = false): String = when (told) {
    is Told.Memory -> stringResource(if (told.kept) R.string.told_memory else R.string.told_memory_recent)
    Told.Crash -> stringResource(R.string.told_crash)
    is Told.Prepare -> stringResource(if (prepared) R.string.told_prepare_kept else R.string.told_prepare)
}

/**
 * The last run's end told on the editor or a Prepare step, once it is on screen and no question is up: a passing
 * notice at the top, its key the log's `details` for a crash, Prepare again on a roll prepared before. `shown` lays one.
 */
@Composable
fun ToldSlot(m: RollModel, step: Step, details: () -> Unit, modifier: Modifier = Modifier, shown: Told? = null) {
    var told by remember { mutableStateOf(shown) }
    // The editor tells once its first frame landed; a Prepare step once its roll is laid.
    val ready = when (step) {
        Step.EDITOR -> m.photo != null && m.waiting == null
        Step.FILM, Step.WINDOW -> m.roll != null
        else -> false
    }
    LaunchedEffect(ready, step) {
        if (!ready || told != null) return@LaunchedEffect
        // A question up goes first: the notice waits for it.
        snapshotFlow { m.said }.first { it == null }
        told = m.claim { it !is Told.Prepare || step != Step.EDITOR || m.roll?.prepared?.any { p -> p } == true } ?: return@LaunchedEffect
    }
    LaunchedEffect(told) {
        val t = told ?: return@LaunchedEffect
        delay(if (action(t, step) != null) DS.NoticeStyle.actionLifeMs else DS.NoticeStyle.lifeMs)
        told = null
    }
    val seen = remember { MutableTransitionState(shown != null) }.apply { targetState = told != null }
    val last = remember { arrayOfNulls<Told>(1) }
    if (told != null) last[0] = told
    AnimatedVisibility(seen, modifier, enter = fadeIn(tween(DS.Motion.fadeInMs)), exit = fadeOut(tween(DS.Motion.fadeOutMs))) {
        val t = last[0] ?: return@AnimatedVisibility
        val key = action(t, step)
        Notice(toldWords(t, prepared = step == Step.EDITOR), key?.let { stringResource(it) }) {
            told = null
            if (t is Told.Prepare) m.startPrepare() else details()
        }
    }
}

/** The key a notice of `told` offers on `step`: the log for a crash, Prepare again in the editor; none otherwise. */
private fun action(told: Told, step: Step): Int? = when {
    told == Told.Crash -> R.string.told_details
    told is Told.Prepare && step == Step.EDITOR -> R.string.told_resume
    else -> null
}

/** A passing notice (standing in for the notice capsule): `text` in a raised capsule, its `action` a neutral text key. */
@Composable
private fun Notice(text: String, action: String?, acted: () -> Unit) {
    Row(
        Modifier.widthIn(max = DS.HomeStyle.toldMax).heightIn(min = DS.NoticeStyle.minHeight)
            .veil(DS.NoticeStyle.radius)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = DS.NoticeStyle.padX, vertical = DS.NoticeStyle.padY),
        horizontalArrangement = Arranged.inline,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(text, Modifier.weight(1f, fill = false), role = TextRole.CAPTION, tone = Tone.PRIMARY, wrap = true)
        if (action != null) Label(
            action,
            Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = acted).padding(vertical = DS.NoticeStyle.actionReach),
            role = TextRole.BUTTON,
            weight = DS.Type.strong,
        )
    }
}

/**
 * Home's line on how the last run ended, under the mark while Home is the first screen: led by the info glyph, its
 * link to Prepare again (the screen's one blue) or the log's details for a crash.
 */
@Composable
fun ToldLine(told: Told, again: () -> Unit, details: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = DS.HomeStyle.toldMax).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arranged.lines) {
        Row(horizontalArrangement = Arranged.inline) {
            Icon(Icons.info, Modifier.padding(top = DS.HomeStyle.toldGlyphTop).size(DS.HomeStyle.toldGlyph), DS.Ink.secondary)
            Label(toldWords(told), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
        val link = when (told) {
            is Told.Prepare -> (if (told.window) R.string.told_resume_window else R.string.prepare_again) to Tone.ACCENT
            Told.Crash -> R.string.told_details to Tone.TERTIARY
            is Told.Memory -> null
        }
        if (link != null) Label(
            stringResource(link.first),
            Modifier.padding(start = DS.HomeStyle.toldLinkInset)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { if (told is Told.Prepare) again() else details() }
                .padding(vertical = DS.HomeStyle.toldLinkReach),
            role = TextRole.CAPTION,
            tone = link.second,
            weight = DS.Type.strong,
        )
    }
}
