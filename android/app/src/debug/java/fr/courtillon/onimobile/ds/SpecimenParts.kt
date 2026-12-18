package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.Shown
import fr.courtillon.onimobile.ui.AccessCard
import fr.courtillon.onimobile.ui.AccessForm
import fr.courtillon.onimobile.ui.decimal
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import uniffi.oni_mobile_ffi.Readout

/* The parts the screens still lay beside the v3 components, each in its states, until their screens move off them. */

private val keyStates = listOf(R.string.specimen_idle, R.string.specimen_pressed, R.string.specimen_disabled, R.string.specimen_on, R.string.specimen_sunk)

/** Every key's kind in every state, the bar's glyph key, then the keycaps with their words a screen commits with. */
@Composable
internal fun Keys() {
    val cell = DS.Touch.target + DS.Space.s
    val name = Modifier.width(DS.Touch.target * 2 - DS.Space.m)
    Shelf(R.string.specimen_keys, DS.Material.KEYCAP) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
            Box(name)
            for (s in keyStates) Box(Modifier.width(cell), contentAlignment = Alignment.Center) { Name(s, Modifier.wrapContentWidth(unbounded = true)) }
        }
        val kinds = listOf(
            ButtonKind.ACCENT to R.string.specimen_accent, ButtonKind.NEUTRAL to R.string.specimen_keycap, ButtonKind.NEUTRAL to R.string.specimen_plain,
            ButtonKind.NEUTRAL to R.string.specimen_awaited, ButtonKind.DESTRUCTIVE to R.string.specimen_destructive,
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
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.NEUTRAL) {}
            Button(stringResource(R.string.export), Modifier.weight(1f), kind = ButtonKind.ACCENT) {}
        }
        Name(R.string.specimen_working)
        Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth(), icon = Icons.chevronRight, iconAfter = true, kind = ButtonKind.ACCENT, working = stringResource(R.string.continue_step)) {}
    }
}

