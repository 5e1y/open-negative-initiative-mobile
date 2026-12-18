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
import androidx.compose.runtime.DisposableEffect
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
import fr.courtillon.onimobile.ds.StepHand
import fr.courtillon.onimobile.ds.StepKey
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
import fr.courtillon.onimobile.roll.figureOf
import fr.courtillon.onimobile.roll.stepOf
import fr.courtillon.onimobile.roll.id
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit

/** What the zone asks of the editor: a choice's list, the film base's why. */
internal class ZoneAsks(val listed: (String) -> Unit, val why: () -> Unit)

/**
 * The open effect (owner, r23): one line under nothing, upright or on its side: a slider's − track + value ↺, a
 * choice's or a switch's band and ↺, keys, or the idle reason; no name over it (the row says it). Another passes in.
 */
@Composable
internal fun Zone(m: RollModel, effects: List<Effect>, open: Effect?, state: ToolsState, size: ToolsSize, asks: ZoneAsks, modifier: Modifier = Modifier, row: Boolean = false) {
    // Upright the zone passes sideways; on its side the column moves vertically, the newcomer from where it rose or fell.
    val toward = if (!row) { _: String?, _: String? -> state.toward } else { from: String?, to: String? ->
        val a = effects.indexOfFirst { it.key == from }
        val b = effects.indexOfFirst { it.key == to }
        if (a < 0 || b < 0) 0f else ToolsStyle.passShare * sign((b - a).toFloat())
    }
    Pass(open?.key, if (row) modifier.fillMaxSize() else modifier.fillMaxWidth().height(size.zone), toward = toward, vertical = row) { key ->
        val e = effects.firstOrNull { it.key == key }
        Box(
            Modifier.fillMaxSize().then(if (row) Modifier.padding(horizontal = ToolsStyle.sideRowGutter) else Modifier.gutters()),
            contentAlignment = Alignment.Center,
        ) {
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
                    // No effects yet (a restored roll waiting for its engine): a quiet blank in the control's place.
                    null -> if (effects.isEmpty()) Box(Modifier.fillMaxWidth().height(DS.Touch.target).background(DS.Colour.surface, CircleShape).clearAndSetSemantics {})
                    is Effect.Live -> RowLive(m, e.control, state, state.arriving == e.key, asks, keysOnLine = effects.none { it is Effect.KeysOf && it.slider.id == e.key })
                    is Effect.KeysOf -> KeysBand(m, e.slider.label, e.slider.keys, size, asks, e.key, Modifier.weight(1f).fillMaxHeight())
                    is Effect.IdleBlock -> RowIdle(m, e.idle, e.block.controls.first().id())
                    Effect.Base -> RowBase(m, asks)
                    is Effect.Geometry -> GeometryRow(m, e.mirror)
                }
            }
        }
    }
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

/** The name the zone's live region says for `e`. */
@Composable
private fun rowName(e: Effect): String = when (e) {
    is Effect.Live -> e.control.label()
    is Effect.KeysOf -> e.slider.label
    is Effect.IdleBlock -> e.block.name
    Effect.Base -> stringResource(R.string.base_tile)
    is Effect.Geometry -> geometryName(e.mirror)
}

/** One control open: its band weighted, then (a slider) + and its value, then ↺ at the far right. */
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
            val stepper = rememberStepper(m, c)
            StepKey(Icons.minus, stringResource(R.string.effect_less), stepper.able, stepper.hand(-1))
            SliderBand(m, c, state, arriving, Modifier.weight(1f).fillMaxHeight())
            StepKey(Icons.plus, stringResource(R.string.effect_more), stepper.able, stepper.hand(1))
            Figure(c.readout, Modifier.clearAndSetSemantics {})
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

/**
 * − and + on slider `c`: one fine notch a press (the fine readout's last place), each its own undo step; a held key
 * repeats inside one gesture. Taps faster than the engine reads back step on from the last aim.
 */
private class Stepper(val m: RollModel, var c: Control.Slider) {
    var aim: Double? = null
    var aimedAt = 0L
    val able get() = figureOf(c.fine) != null

    private fun next(by: Int, held: Boolean) {
        val now = SystemClock.uptimeMillis()
        val from = aim?.takeIf { now - aimedAt < ToolsStyle.stepAimMs } ?: figureOf(c.fine) ?: return
        val to = from + by * stepOf(c.fine)
        aim = to
        aimedAt = now
        m.enter(c.id, to, held)
    }

    fun hand(by: Int) = object : StepHand {
        override fun tapped() = next(by, held = false)
        override fun held() {
            m.grab()
            next(by, held = true)
        }
        override fun repeated() = next(by, held = true)
        override fun lifted() {
            m.release()
            aim = null
        }
    }
}

@Composable
private fun rememberStepper(m: RollModel, c: Control.Slider): Stepper = remember(m, c.id) { Stepper(m, c) }.also { it.c = c }

/** An idle effect: its reason (and "Prepare again") weighted, 48 of air where ↺ stands; a touch is refused. */
@Composable
private fun RowScope.RowIdle(m: RollModel, idle: uniffi.oni_mobile_ffi.Idle, back: String) {
    val haptics = LocalHaptics.current
    Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) { detectTapGestures { haptics.refuse() } }, contentAlignment = Alignment.CenterStart) {
        IdleNote(m, idle, back, Modifier.fillMaxWidth())
    }
    Spacer(Modifier.width(ToolsStyle.lineGap + DS.Touch.target))
}

/** The film base asked: Why?, what to do (the photo armed for it), Skip saying what it does. */
@Composable
private fun RowBase(m: RollModel, asks: ZoneAsks) {
    ArmBase(m)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
        GlyphKey(Icons.info, stringResource(R.string.flat_why)) { asks.why() }
        Label(stringResource(R.string.base_note_short), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        // Skip while the base is still asked; once picked or skipped, a touch on the photo picks it again.
        if (m.photo?.awaitingBase == true) Button(stringResource(R.string.skip_base), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.skipBase() }
    }
}

/** The photo armed for the base's touch as the question shows: an instruction, not a key, asks for it. */
@Composable
private fun ArmBase(m: RollModel) {
    LaunchedEffect(m.photo?.index, m.basePicked) { m.picking = true }
    DisposableEffect(m) { onDispose { m.picking = false } }
}

/** A slider's key on the zone's line (Auto): a compact neutral key, on while it holds. */
@Composable
private fun LineKey(m: RollModel, k: Key) {
    Button(k.label, size = ButtonSize.SMALL, kind = ButtonKind.NEUTRAL, on = k.pressed) { m.press(k.id) }
}

/** The slider band: the rail, its track traced from rest and its knob glided out when it `arriving`. */
@Composable
private fun SliderBand(m: RollModel, c: Control.Slider, state: ToolsState, arriving: Boolean, modifier: Modifier = Modifier) {
    val said = listOfNotNull(c.readout.lean, c.readout.text()).joinToString(" ")
    val resetWord = stringResource(R.string.effect_reset)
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
