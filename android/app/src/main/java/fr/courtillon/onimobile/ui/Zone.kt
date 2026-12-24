package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints
import fr.courtillon.onimobile.ds.ValueRow
import fr.courtillon.onimobile.ds.BlobFace
import fr.courtillon.onimobile.ds.LocalControlFace
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.shownWorking
import androidx.compose.runtime.mutableIntStateOf
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.settleSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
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
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Figure
import fr.courtillon.onimobile.ds.FigureRole
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Pass
import fr.courtillon.onimobile.ds.Blob
import fr.courtillon.onimobile.ds.Steps
import fr.courtillon.onimobile.ds.nearestStep
import fr.courtillon.onimobile.ds.SliderFill
import fr.courtillon.onimobile.ds.SliderHand
import fr.courtillon.onimobile.ds.StepHand
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.fitsOneRow
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slide
import fr.courtillon.onimobile.roll.KINDS
import fr.courtillon.onimobile.roll.kindName
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.figureOf
import fr.courtillon.onimobile.roll.stepOf
import fr.courtillon.onimobile.roll.id
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Lit
import kotlinx.coroutines.flow.first
import fr.courtillon.onimobile.ds.Wheel
import fr.courtillon.onimobile.ds.TrinilPaths
import fr.courtillon.onimobile.ds.trinilAt

/** What the zone asks of the editor: a choice's list, the film base's why. */
internal fun interface ZoneAsks { fun why() }

/**
 * The open effect (owner, r27): a slider's blob (− value + inside it), a choice's or a switch's band, keys, or the idle
 * reason; no ↺ (a double tap on the track or the block's menu resets). Upright it stands in the row's place, so it says
 * its name; on its side (`row`) its swatch, still ringed beside it, does. Another passes in.
 */
@Composable
internal fun Zone(m: RollModel, effects: List<Effect>, open: Effect?, state: ToolsState, size: ToolsSize, asks: ZoneAsks, modifier: Modifier = Modifier, row: Boolean = false) {
    // Sliders and wheels pass on one face kept, a slider to the next on one blob, its value alone moving (owner, r33).
    val kept = remember { FaceKept() }
    val edge = if (row) ToolsStyle.sideRowGutter else DS.Space.none
    // The room is the zone's own, under the photo on its side, never the window's.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val room = (maxWidth - edge * 2).coerceAtMost(ToolsStyle.sideRowMost)
        val faced = open?.let { it.onBlob() != null || it.wheeled(room) } == true
        if (faced) kept.key = open?.key
        open?.takeIf { it.onBlob() != null }?.let { kept.blob = it.key }
        val real = { k: String? -> if (k == FACE) kept.key else k }
        // Upright the zone passes sideways; on its side the column moves vertically, the newcomer from where it rose or fell.
        val toward = if (!row) { _: String?, _: String? -> state.toward } else { from: String?, to: String? ->
            val a = effects.indexOfFirst { it.key == real(from) }
            val b = effects.indexOfFirst { it.key == real(to) }
            if (a < 0 || b < 0) 0f else ToolsStyle.passShare * sign((b - a).toFloat())
        }
        // Its sliders, wheels, tabs and keys on the swatches' own quiet ground (owner, r33).
        CompositionLocalProvider(LocalControlFace provides ToolsStyle.swatchGround) {
            Pass(if (faced) FACE else open?.key, Modifier.fillMaxSize(), toward = toward, vertical = row) { key ->
                val e = effects.firstOrNull { it.key == real(key) }
                Box(
                    Modifier.fillMaxSize().padding(horizontal = edge),
                    contentAlignment = Alignment.Center,
                ) {
                    val said = e?.let { rowName(it) }.orEmpty()
                    val named = !row && key != FACE && said.isNotEmpty()
                    // The black's tool and the dust's say how in their name's place, their key lit above it naming them: their keys need the line under.
                    val how = when (e) { Effect.Base -> stringResource(R.string.base_note_short); Effect.Dust -> stringResource(R.string.dust_note); else -> said }
                    if (named) FaceName(how, size, Modifier.align(Alignment.TopCenter))
                    Row(
                        Modifier
                            .then(if (named) Modifier.nameClear(size) else Modifier)
                            .widthIn(max = ToolsStyle.sideRowMost)
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .semantics { if (said.isNotEmpty()) { contentDescription = said; liveRegion = LiveRegionMode.Polite } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (key == FACE && e != null && (e.onBlob() != null || e.wheeled(room))) FaceRow(m, e, effects, state, size, asks, state.arriving == e.key, kept, row) else when (e) {
                            // No effects yet (a restored roll waiting for its engine): a quiet blank in the control's place.
                            null -> if (effects.isEmpty() && m.unmeasured == null) Box(Modifier.fillMaxWidth().height(DS.Touch.target).background(DS.Colour.surface, CircleShape).clearAndSetSemantics {})
                            is Effect.Live -> RowLive(m, e.control, asks)
                            is Effect.KeysOf -> KeysBand(m, e.slider.label, e.slider.keys, size, asks, e.key, Modifier.weight(1f).fillMaxHeight())
                            is Effect.IdleBlock -> RowIdle(m, e.idle, e.block.controls.first().id())
                            Effect.Kind -> RowKind(m)
                            Effect.Base -> RowBase(m, asks, open == Effect.Base, noted = row) { laid -> if (laid) state.based(m.loose) else state.dropped(Effect.Base) }
                            Effect.Frame -> RowFrame(m)
                            Effect.Dust -> RowDust(m)
                            // A negative's conversions (ConversionRow), its recipes (LabRow) and a digital photo's films (FilmRow) stand in a row of their own, in this place.
                            Effect.Conversion, Effect.Lab -> Unit
                            Effect.Stock -> if (!triesFilms(m, e)) RowStock(m)
                            is Effect.Geometry -> if (e.mirror) GeometryRow(m, true) else TurnRow(m)
                        }
                    }
                }
            }
        }
    }
}

