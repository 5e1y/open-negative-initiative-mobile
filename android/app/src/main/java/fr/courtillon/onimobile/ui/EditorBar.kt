package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.min

/**
 * The editor's bar (direction §3.1): Back in a disc at the left; at the right a capsule of four glyph keys, Avant
 * (held), Undo, Redo and ⋯, then Export, a pill when its word fits, else a disc. Nothing in it has an "on" state.
 */
@Composable
internal fun EditorBar(m: RollModel, exporting: Boolean, menu: () -> Unit, export: () -> Unit, modifier: Modifier = Modifier) {
    val e = DS.EditorStyle
    Row(
        modifier.fillMaxWidth().heightIn(min = e.bar).padding(horizontal = e.barSide),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackDisc(m)
        if (m.readOnly != null) ReadOnlyPill(m, bare = true)
        val live = m.unmeasured == null
        val capsule = @Composable { tight: Boolean ->
            Row(
                Modifier.heightIn(min = e.disc).veil(e.disc / 2).padding(horizontal = e.capsulePad),
                horizontalArrangement = e.capsuleKeys(tight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvantKey(m, enabled = live && m.live)
                GlyphKey(Icons.undo, stringResource(R.string.undo), enabled = live && m.photo?.canUndo == true) { m.undo() }
                GlyphKey(Icons.redo, stringResource(R.string.redo), enabled = live && m.photo?.canRedo == true) { m.redo() }
                GlyphKey(Icons.more, stringResource(R.string.more_options), enabled = m.live) { menu() }
            }
        }
        val key = @Composable { worded: Boolean ->
            Box(Modifier.padding(end = e.faceInset)) { ExportPill(m, worded, exporting, enabled = live, export) }
        }
        // Export is worded when the word fits whole beside the capsule, a disc otherwise; a narrow column tightens the keys.
        SubcomposeLayout(Modifier.weight(1f)) { c ->
            val free = Constraints()
            val gap = (e.barGap - (DS.Touch.target - e.disc) / 2).roundToPx()
            val disc = subcompose(BarSlot.DISC) { key(false) }.first().measure(free)
            var keys = subcompose(BarSlot.KEYS) { capsule(false) }.first().measure(free)
            if (keys.width + gap + disc.width > c.maxWidth) keys = subcompose(BarSlot.TIGHT) { capsule(true) }.first().measure(free)
            val room = c.maxWidth - keys.width - gap
            val pill = subcompose(BarSlot.WORD) { key(true) }.first().measure(free)
            val export = if (pill.width <= room) pill else disc
            val h = maxOf(keys.height, export.height, c.minHeight)
            layout(c.maxWidth, h) {
                val x = c.maxWidth - export.width
                export.place(x, (h - export.height) / 2)
                keys.place(x - gap - keys.width, (h - keys.height) / 2)
            }
        }
    }
}

private enum class BarSlot { DISC, KEYS, TIGHT, WORD }

/** Back in a 44 dp `surface` disc with its lit hairline: Home, saying where the hand was. */
@Composable
private fun BackDisc(m: RollModel) {
    val flight = LocalFlight.current
    val said = backSaid(m)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .size(DS.Touch.target)
            .clickable(interaction, null, role = Role.Button) { flight.back(m) }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(DS.EditorStyle.disc).veil(DS.EditorStyle.disc / 2), contentAlignment = Alignment.Center) {
            Icon(Icons.arrowLeft, Modifier.size(DS.Touch.glyph), if (pressed) DS.Colour.ink else DS.Colour.ink2)
        }
    }
}

/** Back's words: where it leads, and the roll and the photo the hand is on, so a screen reader never loses its place. */
@Composable
private fun backSaid(m: RollModel): String {
    val name = m.folder?.takeIf { m.roll != null }?.let { java.io.File(it).name } ?: return stringResource(R.string.back)
    val where = m.where ?: return stringResource(R.string.back_roll, name)
    return stringResource(R.string.back_where, name, where.first, where.second)
}

/**
 * Avant: a tap leaves the photo before its edits until tapped again; a hold shows it only while held, as a long press
 * on the photo does. TalkBack's double tap turns it on and off, its state said.
 */
@Composable
private fun AvantKey(m: RollModel, enabled: Boolean) {
    val model by rememberUpdatedState(m)
    var held by remember { mutableStateOf(false) }
    val haptics = LocalHaptics.current
    val name = stringResource(R.string.before_hold)
    val state = stringResource(if (m.comparing) R.string.switch_on else R.string.switch_off)
    Box(
        Modifier
            .size(DS.Touch.target)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    // A tap leaves Before on or off; a hold past the long press only peeks, then goes back.
                    val was = model.comparing
                    val from = System.currentTimeMillis()
                    held = true
                    haptics.tick()
                    model.compare(true)
                    try {
                        tryAwaitRelease()
                    } finally {
                        held = false
                        val tap = System.currentTimeMillis() - from < viewConfiguration.longPressTimeoutMillis
                        model.compare(if (tap) !was else was)
                    }
                })
            }
            .semantics {
                contentDescription = name
                stateDescription = state
                role = Role.Button
                if (enabled) onClick {
                    model.compare(!model.comparing)
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.before, Modifier.size(DS.Touch.glyph), if (!enabled) DS.Colour.inkOff else if (held || m.comparing) DS.Colour.ink else DS.Colour.ink2)
    }
}

/**
 * Export: the screen's one blue, worded "Exporter" where the bar has room, a disc with its glyph otherwise; neutral
 * while its sheet is up or an export runs on behind it, a roll's run then counted on it ("5 sur 23"), never cut.
 */
@Composable
private fun ExportPill(m: RollModel, worded: Boolean, exporting: Boolean, enabled: Boolean, export: () -> Unit) {
    val run = m.export.phase as? ExportPhase.Running
    val kind = if (exporting || run != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT
    val word = stringResource(R.string.export)
    val n = run?.which?.size ?: 0
    val at = min(run?.done?.plus(1) ?: 0, n)
    // The count sits in a box as wide as its last value, so the pill keeps its width as it counts.
    val count: (@Composable (Tone) -> Unit)? = if (worded && n > 1) { tone ->
        Figure(stringResource(R.string.notif_count, at, n), stringResource(R.string.notif_count, n, n), tone = tone)
    } else null
    Button(
        if (worded) word else "",
        icon = if (worded) null else Icons.export,
        help = if (n > 1) stringResource(R.string.exporting_photo, at, n) else word,
        kind = kind,
        size = ButtonSize.BAR,
        enabled = enabled,
        face = count,
        clicked = export,
    )
}
