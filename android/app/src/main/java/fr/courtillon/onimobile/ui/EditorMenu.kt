package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PopoverCaption
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.blockOf
import fr.courtillon.onimobile.roll.isCut
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The bar's ⋯ (owner, r34): a menu grown from its key, the photo's group then the roll's, each row its glyph then its
 * words, no description under them (owner, r34). Any row, a tap away or Back puts it away; a look copied goes into its key over the tools (`LookKey`).
 */
@Composable
internal fun ColumnScope.EditorMenu(m: RollModel, closed: () -> Unit) {
    val haptics = LocalHaptics.current
    val turning = LocalTurning.current
    val redraw = { edit: () -> Job? -> turning?.redraw(edit) ?: edit() }
    val scope = rememberCoroutineScope()
    val live = m.unmeasured == null && m.live
    val p = m.photo
    PopoverCaption(stringResource(R.string.menu_scope_photo), first = true)
    val held = m.copied != null
    PopoverRow(stringResource(R.string.copy_look), Icons.copy, enabled = live && p != null) {
        closed()
        m.copyLook()
    }
    // The paste only once a look is held: nothing to lay before.
    Fold(held) {
        PopoverRow(stringResource(R.string.paste_here), Icons.paste, enabled = live && p != null) {
            closed()
            redraw { m.pasteHere() }
        }
    }
    // The open effect's category put back on its prepared settings, the photo's other categories kept.
    val block = m.blocks.firstOrNull { it.name == m.dialBlock } ?: blockOf(m.blocks, m.dial)
    if (block != null) BlockReset(m, block, closed)
    PopoverRow(stringResource(R.string.reset_photo), Icons.reset, enabled = live && !m.rested, why = stringResource(R.string.reset_photo_none).takeIf { m.rested }) {
        closed()
        scope.launch {
            redraw { m.reset() }?.join()
            haptics.rest()
        }
    }
    val cut = m.onStage()?.let { m.roll?.photos?.getOrNull(it) }?.let(::isCut) == true
    PopoverRow(stringResource(if (cut) R.string.split_again else R.string.split_photo), Icons.split, enabled = live && p != null && m.readOnly == null && !m.exporting) {
        closed()
        m.partPhoto()
    }
    PopoverCaption(stringResource(R.string.menu_scope_roll))
    PopoverRow(stringResource(R.string.orient_roll), Icons.rotate, enabled = live && m.readOnly == null) {
        m.orientRoll()
        closed()
    }
    Fold(held) {
        PopoverRow(stringResource(R.string.paste_roll), Icons.roll, enabled = live && m.readOnly == null) {
            closed()
            redraw { m.pasteRoll() }
        }
    }
    // Single photos stand on no roll's Prepare: each reads its own film.
    if (!m.loose) PopoverRow(stringResource(R.string.prepare_again), Icons.scan, enabled = !m.busy && !m.exporting) {
        closed()
        m.startPrepare()
    }
}
