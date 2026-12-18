package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import kotlinx.coroutines.flow.MutableStateFlow

/** The accents the specimen shows: the accent key idle, pressed and on, the accent keycap with its words, and at work. */
const val SPECIMEN_ACCENTS = 5

/** A finger held on a control for good: a source that has said `interaction` to whoever listens, and takes no other. */
class Held(interaction: Interaction = PressInteraction.Press(Offset.Zero)) : MutableInteractionSource {
    override val interactions = MutableStateFlow(interaction)
    override suspend fun emit(interaction: Interaction) {}
    override fun tryEmit(interaction: Interaction) = true
}

/** A state's name, small and quiet, over or beside what shows it. */
@Composable
private fun Name(text: Int, modifier: Modifier = Modifier) {
    Label(stringResource(text), modifier, role = TextRole.CAPTION, tone = Tone.TERTIARY)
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
private fun Shelf(title: Int, material: DS.Material?, shown: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(title), role = TextRole.SECTION)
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
        KeyPlate(Modifier.fillMaxWidth().padding(top = DS.Space.s)) {
            Button(stringResource(R.string.back), Modifier.weight(1f), kind = ButtonKind.KEYCAP) {}
            Button(stringResource(R.string.export), Modifier.weight(1f), kind = ButtonKind.ACCENT) {}
        }
        Name(R.string.specimen_working)
        Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth(), icon = Icons.chevronRight, iconAfter = true, kind = ButtonKind.ACCENT, working = true) {}
    }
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
        val zero = stringResource(R.string.specimen_zero)
        Slider(stringResource(R.string.specimen_rest), zero, 0.5f, Still, rest = 0.5f)
        Slider(stringResource(R.string.specimen_turned), stringResource(R.string.specimen_plus), 0.62f, Still, rest = 0.5f, turned = true)
        Slider(
            stringResource(R.string.specimen_bipolar), stringResource(R.string.specimen_minus), 0.38f, Still,
            fill = SliderFill.Bipolar(DS.Ramp.blue, DS.Ramp.yellow), rest = 0.5f,
        )
        Slider(stringResource(R.string.specimen_disabled), zero, 0.5f, Still, enabled = false, rest = 0.5f)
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
                    Label(stringResource(R.string.settings), role = TextRole.SECTION)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_float)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).background(photo), contentAlignment = Alignment.Center) {
                    Box(Modifier.veil(DS.Corner.card, over = true).padding(horizontal = DS.Space.m, vertical = DS.Space.s)) {
                        Label(stringResource(R.string.specimen_exposure), role = TextRole.VALUE)
                    }
                }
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

/** A dialog's veil card over the ground it dims, laid in place as the shots lay it, as tall as the card it centres. */
@Composable
private fun DialogShelf() {
    Shelf(R.string.specimen_dialog, DS.Material.VEIL) {
        Box(Modifier.height(IntrinsicSize.Min)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                Dialog(stringResource(R.string.not_measured), stringResource(R.string.not_measured_note), {}) {
                    Button(stringResource(R.string.close)) {}
                    Button(stringResource(R.string.got_it), kind = ButtonKind.KEYCAP) {}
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

/** A block's head folded and open, then sections on air: a single control bare, rows in a group. */
@Composable
private fun Blocks() {
    val title = stringResource(R.string.specimen_block)
    Shelf(R.string.specimen_blocks, null, shown = false) {
        BlockHead(title, open = false, folded = {})
        BlockHead(title, open = true, folded = {})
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
                Note(stringResource(R.string.export_note), Modifier.part(Part.CONTROL))
                Section(stringResource(R.string.format)) { Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 0) {} }
            }
        }
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 5)) {
            LazySheet(
                stringResource(R.string.settings),
                Modifier.fillMaxSize(),
                kind = SheetKind.SIDE,
                closed = {},
                actions = { Button(stringResource(R.string.reset), size = ButtonSize.COMPACT, kind = ButtonKind.KEYCAP) {} },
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
            Tag(stringResource(R.string.before))
            Lamp(true)
            Name(R.string.specimen_lit)
            Lamp(false)
            Name(R.string.specimen_dark)
        }
        WarningBand(stringResource(R.string.not_measured))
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

/** A count among many, the frame unreadable, and a roll of one photo, its keys gone but their room kept. */
@Composable
private fun Counters() {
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
        Counters()
    }
}

/** A notice in the screen's flow: one line with its close key, then two lines with a key to see more. */
@Composable
private fun InlineNotices() {
    Shelf(R.string.specimen_inline_notice, null) {
        InlineNotice(true, stringResource(R.string.prep_stopped), {})
        InlineNotice(true, stringResource(R.string.prep_failed), {}, hint = stringResource(R.string.prep_failed_hint), action = stringResource(R.string.details))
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
                        head = { Label(stringResource(R.string.prepare_title), Modifier.gutters(), role = TextRole.SCREEN_WIDE) },
                        foot = { Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth().gutters(), kind = ButtonKind.PLAIN) {} },
                    ) { Label(stringResource(R.string.film_type), Modifier.gutters(), role = TextRole.CAPTION, tone = Tone.SECONDARY) }
                },
            )
        }
    }
}

/** Every shelf, in the order a page reads them. */
private val shelves: List<@Composable () -> Unit> = listOf(
    { Keys() }, { HapticsShelf() }, { TabsShelf() }, { Switches() }, { Sliders() }, { ValueRows() }, { Hollows() }, { Veils() },
    { SheetShelf() }, { DialogShelf() }, { StepHeaders() }, { Groups() }, { TextFields() }, { ProgressShelf() }, { Blocks() }, { Marks() },
    { Counters() }, { InlineNotices() }, { Panes() },
    { Sheets() },
    { Shelf(R.string.specimen_rhythm, null, shown = false) { RhythmPlate() } },
    { Shelf(R.string.specimen_nest, null, shown = false) { NestPlate() } },
)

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