/** The zone's one key for every effect on the face, and the face's one key for every slider. */
private const val FACE = "\u0000face"
private const val BLOB = "\u0000blob"

/** The effects on the face and on the blob last open, which the kept face and blob stand for while they leave. */
private class FaceKept {
    var key: String? = null
    var blob: String? = null
}

/** Whether `e` turns on the wheel: a slider's keys (Auto), or a choice whose names do not all fit one row of tabs. */
@Composable
private fun Effect.wheeled(room: Dp): Boolean = when (this) {
    is Effect.KeysOf -> true
    is Effect.Live -> (control as? Control.Choice)?.takeIf { it.why() == null }?.let { c -> !fitsOneRow(c.options.map { it.name }, room) } == true
    else -> false
}

/** The slider `e` opens on the blob, live or the frame's angle; none for an idle control. */
private fun Effect.onBlob(): Control.Slider? = when (this) {
    is Effect.Live -> (control as? Control.Slider)?.takeIf { it.why() == null }
    is Effect.Geometry -> angle.takeIf { !mirror }
    else -> null
}

/**
 * A slider or a wheel on the face kept: a slider to the next on one blob, its value traced again from rest; a slider to a
 * wheel handed over on the face, the drum turning in; the face opening from its centre where none lay. Right of a
 * slider its Auto keys or the quarter turn, handed over, its width gliding.
 */
