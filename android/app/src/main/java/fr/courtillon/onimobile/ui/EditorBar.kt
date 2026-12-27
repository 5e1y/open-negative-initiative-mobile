package fr.courtillon.onimobile.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import fr.courtillon.onimobile.ds.Spinner
import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.still
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.ExportPhase
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.min

/** Where a key lies in the window, which the menu it opens grows from. */
internal class KeyAt {
    var rect by mutableStateOf<Rect?>(null)
}

/**
 * The editor's bar (direction §3.1): Back in a disc at the left; at the right a capsule of three glyph keys, Undo, Redo
 * and ⋯, then the worded Export pill; Before is a long press on the photo (owner). Nothing has an "on" state.
 */
@Composable
internal fun EditorBar(m: RollModel, exporting: Boolean, menu: () -> Unit, export: () -> Unit, modifier: Modifier = Modifier, moreAt: KeyAt = KeyAt()) {
    val e = DS.EditorStyle
    val turning = LocalTurning.current
    val redraw = { edit: () -> kotlinx.coroutines.Job? -> turning?.redraw(edit) ?: edit() }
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
                GlyphKey(Icons.undo, stringResource(R.string.undo), enabled = live && m.photo?.canUndo == true, repeat = m::undo) { redraw { m.undo() } }
                GlyphKey(Icons.redo, stringResource(R.string.redo), enabled = live && m.photo?.canRedo == true, repeat = m::redo) { redraw { m.redo() } }
                GlyphKey(Icons.more, stringResource(R.string.more_options), Modifier.onGloballyPositioned { moreAt.rect = it.boundsInWindow() }, enabled = m.live) { menu() }
            }
        }
        val key = @Composable { bare: Boolean ->
            Box(Modifier.padding(end = e.faceInset)) { ExportPill(m, exporting, enabled = live, bare, export) }
        }
        // Export keeps its word: the capsule tightens first where the column is narrow, and its glyph alone stands only
        // where the capsule would still lie over Back, on a small phone with its type at its largest.
        SubcomposeLayout(Modifier.weight(1f).cropAside(m)) { c ->
            val free = Constraints()
            val gap = (e.barGap - (DS.Touch.target - e.disc) / 2).roundToPx()
            var export = subcompose(BarSlot.WORD) { key(false) }.first().measure(free)
            var keys = subcompose(BarSlot.KEYS) { capsule(false) }.first().measure(free)
            if (keys.width + gap + export.width > c.maxWidth) keys = subcompose(BarSlot.TIGHT) { capsule(true) }.first().measure(free)
            if (keys.width + gap + export.width > c.maxWidth) export = subcompose(BarSlot.GLYPH) { key(true) }.first().measure(free)
            val h = maxOf(keys.height, export.height, c.minHeight)
            layout(c.maxWidth, h) {
                val x = c.maxWidth - export.width
                export.place(x, (h - export.height) / 2)
                keys.place(x - gap - keys.width, (h - keys.height) / 2)
            }
        }
    }
}

private enum class BarSlot { KEYS, TIGHT, WORD, GLYPH }

/**
 * The editor's rail on its side (direction §3.2): Back at its top, the capsule standing in its middle, Export a round worded
 * accent key at its foot; padded past the start cutout. The capsule's keys stand 40 apart where the room is short.
 */
@Composable
internal fun EditorRail(m: RollModel, exporting: Boolean, menu: () -> Unit, export: () -> Unit, modifier: Modifier = Modifier, moreAt: KeyAt = KeyAt()) {
    val e = DS.EditorStyle
    val turning = LocalTurning.current
    val redraw = { edit: () -> kotlinx.coroutines.Job? -> turning?.redraw(edit) ?: edit() }
    val live = m.unmeasured == null
    BoxWithConstraints(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).width(e.rail).fillMaxHeight().padding(vertical = e.railEnd),
    ) {
        val locked = m.readOnly != null
        val keys = DS.Touch.target * 3 + e.capsulePad * 2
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
                Modifier.cropAside(m).widthIn(min = e.disc).veil(e.disc / 2).padding(vertical = if (tight) DS.Space.none else e.capsulePad),
                verticalArrangement = e.capsuleKeys(tight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GlyphKey(Icons.undo, stringResource(R.string.undo), enabled = live && m.photo?.canUndo == true, repeat = m::undo) { redraw { m.undo() } }
                GlyphKey(Icons.redo, stringResource(R.string.redo), enabled = live && m.photo?.canRedo == true, repeat = m::redo) { redraw { m.redo() } }
                GlyphKey(Icons.more, stringResource(R.string.more_options), Modifier.onGloballyPositioned { moreAt.rect = it.boundsInWindow() }, enabled = m.live) { menu() }
            }
            Spacer(Modifier.weight(1f).heightIn(min = e.railGap))
            Box(Modifier.cropAside(m)) { ExportDisc(m, exporting, enabled = live, export) }
        }
    }
}

