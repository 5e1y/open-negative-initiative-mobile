package fr.courtillon.onimobile.ui

import kotlin.math.sign
import androidx.compose.ui.platform.LocalView
import android.os.SystemClock
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.ds.textStyle
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.ChoiceStepper
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Knob
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Pass
import fr.courtillon.onimobile.ds.Rail
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.Switch
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.fitsOneRow
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.id
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit

/** What the zone asks of the editor: a figure typed, a choice's list, the film base's why. */
internal class ZoneAsks(val entered: (String) -> Unit, val listed: (String) -> Unit, val why: () -> Unit)

/**
 * The open effect (direction §4.9): one fixed box under the strip, a line (name, keys, value, ↺) over a band (the
 * slider, the tabs, the stepper, the switch or the idle reason). Another effect passes in sideways, nothing grows.
 */
@Composable
internal fun Zone(m: RollModel, effects: List<Effect>, open: Effect?, state: ToolsState, size: ToolsSize, asks: ZoneAsks, modifier: Modifier = Modifier, row: Boolean = false) {
    if (row) return RowZone(m, effects, open, state, asks, modifier)
    Pass(open?.key, modifier.fillMaxWidth().height(size.zone), toward = { _, _ -> state.toward }) { key ->
        // No effects yet (a restored roll waiting for its engine): the zone's parts as quiet blanks in their places.
        if (key == null && effects.isEmpty()) return@Pass Blank(size)
        val e = effects.firstOrNull { it.key == key } ?: return@Pass Spacer(Modifier.fillMaxWidth().height(size.zone))
        Column(Modifier.fillMaxWidth().height(size.zone).gutters()) {
            when (e) {
                is Effect.Live -> Live(m, e.control, state, state.arriving == e.key, size, asks, keysOnLine = effects.none { it is Effect.KeysOf && it.slider.id == e.key })
                is Effect.KeysOf -> {
                    Line(size, e.slider.label) { Spacer(Modifier.size(DS.Touch.target)) }
                    KeysBand(m, e.slider.label, e.slider.keys, size, asks, e.key)
                }
                is Effect.IdleBlock -> {
                    Line(size, e.block.name, idle = true) { Spacer(Modifier.size(DS.Touch.target)) }
                    IdleBand(m, e.idle, e.block.controls.first().id(), size)
                }
                Effect.Base -> BaseZone(m, size, asks)
                is Effect.Geometry -> GeometryZone(m, e.mirror)
            }
        }
    }
}

/**
 * The zone's line, 48 tall at least: the effect's `name` (heard in the head when `headed`), then `trailing` holding the right
 * gutter; where a word of the name would be cut beside it (large type), the name stands over it instead.
 */
@Composable
private fun Line(size: ToolsSize, name: String, idle: Boolean = false, headed: Boolean = true, trailing: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = textStyle(TextRole.LABEL)
    val widest = remember(name, style) { name.split(' ').maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width } }
    Layout(
        {
            // Under the head the name is heard in the head's one button; alone (the film base) it speaks as it changes.
            Label(name, if (headed) Modifier.clearAndSetSemantics {} else Modifier.semantics { liveRegion = LiveRegionMode.Polite }, role = TextRole.LABEL, tone = if (idle) Tone.INK2 else Tone.INK, lines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = ToolsStyle.lineParts) { trailing() }
        },
        Modifier.fillMaxWidth().height(size.line),
    ) { (label, tail), c ->
        val h = c.maxHeight
        val end = tail.measure(c.copy(minWidth = 0, minHeight = 0))
        val room = c.maxWidth - end.width - ToolsStyle.lineGap.roundToPx()
        if (widest <= room) {
            val n = label.measure(Constraints(maxWidth = room.coerceAtLeast(0), maxHeight = h))
            layout(c.maxWidth, h) {
                n.place(0, (h - n.height) / 2)
                end.place(c.maxWidth - end.width, (h - end.height) / 2)
            }
        } else {
            val n = label.measure(Constraints(maxWidth = c.maxWidth, maxHeight = (h - end.height).coerceAtLeast(0)))
            layout(c.maxWidth, h) {
                n.place(0, 0)
                end.place(c.maxWidth - end.width, h - end.height)
            }
        }
    }
}

