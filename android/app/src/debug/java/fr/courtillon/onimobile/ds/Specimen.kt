package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import androidx.compose.ui.platform.LocalConfiguration
import uniffi.oni_mobile_ffi.Readout
import kotlin.math.roundToInt
import fr.courtillon.onimobile.roll.Shown
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.flow.MutableStateFlow
import fr.courtillon.onimobile.ui.decimal

/**
 * The accents the specimen shows: the accent key idle, pressed and on, the accent keycap with its words and at work,
 * the bar's Export, the docked key, and each band's text key.
 */
const val SPECIMEN_ACCENTS = 9

/** A finger held on a control for good: a source that has said `interaction` to whoever listens, and takes no other. */
class Held(interaction: Interaction = PressInteraction.Press(Offset.Zero)) : MutableInteractionSource {
    override val interactions = MutableStateFlow(interaction)
    override suspend fun emit(interaction: Interaction) {}
    override fun tryEmit(interaction: Interaction) = true
}

/** A state's name, small and quiet, over or beside what shows it. */
@Composable
internal fun Name(text: Int, modifier: Modifier = Modifier) = Name(stringResource(text), modifier)

@Composable
internal fun Name(text: String, modifier: Modifier = Modifier) {
    Label(text, modifier, role = TextRole.CAPTION, tone = Tone.TERTIARY)
}

/** The material a shelf shows, said with what it means; a group is a step of the surfaces, no material. */
private fun meaning(material: DS.Material?): Int = when (material) {
    DS.Material.KEYCAP -> R.string.specimen_capped
    DS.Material.HOLLOW -> R.string.specimen_hollowed
    DS.Material.VEIL -> R.string.specimen_veiled
    null -> R.string.specimen_step
}

/** A shelf of the specimen: its name and its material's meaning, if it has one shown, then what it shows. */
@Composable
internal fun Shelf(title: Int, material: DS.Material?, shown: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(title), role = TextRole.HEADING)
            if (shown) Name(meaning(material))
        }
        content()
    }
}

private val keyStates = listOf(R.string.specimen_idle, R.string.specimen_pressed, R.string.specimen_disabled, R.string.specimen_on, R.string.specimen_sunk)

/** Every key's kind in every state, the bar's glyph key, then the keycaps with their words a screen commits with. */
@Composable
private fun Keys() {
    val cell = DS.Touch.target + DS.Space.s
    val name = Modifier.width(DS.Touch.target * 2 - DS.Space.m)
    Shelf(R.string.specimen_keys, DS.Material.KEYCAP) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Box(name)
            for (s in keyStates) Box(Modifier.width(cell), contentAlignment = Alignment.Center) { Name(s, Modifier.wrapContentWidth(unbounded = true)) }
        }
        val kinds = listOf(
            ButtonKind.ACCENT to R.string.specimen_accent, ButtonKind.KEYCAP to R.string.specimen_keycap, ButtonKind.PLAIN to R.string.specimen_plain,
            ButtonKind.AWAITED to R.string.specimen_awaited, ButtonKind.DESTRUCTIVE to R.string.specimen_destructive,
        )
        for ((kind, called) in kinds) Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Name(called, name)
            val help = stringResource(called)
            val key = @Composable { enabled: Boolean, on: Boolean, sunk: Boolean, held: Boolean ->
                Box(Modifier.width(cell), contentAlignment = Alignment.Center) {
                    val touch = remember(held) { if (held) Held() else MutableInteractionSource() }
                    Button("", icon = Icons.share, help = help, kind = kind, enabled = enabled, on = on, sunk = sunk, interaction = touch) {}
                }
            }
            key(true, false, false, false)
            key(true, false, false, true)
            key(false, false, false, false)
            key(true, true, false, false)
            key(true, false, true, false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Name(R.string.specimen_glyph, name)
            val help = stringResource(R.string.undo)
            val key = @Composable { enabled: Boolean, held: Boolean ->
                Box(Modifier.width(cell), contentAlignment = Alignment.Center) {
                    IconButton(Icons.undo, help, enabled = enabled, interaction = remember(held) { if (held) Held() else MutableInteractionSource() }) {}
                }
            }
            key(true, false)
            key(true, true)
            key(false, false)
        }
        // A quiet key at rest, bare words, and under a finger, sunk in the tabs' hollow.
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Name(R.string.specimen_quiet, name)
            Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET) {}
            Button(stringResource(R.string.stop), icon = Icons.cross, kind = ButtonKind.QUIET, interaction = remember { Held() }) {}
        }
        KeyPlate(Modifier.fillMaxWidth().padding(top = DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) {}
            Button(stringResource(R.string.export), Modifier.weight(1f), kind = ButtonKind.ACCENT) {}
        }
        Name(R.string.specimen_working)
        Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth(), icon = Icons.chevronRight, iconAfter = true, kind = ButtonKind.ACCENT, working = stringResource(R.string.continue_step)) {}
    }
}

