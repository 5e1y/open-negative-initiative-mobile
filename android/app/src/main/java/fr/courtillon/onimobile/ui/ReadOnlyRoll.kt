package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LockPill
import fr.courtillon.onimobile.ds.LockPillStyle
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay

/** How long a passing fact stays under the bar before it goes by itself. */
private const val NOTICE_MS = 2400L

/** Whether a bar `inner` wide holds the pill's round beside its seven keys; else the stage's head takes it. */
internal fun barHoldsPill(inner: Dp): Boolean = 8 * DS.Touch.target <= inner

/**
 * A read-only roll's pill beside Back: it comes once the roll's first photo has landed, grows a breath the first time
 * the roll is changed, opens the card that explains it, and fades once the folder takes a write again. `bare`, its
 * glyph alone.
 */
// stand-in for w1-28: its ReadOnlyChip takes this place, keeping the entry, the pulse, the fade and the card's tap.
@Composable
internal fun ReadOnlyPill(m: RollModel, modifier: Modifier = Modifier, bare: Boolean = false) {
    val s = LockPillStyle
    // A pill laid after its photo landed, on a turn of the phone, is there at once.
    val landed = m.photo != null && m.waiting == null
    var entered by remember { mutableStateOf(landed) }
    LaunchedEffect(landed) { if (landed) entered = true }
    // The first change alone marks it: one seen before this pill was laid is not marked again.
    val scale = remember { Animatable(1f) }
    var marked by remember { mutableStateOf(m.changedReadOnly) }
    LaunchedEffect(m.changedReadOnly) {
        val changed = m.changedReadOnly
        if (!changed || marked) {
            marked = changed
            return@LaunchedEffect
        }
        marked = true
        scale.animateTo(s.pulse, spring(s.pressDamping, s.pressStiffness))
        scale.animateTo(1f, spring(s.popDamping, s.popStiffness))
    }
    val from = with(LocalDensity.current) { -s.enterFrom.roundToPx() }
    val words = stringResource(R.string.readonly)
    AnimatedVisibility(
        entered && m.readOnly != null,
        modifier,
        enter = slideInVertically(spring(s.settleDamping, s.settleStiffness, IntOffset.VisibilityThreshold)) { from } +
            fadeIn(spring(s.settleDamping, s.settleStiffness)),
        exit = fadeOut(tween(s.leaveMs)),
    ) {
        LockPill(
            Icons.lock,
            if (bare) "" else words,
            Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
            help = words,
        ) { m.readOnlyCard = true }
    }
}

/**
 * What a read-only roll means, said once as it first opens and again from its pill: what is not kept, where exports
 * go, the system's own refusal on its line. Its key is neutral: nothing here is a fault to mend.
 */
// stand-in for w1-09: its trouble card (fault = false, no log key) takes this dialog's place.
@Composable
internal fun ReadOnlyCard(m: RollModel) {
    val refusal = m.readOnly ?: return
    val told = { m.readOnlyTold() }
    Dialog(
        stringResource(R.string.readonly_title),
        stringResource(R.string.readonly_kept) + "\n\n" + stringResource(R.string.readonly_details, refusal),
        told,
    ) {
        Button(stringResource(R.string.got_it), kind = ButtonKind.KEYCAP) { told() }
    }
}

/** A passing fact said awhile on a veil at the stage's head, then gone by itself. */
// stand-in for w1-09: its NoticeCapsule takes this place, fed by `RollModel.notice`.
@Composable
internal fun Notice(m: RollModel, modifier: Modifier = Modifier) {
    val fact = m.notice
    LaunchedEffect(fact) {
        if (fact == null) return@LaunchedEffect
        delay(NOTICE_MS)
        m.notice = null
    }
    // Its words stay while it fades, the fact itself already gone.
    val last = remember { mutableStateOf(fact) }
    SideEffect { if (fact != null) last.value = fact }
    val words = fact ?: last.value ?: return
    AnimatedVisibility(fact != null, modifier, enter = fadeIn(tween(DS.Motion.fadeInMs)), exit = fadeOut(tween(DS.Motion.fadeOutMs))) {
        Label(
            stringResource(words),
            Modifier.padding(DS.Space.s).veil(DS.Radius.group, over = true, float = true).padding(horizontal = DS.Space.m, vertical = DS.Space.s),
            role = TextRole.CAPTION,
        )
    }
}

/** What a roll holds, on its cover: `said`, and that it is read-only behind its lock when it was `locked` as it was left. */
@Composable
internal fun RollMeta(said: String, locked: Boolean, role: TextRole, tone: Tone) {
    if (!locked) return Label(said, role = role, tone = tone)
    val words = if (said.isEmpty()) stringResource(R.string.readonly) else stringResource(R.string.roll_meta_readonly, said)
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.lock, Modifier.size(LockPillStyle.glyph), ink(Tone.SECONDARY))
        Label(words, role = role, tone = Tone.SECONDARY)
    }
}

/** Where a read-only roll's exports are written, under the export sheet's choices. */
@Composable
internal fun ExportsNote(m: RollModel) {
    val name = m.roll?.name ?: return
    if (m.readOnly == null) return
    Note(stringResource(R.string.export_readonly, name), Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.SectionStyle.after))
}