/** The zone before its effects: a name's and a control's blanks in the line's and the band's places, still. */
@Composable
private fun Blank(size: ToolsSize) {
    Column(Modifier.fillMaxWidth().height(size.zone).gutters().clearAndSetSemantics {}) {
        Box(Modifier.fillMaxWidth().height(size.line), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth(BLANK_NAME).height(DS.Space.m).background(DS.Colour.surface, CircleShape))
        }
        Band(size) { Box(Modifier.fillMaxWidth().height(DS.Touch.target).background(DS.Colour.surface, CircleShape)) }
    }
}

/** A blank name's share of the zone's width. */
internal const val BLANK_NAME = 0.32f

/** The band under the line, its whole height, its content centred. */
@Composable
private fun Band(size: ToolsSize, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(size.band), contentAlignment = Alignment.Center) { content() }
}

/** ↺, always there (G2): `inkOff` and still while the effect stands at its prepared value. */
@Composable
private fun ResetKey(atRest: Boolean, reset: () -> Unit) {
    val haptics = LocalHaptics.current
    GlyphKey(Icons.restore, stringResource(if (atRest) R.string.effect_at_rest else R.string.effect_reset), enabled = !atRest) {
        haptics.rest()
        reset()
    }
}

/** One control open: a slider, a choice, a switch or a row of keys, idle or live. */
@Composable
private fun Live(m: RollModel, c: Control, state: ToolsState, arriving: Boolean, size: ToolsSize, asks: ZoneAsks, keysOnLine: Boolean) {
    val why = c.why()
    when (c) {
        is Control.Slider -> {
            var rested by remember(c.id) { mutableStateOf(false) }
            Line(size, c.label, idle = why != null) {
                if (why == null && keysOnLine) c.keys.forEach { k -> LineKey(m, k) }
                Value(c, idle = why != null) { asks.entered(c.id) }
                if (why == null) ResetKey(c.atRest) { m.rest(c.id); rested = true } else Spacer(Modifier.size(DS.Touch.target))
            }
            if (why != null) IdleBand(m, why, c.id, size) else Band(size) { SliderBand(m, c, state, arriving, asks) }
            ResetSaid(c, rested) { rested = false }
        }
        is Control.Choice -> {
            val label = if (c.retouched) stringResource(R.string.choice_retouched, c.label) else c.label
            Line(size, label, idle = why != null) {
                // The option chosen at the trailing edge, before the reset, as a slider's value stands.
                c.options.firstOrNull { it.key == c.chosen }?.let { Label(it.name, tone = Tone.INK2) }
                if (why == null) ResetKey(c.atRest) { m.rest(c.id) } else Spacer(Modifier.size(DS.Touch.target))
            }
            if (why != null) IdleBand(m, why, c.id, size)
            else Options(
                c.label,
                c.options.map { it.name },
                c.options.map { it.group },
                c.options.indexOfFirst { it.key == c.chosen },
                size,
                asks,
                c.id,
            ) { m.choose(c.id, c.options[it].key) }
        }
        is Control.Switch -> {
            Line(size, c.label, idle = why != null) {
                if (why == null) ResetKey(c.atRest) { m.rest(c.id) } else Spacer(Modifier.size(DS.Touch.target))
            }
            if (why != null) IdleBand(m, why, c.id, size)
            else Band(size) {
                val word = stringResource(if (c.on) R.string.switch_on else R.string.switch_off)
                Switch(word, c.on, Modifier.fillMaxWidth().semantics { contentDescription = c.label }) { m.switch(c.id, it) }
            }
        }
        is Control.Keys -> {
            Line(size, c.label) {
                // Keys have no rest, so no reset: the value takes the trailing edge, never moving.
                Label(c.keys.firstOrNull { it.pressed }?.label ?: stringResource(R.string.keys_by_hand), tone = Tone.INK2)
            }
            KeysBand(m, c.label, c.keys, size, asks, c.id)
        }
    }
}