/** The editor's bar at rest and with both its sheets open, then the Settings toggle held still at three depths. */
@Composable
private fun BarShelf() {
    Shelf(R.string.specimen_bar, null, shown = false) {
        Name(R.string.specimen_rest)
        SpecimenBar(lit = false)
        Name(R.string.specimen_on)
        SpecimenBar(lit = true)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Name(R.string.specimen_toggle, Modifier.width(DS.Touch.target * 2 - DS.Space.m))
            val help = stringResource(R.string.settings)
            val (lit, unlit) = stringResource(R.string.panel_open) to stringResource(R.string.panel_closed)
            for ((depth, state) in listOf(0f to R.string.specimen_idle, 0.5f to R.string.specimen_half, 1f to R.string.specimen_on)) {
                Column(Modifier.width(DS.Touch.target + DS.Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToggleKey(depth == 1f, help, lit, unlit, ToggleGlyph.Sliders, Modifier.size(DS.Touch.target), depth = depth) {}
                    Name(state, Modifier.wrapContentWidth(unbounded = true))
                }
            }
        }
    }
}

/**
 * The editor's bar across the shelf as `chrome` lays it, Back's ink and Export's face as far in from its ends; `lit`,
 * Settings lit and Export sunk, as with their sheets open.
 */
@Composable
private fun SpecimenBar(lit: Boolean) {
    val bar = DS.BarStyle
    val (open, closed) = stringResource(R.string.panel_open) to stringResource(R.string.panel_closed)
    ChromeKeys(
        Orientation.Horizontal,
        listOf(
            listOf { IconButton(Icons.arrowLeft, stringResource(R.string.back)) {} },
            listOf({ IconButton(Icons.undo, stringResource(R.string.undo)) {} }, { IconButton(Icons.redo, stringResource(R.string.redo), enabled = false) {} }),
            listOf({ IconButton(Icons.rotate, stringResource(R.string.rotate)) {} }, { IconButton(Icons.mirror, stringResource(R.string.mirror)) {} }),
            listOf { ToggleKey(lit, stringResource(R.string.settings), open, closed, ToggleGlyph.Sliders) {} },
        ),
        { worded ->
            val word = stringResource(R.string.export)
            Button(if (worded) word else "", help = word, icon = Icons.share, size = ButtonSize.BAR, kind = ButtonKind.ACCENT, sunk = lit) {}
        },
        stringResource(R.string.export),
        (bar.key - bar.backInk) / 2,
        (bar.key - bar.export) / 2,
        Modifier.fillMaxWidth(),
    )
}

@Composable
private fun TabsShelf() {
    val names = listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll))
    Shelf(R.string.specimen_tabs, DS.Material.HOLLOW) {
        val states = listOf(
            Triple(R.string.specimen_none_chosen, -1, true), Triple(R.string.specimen_first, 0, true),
            Triple(R.string.specimen_last, 1, true), Triple(R.string.specimen_disabled, 0, false),
        )
        for ((state, chosen, enabled) in states) {
            Name(state)
            Tabs(names, chosen, enabled = enabled) {}
        }
    }
}

@Composable
private fun Switches() {
    Shelf(R.string.specimen_switch, DS.Material.HOLLOW) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Column(Modifier.weight(1f)) {
                Switch(stringResource(R.string.specimen_off), false) {}
                Switch(stringResource(R.string.specimen_on), true) {}
                Switch(stringResource(R.string.specimen_half), null) {}
            }
            Column(Modifier.weight(1f)) {
                Switch(stringResource(R.string.specimen_pressed), false, interaction = remember { Held() }) {}
                Switch(stringResource(R.string.specimen_disabled), true, enabled = false) {}
            }
        }
    }
}

/** A slider no hand holds. */
private object Still : SliderHand {
    override fun grab() {}
    override fun slide(position: Float) {}
    override fun release() {}
    override fun reset() {}
}

@Composable
private fun Sliders() {
    Shelf(R.string.specimen_slider, DS.Material.HOLLOW) {
        val widest = stringResource(R.string.specimen_widest)
        val zero = readout(stringResource(R.string.specimen_zero), EV, widest, atRest = true)
        val plus = readout(stringResource(R.string.specimen_plus), EV, widest)
        // A bipolar slider leans to an end, the engine's word before its bare figure.
        val cold = readout(stringResource(R.string.specimen_minus), widest = widest, lean = stringResource(R.string.specimen_cold))
        Slider(stringResource(R.string.specimen_rest), zero, zero.value, 0.5f, Still, rest = 0.5f)
        Slider(stringResource(R.string.specimen_turned), plus, plus.value, 0.62f, Still, rest = 0.5f, turned = true)
        Slider(
            stringResource(R.string.specimen_bipolar), cold, cold.value, 0.38f, Still,
            fill = SliderFill.Bipolar(DS.Ramp.blue, DS.Ramp.yellow), rest = 0.5f,
        )
        Slider(stringResource(R.string.specimen_disabled), zero, zero.value, 0.5f, Still, enabled = false, rest = 0.5f)
    }
}

