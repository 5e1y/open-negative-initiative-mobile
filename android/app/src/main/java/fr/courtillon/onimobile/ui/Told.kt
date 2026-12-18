package fr.courtillon.onimobile.ui

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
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
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.NoticeAction
import fr.courtillon.onimobile.roll.NoticeKind
import kotlinx.coroutines.flow.first

/** What `told` says to the person, in the words of the screen that tells it. */
@Composable
fun toldWords(told: Ended, prepared: Boolean = false): String = when (told) {
    is Ended.Memory -> stringResource(if (told.kept) R.string.told_memory else R.string.told_memory_recent)
    Ended.Crash -> stringResource(R.string.told_crash)
    is Ended.Prepare -> stringResource(if (prepared) R.string.told_prepare_kept else R.string.told_prepare)
}

/**
 * The last run's end told on the editor or a Prepare step as a notice, once it is on screen and no question is up: its
 * key the log's `details` for a crash, Prepare again on a roll prepared before.
 */
@Composable
fun ToldNotices(m: RollModel, details: () -> Unit) {
    val step = m.step
    // The editor tells once its first frame landed; a Prepare step once its roll is laid.
    val ready = when (step) {
        Step.EDITOR -> m.photo != null && m.waiting == null
        Step.FILM, Step.WINDOW -> m.roll != null
        else -> false
    }
    LaunchedEffect(ready, step) {
        if (!ready) return@LaunchedEffect
        // A card up goes first: the notice waits for it.
        snapshotFlow { m.trouble }.first { it == null }
        val t = m.claim { it !is Ended.Prepare || step != Step.EDITOR || m.roll?.prepared?.any { p -> p } == true } ?: return@LaunchedEffect
        m.tell(t, step, details)
    }
}

/** `t` said as a notice on `step`, in that screen's words: Prepare again offered in the editor, the log on a crash. */
fun RollModel.tell(t: Ended, step: Step, details: () -> Unit) {
    val res = getApplication<Application>().resources
    val prepared = step == Step.EDITOR
    when (t) {
        is Ended.Memory -> notify(NoticeKind.CLOSED_MEMORY, on = step, words = res.getString(if (t.kept) R.string.told_memory else R.string.told_memory_recent))
        Ended.Crash -> notify(NoticeKind.CLOSED_CRASH, NoticeAction.Act(R.string.told_details, details), step, res.getString(R.string.told_crash))
        is Ended.Prepare -> notify(
            NoticeKind.CLOSED_PREPARE,
            if (prepared) NoticeAction.Act(R.string.told_resume) { startPrepare() } else null,
            step,
            res.getString(if (prepared) R.string.told_prepare_kept else R.string.told_prepare),
        )
    }
}

/**
 * Home's line on how the last run ended, under the mark while Home is the first screen: led by the info glyph, its
 * link to Prepare again (the screen's one blue) or the log's details for a crash.
 */
@Composable
fun ToldLine(told: Ended, again: () -> Unit, details: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = DS.HomeStyle.toldMax).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arranged.lines) {
        Row(horizontalArrangement = Arranged.inline) {
            Icon(Icons.info, Modifier.padding(top = DS.HomeStyle.toldGlyphTop).size(DS.HomeStyle.toldGlyph), DS.Ink.secondary)
            Label(toldWords(told), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
        val link = when (told) {
            is Ended.Prepare -> (if (told.window) R.string.told_resume_window else R.string.prepare_again) to Tone.ACCENT
            Ended.Crash -> R.string.told_details to Tone.TERTIARY
            is Ended.Memory -> null
        }
        if (link != null) Label(
            stringResource(link.first),
            Modifier.padding(start = DS.HomeStyle.toldLinkInset)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { if (told is Ended.Prepare) again() else details() }
                .padding(vertical = DS.HomeStyle.toldLinkReach),
            role = TextRole.CAPTION,
            tone = link.second,
            emphasis = true,
        )
    }
}
