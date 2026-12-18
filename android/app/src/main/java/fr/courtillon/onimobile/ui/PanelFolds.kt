package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.reducedMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FoldStyle
import fr.courtillon.onimobile.ds.PanelMotion
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control

/** The words a teaser borrows: a switch on and off, and a choice's name whose own values have been moved since. */
internal class TeaserWords(val on: String, val off: String, val departed: (String) -> String)

/**
 * What a block holds off its rest, in the engine's order and as each control reads: a slider's readout, a choice's
 * name (departed, with its plus), a switch's state, the key pressed. The engine alone says what is at rest.
 */
internal fun teaserParts(block: Block, words: TeaserWords): List<String> = block.controls.mapNotNull { c ->
    when (c) {
        is Control.Slider -> c.readout.text().takeUnless { c.atRest }
        is Control.Choice -> c.options.firstOrNull { it.key == c.chosen }?.takeUnless { c.atRest }?.let { if (c.retouched) words.departed(it.name) else it.name }
        is Control.Switch -> (if (c.on) words.on else words.off).takeUnless { c.atRest }
        is Control.Keys -> c.keys.firstOrNull { it.pressed }?.label?.takeUnless { c.atRest }
    }
}

/** A folded block in one line: what it holds off its rest, or `onRest` where nothing is; none for a block of nothing. */
internal fun teaser(block: Block, words: TeaserWords, onRest: String): String? =
    if (block.controls.isEmpty()) null else teaserParts(block, words).ifEmpty { listOf(onRest) }.joinToString(TEASER_BETWEEN)

/** Between two of a teaser's parts. */
internal const val TEASER_BETWEEN = " · "

/** A folded block's head: its teaser, whether that is the faint word for nothing moved, and what it says aloud. */
internal class Teased(val line: String?, val faint: Boolean, val said: String)

@Composable
internal fun teased(block: Block): Teased {
    val departed = stringResource(R.string.choice_departed)
    val words = TeaserWords(stringResource(R.string.switch_on), stringResource(R.string.switch_off)) { departed.format(it) }
    val moved = teaserParts(block, words).size
    val said = if (moved == 0) stringResource(R.string.block_folded_rest, block.name)
    else pluralStringResource(R.plurals.block_folded_changed, moved, block.name, moved)
    return Teased(teaser(block, words, stringResource(R.string.block_at_rest)), moved == 0, said)
}

/**
 * A block's controls opening under its head and folding back into it on SETTLE, the blocks below carried along; they
 * fade in a moment after the room opens and out before it closes. At once while animations are off.
 */
@Composable
internal fun ColumnScope.Fold(open: Boolean, content: @Composable () -> Unit) {
    val still = reducedMotion()
    AnimatedVisibility(
        open,
        enter = if (still) EnterTransition.None
        else expandVertically(PanelMotion.settle(), expandFrom = Alignment.Top) + fadeIn(tween(DS.Motion.fadeInMs, delayMillis = FoldStyle.fadeLagMs)),
        exit = if (still) ExitTransition.None
        else shrinkVertically(PanelMotion.settle(), shrinkTowards = Alignment.Top) + fadeOut(tween(DS.Motion.fadeOutMs)),
    ) { content() }
}

/** A row of the panel's list gliding to its place as a block comes or goes above it, and fading as it comes or goes itself. */
@Composable
internal fun LazyItemScope.gliding(): Modifier =
    if (reducedMotion()) Modifier
    else Modifier.animateItem(fadeInSpec = tween(DS.Motion.fadeInMs), placementSpec = PanelMotion.reveal(), fadeOutSpec = tween(DS.Motion.fadeOutMs))

/** The key of the list's last row, the room under its last block. */
internal const val PANEL_FOOT = "panel foot"