@Composable
private fun ValueRows() {
    val title = stringResource(R.string.stock)
    val value = stringResource(R.string.specimen_stock_value)
    Shelf(R.string.specimen_value_row, DS.Material.HOLLOW) {
        Name(R.string.specimen_idle)
        ValueRow(title, value) {}
        Name(R.string.specimen_pressed)
        ValueRow(title, value, interaction = remember { Held() }) {}
        Name(R.string.specimen_disabled)
        ValueRow(title, value, enabled = false) {}
    }
}

/** Bare hollows: a control's at depth 1, a tray's at depth 0.5. */
@Composable
private fun Hollows() {
    Shelf(R.string.specimen_hollow, DS.Material.HOLLOW) {
        Name(R.string.specimen_depth_one)
        Box(Modifier.fillMaxWidth().height(DS.Touch.target).hollow(DS.Touch.target / 2, style = DS.HollowStyle.control))
        Name(R.string.specimen_depth_half)
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).hollow(DS.GroupStyle.radius, style = DS.HollowStyle.tray))
    }
}

/** A negative's stand-in for the film: its warm base, a frame a shade apart from the last. */
private fun negative(i: Int): ImageBitmap {
    val image = ImageBitmap(DS.FilmStyle.frameWidth.value.toInt(), DS.FilmStyle.frameHeight.value.toInt())
    val paint = Paint().apply { color = lerp(DS.Ramp.yellow, DS.Ramp.red, i / 6f) }
    Canvas(image).drawRect(0f, 0f, image.width.toFloat(), image.height.toFloat(), paint)
    return image
}

/** The film as Prepare fills it: a frame landed, one left out of the vote, the flat-field the gauge jumps, one pending. */
@Composable
private fun FilmShelf() {
    val landed = remember { (0 until 2).associateWith { Shown(it, negative(it), it != 1) } }
    Shelf(R.string.specimen_film, null, shown = false) {
        Name(R.string.specimen_film_note)
        for (colour in listOf(true, false)) {
            FilmStrip(4, 2, { landed[it] }, colour = colour, scroll = remember { FilmScroll() }, description = "", pad = DS.Space.xxs)
        }
    }
}

/** A stand-in for a negative's warm base under a float. */
private val photo = Brush.linearGradient(listOf(DS.Ramp.yellow, DS.Ramp.red, DS.Colour.ground))

/** A veil as a sheet on the ground, and as a small float over a photo. */
@Composable
private fun Veils() {
    Shelf(R.string.specimen_veil, DS.Material.VEIL) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_sheet)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).veil(DS.SheetStyle.radius, float = false).padding(DS.Space.m)) {
                    Label(stringResource(R.string.settings), role = TextRole.Z_TITLE)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_float)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).background(photo), contentAlignment = Alignment.Center) {
                    Box(Modifier.veil(DS.Corner.card, over = true).padding(horizontal = DS.Space.m, vertical = DS.Space.s)) {
                        Figure(readout(stringResource(R.string.specimen_plus), EV, stringResource(R.string.specimen_widest)))
                    }
                }
            }
        }
    }
}

/** The readout's capsule over a photo: a rail's hues muted save round its knob, and a bare switch, of one height. */
@Composable
private fun Readouts() {
    Shelf(R.string.specimen_readout, DS.Material.VEIL) {
        Column(
            Modifier.fillMaxWidth().background(photo).padding(DS.Space.m),
            verticalArrangement = Arrangement.spacedBy(DS.Space.m),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ReadoutCapsule(stringResource(R.string.specimen_bipolar), stringResource(R.string.specimen_minus), Modifier.fillMaxWidth()) {
                Rail(
                    null, null, 0.31f, Still, Modifier.fillMaxWidth(), fill = SliderFill.Bipolar(DS.Ramp.blue, DS.Ramp.yellow), rest = 0.5f,
                    turned = true, chroma = DS.ReadoutStyle.chroma, reveal = DS.ReadoutStyle.reveal, tall = DS.ReadoutStyle.control,
                )
            }
            ReadoutCapsule(stringResource(R.string.specimen_switch), stringResource(R.string.specimen_lit), Modifier.fillMaxWidth()) {
                Switch(true, Modifier.fillMaxWidth()) {}
            }
        }
    }
}

/** A step's head: Back as a chevron at the start, the step's place in the flow on its line. */
@Composable
private fun StepHeaders() {
    Shelf(R.string.specimen_step_header, null, shown = false) {
        StepHeader(1, 2, {})
    }
}

/** The one sheet, risen and laid in place: its handle, its title and ×, a few rows of what it holds. */
@Composable
private fun SheetShelf() {
    Shelf(R.string.specimen_sheet_shelf, DS.Material.VEIL) {
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 6)) {
            Sheet(true, stringResource(R.string.stock), {}) {
                for (row in listOf(R.string.specimen_first, R.string.specimen_last)) Box(
                    Modifier.fillMaxWidth().height(DS.SheetStyle.row).padding(horizontal = DS.SheetStyle.gutter),
                    contentAlignment = Alignment.CenterStart,
                ) { Label(stringResource(row), role = TextRole.BODY) }
            }
        }
    }
}