@Composable
private fun RowScope.FaceRow(m: RollModel, e: Effect, effects: List<Effect>, state: ToolsState, size: ToolsSize, asks: ZoneAsks, arriving: Boolean, kept: FaceKept, row: Boolean) {
    val c = e.onBlob()
    Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        // Upright the face has just grown from the effect's swatch: it is there already, as tall as the row.
        val whole = if (row) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
        BlobFace(Modifier.weight(1f).then(if (row) Modifier else Modifier.fillMaxHeight()), opening = arriving && row) {
            Handover(if (c != null) BLOB else e.key, align = Alignment.Center) { k ->
                val f = effects.firstOrNull { it.key == (if (k == BLOB) kept.blob else k) }
                val slider = f?.onBlob()
                val here = state.arriving == f?.key
                when {
                    f == null -> Unit
                    slider != null -> SliderBand(m, slider, state, here, whole) { if (f is Effect.Geometry) m.straightening = it }
                    f is Effect.KeysOf -> KeysBand(m, f.slider.label, f.slider.keys, size, asks, f.key, whole, arriving = here)
                    f is Effect.Live -> (f.control as? Control.Choice)?.let { ch -> ChoiceWheel(m, ch, size, here, whole) }
                }
            }
            if (!row) Handover(rowName(e), Modifier.fillMaxSize(), Alignment.TopCenter) { FaceName(it, size) }
        }
        val beside = e.key.takeIf { c != null && (e is Effect.Geometry || (c.keys.isNotEmpty() && effects.none { it is Effect.KeysOf && it.slider.id == e.key })) }
        Row(Modifier.settleSize(), verticalAlignment = Alignment.CenterVertically) {
            Handover(beside, align = Alignment.CenterStart) { key ->
                val b = effects.firstOrNull { it.key == key }
                if (b != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    if (b is Effect.Geometry) {
                        Spacer(Modifier.width(ToolsStyle.lineGap))
                        TurnKey(m)
                    } else b.onBlob()?.keys?.forEach { k ->
                        Spacer(Modifier.width(ToolsStyle.lineGap))
                        LineKey(m, k)
                    }
                }
            }
        }
    }
}

/** A choice on the wheel, its drum turning in when it is `arriving`. */
@Composable
private fun ChoiceWheel(m: RollModel, c: Control.Choice, size: ToolsSize, arriving: Boolean, modifier: Modifier) {
    Options(m, c.label, c.options.map { it.name }, c.options.map { it.group }, c.options.indexOfFirst { it.key == c.chosen }, size, modifier, wheel = true, arriving = arriving) {
        m.pick(c.id, c.options[it].key)
    }
}

/** The open effect's name at the head of its face, over its value. */
@Composable
private fun FaceName(name: String, size: ToolsSize, modifier: Modifier = Modifier) {
    Label(name, modifier.padding(top = ToolsStyle.nameTop(size, LocalDensity.current.fontScale)).clearAndSetSemantics {}, role = TextRole.CAPTION, tone = Tone.INK2, centred = true)
}

/** Clear of the face's name, and as far from its sides as its corners need. */
@Composable
private fun Modifier.nameClear(size: ToolsSize): Modifier = padding(horizontal = ToolsStyle.faceSide).padding(top = ToolsStyle.nameFoot(size, LocalDensity.current.fontScale))

/** The name the zone says for `e`. */
@Composable
private fun rowName(e: Effect): String = when (e) {
    is Effect.Live -> e.control.label()
    is Effect.KeysOf -> e.slider.label
    is Effect.IdleBlock -> e.block.name
    Effect.Kind -> stringResource(R.string.kind_tile)
    Effect.Base -> stringResource(R.string.base_tile)
    Effect.Frame -> stringResource(R.string.frame_tile)
    Effect.Dust -> stringResource(R.string.dust_tile)
    Effect.Lab -> stringResource(R.string.lab_tile)
    Effect.Conversion -> stringResource(R.string.conversion_tile)
    Effect.Stock -> stringResource(R.string.stock)
    is Effect.Geometry -> geometryName(e.mirror)
}

/** A single photo's type in three tabs, each reading the photo again as that type. */
@Composable
private fun RowScope.RowKind(m: RollModel) {
    val names = KINDS.map { stringResource(kindName(it)) }
    Options(m, stringResource(R.string.kind_tile), names, names, KINDS.indexOf(m.photo?.laidFilm), ToolsStyle.sized(false, 1f), Modifier.weight(1f).fillMaxHeight()) {
        m.chooseLooseFilm(KINDS[it])
    }
}

