package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MenuCaption
import fr.courtillon.onimobile.ds.MenuCard
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.MenuRule
import fr.courtillon.onimobile.ds.MenuStyle
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.blockOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The bar's ⋯ (direction §3.1): a menu card docked at the foot, laid in its `Overlay`, every action a key with its glyph
 * under its scope's caption (r29). Copier leaves it open, its pastes coming in; any other key, a tap away or Back puts it away.
 */
@Composable
internal fun EditorMenu(m: RollModel, closed: () -> Unit) {
    val haptics = LocalHaptics.current
    val turning = LocalTurning.current
    val redraw = { edit: () -> Job? -> turning?.redraw(edit) ?: edit() }
    val scope = rememberCoroutineScope()
    val live = m.unmeasured == null && m.live
    // The card sizes to its rows; when the window is short they scroll, the last one clearing the system's bar.
    MenuCard(docked = true, foot = false) {
        val p = m.photo
        val scroll = rememberScrollState()
        Column(Modifier.weight(1f, fill = false).cut(scroll).verticalScroll(scroll).safeBottom().padding(bottom = MenuStyle.foot)) {
            MenuCaption(stringResource(R.string.menu_scope_photo))
            MenuRow(stringResource(R.string.copy_look), Icons.copy, enabled = live && p != null) { m.copyLook() }
            // The paste only once a look is held: nothing to lay before.
            if (m.copied != null) {
                MenuRow(stringResource(R.string.paste_here), Icons.paste, enabled = live && p != null && !m.busy) {
                    closed()
                    redraw { m.pasteHere() }
                }
            }
            // The open effect's category put back on its prepared settings, the photo's other categories kept.
            val block = m.blocks.firstOrNull { it.name == m.dialBlock } ?: blockOf(m.blocks, m.dial)
            if (block != null) {
                val moved = block.controls.count { !it.atRest() }
                MenuRow(
                    stringResource(R.string.block_reset), Icons.restore, trailing = block.name, enabled = live && moved > 0,
                    why = stringResource(R.string.block_at_rest).takeIf { moved == 0 },
                ) {
                    closed()
                    redraw { m.restBlock(block) }
                }
            }
            MenuRow(stringResource(R.string.reset_photo), Icons.reset, enabled = live && !m.rested, why = stringResource(R.string.reset_photo_none).takeIf { m.rested }) {
                closed()
                scope.launch {
                    redraw { m.reset() }?.join()
                    haptics.rest()
                }
            }
            MenuRule()
            MenuCaption(stringResource(R.string.menu_scope_roll))
            MenuRow(stringResource(R.string.orient_roll), Icons.rotate, enabled = live && m.readOnly == null) {
                m.orientRoll()
                closed()
            }
            if (m.copied != null) {
                MenuRow(stringResource(R.string.paste_roll), Icons.roll, enabled = live && m.readOnly == null && !m.busy) {
                    closed()
                    redraw { m.pasteRoll() }
                }
            }
            MenuRow(stringResource(R.string.prepare_again), Icons.scan, trailing = stringResource(R.string.prepare_again_note), enabled = !m.busy && !m.exporting) {
                closed()
                m.startPrepare()
            }
        }
    }
}

/** The rows faded out over the fade's height at each edge `scroll` can still go past. */
private fun Modifier.cut(scroll: ScrollState) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val fade = DS.Space.l.toPx()
    if (scroll.canScrollForward) {
        val top = size.height - fade
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), top, size.height), Offset(0f, top), Size(size.width, fade), blendMode = BlendMode.DstIn)
    }
    if (scroll.canScrollBackward) {
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, fade), Offset.Zero, Size(size.width, fade), blendMode = BlendMode.DstIn)
    }
}
