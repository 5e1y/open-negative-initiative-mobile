package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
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
import fr.courtillon.onimobile.ds.timed
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Chip
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.roll.Trouble
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ink
import fr.courtillon.onimobile.roll.RollModel

/** Whether a bar `inner` wide holds the pill's round beside its seven keys; else the stage's head takes it. */
internal fun barHoldsPill(inner: Dp): Boolean = 8 * DS.Touch.target <= inner

/**
 * A read-only roll's chip beside Back: it comes once the roll's first photo has landed, grows a breath the first time
 * the roll is changed, raises the card that explains it, and fades once the folder takes a write again. `bare`, its
 * glyph alone.
 */
@Composable
internal fun ReadOnlyPill(m: RollModel, modifier: Modifier = Modifier, bare: Boolean = false) {
    val s = ReadOnlyStyle
    // A chip laid after its photo landed, on a turn of the phone, is there at once.
    val landed = m.photo != null && m.waiting == null
    var entered by remember { mutableStateOf(landed) }
    LaunchedEffect(landed) { if (landed) entered = true }
    // The first change alone marks it: one seen before this chip was laid is not marked again.
    val scale = remember { Animatable(1f) }
    var marked by remember { mutableStateOf(m.changedReadOnly) }
    LaunchedEffect(m.changedReadOnly) {
        val changed = m.changedReadOnly
        if (!changed || marked) {
            marked = changed
            return@LaunchedEffect
        }
        marked = true
        scale.animateTo(s.pulse, Motion.press())
        scale.animateTo(1f, Motion.pop())
    }
    val from = with(LocalDensity.current) { -s.enterFrom.roundToPx() }
    val words = stringResource(R.string.readonly)
    // Always laid, so a row that seats it (the bar) has its box before it shows.
    Box(modifier) {
        AnimatedVisibility(
            entered && m.readOnly != null,
            enter = slideInVertically(Motion.settle(IntOffset.VisibilityThreshold)) { from } + fadeIn(Motion.settle()),
            exit = fadeOut(Motion.timed(s.leaveMs, reducedMotion())),
        ) {
            Chip(
                Icons.lock,
                if (bare) "" else words,
                Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
                help = words,
            ) { m.readOnly?.let { m.raise(Trouble(Trouble.Kind.READ_ONLY, it, fault = false, recover = m.folder?.let { f -> m.chooseAgain?.let { c -> { c(f) } } })) } }
        }
    }
}

/** What a roll holds, on its cover: `said`, and that it is read-only behind its lock when it was `locked` as it was left. */
@Composable
internal fun RollMeta(said: String, locked: Boolean, role: TextRole, tone: Tone) {
    if (!locked) return Label(said, role = role, tone = tone)
    val words = if (said.isEmpty()) stringResource(R.string.readonly) else stringResource(R.string.roll_meta_readonly, said)
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.lock, Modifier.size(DS.ChipStyle.glyph), ink(Tone.INK2))
        Label(words, role = role, tone = Tone.INK2)
    }
}

/** Where a read-only roll's exports are written, under the export sheet's choices. */
@Composable
internal fun ExportsNote(m: RollModel) {
    val name = m.roll?.name ?: return
    if (m.readOnly == null) return
    Note(stringResource(R.string.export_readonly, name), Modifier.padding(start = DS.SectionStyle.inset, end = DS.SectionStyle.inset, bottom = DS.SectionStyle.after))
}

/** The read-only chip's entry, its mark and its leave. */
private object ReadOnlyStyle {
    /** How far above its place it comes from, and how long it takes to fade once its state is gone. */
    val enterFrom = DS.Space.s
    const val leaveMs = 240
    /** Marked once: grown this far on PRESS, back on POP. */
    const val pulse = 1.06f
}
