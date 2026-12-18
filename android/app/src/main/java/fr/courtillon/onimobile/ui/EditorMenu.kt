package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MenuCard
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.MenuRule
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.launch

/**
 * The bar's ⋯ (direction §3.1): a menu card docked at the foot of `this` box, 8 from its sides and the inset. Pivoter
 * and Miroir leave it open, the photo turning above it; any other row, a tap away or Back puts it away.
 */
@Composable
internal fun EditorMenu(m: RollModel, turning: Turning, closed: () -> Unit) {
    BackHandler(onBack = closed)
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val live = m.unmeasured == null && m.live
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { closed() } }, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.safeBottom().padding(DS.EditorStyle.menuMargin).pointerInput(Unit) { detectTapGestures { } }) {
            MenuCard(docked = true) {
                val p = m.photo
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = DS.EditorStyle.menuInset),
                    horizontalArrangement = Arranged.halves,
                ) {
                    HalfKey(stringResource(R.string.menu_rotate), stringResource(R.string.degrees, (p?.quarterTurns?.toInt() ?: 0) * QUARTER_DEGREES), live) { turning.rotate() }
                    HalfKey(stringResource(R.string.mirror), stringResource(if (p?.mirrored == true) R.string.yes else R.string.no), live) { turning.mirror() }
                }
                MenuRow(stringResource(R.string.orient_roll), enabled = live && m.readOnly == null) {
                    m.orientRoll()
                    closed()
                }
                MenuRule()
                MenuRow(stringResource(R.string.reset_photo), enabled = live && !m.rested) {
                    closed()
                    scope.launch {
                        m.reset().join()
                        haptics.rest()
                    }
                }
                MenuRow(stringResource(R.string.prepare_again), enabled = !m.busy && !m.exporting) {
                    closed()
                    m.startPrepare()
                }
            }
        }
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
