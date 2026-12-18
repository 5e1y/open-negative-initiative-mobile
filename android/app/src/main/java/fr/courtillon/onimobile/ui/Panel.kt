package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.ds.cueing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.ActionRow
import fr.courtillon.onimobile.ds.BlockHead
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.cardFill
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Keyset
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.RadioRow
import fr.courtillon.onimobile.ds.Slider
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.fades
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import fr.courtillon.onimobile.roll.KEYED
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.ordered
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit

/** One line of the panel's list: a block's head, the film base's request, a block's note or one of its controls. */
private sealed interface PanelLine {
    val key: String

    data class Head(val block: Block, val open: Boolean) : PanelLine {
        override val key get() = "head:" + block.tab + block.name
    }

    data class Said(val block: Block, val idle: Idle) : PanelLine {
        override val key get() = "said:" + block.tab + block.name
    }

    data class Row(val control: Control, val why: Idle?, val first: Boolean, val last: Boolean) : PanelLine {
        override val key get() = "row:" + control.id()
    }

    data class Reset(val block: Block) : PanelLine {
        override val key get() = "reset:" + block.tab + block.name
    }

    data object Base : PanelLine {
        override val key get() = "base"
    }
}

/** The panel's lines: every block's head, the open one's rows under it; the film base's request first while asked. */
private fun lines(blocks: List<Block>, open: String?, base: Boolean): List<PanelLine> = buildList {
    if (base) add(PanelLine.Base)
    for (b in blocks) {
        val opened = b.name == open
        add(PanelLine.Head(b, opened))
        if (!opened) continue
        val notes = idleNotes(b.controls)
        notes.block?.let { add(PanelLine.Said(b, it)) }
        val changed = b.controls.any { !it.atRest() }
        b.controls.forEachIndexed { i, c ->
            add(PanelLine.Row(c, if (i in notes.rows) c.why() else null, i == 0 && notes.block == null, i == b.controls.lastIndex && !changed))
        }
        // A block with changes ends on its way back to the preparation.
        if (changed) add(PanelLine.Reset(b))
    }
}

/** The block open: the first the hand has not folded, one at a time. */
internal fun openBlock(blocks: List<Block>, folded: Set<String>): String? = blocks.firstOrNull { it.name !in folded }?.name

