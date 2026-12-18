package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MenuCaption
import fr.courtillon.onimobile.ds.MenuCard
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.MenuRule
import fr.courtillon.onimobile.ds.MenuStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.blockOf
import kotlinx.coroutines.launch

/**
 * The bar's ⋯ (direction §3.1): a menu card docked at the foot, laid in its `Overlay`. Pivoter and Miroir leave it
 * open, the photo turning above it, and so does Copier, its pastes coming in; any other row, a tap away
 * or Back puts it away.
 */
@Composable
internal fun EditorMenu(m: RollModel, turning: Turning, closed: () -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val live = m.unmeasured == null && m.live
    // The card sizes to its rows; when the window is short they scroll, the last one clearing the system's bar.
    MenuCard(docked = true, foot = false) {
        val p = m.photo
        Row(
            Modifier.fillMaxWidth().padding(horizontal = MenuStyle.inset),
            horizontalArrangement = Arranged.halves,
        ) {
            HalfKey(stringResource(R.string.menu_rotate), stringResource(R.string.degrees, (p?.quarterTurns?.toInt() ?: 0) * QUARTER_DEGREES), live) { turning.rotate() }
            HalfKey(stringResource(R.string.mirror), stringResource(if (p?.mirrored == true) R.string.yes else R.string.no), live) { turning.mirror() }
        }
        val scroll = rememberScrollState()
        Column(Modifier.weight(1f, fill = false).cut(scroll).verticalScroll(scroll).safeBottom().padding(bottom = DS.Rhythm.rowInset + DS.Space.m)) {
            MenuCaption(stringResource(R.string.menu_scope_photo))
            MenuRow(stringResource(R.string.copy_look), enabled = live && p != null) { m.copyLook() }
            // The paste only once a look is held: nothing to lay before.
            if (m.copied != null) {
                MenuRow(stringResource(R.string.paste_here), enabled = live && p != null && !m.busy) {
                    closed()
                    m.pasteHere()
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
                    m.restBlock(block)
                }
            }
            MenuRow(stringResource(R.string.reset_photo), enabled = live && !m.rested, why = stringResource(R.string.reset_photo_none).takeIf { m.rested }) {
                closed()
                scope.launch {
                    m.reset().join()
                    haptics.rest()
                }
            }
            MenuRule()
            MenuCaption(stringResource(R.string.menu_scope_roll))
            MenuRow(stringResource(R.string.orient_roll), enabled = live && m.readOnly == null) {
                m.orientRoll()
                closed()
            }
            if (m.copied != null) {
                MenuRow(stringResource(R.string.paste_roll), enabled = live && m.readOnly == null && !m.busy) {
                    closed()
                    m.pasteRoll()
                }
            }
            MenuRow(stringResource(R.string.prepare_again), trailing = stringResource(R.string.prepare_again_note), enabled = !m.busy && !m.exporting) {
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

private const val QUARTER_DEGREES = 90

/** Half the menu's width, a row tall: its name in Body Medium, its state under it in Caption `ink2`. */
@Composable
private fun RowScope.HalfKey(name: String, state: String, enabled: Boolean, act: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val lit by fade(interaction.collectIsPressedAsState().value)
    val shape = RoundedCornerShape(DS.EditorStyle.halfRadius)
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = DS.EditorStyle.halfKey)
            .clip(shape)
            .background(if (lit > 0f) DS.Colour.chosen else DS.Colour.control)
            .semantics(mergeDescendants = true) {
                contentDescription = name
                stateDescription = state
            }
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = act),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val off = if (enabled) null else Tone.OFF
        Label(name, Modifier.clearAndSetSemantics {}, tone = off ?: Tone.INK, emphasis = true, centred = true)
        Label(state, Modifier.clearAndSetSemantics {}, role = TextRole.CAPTION, tone = off ?: Tone.INK2, centred = true)
    }
}