/** After ↺, once the engine lays the prepared value, TalkBack says it. */
@Composable
private fun ResetSaid(c: Control.Slider, rested: Boolean, said: () -> Unit) {
    val view = LocalView.current
    val back = stringResource(R.string.effect_reset_said, c.readout.lean.orEmpty(), c.readout.text()).replace("  ", " ")
    LaunchedEffect(rested, c.atRest) {
        if (rested && c.atRest) {
            view.announceForAccessibility(back)
            said()
        }
    }
}

/**
 * The open effect on its side (§3.3): one line under the photo, no name (the plate and the column say it), the band
 * then its value and ↺, at most `sideRowMost` wide and centred. The live region says the name only.
 */
@Composable
private fun RowZone(m: RollModel, effects: List<Effect>, open: Effect?, state: ToolsState, asks: ZoneAsks, modifier: Modifier) {
    // The column moves vertically: the newcomer comes from below when the column rose to it, from above when it fell.
    val toward = { from: String?, to: String? ->
        val a = effects.indexOfFirst { it.key == from }
        val b = effects.indexOfFirst { it.key == to }
        if (a < 0 || b < 0) 0f else ToolsStyle.passShare * sign((b - a).toFloat())
    }
    Pass(open?.key, modifier.fillMaxSize(), toward = toward, vertical = true) { key ->
        val e = effects.firstOrNull { it.key == key }
        Box(Modifier.fillMaxSize().padding(horizontal = ToolsStyle.sideRowGutter), contentAlignment = Alignment.Center) {
            val said = e?.let { rowName(it) }.orEmpty()
            Row(
                Modifier
                    .widthIn(max = ToolsStyle.sideRowMost)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .semantics { if (said.isNotEmpty()) { contentDescription = said; liveRegion = LiveRegionMode.Polite } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (e) {
                    null -> if (effects.isEmpty()) Box(Modifier.fillMaxWidth().height(DS.Touch.target).background(DS.Colour.surface, CircleShape).clearAndSetSemantics {})
                    is Effect.Live -> RowLive(m, e.control, state, state.arriving == e.key, asks, keysOnLine = effects.none { it is Effect.KeysOf && it.slider.id == e.key })
                    is Effect.KeysOf -> KeysBand(m, e.slider.label, e.slider.keys, ToolsStyle.sized(false, 1f), asks, e.key, Modifier.weight(1f).fillMaxHeight())
                    is Effect.IdleBlock -> RowIdle(m, e.idle, e.block.controls.first().id())
                    Effect.Base -> RowBase(m, asks)
                    is Effect.Geometry -> GeometryRow(m, e.mirror)
                }
            }
        }
    }
}

/** The name the row's live region says for `e`. */
@Composable
private fun rowName(e: Effect): String = when (e) {
    is Effect.Live -> e.control.label()
    is Effect.KeysOf -> e.slider.label
    is Effect.IdleBlock -> e.block.name
    Effect.Base -> stringResource(R.string.base_tile)
    is Effect.Geometry -> geometryName(e.mirror)
}

/** One control open on the row: the band weighted, then its value and ↺ on the same line. */
@Composable
private fun RowScope.RowLive(m: RollModel, c: Control, state: ToolsState, arriving: Boolean, asks: ZoneAsks, keysOnLine: Boolean) {
    val why = c.why()
    if (why != null) return RowIdle(m, why, c.id())
    val size = ToolsStyle.sized(false, 1f)
    when (c) {
        is Control.Slider -> {
            var rested by remember(c.id) { mutableStateOf(false) }
            if (keysOnLine) c.keys.forEach { k ->
                LineKey(m, k)
                Spacer(Modifier.width(ToolsStyle.lineGap))
            }
            SliderBand(m, c, state, arriving, asks, Modifier.weight(1f).fillMaxHeight())
            Spacer(Modifier.width(ToolsStyle.plateGap))
            Value(c, idle = false) { asks.entered(c.id) }
            Spacer(Modifier.width(ToolsStyle.lineGap))
            ResetKey(c.atRest) { m.rest(c.id); rested = true }
            ResetSaid(c, rested) { rested = false }
        }
        is Control.Choice -> {
            Options(
                c.label,
                c.options.map { it.name },
                c.options.map { it.group },
                c.options.indexOfFirst { it.key == c.chosen },
                size,
                asks,
                c.id,
                Modifier.weight(1f).fillMaxHeight(),
            ) { m.choose(c.id, c.options[it].key) }
            Spacer(Modifier.width(ToolsStyle.lineGap))
            ResetKey(c.atRest) { m.rest(c.id) }
        }
        is Control.Switch -> {
            val word = stringResource(if (c.on) R.string.switch_on else R.string.switch_off)
            Switch(word, c.on, Modifier.weight(1f).semantics { contentDescription = c.label }) { m.switch(c.id, it) }
            Spacer(Modifier.width(ToolsStyle.lineGap))
            ResetKey(c.atRest) { m.rest(c.id) }
        }
        is Control.Keys -> KeysBand(m, c.label, c.keys, size, asks, c.id, Modifier.weight(1f).fillMaxHeight())
    }
}

/** An idle effect on the row: its reason (and "Prepare again") weighted, 48 of air where ↺ stands; a touch is refused. */
@Composable
private fun RowScope.RowIdle(m: RollModel, idle: uniffi.oni_mobile_ffi.Idle, back: String) {
    val haptics = LocalHaptics.current
    Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) { detectTapGestures { haptics.refuse() } }, contentAlignment = Alignment.CenterStart) {
        IdleNote(m, idle, back, Modifier.fillMaxWidth())
    }
    Spacer(Modifier.width(ToolsStyle.lineGap + DS.Touch.target))
}