/** The carousel's rows: one at rest, one changed on this frame with its dot, and one lit in the lens. */
@Composable
private fun DialRows() {
    Shelf(R.string.specimen_dial_rows, DS.Material.KEYCAP) {
        Column(Modifier.widthIn(max = DS.DialStyle.width).fillMaxWidth()) {
            val name = stringResource(R.string.specimen_bipolar)
            val value = stringResource(R.string.specimen_minus)
            DialRow(name, value, dialFaces(idle = false, departed = false), lit = false, departed = false, off = { -1f })
            Box(Modifier.fillMaxWidth().height(DS.DialStyle.lens).drawBehind { cap(DS.Colour.lens, Offset.Zero, size, size.height / 2) }, contentAlignment = Alignment.Center) {
                DialRow(name, value, dialFaces(idle = false, departed = true), lit = true, departed = true, off = { 0f })
            }
            DialRow(name, value, dialFaces(idle = false, departed = true), lit = false, departed = true, off = { 1f })
        }
    }
}

/** A question on the card's chrome over the ground it dims, its keys stacked, laid in place as the shots lay it. */
@Composable
private fun DialogShelf() {
    Shelf(R.string.specimen_dialog, DS.Material.VEIL) {
        Box(Modifier.height(IntrinsicSize.Min)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                Dialog(stringResource(R.string.not_measured), stringResource(R.string.not_measured_note), {}) {
                    Key(stringResource(R.string.prepare_again)) {}
                    Key(stringResource(R.string.close)) {}
                }
            }
        }
        // The quiet key a card offers beside its blue, its words in grey.
        TextKey(stringResource(R.string.share_log), icon = Icons.share) {}
    }
}

/** A passing fact's capsule, the engine's words under Details, then a fault's card over the ground it dims, laid in place. */
@Composable
private fun NoticeShelf() {
    Shelf(R.string.specimen_notice, DS.Material.VEIL) {
        NoticeCapsule(stringResource(R.string.notice_base_set), Icons.check, null, {}, {})
        Details(stringResource(R.string.specimen_reason), open = true)
        Box(Modifier.height(IntrinsicSize.Min)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                TroubleCard(
                    stringResource(R.string.trouble_other_title),
                    stringResource(R.string.trouble_other_kept),
                    stringResource(R.string.specimen_reason),
                    null,
                    {},
                    {},
                    onShare = {},
                )
            }
        }
    }
}

/** A row's keys said beside its name, let go and pressed, and the key that brings a value back on its rest. */
@Composable
private fun Chips() {
    Shelf(R.string.specimen_chips, DS.Material.HOLLOW) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Chip(stringResource(R.string.specimen_idle), false)
            Chip(stringResource(R.string.specimen_pressed), true)
            ResetKey(true, stringResource(R.string.specimen_rest)) {}
        }
    }
}

/** One choice among names of any length: one taken, one moved since it was laid, none to take. */
@Composable
private fun ChoiceRows() {
    val names = listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll), stringResource(R.string.specimen_half))
    Shelf(R.string.specimen_choice, DS.Material.HOLLOW) {
        Name(R.string.specimen_first)
        ChoiceRow(names, 0) {}
        Name(R.string.specimen_departed)
        ChoiceRow(names, 1, departed = true) {}
        Name(R.string.specimen_disabled)
        ChoiceRow(names, 0, enabled = false) {}
    }
}

/** The picker over the photo's foot: a name in its well, then the well empty before the first. */
@Composable
private fun OptionRails() {
    val names = listOf(stringResource(R.string.specimen_off), stringResource(R.string.specimen_on), stringResource(R.string.specimen_half))
    Shelf(R.string.specimen_picker, DS.Material.HOLLOW) {
        Name(R.string.specimen_first)
        OptionRail(names, 0, { 0f }, { 0f }, true, {})
        Name(R.string.specimen_none_chosen)
        OptionRail(names, -1, { 0f }, { 0f }, true, {})
    }
}

/** A value's figures as a counter turns them, and a film counter's, its leading zeros faint. */
@Composable
private fun Counters() {
    Shelf(R.string.specimen_counters, null, shown = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.l), verticalAlignment = Alignment.CenterVertically) {
            Odometer(stringResource(R.string.specimen_plus), textStyle(TextRole.CAPTION))
            RollingDigits(12, 3, textStyle(TextRole.CAPTION), DS.State.disabled, idle = false)
        }
    }
}

