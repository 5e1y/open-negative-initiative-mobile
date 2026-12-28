package fr.courtillon.onimobile.ui

import android.app.Application
import android.content.res.Resources
import android.os.Build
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
 * key the log's `details` for a crash or memory taken back, Prepare again on a roll prepared before.
 */
@Composable
fun ToldNotices(m: RollModel, details: (Ended) -> Unit) {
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

/** What the log shared after `told` says in its body: how the run ended, the app's `version` and the phone. */
fun endText(res: Resources, told: Ended, version: String, device: String = "Android ${Build.VERSION.RELEASE} · ${Build.MODEL}"): String {
    val said = when (told) {
        is Ended.Memory -> if (told.kept) R.string.told_memory else R.string.told_memory_recent
        Ended.Crash -> R.string.told_crash
        is Ended.Prepare -> R.string.told_prepare
    }
    return listOf(res.getString(said), "ONI mobile $version", device).joinToString("\n")
}

/** `t` said as a notice on `step`, in that screen's words: Prepare again offered in the editor, the log on any other end. */
fun RollModel.tell(t: Ended, step: Step, details: (Ended) -> Unit) {
    val res = getApplication<Application>().resources
    val prepared = step == Step.EDITOR
    when (t) {
        is Ended.Memory -> notify(NoticeKind.CLOSED_MEMORY, NoticeAction.Act(R.string.told_details) { details(t) }, step, words = res.getString(if (t.kept) R.string.told_memory else R.string.told_memory_recent))
        Ended.Crash -> notify(NoticeKind.CLOSED_CRASH, NoticeAction.Act(R.string.told_details) { details(t) }, step, res.getString(R.string.told_crash))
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
 * link to Prepare again (the screen's one accent) or the log's details for any other end.
 */
@Composable
fun ToldLine(told: Ended, again: () -> Unit, details: (Ended) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = DS.HomeStyle.toldMax).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arranged.lines) {
        Row(horizontalArrangement = Arranged.inline) {
            Icon(Icons.info, Modifier.padding(top = DS.HomeStyle.toldGlyphTop).size(DS.HomeStyle.toldGlyph), DS.Colour.ink2)
            Label(toldWords(told), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        }
        val link = when (told) {
            is Ended.Prepare -> (if (told.window) R.string.told_resume_window else R.string.prepare_again) to Tone.INK
            Ended.Crash, is Ended.Memory -> R.string.told_details to Tone.INK2
        }
        Label(
            stringResource(link.first),
            Modifier.padding(start = DS.HomeStyle.toldLinkInset)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { if (told is Ended.Prepare) again() else details(told) }
                .padding(vertical = DS.HomeStyle.toldLinkReach),
            role = TextRole.CAPTION,
            tone = link.second,
            emphasis = true,
        )
    }
}