/** The film base asked on the row: Why?, what to do (the photo armed for it), Skip saying what it does. */
@Composable
private fun RowBase(m: RollModel, asks: ZoneAsks) {
    ArmBase(m)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
        GlyphKey(Icons.info, stringResource(R.string.flat_why)) { asks.why() }
        Label(stringResource(R.string.base_note_short), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        Button(stringResource(R.string.skip_base), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.skipBase() }
    }
}

/** The photo armed for the base's touch as the question shows: an instruction, not a key, asks for it. */
@Composable
private fun ArmBase(m: RollModel) {
    LaunchedEffect(m.photo?.index) { m.picking = true }
}

/** A slider's key on the zone's line (Auto): a compact neutral key, on while it holds. */
@Composable
private fun LineKey(m: RollModel, k: Key) {
    Button(k.label, size = ButtonSize.SMALL, kind = ButtonKind.NEUTRAL, on = k.pressed) { m.press(k.id) }
}

/** The lean and the value at the line's end, one target opening the exact entry; idle, still in `ink2` (it is information), no target. */
@Composable
private fun Value(c: Control.Slider, idle: Boolean, entered: () -> Unit) {
    val r = c.readout
    Row(
        (if (idle) Modifier else Modifier.heightIn(min = DS.Touch.target).clickable(onClickLabel = stringResource(R.string.effect_entry), onClick = entered)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = ToolsStyle.lineParts,
    ) {
        r.lean?.let { Label(it, tone = Tone.INK2) }
        if (idle) Label(r.text(), tone = Tone.INK2, figures = true) else Figure(r)
    }
}

/** The slider band: the rail, its track traced from rest and its knob glided out when it `arriving`. */
@Composable
private fun SliderBand(m: RollModel, c: Control.Slider, state: ToolsState, arriving: Boolean, asks: ZoneAsks, modifier: Modifier = Modifier) {
    val said = listOfNotNull(c.readout.lean, c.readout.text()).joinToString(" ")
    val resetWord = stringResource(R.string.effect_reset)
    val entryWord = stringResource(R.string.effect_entry)
    val reduced = reducedMotion()
    Rail(
        c.label,
        said,
        // The photo this zone was laid for: its change of frame glides the knob to the next one's value.
        glided(c.position, remember(m.blocks) { m.photo?.index?.toInt() }),
        object : SliderHand {
            override fun grab() {
                state.sliding = true
                m.pick(c.id)
                m.grab()
            }
            override fun slide(position: Float) = m.slide(c.id, position)
            override fun release() {
                state.sliding = false
                state.heldUntil = SystemClock.uptimeMillis() + ToolsStyle.plateHoldMs
                m.release()
            }
            override fun reset() {
                m.rest(c.id)
            }
        },
        modifier.semantics {
            customActions = listOfNotNull(
                CustomAccessibilityAction(entryWord) { asks.entered(c.id); true },
                if (!c.atRest) CustomAccessibilityAction(resetWord) { m.rest(c.id); true } else null,
            ) + c.keys.map { k -> CustomAccessibilityAction(k.label) { m.press(k.id); true } }
        },
        fill = painted(c.lit),
        knob = when (c.knob) { Ink.WHITE -> Knob.WHITE; Ink.BLACK -> Knob.BLACK; else -> Knob.GREY },
        rest = c.rest,
        notches = c.notches,
        arriving = arriving && !reduced,
    )
}

/** A choice or a row of keys as a band: one row of tabs when every name fits whole, else the stepper and its list. */
@Composable
private fun Options(label: String, names: List<String>, groups: List<String>, chosen: Int, size: ToolsSize, asks: ZoneAsks, id: String, modifier: Modifier = Modifier.fillMaxWidth().height(size.band), picked: (Int) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (fitsOneRow(names, maxWidth)) return@BoxWithConstraints Tabs(names, chosen, Modifier.fillMaxWidth(), picked = picked)
        val byHand = stringResource(R.string.keys_by_hand)
        val name = names.getOrNull(chosen) ?: byHand
        val group = groups.getOrNull(chosen)
        ChoiceStepper(
            name,
            group,
            back = if (chosen > 0) ({ picked(chosen - 1) }) else null,
            on = if (chosen < names.lastIndex) ({ picked((chosen + 1).coerceAtLeast(0)) }) else null,
            listed = { asks.listed(id) },
            Modifier.fillMaxSize(),
            said = listOfNotNull(label, group?.takeIf { it.isNotBlank() && it != name }, name).joinToString(", "),
        )
    }
}