/** Out of the way while the photo is cropped: its history and its export say nothing of a frame still in hand. */
@Composable
private fun Modifier.cropAside(m: RollModel): Modifier {
    val aside = m.cropping.up
    val shown = fade(!aside)
    return graphicsLayer { alpha = shown.value }.still(aside).then(if (aside) Modifier.clearAndSetSemantics {} else Modifier)
}

/** Export as a 48 disc on the rail, its glyph on the one accent, worded under it; a run counted there in its place. */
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
                icon = Icons.export.takeIf { run == null },
                face = if (run == null) null else { _ -> Spinner(fraction = if (n > 1) run.done.toFloat() / n else null) },
                help = if (n > 1) stringResource(R.string.exporting_photo, at, n) else word,
                kind = ButtonKind.ACCENT,
                size = ButtonSize.BAR,
                enabled = enabled,
                sunk = exporting || run != null,
                clicked = export,
            )
        }
        val caption = Modifier.clearAndSetSemantics { }
        if (n > 1) Figure(stringResource(R.string.notif_count, at, n), stringResource(R.string.notif_count, n, n), caption, FigureRole.CAPTION, Tone.INK2)
        else Label(word, caption, role = TextRole.CAPTION, tone = if (enabled) Tone.INK2 else Tone.OFF)
    }
}

/** Back in a 48 dp `surface` disc: the grid the photo came from, saying where the hand was. */
@Composable
private fun BackDisc(m: RollModel) {
    val flight = LocalFlight.current
    val gf = LocalGridFlight.current
    // Back leads to the grid the photo lies on, the photo shrinking into its tile, as the system's Back does (owner, r28).
    // While the photo is cropped it leads back to that photo, as it was.
    val back = { if (m.cropping.up) m.cropping.cancel() else if (gf != null && m.live) gf.back(m, flight) else m.leaveEditor() }
    val said = if (m.cropping.up) stringResource(R.string.crop_cancel) else backSaid(m)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .size(DS.Touch.target)
            .clickable(interaction, null, role = Role.Button) { back() }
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
    if (m.loose) return stringResource(R.string.back_photos)
    val name = m.folder?.takeIf { m.roll != null }?.let { java.io.File(it).name } ?: return stringResource(R.string.back)
    val where = m.where ?: return stringResource(R.string.back_roll, name)
    return stringResource(R.string.back_where, name, where.first, where.second)
}

/**
 * Export: the screen's one accent, worded "Exporter" on every bar. While its sheet is up or a run goes on, it gives the accent
 * up and sits held in its hollow, the mark turning in it for one photo and a roll's counted on it ("5 sur 23"), never cut;
 * `bare`, its glyph or the mark alone, the word still said.
 */
@Composable
private fun ExportPill(m: RollModel, exporting: Boolean, enabled: Boolean, bare: Boolean, export: () -> Unit) {
    val run = m.export.phase as? ExportPhase.Running
    val word = stringResource(R.string.export)
    val n = run?.which?.size ?: 0
    val at = min(run?.done?.plus(1) ?: 0, n)
    // The count sits in a box as wide as its last value, so the pill keeps its width as it counts.
    val count: (@Composable (Tone) -> Unit)? = if (bare && run != null) { _ ->
        Spinner(fraction = if (n > 1) run.done.toFloat() / n else null)
    } else if (n > 1) { tone ->
        Figure(stringResource(R.string.notif_count, at, n), stringResource(R.string.notif_count, n, n), tone = tone)
    } else if (run != null) { tone ->
        // One photo has no count: the mark turns in the word's place, at the word's width.
        Box(contentAlignment = Alignment.Center) {
            Label(word, Modifier.graphicsLayer { alpha = 0f }, role = TextRole.LABEL, tone = tone)
            Spinner()
        }
    } else null
    Box(contentAlignment = Alignment.Center) {
        Button(
            if (bare) "" else word,
            if (bare) Modifier.size(DS.Touch.target) else Modifier,
            icon = Icons.export.takeIf { bare && run == null },
            help = if (n > 1) stringResource(R.string.exporting_photo, at, n) else word,
            kind = ButtonKind.ACCENT,
            size = ButtonSize.BAR,
            enabled = enabled,
            sunk = exporting || run != null,
            face = count,
            clicked = export,
        )
    }
}