/** A single photo's film: its canister and name in a value row that opens the stocks of its type. */
@Composable
private fun RowScope.RowStock(m: RollModel) {
    val p = m.photo
    val can: @Composable () -> Unit = {
        CanisterArt(rememberCanister(p?.stock, p?.laidFilm, ToolsStyle.canister), developed = true, Modifier.size(ToolsStyle.canister))
    }
    ValueRow(
        stringResource(R.string.stock),
        p?.stockName ?: stringResource(R.string.choose_stock),
        Modifier.weight(1f),
        enabled = p?.laidFilm != null && !m.busy,
        labelled = false,
        leading = can,
    ) { m.stockShown = true }
}

/** One control open: its band weighted; a slider the blob holding its − value +. */
@Composable
private fun RowScope.RowLive(m: RollModel, c: Control, asks: ZoneAsks) {
    val why = c.why()
    if (why != null) return RowIdle(m, why, c.id())
    val size = ToolsStyle.sized(false, 1f)
    when (c) {
        // On the blob, laid by the zone (BlobRow), its keys (Auto) right of it on its line (owner, r29).
        is Control.Slider -> Unit
        is Control.Choice -> {
            Options(
                m,
                c.label,
                c.options.map { it.name },
                c.options.map { it.group },
                c.options.indexOfFirst { it.key == c.chosen },
                size,
                Modifier.weight(1f).fillMaxHeight(),
            ) { m.choose(c.id, c.options[it].key) }
        }
        is Control.Keys -> KeysBand(m, c.label, c.keys, size, asks, c.id, Modifier.weight(1f).fillMaxHeight())
        // The square stands on a tier of its own (Deck, SideField); on its side, once put away, its keys turn here.
        is Control.Field -> KeysBand(m, c.label, c.keys, size, asks, c.id, Modifier.weight(1f))
    }
}

/**
 * − and + on slider `c`: one step of the shown readout's last place a press, from where the slider stands, so every
 * press changes what is read; a press is one gesture (held, it repeats), one undo step. Faster taps step on from the last aim
 * while the readout stays on that run of steps; a drag, reset or undo elsewhere drops the aim.
 */
private class Stepper(val m: RollModel, var c: Control.Slider) {
    var aim: Double? = null
    var aimedFrom: Double? = null
    var aimedAt = 0L
    val able get() = figureOf(c.readout) != null && figureOf(c.fine) != null
    /** Whether the press began as another photo was opening: its readout is not in, so each step is taken from what the engine holds. */
    private var coming = false

    private fun next(by: Int, held: Boolean) {
        if (coming) {
            aim = null
            m.step(c.id, by, held)
            return
        }
        val now = SystemClock.uptimeMillis()
        val read = figureOf(c.readout) ?: return
        val step = stepOf(c.readout)
        // The readout still on the run of steps (between its start and its aim) keeps the aim; anything else drops it.
        val on = { a: Double, b: Double -> read in min(a, b) - step / 2..max(a, b) + step / 2 }
        val kept = aim?.takeIf { now - aimedAt < ToolsStyle.stepAimMs && on(aimedFrom ?: it, it) }
        if (kept == null) aimedFrom = read
        val to = (kept ?: read) + by * step
        aim = to
        aimedAt = now
        m.enter(c.id, to, held)
    }

    fun hand(by: Int) = object : StepHand {
        override fun tapped() {
            coming = m.askedPhoto != null
            next(by, held = false)
        }
        override fun held() {
            coming = m.askedPhoto != null
            m.grab()
            next(by, held = true)
        }
        override fun repeated() = next(by, held = true)
        override fun lifted() {
            m.release()
        }
    }
}

@Composable
private fun rememberStepper(m: RollModel, c: Control.Slider): Stepper = remember(m, c.id) { Stepper(m, c) }.also { it.c = c }

/** An idle effect: its reason (and "Prepare again") across the line; a touch is refused. */
@Composable
private fun RowScope.RowIdle(m: RollModel, idle: uniffi.oni_mobile_ffi.Idle, back: String) {
    val haptics = LocalHaptics.current
    Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) { detectTapGestures { haptics.refuse() } }, contentAlignment = Alignment.CenterStart) {
        IdleNote(m, idle, back, Modifier.fillMaxWidth())
    }
}