/** A row of keys as a band (a `Keys` control, or a slider's keys on a tile of their own). */
@Composable
private fun KeysBand(m: RollModel, label: String, keys: List<Key>, size: ToolsSize, asks: ZoneAsks, id: String, modifier: Modifier = Modifier.fillMaxWidth().height(size.band)) {
    Options(label, keys.map { it.label }, keys.map { "" }, keys.indexOfFirst { it.pressed }, size, asks, id, modifier) { m.press(keys[it].id) }
}

/** An idle effect's band: its reason and, where Prepare changes it, "Prepare again"; a touch elsewhere is refused. */
@Composable
private fun IdleBand(m: RollModel, idle: uniffi.oni_mobile_ffi.Idle, back: String, size: ToolsSize) {
    val haptics = LocalHaptics.current
    Band(size, Modifier.pointerInput(Unit) { detectTapGestures { haptics.refuse() } }) {
        IdleNote(m, idle, back, Modifier.fillMaxWidth())
    }
}

/** The film base asked: its name, Why? at its end, then what to do (the photo armed for it) and Skip saying what it does. */
@Composable
private fun BaseZone(m: RollModel, size: ToolsSize, asks: ZoneAsks) {
    ArmBase(m)
    Line(size, stringResource(R.string.base_tile), headed = false) {
        GlyphKey(Icons.info, stringResource(R.string.flat_why)) { asks.why() }
    }
    Band(size) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(R.string.base_note_short), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
            Button(stringResource(R.string.skip_base), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.skipBase() }
        }
    }
}

/** A hue as the phone's ramps paint it: physical and muted, never the accent. */
internal fun ink(i: Ink): Color = when (i) {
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

/** A slider's place, glided to from the last frame's when `frame`, the photo the tools were laid for, changes. */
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
