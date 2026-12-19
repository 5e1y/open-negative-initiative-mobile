package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PopoverBand
import fr.courtillon.onimobile.ds.PopoverCaption
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.ds.PopoverRule
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.blockOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The bar's ⋯ (owner, r33): a menu grown from its key, the photo's group then the roll's, each row its words with its
 * glyph at the end, a row out of use saying why. Copier leaves it open, its pastes coming in; any other row, a tap away
 * or Back puts it away.
 */
@Composable
internal fun ColumnScope.EditorMenu(m: RollModel, closed: () -> Unit) {
    val haptics = LocalHaptics.current
    val turning = LocalTurning.current
    val redraw = { edit: () -> Job? -> turning?.redraw(edit) ?: edit() }
    val scope = rememberCoroutineScope()
    val live = m.unmeasured == null && m.live
    val p = m.photo
    PopoverCaption(stringResource(R.string.menu_scope_photo))
    val held = m.copied != null
    PopoverRow(stringResource(R.string.copy_look), Icons.copy, trailing = stringResource(R.string.copy_held).takeIf { held }, enabled = live && p != null) { m.copyLook() }
    // The paste only once a look is held, unfolding under Copy as it comes: nothing to lay before.
    Fold(held) {
        Column {
            PopoverRule()
            PopoverRow(stringResource(R.string.paste_here), Icons.paste, enabled = live && p != null && !m.busy) {
                closed()
                redraw { m.pasteHere() }
            }
        }
    }
    // The open effect's category put back on its prepared settings, the photo's other categories kept.
    val block = m.blocks.firstOrNull { it.name == m.dialBlock } ?: blockOf(m.blocks, m.dial)
    if (block != null) {
        val moved = block.controls.count { !it.atRest() }
        PopoverRule()
        PopoverRow(
            stringResource(R.string.block_reset), Icons.restore, trailing = block.name, enabled = live && moved > 0,
            why = stringResource(R.string.block_at_rest).takeIf { moved == 0 },
        ) {
            closed()
            redraw { m.restBlock(block) }
        }
    }
    PopoverRule()
    PopoverRow(stringResource(R.string.reset_photo), Icons.reset, enabled = live && !m.rested, why = stringResource(R.string.reset_photo_none).takeIf { m.rested }) {
        closed()
        scope.launch {
            redraw { m.reset() }?.join()
            haptics.rest()
        }
    }
    PopoverBand()
    PopoverCaption(stringResource(R.string.menu_scope_roll))
    PopoverRow(stringResource(R.string.orient_roll), Icons.rotate, enabled = live && m.readOnly == null) {
        m.orientRoll()
        closed()
    }
    Fold(held) {
        Column {
            PopoverRule()
            PopoverRow(stringResource(R.string.paste_roll), Icons.roll, enabled = live && m.readOnly == null && !m.busy) {
                closed()
                redraw { m.pasteRoll() }
            }
        }
    }
    PopoverRule()
    PopoverRow(stringResource(R.string.prepare_again), Icons.scan, trailing = stringResource(R.string.prepare_again_note), enabled = !m.busy && !m.exporting) {
        closed()
        m.startPrepare()
    }
}