/**
 * The black's point while it is placed: how, where no line over it says so (`noted`), Confirm where it already stands
 * well, and Skip while the film's base is asked; `closed` as soon as the point goes, told whether it was laid. `live` until then.
 */
@Composable
private fun RowBase(m: RollModel, asks: ZoneAsks, live: Boolean, noted: Boolean, closed: (Boolean) -> Unit) {
    val awaiting = m.photo?.awaitingBase == true
    val over by rememberUpdatedState(closed)
    // Put away, its line lingers as the row comes back: the point is laid again only once it is `live` again.
    LaunchedEffect(m.photo?.index, live) {
        if (!live) return@LaunchedEffect
        val before = m.basePicked
        m.placePoint()
        // Never held for the engine: the hand is free as the point goes, the photo following.
        snapshotFlow { m.basePoint }.first { it == null }
        over(m.basePicked != before)
    }
    DisposableEffect(m) { onDispose { m.cancelPoint() } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
        GlyphKey(Icons.info, stringResource(R.string.flat_why)) { asks.why() }
        if (noted) Label(stringResource(R.string.base_note_short), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        else Spacer(Modifier.weight(1f))
        if (awaiting) Button(stringResource(R.string.skip_short), help = stringResource(R.string.skip_base), kind = ButtonKind.QUIET, size = ButtonSize.COMPACT, enabled = !m.basing) {
            m.cancelPoint()
            m.skipBase()
        }
        // Raised off the zone's own ground, the one key here a hand looks for.
        CompositionLocalProvider(LocalControlFace provides DS.Colour.control) {
            Button(stringResource(R.string.base_confirm), help = stringResource(R.string.base_confirm_here), size = ButtonSize.COMPACT) { m.dropPoint() }
        }
    }
}

/** The dust's tool: what is left to take away on the photo, as it is searched and once it is, and the key that takes it all. */
@Composable
private fun RowDust(m: RollModel) {
    val d = m.dusting
    val found = d.found
    val said = when {
        found > 0 -> pluralStringResource(R.plurals.dust_found, found, found)
        d.dust?.found == null -> stringResource(R.string.dust_searching)
        else -> stringResource(if (d.laid > 0) R.string.dust_clean else R.string.dust_none)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
        Handover(said, Modifier.weight(1f), Alignment.CenterStart) { Label(it, role = TextRole.BODY, tone = Tone.INK2) }
        // Raised off the zone's own ground, as the black's Confirm.
        CompositionLocalProvider(LocalControlFace provides DS.Colour.control) {
            Button(stringResource(R.string.dust_all), help = said, size = ButtonSize.COMPACT, enabled = found > 0) { d.clean() }
        }
    }
}

/** The measuring window while it is shown: what is read in it, and Reset, back to the picture found on the scan. */
@Composable
private fun RowFrame(m: RollModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = ToolsStyle.bandKeys, verticalAlignment = Alignment.CenterVertically) {
        Label(stringResource(if (m.loose) R.string.frame_note_alone else R.string.frame_note), Modifier.weight(1f), role = TextRole.CAPTION, tone = Tone.INK2, wrap = true)
        Button(stringResource(R.string.reset), help = stringResource(R.string.window_reset), kind = ButtonKind.NEUTRAL, size = ButtonSize.SMALL) { m.resetWindow() }
    }
}

/** A slider's key on the zone's line (Auto): a compact neutral key, on while it holds. */
@Composable
private fun LineKey(m: RollModel, k: Key) {
    Button(k.label, size = ButtonSize.SMALL, kind = ButtonKind.NEUTRAL, on = k.pressed, working = k.label.takeIf { shownWorking(m.pressing == k.id) }) { m.press(k.id) }
}

