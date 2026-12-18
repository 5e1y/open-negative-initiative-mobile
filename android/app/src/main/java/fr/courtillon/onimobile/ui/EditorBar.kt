package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.min

/**
 * The editor's bar (direction §3.1): Back in a disc at the left; at the right a capsule of four glyph keys, Avant
 * (held), Undo, Redo and ⋯, then the worded Export pill. Nothing in it has an "on" state.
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
                // Tight, the capsule's own ends go too: its glyphs' targets already keep them off its edge.
                Modifier.heightIn(min = e.disc).veil(e.disc / 2).padding(horizontal = if (tight) DS.Space.none else e.capsulePad),
                horizontalArrangement = e.capsuleKeys(tight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvantKey(m, enabled = live && m.live)
                GlyphKey(Icons.undo, stringResource(R.string.undo), enabled = live && m.photo?.canUndo == true) { m.undo() }
                GlyphKey(Icons.redo, stringResource(R.string.redo), enabled = live && m.photo?.canRedo == true) { m.redo() }
                GlyphKey(Icons.more, stringResource(R.string.more_options), enabled = m.live) { menu() }
            }
        }
        val key = @Composable {
            Box(Modifier.padding(end = e.faceInset)) { ExportPill(m, exporting, enabled = live, export) }
        }
        // Export keeps its word everywhere: the capsule tightens first where the column is narrow.
        SubcomposeLayout(Modifier.weight(1f)) { c ->
            val free = Constraints()
            val gap = (e.barGap - (DS.Touch.target - e.disc) / 2).roundToPx()
            val export = subcompose(BarSlot.WORD) { key() }.first().measure(free)
            var keys = subcompose(BarSlot.KEYS) { capsule(false) }.first().measure(free)
            if (keys.width + gap + export.width > c.maxWidth) keys = subcompose(BarSlot.TIGHT) { capsule(true) }.first().measure(free)
            val h = maxOf(keys.height, export.height, c.minHeight)
            layout(c.maxWidth, h) {
                val x = c.maxWidth - export.width
                export.place(x, (h - export.height) / 2)
                keys.place(x - gap - keys.width, (h - keys.height) / 2)
            }
        }
    }
}

private enum class BarSlot { KEYS, TIGHT, WORD }

/**
 * The editor's rail on its side (direction §3.2): Back at its top, the capsule standing in its middle, Export a round worded
 * accent key at its foot; padded past the start cutout. The capsule's keys stand 40 apart where the room is short.
 */
@Composable
internal fun EditorRail(m: RollModel, exporting: Boolean, menu: () -> Unit, export: () -> Unit, modifier: Modifier = Modifier) {
    val e = DS.EditorStyle
    val live = m.unmeasured == null
    BoxWithConstraints(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).width(e.rail).fillMaxHeight().padding(vertical = e.railEnd),
    ) {
        val locked = m.readOnly != null
        val keys = DS.Touch.target * 4 + e.capsulePad * 2
        val room = maxHeight - DS.Touch.target * 2 - DS.Space.m - (if (locked) DS.Touch.target + e.railGap else DS.Space.none)
        val tight = room < keys + e.railGap * 2
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            BackDisc(m)
            if (locked) {
                Spacer(Modifier.height(e.railGap))
                ReadOnlyPill(m, bare = true)
            }
            Spacer(Modifier.weight(1f).heightIn(min = e.railGap))
            Column(
                // Tight, the capsule's own ends go too: its glyphs' targets already keep them off its edge.
                Modifier.widthIn(min = e.disc).veil(e.disc / 2).padding(vertical = if (tight) DS.Space.none else e.capsulePad),
                verticalArrangement = e.capsuleKeys(tight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AvantKey(m, enabled = live && m.live)
                GlyphKey(Icons.undo, stringResource(R.string.undo), enabled = live && m.photo?.canUndo == true) { m.undo() }
                GlyphKey(Icons.redo, stringResource(R.string.redo), enabled = live && m.photo?.canRedo == true) { m.redo() }
                GlyphKey(Icons.more, stringResource(R.string.more_options), enabled = m.live) { menu() }
            }
            Spacer(Modifier.weight(1f).heightIn(min = e.railGap))
            ExportDisc(m, exporting, enabled = live, export)
        }
    }
}

/** Export as a 48 disc on the rail, its glyph on the one blue, worded under it; a run counted there in its place. */
@Composable
private fun ExportDisc(m: RollModel, exporting: Boolean, enabled: Boolean, export: () -> Unit) {
    val run = m.export.phase as? ExportPhase.Running
    val word = stringResource(R.string.export)
    val n = run?.which?.size ?: 0
    val at = min(run?.done?.plus(1) ?: 0, n)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(DS.Touch.target), contentAlignment = Alignment.Center) {
            // TalkBack and the tooltip say Export, or the run's count, as the upright pill does.
            Button(
                "",
                Modifier.size(DS.Touch.target),
                icon = Icons.export,
                help = if (n > 1) stringResource(R.string.exporting_photo, at, n) else word,
                kind = ButtonKind.ACCENT,
                size = ButtonSize.BAR,
                enabled = enabled,
                sunk = exporting || run != null,
                clicked = export,
            )
            if (run != null) Box(Modifier.matchParentSize().padding(horizontal = DS.ButtonStyle.workingInset).padding(bottom = DS.ButtonStyle.workingFoot)) {
                Progress(if (n > 1) run.done.toFloat() / n else null, Modifier.align(Alignment.BottomCenter))
            }
        }
        val caption = Modifier.clearAndSetSemantics { }
        if (n > 1) Figure(stringResource(R.string.notif_count, at, n), stringResource(R.string.notif_count, n, n), caption, FigureRole.CAPTION, Tone.INK2)
        else Label(word, caption, role = TextRole.CAPTION, tone = if (enabled) Tone.INK2 else Tone.OFF)
    }
}

/** Back in a 48 dp `surface` disc with its lit hairline: Home, saying where the hand was. */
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
 * Export: the screen's one blue, worded "Exporter" on every bar. While its sheet is up or a run goes on, it gives the blue
 * up and sits held in its hollow, the run along its foot and a roll's counted on it ("5 sur 23"), never cut.
 */
@Composable
private fun ExportPill(m: RollModel, exporting: Boolean, enabled: Boolean, export: () -> Unit) {
    val run = m.export.phase as? ExportPhase.Running
    val word = stringResource(R.string.export)
    val n = run?.which?.size ?: 0
    val at = min(run?.done?.plus(1) ?: 0, n)
    // The count sits in a box as wide as its last value, so the pill keeps its width as it counts.
    val count: (@Composable (Tone) -> Unit)? = if (n > 1) { tone ->
        Figure(stringResource(R.string.notif_count, at, n), stringResource(R.string.notif_count, n, n), tone = tone)
    } else null
    Box(contentAlignment = Alignment.Center) {
        Button(
            word,
            help = if (n > 1) stringResource(R.string.exporting_photo, at, n) else word,
            kind = ButtonKind.ACCENT,
            size = ButtonSize.BAR,
            enabled = enabled,
            sunk = exporting || run != null,
            face = count,
            clicked = export,
        )
        if (run != null) Box(Modifier.matchParentSize().padding(horizontal = DS.ButtonStyle.workingInset).padding(bottom = DS.ButtonStyle.workingFoot)) {
            Progress(if (n > 1) run.done.toFloat() / n else null, Modifier.align(Alignment.BottomCenter))
        }
    }
}