/**
 * The parameters (direction §4.9), always under the strip: one scroll of full-width block heads, one block open, its
 * head held at the top while its rows pass under it. A tap on a slider's value asks for a figure (`entered`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Panel(m: RollModel, list: LazyListState, entered: (String) -> Unit, modifier: Modifier = Modifier) {
    val blocks = ordered(m.blocks)
    val names = blocks.map { it.name }
    val open = openBlock(blocks, m.folded)
    val base = m.photo?.awaitingBase == true && m.unmeasured == null
    val lines = lines(blocks, open, base)
    // An undo, a redo or a return from Prepare brings its control's row into view, its block opened.
    suspend fun reveal(id: String) {
        val block = blocks.firstOrNull { b -> b.controls.any { it.id() == id } } ?: return
        if (block.name != open) m.openOnly(block.name, names)
        val at = lines(blocks, block.name, base).indexOfFirst { it is PanelLine.Row && it.control.id() == id }
        if (at < 0) return
        val head = lines(blocks, block.name, base).indexOfFirst { it is PanelLine.Head && it.block.name == block.name }
        val shown = list.layoutInfo.visibleItemsInfo.any { it.index == at && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }
        if (shown) return
        // The head sticks over the list's top: the row lands under it, else at the top with its head.
        val to = if (at - head <= 1) head else at - 1
        list.settleTo(to)
    }
    LaunchedEffect(m.toldSerial) {
        val moved = m.told as? Told.Moved ?: return@LaunchedEffect
        reveal(moved.id)
    }
    LaunchedEffect(m.returnTo) {
        val id = m.returnTo ?: return@LaunchedEffect
        reveal(id)
        m.returnTo = null
    }
    // On its side the column runs on past its foot: a fade there says more lies under it.
    LazyColumn(modifier.background(DS.Colour.ground).fades(list, headFade = DS.Space.none), state = list) {
        // A restored photo still opening keeps the panel's frame where its blocks will stand, the strip unmoved above it.
        if (blocks.isEmpty()) item("waiting") {
            Box(Modifier.fillParentMaxSize().cardFill({ 1f }, DS.PanelStyle.pressFill, top = true, bottom = true))
        }
        for (line in lines) when (line) {
            is PanelLine.Head -> {
                val head: @Composable () -> Unit = {
                    val told = teased(line.block)
                    BlockHead(line.block.name, line.open, Modifier.background(DS.Colour.ground), told.moved, told.said, joined = true) {
                        // The tapped head stays under the finger while the rows above it fold and its own open.
                        val to = if (line.open) null else line.block.name
                        val off = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == line.key }?.offset
                        m.openOnly(to, names)
                        val at = lines(blocks, to, base).indexOfFirst { it.key == line.key }
                        if (off != null && at >= 0) list.requestScrollToItem(at, -off)
                    }
                }
                if (line.open) stickyHeader(line.key) { head() } else item(line.key) { Box(gliding()) { head() } }
            }
            is PanelLine.Said -> item(line.key) {
                Box(gliding().cardFill({ 1f }, DS.PanelStyle.pressFill, top = false, bottom = false)) {
                    IdleNote(m, line.idle, line.block.controls.first().id(), Modifier.gutters().padding(top = DS.EditorStyle.openGap))
                }
            }
            is PanelLine.Row -> item(line.key) {
                // Between two controls clearly more room than from a label to its track.
                val top = if (line.first) DS.EditorStyle.openGap else DS.EditorStyle.rowGap
                // A value row's words already stand at the gutter: it bleeds to the panel's edge as the heads do.
                val bottom = if (line.last) DS.EditorStyle.openGap else DS.EditorStyle.flush
                // The open block's rows and its head are one card.
                val card = gliding().cardFill({ 1f }, DS.PanelStyle.pressFill, top = false, bottom = line.last)
                // An undo or a redo that moved this row marks it a moment, in view or brought there.
                val cue = key(m.toldSerial) { cueing((m.told as? Told.Moved)?.id == line.control.id(), held = false) }
                Box(card.cued(cue).then(if (line.control.listed()) Modifier else Modifier.gutters()).padding(top = top, bottom = bottom)) {
                    ControlRow(m, line.control, line.why, entered)
                }
            }
            is PanelLine.Reset -> item(line.key) {
                val card = gliding().cardFill({ 1f }, DS.PanelStyle.pressFill, top = false, bottom = true)
                Box(card.gutters().padding(top = DS.SectionStyle.gap, bottom = DS.EditorStyle.openGap)) {
                    val moved = line.block.controls.count { !it.atRest() }
                    ActionRow(
                        stringResource(R.string.block_reset),
                        pluralStringResource(R.plurals.block_moved, moved, moved),
                        Icons.restore,
                    ) { m.restBlock(line.block) }
                }
            }
            PanelLine.Base -> item(line.key) { BaseBand(m) }
        }
        // The last block scrolls clear of the navigation bar.
        item("foot") { Box(Modifier.safeBottom().windowInsetsPadding(WindowInsets.navigationBars).height(DS.EditorStyle.panelFoot)) }
    }
}

/** The row the hand left lit: a line its height a step inside the edge, in `ink`, at `share` of its opacity. */
private fun Modifier.cued(share: State<Float>): Modifier = drawBehind {
    val a = share.value
    if (a <= 0f) return@drawBehind
    val x = DS.PanelStyle.cueInset.toPx()
    drawLine(DS.PanelStyle.cueInk.copy(alpha = a), Offset(x, 0f), Offset(x, size.height), DS.PanelStyle.cueWidth.toPx())
}

/** One control, and under it `why` it stands idle, read as one by TalkBack. */
@Composable
private fun ControlRow(m: RollModel, c: Control, why: Idle?, entered: (String) -> Unit) {
    if (why == null) return ControlLine(m, c, entered)
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arranged.lines) {
        ControlLine(m, c, entered)
        IdleNote(m, why, c.id())
    }
}

/** One control of the panel: its name in `ink2`, its value in `ink`, idle in `inkOff`. */
@Composable
private fun ControlLine(m: RollModel, c: Control, entered: (String) -> Unit) {
    when (c) {
        is Control.Slider -> Column(verticalArrangement = Arranged.lines) {
            Slider(
                c.label,
                c.readout,
                c.readout.text(),
                // The photo this panel was laid for: its change of frame glides the knob to the next one's value.
                glided(c.position, remember(m.blocks) { m.photo?.index?.toInt() }),
                object : SliderHand {
                    override fun grab() {
                        m.pick(c.id)
                        m.grab()
                    }
                    override fun slide(position: Float) = m.slide(c.id, position)
                    override fun release() {
                        m.release()
                    }
                    override fun reset() {
                        m.pick(c.id)
                        m.rest(c.id)
                    }
                },
                fill = painted(c.lit),
                knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
                enabled = !c.idle,
                rest = c.rest,
                notches = c.notches,
                entered = { entered(c.id) },
            )
            if (c.keys.isNotEmpty()) Keys(m, c.keys) { m.pick(c.id + KEYED) }
        }
        is Control.Choice -> Choice(m, c)
        is Control.Switch -> Switch(c.label, c.on, Modifier.fillMaxWidth(), enabled = !c.idle) { m.switch(c.id, it) }
        is Control.Keys -> Column(verticalArrangement = Arranged.lines) {
            Label(c.label, tone = Tone.INK2)
            Keys(m, c.keys)
        }
    }
}

/** Options past this many leave the segments for a value row that opens on its radio rows. */
private const val SEGMENTS = 4