/** A key's menu, laid in place above the key it rises from. */
@Composable
private fun MenuShelf() {
    Shelf(R.string.specimen_menu, null, shown = false) {
        Box(Modifier.fillMaxWidth().padding(top = MenuStyle.row * 2 + MenuStyle.gap).height(DS.Touch.target)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                Menu({}) {
                    MenuRow(stringResource(R.string.share_tiffs)) {}
                    MenuRow(stringResource(R.string.share_as_jpeg)) {}
                }
            }
        }
    }
}
/** A group on the ground, raised a step, and on a sheet, lifted a step. */
@Composable
private fun Groups() {
    val rows = @Composable { on: Int ->
        Label(stringResource(R.string.specimen_rows))
        Name(on)
    }
    Shelf(R.string.specimen_group, null) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Group(Ground.GROUND, Modifier.weight(1f)) { rows(R.string.specimen_on_ground) }
            Box(Modifier.weight(1f).veil(DS.SheetStyle.radius, float = false).padding(DS.Space.m)) {
                Group(Ground.RAISED) { rows(R.string.specimen_on_sheet) }
            }
        }
    }
}

@Composable
private fun TextFields() {
    val roll = stringResource(R.string.specimen_roll)
    Shelf(R.string.specimen_text_field, null, shown = false) {
        Name(R.string.specimen_idle)
        TextField("", roll) {}
        Name(R.string.specimen_focused)
        TextField(stringResource(R.string.specimen_typed), roll, interaction = remember { Held(FocusInteraction.Focus()) }) {}
        Name(R.string.specimen_disabled)
        TextField(stringResource(R.string.specimen_typed), roll, enabled = false) {}
    }
}

@Composable
private fun ProgressShelf() {
    Shelf(R.string.specimen_progress, null, shown = false) {
        Name(R.string.specimen_known)
        Progress(0.4f)
        Name(R.string.specimen_unknown)
        Progress(null)
        StatusLine(stringResource(R.string.specimen_waiting), lit = false)
        StatusLine(stringResource(R.string.specimen_ready), lit = true)
    }
}

/** A key held to act: at rest, then half held, its darker face swept halfway inside its one shape. */
@Composable
private fun HoldShelf() {
    Shelf(R.string.specimen_hold_key, DS.Material.KEYCAP) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            HoldKey(stringResource(R.string.stop), stringResource(R.string.hold_to_stop), Modifier.weight(1f)) {}
            HoldKey(stringResource(R.string.stop), stringResource(R.string.hold_to_stop), Modifier.weight(1f), shown = 0.5f) {}
        }
    }
}

/** A block's head folded and open, then sections on air: a single control bare, rows in a group. */
@Composable
private fun Blocks() {
    val title = stringResource(R.string.specimen_block)
    Shelf(R.string.specimen_blocks, null, shown = false) {
        BlockHead(title, open = false, folded = {})
        BlockHead(title, open = true, folded = {})
        // The panel's end: a row that does one thing, at rest, under the finger and refused.
        Group {
            ActionRow(stringResource(R.string.reset_all), stringResource(R.string.reset_note), Icons.restore) {}
            ActionRow(stringResource(R.string.prepare_again), stringResource(R.string.prepare_again_note), Icons.chevronRight, interaction = Held()) {}
            ActionRow(stringResource(R.string.reset_all), stringResource(R.string.reset_none), Icons.restore, enabled = false) {}
        }
        Stack(Modifier.fillMaxWidth()) {
            Section(title) { Note(stringResource(R.string.not_measured_note)) }
            Section(title, rows = true) {
                Label(stringResource(R.string.specimen_rows))
                Label(stringResource(R.string.specimen_rows))
            }
        }
    }
}

/** A screen's head, then a sheet risen with its close keycap, body and foot, and a lazy one with its actions. */
@Composable
private fun Sheets() {
    val block = stringResource(R.string.specimen_block)
    Shelf(R.string.specimen_sheets, DS.Material.VEIL) {
        Head(stringResource(R.string.step_of, 1, 2), stringResource(R.string.prepare_title))
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 8)) {
            Sheet(
                stringResource(R.string.export),
                Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                closed = {},
                foot = { Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.KEYCAP) {} },
            ) {
                Note(stringResource(R.string.export_footer), Modifier.part(Part.CONTROL))
                Section(stringResource(R.string.format)) { Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 0) {} }
            }
        }
        // A floating card held by its handle, its title cut in its middle, a line cut from its start.
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 4)) {
            Sheet(
                stringResource(R.string.specimen_long_roll),
                Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                kind = SheetKind.FLOATING,
                closed = {},
                handle = true,
            ) {
                Note(stringResource(R.string.export_footer), Modifier.part(Part.CONTROL))
                // A path cut from its start, so its end, the folder itself, stays.
                CutLine(stringResource(R.string.specimen_long_roll), textStyle(TextRole.CAPTION), Modifier.part(Part.CONTROL), start = true)
            }
        }
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 5)) {
            LazySheet(
                stringResource(R.string.settings),
                Modifier.fillMaxSize(),
                kind = SheetKind.SIDE,
                closed = {},
                subtitle = stringResource(R.string.settings_meta, 12, 36, stringResource(R.string.specimen_stock_value)),
            ) {
                items(3) { BlockHead(block, open = false, folded = {}) }
            }
        }
    }
}