/** The slider band: the blob, − value +, its fill traced from rest when it is `arriving`. */
@Composable
private fun SliderBand(m: RollModel, c: Control.Slider, state: ToolsState, arriving: Boolean, modifier: Modifier = Modifier, held: (Boolean) -> Unit = {}) {
    val said = listOfNotNull(c.readout.lean, c.readout.text()).joinToString(" ")
    val resetWord = stringResource(R.string.effect_reset)
    val reduced = reducedMotion()
    val stepper = rememberStepper(m, c)
    if (c.notches.size > 1) return StepsBand(m, c, state, said, modifier, held)
    // The photo this zone was laid for: its change of frame glides the knob to the next one's value.
    val at = glided(c.position, remember(m.blocks) { m.photo?.index?.toInt() }, c.id)
    Blob(
        c.label,
        said,
        at,
        object : SliderHand {
            override fun grab() {
                state.sliding = true
                held(true)
                m.pick(c.id)
                m.grab(Slide.One(c.id, at))
            }
            override fun slide(position: Float) = m.slide(c.id, position)
            override fun release() {
                state.sliding = false
                held(false)
                m.release()
            }
            override fun reset() {
                m.rest(c.id)
            }
        },
        modifier = modifier.semantics {
            customActions = listOfNotNull(
                if (!c.atRest) CustomAccessibilityAction(resetWord) { m.rest(c.id); true } else null,
            ) + c.keys.map { k -> CustomAccessibilityAction(k.label) { m.press(k.id); true } }
        },
        less = stepper.hand(-1),
        more = stepper.hand(1),
        lessHelp = stringResource(R.string.effect_less),
        moreHelp = stringResource(R.string.effect_more),
        lessGlyph = Icons.minus,
        moreGlyph = Icons.plus,
        stepping = stepper.able,
        fill = painted(c.lit),
        rest = c.rest,
        notches = c.notches,
        arriving = arriving && !reduced,
    ) { Figure(c.readout, Modifier.clearAndSetSemantics {}, role = FigureRole.BODY, centred = true) }
}

/** A slider on notches alone (a digital photo's film effects): its steps as dots, − and + a step each. */
@Composable
private fun StepsBand(m: RollModel, c: Control.Slider, state: ToolsState, said: String, modifier: Modifier, held: (Boolean) -> Unit) {
    val steps = remember(c.notches) { c.notches.sorted() }
    val stepper = remember(m, c.id) { NotchStepper(m, c) }.also { it.c = c }
    Steps(
        c.label,
        said,
        c.position,
        steps,
        object : SliderHand {
            override fun grab() {
                state.sliding = true
                held(true)
                m.pick(c.id)
                m.grab()
            }
            override fun slide(position: Float) = m.slide(c.id, position)
            override fun release() {
                state.sliding = false
                held(false)
                m.release()
            }
            override fun reset() {
                m.rest(c.id)
            }
        },
        less = stepper.hand(-1),
        more = stepper.hand(1),
        lessHelp = stringResource(R.string.effect_less),
        moreHelp = stringResource(R.string.effect_more),
        lessGlyph = Icons.minus,
        moreGlyph = Icons.plus,
        modifier = modifier,
        rest = c.rest,
    ) { Figure(c.readout, Modifier.clearAndSetSemantics {}, role = FigureRole.BODY, centred = true) }
}

/**
 * − and + on a notched slider: one notch a press from the one it stands on, held it walks on a notch each repeat; the
 * press is one gesture, one undo step.
 */
private class NotchStepper(val m: RollModel, var c: Control.Slider) {
    private var at: Int? = null
    private var coming = false

    private fun next(by: Int) {
        // The next photo's own notch is not in yet: walked from the one the engine holds.
        if (coming) return m.step(c.id, by, held = true).let {}
        val steps = c.notches.sorted()
        if (steps.size < 2) return
        val from = at ?: nearestStep(steps, c.position)
        val to = (from + by).coerceIn(0, steps.lastIndex)
        at = to
        if (to != from) m.slide(c.id, steps[to])
    }

