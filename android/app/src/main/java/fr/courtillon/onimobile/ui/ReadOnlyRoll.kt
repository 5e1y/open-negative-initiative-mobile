package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.times
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.timed
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Chip
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.roll.Trouble
import fr.courtillon.onimobile.roll.RollModel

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

/** The read-only chip's entry, its mark and its leave. */
private object ReadOnlyStyle {
    /** How far above its place it comes from, and how long it takes to fade once its state is gone. */
    val enterFrom = DS.Space.s
    const val leaveMs = 240
    /** Marked once: grown this far on PRESS, back on POP. */
    const val pulse = 1.06f
}