@Composable
private fun Marks() {
    Shelf(R.string.specimen_marks, null, shown = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m), verticalAlignment = Alignment.CenterVertically) {
            Tag(stringResource(R.string.tag_before))
            Tag(stringResource(R.string.percent, 100), figure = true)
            Lamp(true)
            Name(R.string.specimen_lit)
            Lamp(false)
            Name(R.string.specimen_dark)
            Print(stringResource(R.string.strip_count, 12, 36))
        }
        WarningBand(stringResource(R.string.last_run_ended))
        // The strip's work marks, each in its band: retouched, exported, changed since.
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m), verticalAlignment = Alignment.CenterVertically) {
            for (work in listOf(Work.EDITED, Work.CURRENT, Work.STALE)) Box(Modifier.size(DS.StripStyle.markBand).workMark(work))
        }
    }
}

/** The photo's lessons in the notice's veil: a slide to learn, one learnt; the ghost fingertip over the photo. */
@Composable
private fun Lessons() {
    Shelf(R.string.specimen_lessons, DS.Material.VEIL) {
        val walk = stringResource(R.string.lesson_walk)
        val walkSaid = stringResource(R.string.lesson_walk_said)
        Lesson(walk, walkSaid, Icons.slideVertical)
        Lesson(walk, walkSaid, Icons.slideVertical, checked = true)
        Box(Modifier.width(DS.Touch.target).height(DS.Touch.target).drawBehind { ghost(center, 1f) })
    }
}

/** The eight words with their names, in the order the grammar lists them. */
private val words = listOf(
    Word.TICK to R.string.specimen_tick, Word.CHAPTER to R.string.specimen_chapter, Word.EDGE to R.string.specimen_edge,
    Word.REST to R.string.specimen_rest_word, Word.LAND to R.string.specimen_land, Word.HOLD to R.string.specimen_hold,
    Word.COMMIT to R.string.specimen_commit, Word.REFUSE to R.string.specimen_refuse,
)

/** The haptic vocabulary, a keycap a word: a tap says its word alone, the key's own press muted. */
@Composable
private fun HapticsShelf() {
    val haptics = LocalHaptics.current
    val muted = remember(haptics) { Grammar({ _, _ -> }, haptics::now) { _, _ -> } }
    Shelf(R.string.specimen_haptics, null, shown = false) {
        Name(R.string.specimen_haptics_note)
        for (row in words.chunked(words.size / 2)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DS.CapStyle.gap)) {
            CompositionLocalProvider(LocalHaptics provides muted) {
                for ((word, name) in row) Button(stringResource(name), Modifier.weight(1f), kind = ButtonKind.KEYCAP, size = ButtonSize.SMALL) { haptics.play(word) }
            }
        }
    }
}

/** How long the springs' plots run, past SETTLE's and TRAVEL's settling, and the step their curves are sampled at, in ms. */
private const val SPRING_SPAN = 800L
private const val SAMPLE = 4L

/** Where a share lies across a plot `tall` high: 0 near its foot, 1 near its head, room above for an overshoot. */
private fun rise(v: Float, tall: Float, pad: Float): Float {
    val (low, high) = -0.05f to 1.2f
    return pad + (tall - 2 * pad) * (1f - (v - low) / (high - low))
}