    fun hand(by: Int) = object : StepHand {
        override fun tapped() {
            coming = m.askedPhoto != null
            m.pick(c.id)
            m.grab()
            next(by)
            m.release()
            at = null
        }
        override fun held() {
            coming = m.askedPhoto != null
            m.pick(c.id)
            m.grab()
            next(by)
        }
        override fun repeated() = next(by)
        override fun lifted() {
            m.release()
            at = null
        }
    }
}

/**
 * Pivoter (owner, r29) with no angle to turn: the key turning the photo a quarter clockwise alone at the end; with one,
 * the blob holds the angle (BlobRow), the framing guides over the photo while the finger turns it.
 */
@Composable
private fun RowScope.TurnRow(m: RollModel) {
    Spacer(Modifier.weight(1f))
    TurnKey(m)
}

/** The key turning the photo a quarter clockwise. */
@Composable
private fun TurnKey(m: RollModel) {
    val turning = LocalTurning.current
    val live = m.unmeasured == null && m.live && m.photo != null
    // Its glyph turns a quarter with each tap, as the photo does.
    var turns by remember { mutableIntStateOf(0) }
    val spin by animateChrome(turns * DS.TurnStyle.quarter)
    GlyphKey(trinilAt(TrinilPaths.ROTATE_90, DS.Touch.glyph), stringResource(R.string.rotate), Modifier.graphicsLayer { rotationZ = spin }, enabled = live) {
        turns++
        turning?.rotate()
    }
}

/**
 * A choice or a row of keys as a band: one row of tabs when every name fits whole, else the wheel (owner, r29); `wheel`
 * always the wheel, as the paper's.
 */
@Composable
private fun Options(m: RollModel, label: String, names: List<String>, groups: List<String>, chosen: Int, size: ToolsSize, modifier: Modifier = Modifier.fillMaxWidth().height(size.band), wheel: Boolean = false, arriving: Boolean = false, picked: (Int) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (!wheel && fitsOneRow(names, maxWidth)) return@BoxWithConstraints Tabs(names, chosen, Modifier.fillMaxWidth(), grab = { m.grab() }, release = { m.release() }, picked = picked)
        val name = names.getOrNull(chosen) ?: stringResource(R.string.keys_by_hand)
        val group = groups.getOrNull(chosen)
        Wheel(
            label,
            names,
            chosen,
            lessHelp = stringResource(R.string.choice_previous),
            moreHelp = stringResource(R.string.choice_next),
            modifier = Modifier.fillMaxWidth().then(if (constraints.hasFixedHeight) Modifier.fillMaxHeight() else Modifier),
            said = listOfNotNull(group?.takeIf { it.isNotBlank() && it != name }, name).joinToString(", "),
            grab = { m.grab() },
            release = { m.release() },
            arriving = arriving,
            picked = picked,
        )
    }
}

/** A row of keys as a band (a `Keys` control, or a slider's keys on a tile of their own). */
@Composable
private fun KeysBand(m: RollModel, label: String, keys: List<Key>, size: ToolsSize, asks: ZoneAsks, id: String, modifier: Modifier = Modifier.fillMaxWidth().height(size.band), arriving: Boolean = false) {
    // Temperature or Tint moved by hand leaves no key pressed: the list then ends on Custom, chosen, on the paper's own
    // wheel (owner, r31, r32).
    val held = keys.indexOfFirst { it.pressed }
    val names = keys.map { it.label } + if (held < 0) listOf(stringResource(R.string.keys_by_hand)) else emptyList()
    Options(m, label, names, names.map { "" }, if (held < 0) keys.size else held, size, modifier, wheel = true, arriving = arriving) { keys.getOrNull(it)?.let { k -> m.turnTo(k.id) } }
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

/** A slider's place, glided to from the last frame's when `frame`, the photo the tools were laid for, changes; anew at each `key`. */
@Composable
internal fun glided(position: Float, frame: Int?, key: Any? = Unit): Float {
    val glide = remember(key) { Glide(position, frame) }
    LaunchedEffect(glide, position, frame) {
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