/** A choice laid as a value row and its radio rows. */
private fun Control.listed(): Boolean = this is Control.Choice && options.size > SEGMENTS

/**
 * A choice: up to four options as segments under its name, more as a value row opening inline on its options. An
 * option whose values were moved by hand since says so on its name's line, so no value reads against the option.
 */
@Composable
private fun Choice(m: RollModel, c: Control.Choice) {
    val chosen = c.options.indexOfFirst { it.key == c.chosen }
    val label = if (c.retouched) stringResource(R.string.choice_retouched, c.label) else c.label
    if (c.options.size <= SEGMENTS) return Column(verticalArrangement = Arranged.lines) {
        Label(label, tone = if (c.idle) Tone.OFF else Tone.INK2, wrap = true)
        Keyset(c.options.map { it.name }, chosen, enabled = !c.idle) { m.choose(c.id, c.options[it].key) }
    }
    var opened by rememberSaveable(c.id) { mutableStateOf(false) }
    Column {
        ValueRow(label, c.options.getOrNull(chosen)?.name ?: "", enabled = !c.idle) { opened = !opened }
        if (opened) c.options.forEachIndexed { i, o ->
            RadioRow(o.name, i == chosen, enabled = !c.idle) {
                m.choose(c.id, o.key)
                opened = false
            }
        }
    }
}

/** A block's keys as segments, or chips past four or when a name would be cut; a lone key stays a key. `touched` before a press. */
@Composable
private fun Keys(m: RollModel, keys: List<Key>, modifier: Modifier = Modifier, touched: () -> Unit = {}) {
    if (keys.size == 1) {
        val k = keys[0]
        return Button(k.label, modifier, size = ButtonSize.SMALL, kind = ButtonKind.NEUTRAL, on = k.pressed) {
            touched()
            m.press(k.id)
        }
    }
    Keyset(keys.map { it.label }, keys.indexOfFirst { it.pressed }, modifier) {
        touched()
        m.press(keys[it].id)
    }
}

/** The film base asked: what it is for, PICK FILM BASE and Skip. */
@Composable
private fun BaseBand(m: RollModel) {
    Column(Modifier.fillMaxWidth().gutters().padding(vertical = DS.EditorStyle.openGap), verticalArrangement = Arranged.keys) {
        Note(stringResource(if (m.picking) R.string.picking_base else R.string.base_note))
        // Why the film's bare edge matters, folded as Prepare's flat field is.
        var why by rememberSaveable { mutableStateOf(false) }
        BlockHead(stringResource(R.string.flat_why), why, fill = DS.Colour.control) { why = !why }
        if (why) for (paragraph in listOf(R.string.base_why_1, R.string.base_why_2)) Note(stringResource(paragraph))
        Row(horizontalArrangement = Arranged.keys) {
            Button(stringResource(R.string.pick_base), Modifier.weight(1f), kind = ButtonKind.NEUTRAL, on = m.picking) { m.picking = !m.picking }
            Button(stringResource(R.string.skip), kind = ButtonKind.NEUTRAL) { m.skipBase() }
        }
    }
}

/** A hue as the phone's ramps paint it: physical and muted, never the accent. */
private fun ink(i: Ink): Color = when (i) {
    Ink.RED -> DS.Ramp.red
    Ink.GREEN -> DS.Ramp.green
    Ink.BLUE -> DS.Ramp.blue
    Ink.CYAN -> DS.Ramp.cyan
    Ink.MAGENTA -> DS.Ramp.magenta
    Ink.YELLOW -> DS.Ramp.yellow
    Ink.WHITE -> DS.Colour.white
    Ink.BLACK -> DS.Colour.black
}

/** A track lit as the engine names it: Temperature blue to yellow, Tint green to magenta, a filter in its own hue. */
internal fun painted(lit: Lit): SliderFill = when (lit) {
    is Lit.Level -> SliderFill.Level
    is Lit.Ramp -> SliderFill.Ramp(ink(lit.hue))
    is Lit.Bipolar -> SliderFill.Bipolar(ink(lit.low), ink(lit.high))
    is Lit.Metal -> SliderFill.Metal
}

/** A slider's place and the frame it was last shown for, gliding from one frame's value to the next's. */
private class Glide(position: Float, var frame: Int?) {
    val at = motionShare(position)
    var running by mutableStateOf(false)
}

/** A slider's place, glided to from the last frame's when `frame`, the photo the panel was laid for, changes. */
@Composable
internal fun glided(position: Float, frame: Int?): Float {
    val glide = remember { Glide(position, frame) }
    LaunchedEffect(position, frame) {
        if (frame == glide.frame) glide.at.snapTo(position) else {
            glide.frame = frame
            glide.running = true
            try {
                glide.at.settleOn(position)
            } finally {
                glide.running = false
            }
        }
    }
    return if (glide.running || frame != glide.frame) glide.at.value else position
}