/** A spring's answer from 0 to 1 over the first 800 ms, the start and end levels, a tick each 100 ms, one where it settles. */
@Composable
private fun SpringPlot(named: Motion.Named) {
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(DS.Touch.target * 3)) {
            Label(named.name, role = TextRole.CAPTION, tone = Tone.SECONDARY)
            val spring = stringResource(R.string.specimen_spring, decimal(named.damping.toDouble(), 2), decimal(named.stiffness.toDouble(), 0))
            Label(spring, role = TextRole.CAPTION, tone = Tone.TERTIARY)
            Label(stringResource(R.string.specimen_ms, decimal(named.ms.toDouble(), 0)), role = TextRole.CAPTION, tone = Tone.TERTIARY)
        }
        Canvas(Modifier.weight(1f).height(DS.Touch.target + DS.Space.m)) {
            val line = DS.Stroke.hairline.toPx()
            val pad = DS.Space.xs.toPx()
            val x = { t: Long -> size.width * t / SPRING_SPAN }
            for (level in listOf(0f, 1f)) {
                val y = rise(level, size.height, pad)
                drawLine(DS.Colour.separator, Offset(0f, y), Offset(size.width, y), line)
            }
            val foot = rise(0f, size.height, pad)
            for (t in 100L until SPRING_SPAN step 100L) {
                drawLine(DS.Colour.separator, Offset(x(t), foot), Offset(x(t), foot - DS.Space.xs.toPx()), line)
            }
            if (named.ms <= SPRING_SPAN) {
                drawLine(DS.Ink.tertiary, Offset(x(named.ms.toLong()), foot), Offset(x(named.ms.toLong()), rise(1f, size.height, pad)), line)
            }
            val curve = Path()
            for (t in 0L..SPRING_SPAN step SAMPLE) {
                val y = rise(named.at(t), size.height, pad)
                if (t == 0L) curve.moveTo(x(t), y) else curve.lineTo(x(t), y)
            }
            drawPath(curve, DS.Ink.primary, style = Stroke(DS.Stroke.emphasis.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A count among many, the frame unreadable, and a roll of one photo, its keys gone but their room kept. */
@Composable
private fun FrameCounters() {
    Shelf(R.string.specimen_counter, null, shown = false) {
        Counter(7, 23, stringResource(R.string.raw_preview), {})
        Counter(12, 36, stringResource(R.string.unreadable_frame), {})
        Counter(1, 1, stringResource(R.string.raw_preview), {})
    }
}

/** The window step's pieces alone, for their own picture: its counter. */
@Composable
fun WindowSpecimen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(DS.Touch.edge), verticalArrangement = Arrangement.spacedBy(DS.Space.l)) {
        FrameCounters()
    }
}

/** Two panes: the film held on the left, the column on the right, its head, its body and its key at the foot. */
@Composable
private fun Panes() {
    Shelf(R.string.specimen_panes, null) {
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 5)) {
            TwoPane(
                film = { Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON) },
                column = {
                    PaneColumn(
                        head = { Label(stringResource(R.string.prepare_title), Modifier.gutters(), role = TextRole.Z_SCREEN) },
                        foot = { Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth().gutters(), kind = ButtonKind.PLAIN) {} },
                    ) { Label(stringResource(R.string.film_type), Modifier.gutters(), role = TextRole.CAPTION, tone = Tone.SECONDARY) }
                },
            )
        }
    }
}

/** The type roles in the order of their size, each with its name and size, and the sample it is shown in. */
private val roles = listOf(
    TextRole.MICRO to R.string.specimen_micro, TextRole.PRINT to R.string.specimen_print, TextRole.CAPTION to R.string.specimen_caption,
    TextRole.BODY to R.string.specimen_body, TextRole.KEY to R.string.specimen_key, TextRole.HEADING to R.string.specimen_heading,
    TextRole.Z_TITLE to R.string.specimen_z_title, TextRole.Z_SCREEN to R.string.specimen_z_screen,
    TextRole.Z_FIGURE to R.string.specimen_z_figure, TextRole.MARK to R.string.specimen_mark,
)

/** Every role named and sized beside a sample set in it, the masthead, then figures stacked on one right edge. */
@Composable
private fun TypeShelf() {
    Shelf(R.string.specimen_type, null, shown = false) {
        for ((role, name) in roles) Row(verticalAlignment = Alignment.CenterVertically) {
            val t = token(role)
            val sized = stringResource(R.string.specimen_role, stringResource(name), t.fontSize.value.roundToInt(), t.lineHeight.value.roundToInt())
            Name(sized, Modifier.width(DS.Touch.target * 2 + DS.Space.l + DS.Space.s))
            // A tag is written in capitals by its source, as the photo's are.
            val sample = when (role) {
                TextRole.MICRO -> R.string.tag_before
                TextRole.MARK -> R.string.specimen_mark_sample
                TextRole.Z_FIGURE -> R.string.specimen_figure_sample
                else -> R.string.specimen_type_sample
            }
            Label(stringResource(sample), Modifier.weight(1f), role = role, caps = role == TextRole.MICRO)
        }
        Masthead(stringResource(R.string.tagline), compact = true)
        FigureColumn()
    }
}

/** A readout as the engine sets it: its unit spaced as the language spaces it, `widest` the box it is given. */
@Composable
fun readout(value: String, unit: String = "", widest: String = value, atRest: Boolean = false, lean: String? = null): Readout {
    // English holds its percent to the figure, French spaces it, as the engine does.
    val french = LocalConfiguration.current.locales[0].language == "fr"
    return Readout(lean, value, unit, unit.isNotEmpty() && (unit != PERCENT || french), widest, atRest)
}

private const val EV = "EV"
private const val PERCENT = "%"

/** The readouts of a carousel's column, every sign and width at and off their rest: their right edges stand in a line. */
@Composable
fun figureColumn(): List<Readout> = listOf(
    readout("\u221236", PERCENT, "\u2212100"),
    readout("\u22129", PERCENT, "\u2212100"),
    readout("0", PERCENT, "\u2212100", atRest = true),
    readout(stringResource(R.string.specimen_figure_plus), EV, stringResource(R.string.specimen_widest)),
    readout("+12", PERCENT, "\u2212100"),
    readout("100", PERCENT, "100"),
)

@Composable
fun FigureColumn(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        for (r in figureColumn()) Figure(r)
    }
}