/** The editor's bar at rest and with both its sheets open, then the Settings toggle held still at three depths. */
@Composable
internal fun BarShelf() {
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
internal fun SpecimenBar(lit: Boolean) {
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
internal fun ValueRows() {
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
internal fun Hollows() {
    Shelf(R.string.specimen_hollow, DS.Material.HOLLOW) {
        Name(R.string.specimen_depth_one)
        Box(Modifier.fillMaxWidth().height(DS.Touch.target).hollow(DS.Touch.target / 2, style = DS.HollowStyle.control))
        Name(R.string.specimen_depth_half)
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).hollow(DS.GroupStyle.radius, style = DS.HollowStyle.tray))
    }
}

/** A negative's stand-in for the film: its warm base, a frame a shade apart from the last. */
internal fun negative(i: Int): ImageBitmap {
    val image = ImageBitmap(DS.FilmStyle.frameWidth.value.toInt(), DS.FilmStyle.frameHeight.value.toInt())
    val paint = Paint().apply { color = lerp(DS.Ramp.yellow, DS.Ramp.red, i / 6f) }
    Canvas(image).drawRect(0f, 0f, image.width.toFloat(), image.height.toFloat(), paint)
    return image
}

/** The film as Prepare fills it: a frame landed, one left out of the vote, the flat-field the gauge jumps, one pending. */
@Composable
internal fun FilmShelf() {
    val landed = remember { (0 until 2).associateWith { Shown(it, negative(it), it != 1) } }
    Shelf(R.string.specimen_film, null, shown = false) {
        Name(R.string.specimen_film_note)
        for (colour in listOf(true, false)) {
            FilmStrip(4, 2, { landed[it] }, colour = colour, scroll = remember { FilmScroll() }, description = "", pad = DS.Space.xs)
        }
    }
}

/** A veil as a sheet on the ground, and as a small float over a photo. */
@Composable
internal fun Veils() {
    Shelf(R.string.specimen_veil, DS.Material.VEIL) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_sheet)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).veil(DS.SheetStyle.radius, float = false).padding(DS.Space.m)) {
                    Label(stringResource(R.string.settings), role = TextRole.TITLE)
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
internal fun Readouts() {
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

/** A step's head: Back on its bar, the title as a Headline, the step's place in the flow on its grey line. */
@Composable
internal fun StepHeaders() {
    Shelf(R.string.specimen_step_header, null, shown = false) {
        StepHead(stringResource(R.string.prepare_title), stringResource(R.string.step_of, 1, 2), {})
    }
}

/** The one sheet, risen and laid in place: its handle, its title and ×, a few rows of what it holds. */
@Composable
internal fun SheetShelf() {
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
internal fun DialRows() {
    Shelf(R.string.specimen_dial_rows, DS.Material.KEYCAP) {
        Column(Modifier.widthIn(max = DS.DialStyle.width).fillMaxWidth()) {
            val name = stringResource(R.string.specimen_bipolar)
            val value = stringResource(R.string.specimen_minus)
            DialRow(name, value, dialFaces(idle = false, departed = false), lit = false, departed = false, off = { -1f })
            Box(Modifier.fillMaxWidth().height(DS.DialStyle.lens).drawBehind { cap(DS.Colour.surface, Offset.Zero, size, size.height / 2) }, contentAlignment = Alignment.Center) {
                DialRow(name, value, dialFaces(idle = false, departed = true), lit = true, departed = true, off = { 0f })
            }
            DialRow(name, value, dialFaces(idle = false, departed = true), lit = false, departed = true, off = { 1f })
        }
    }
}

/** A question on the card's chrome over the ground it dims, its keys stacked, laid in place as the shots lay it. */
@Composable
internal fun DialogShelf() {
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
internal fun NoticeShelf() {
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
internal fun Chips() {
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
internal fun ChoiceRows() {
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
internal fun OptionRails() {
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
internal fun Counters() {
    Shelf(R.string.specimen_counters, null, shown = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.l), verticalAlignment = Alignment.CenterVertically) {
            Odometer(stringResource(R.string.specimen_plus), textStyle(TextRole.CAPTION))
            RollingDigits(12, 3, textStyle(TextRole.CAPTION), DS.State.disabled, idle = false)
        }
    }
}

/** A key's menu, laid in place above the key it rises from. */
@Composable
internal fun MenuShelf() {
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
internal fun Groups() {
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
internal fun TextFields() {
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
internal fun ProgressShelf() {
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
internal fun HoldShelf() {
    Shelf(R.string.specimen_hold_key, DS.Material.KEYCAP) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            HoldKey(stringResource(R.string.stop), stringResource(R.string.hold_to_stop), Modifier.weight(1f)) {}
            HoldKey(stringResource(R.string.stop), stringResource(R.string.hold_to_stop), Modifier.weight(1f), shown = 0.5f) {}
        }
    }
}

/** A block's head folded and open, then sections on air: a single control bare, rows in a group. */
@Composable
internal fun Blocks() {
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
internal fun Sheets() {
    val block = stringResource(R.string.specimen_block)
    Shelf(R.string.specimen_sheets, DS.Material.VEIL) {
        Head(stringResource(R.string.step_of, 1, 2), stringResource(R.string.prepare_title))
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 8)) {
            Sheet(
                stringResource(R.string.export),
                Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                closed = {},
                foot = { Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL) {} },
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
internal fun Marks() {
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
internal fun Lessons() {
    Shelf(R.string.specimen_lessons, DS.Material.VEIL) {
        val walk = stringResource(R.string.lesson_walk)
        val walkSaid = stringResource(R.string.lesson_walk_said)
        Lesson(walk, walkSaid, Icons.slideVertical)
        Lesson(walk, walkSaid, Icons.slideVertical, checked = true)
        Box(Modifier.width(DS.Touch.target).height(DS.Touch.target).drawBehind { ghost(center, 1f) })
    }
}

/** Two panes: the film held on the left, the column on the right, its head, its body and its key at the foot. */
@Composable
internal fun Panes() {
    Shelf(R.string.specimen_panes, null) {
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 5)) {
            TwoPane(
                film = { Surface(Modifier.fillMaxSize(), ground = Ground.SKELETON) },
                column = {
                    PaneColumn(
                        foot = { Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth().gutters(), kind = ButtonKind.NEUTRAL) {} },
                    ) {
                        Label(stringResource(R.string.prepare_title), Modifier.gutters(), role = TextRole.HEADLINE)
                        Label(stringResource(R.string.film_type), Modifier.gutters(), role = TextRole.CAPTION, tone = Tone.INK2)
                    }
                },
            )
        }
    }
}

/** A cover alone with its words' shade, a contact print of three, and the bare film of a roll never seen. */
@Composable
internal fun Prints() {
    val tiles = remember { List(3) { swatch(DS.Touch.target.value.toInt() * 6, DS.Touch.target.value.toInt() * 4, it / 3f) } }
    Shelf(R.string.specimen_prints, null, shown = false) {
        // Home's mark and tagline, as its compact head lays them.
        Mark()
        Tagline(stringResource(R.string.tagline))
        Name(R.string.specimen_printed)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.columnGap)) {
            for ((name, shown) in listOf(R.string.specimen_single to 1, R.string.specimen_contact to 3, R.string.specimen_bare to 0)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                    Name(name)
                    val layout = if (shown == 3) PrintLayout.CONTACT else PrintLayout.SINGLE
                    Print(tiles.take(shown), DS.HomeStyle.cardRadius, layout, scrim = shown == 1, modifier = Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio))
                }
            }
        }
    }
}

/**
 * The key docked at a screen's foot over the ground's fade, a list's foot kept clear of it by what it measured; a key
 * working, its face kept and its glyph a turning ring.
 */
@Composable
internal fun DockShelf() {
    Shelf(R.string.specimen_dock, DS.Material.KEYCAP) {
        Box(Modifier.fillMaxWidth().height(DS.DockStyle.fade + DS.DockStyle.key)) {
            Dock(rememberDockState()) {
                Button(stringResource(R.string.open_roll), icon = Icons.plusBold, kind = ButtonKind.ACCENT, size = ButtonSize.DOCK) {}
            }
        }
        Name(R.string.specimen_working)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Rhythm.keys), verticalAlignment = Alignment.CenterVertically) {
            Spinner(Modifier.size(DS.ButtonStyle.icon), DS.Colour.ink2)
            Button(stringResource(R.string.open_roll), Modifier.weight(1f), icon = Icons.plus, kind = ButtonKind.NEUTRAL, working = stringResource(R.string.prep_reading)) {}
        }
    }
}

/** A slip's band in both its kinds, then the chip a roll's state is said in, worded and bare. */
@Composable
internal fun Slips() {
    Shelf(R.string.specimen_slips, null, shown = false) {
        Band(pluralStringResource(R.plurals.slip_rolls, 3, 3), stringResource(R.string.slip_rolls_action), {}, {})
        Band(
            stringResource(R.string.slip_nothing, stringResource(R.string.specimen_folder)),
            stringResource(R.string.slip_nothing_action),
            {},
            {},
            detail = stringResource(R.string.slip_found, pluralStringResource(R.plurals.slip_found_first, 12, 12, "PDF") + ", " + stringResource(R.string.slip_found_more, 3, "XMP")),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m), verticalAlignment = Alignment.CenterVertically) {
            Chip(Icons.lock, stringResource(R.string.read_only)) {}
            Chip(Icons.lock, "", help = stringResource(R.string.read_only)) {}
        }
    }
}

/** The access card refused, as a first roll's steps show it: why access matters, the system's switch drawn. */
@Composable
internal fun AccessShelf() {
    Shelf(R.string.specimen_access, null, shown = false) {
        AccessCard(AccessState(Phase.REFUSED), AccessForm.FULL, {})
    }
}