/** A run as a bar as long as it lasts on a scale of `span` ms, filled under its easing, its line along the top. */
@Composable
private fun RunBar(named: Motion.Named, span: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
        Label(
            stringResource(R.string.specimen_run, named.name, decimal(named.ms.toDouble(), 0)),
            Modifier.width(DS.Touch.target * 3),
            role = TextRole.CAPTION,
            tone = Tone.SECONDARY,
        )
        Canvas(Modifier.weight(1f).height(DS.Space.l)) {
            val line = DS.Stroke.hairline.toPx()
            drawLine(DS.Colour.separator, Offset(0f, size.height - line / 2), Offset(size.width, size.height - line / 2), line)
            val long = size.width * named.ms / span
            val top = Path()
            val under = Path().apply { moveTo(0f, size.height) }
            for (t in 0L..named.ms.toLong() step SAMPLE) {
                val at = Offset(long * t / named.ms, size.height * (1f - named.at(t)))
                if (t == 0L) top.moveTo(at.x, at.y) else top.lineTo(at.x, at.y)
                under.lineTo(at.x, at.y)
            }
            under.lineTo(long, 0f)
            under.lineTo(long, size.height)
            under.close()
            drawPath(under, DS.Colour.track)
            top.lineTo(long, 0f)
            drawPath(top, DS.Ink.primary, style = Stroke(DS.Stroke.emphasis.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The motion verbs' named springs and runs, each drawn from its own spec, so a curve can be held to its table. */
@Composable
private fun MotionShelf() {
    Shelf(R.string.specimen_motion, null, shown = false) {
        Name(R.string.specimen_springs)
        for (spring in Motion.springs) SpringPlot(spring)
        val span = Motion.runs.maxOf { it.ms }
        Name(R.string.specimen_runs)
        for (run in Motion.runs) RunBar(run, span)
    }
}

/** Every shelf, in the order a page reads them. */
private val shelves: List<@Composable () -> Unit> = listOf(
    { TypeShelf() }, { Keys() }, { BarShelf() }, { HapticsShelf() }, { TabsShelf() }, { Switches() }, { Sliders() }, { Chips() }, { ChoiceRows() },
    { OptionRails() }, { ValueRows() }, { Hollows() }, { Veils() }, { Readouts() }, { DialRows() }, { SheetShelf() }, { DialogShelf() }, { StepHeaders() },
    { NoticeShelf() }, { MenuShelf() }, { Groups() }, { TextFields() }, { ProgressShelf() }, { HoldShelf() }, { FilmShelf() },
    { Blocks() }, { Marks() }, { Lessons() }, { Counters() }, { FrameCounters() }, { Panes() }, { MotionShelf() },
    { Sheets() },
    { Shelf(R.string.specimen_rhythm, null, shown = false) { RhythmPlate() } },
    { Shelf(R.string.specimen_nest, null, shown = false) { NestPlate() } },
    { DockShelf() }, { Prints() }, { Slips() }, { AccessShelf() },
)

/** The motion shelf alone, as the specimen lays it, for a close look at its curves. */
@Composable
fun MotionSpecimen(modifier: Modifier = Modifier) {
    // On its side the shelf keeps one of the specimen's two columns, so its plots read at the specimen's scale.
    BoxWithConstraints(modifier.fillMaxWidth().padding(DS.Touch.edge)) {
        val column = if (maxWidth > DS.Touch.target * 12) (maxWidth - DS.Space.l * 2) / 2 else maxWidth
        Box(Modifier.widthIn(max = column)) { MotionShelf() }
    }
}

/**
 * The design system's specimen: every component in every state under the one light, its material named, as long as
 * its shelves; on a wide screen in two columns cut where their feet come nearest.
 */
@Composable
fun Specimen(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(DS.Touch.edge)) {
        val gap = DS.Space.l
        if (maxWidth > DS.Touch.target * 12) {
            Balanced(gap, gap * 2)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) { for (shelf in shelves) shelf() }
        }
    }
}

/** The shelves in two columns `between` apart, each kept whole and in order, split where the two heights differ least. */
@Composable
private fun Balanced(gap: androidx.compose.ui.unit.Dp, between: androidx.compose.ui.unit.Dp) {
    Layout({ for (shelf in shelves) shelf() }) { measurables, constraints ->
        val space = gap.roundToPx()
        val width = (constraints.maxWidth - between.roundToPx()) / 2
        val placed = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        val tall = { from: Int, to: Int -> (from until to).sumOf { placed[it].height } + space * maxOf(0, to - from - 1) }
        val cut = (1 until placed.size).minBy { k -> maxOf(tall(0, k), tall(k, placed.size)) }
        layout(constraints.maxWidth, maxOf(tall(0, cut), tall(cut, placed.size))) {
            var y = 0
            placed.forEachIndexed { i, p ->
                if (i == cut) y = 0
                p.placeRelative(if (i < cut) 0 else width + between.roundToPx(), y)
                y += p.height + space
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 3000, backgroundColor = 0xFF0D0D0D, showBackground = true)
@Composable
private fun SpecimenPreview() {
    ProvideHaptics { Surface(ground = Ground.GROUND, alignment = Alignment.TopCenter) { Specimen() } }
}
