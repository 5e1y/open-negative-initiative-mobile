package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.ui.AccessCard

/* The parts the screens still lay beside the v3 components, each in its states, until their screens move off them. */

private val keyStates = listOf(R.string.specimen_idle, R.string.specimen_pressed, R.string.specimen_disabled, R.string.specimen_on, R.string.specimen_sunk)

/** Every key's kind in every state, the bar's glyph key, then the keycaps with their words a screen commits with. */
@Composable
internal fun Keys() {
    val cell = DS.Touch.target + DS.Space.s
    val name = Modifier.width(DS.Touch.target * 2 - DS.Space.m)
    Shelf(R.string.specimen_keys, Material.KEYCAP) {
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
        Name(R.string.specimen_working)
        Button(stringResource(R.string.continue_step), Modifier.fillMaxWidth(), icon = Icons.chevronRight, iconAfter = true, kind = ButtonKind.ACCENT, working = stringResource(R.string.continue_step)) {}
    }
}

@Composable
internal fun ValueRows() {
    val title = stringResource(R.string.stock)
    val value = stringResource(R.string.specimen_stock_value)
    Shelf(R.string.specimen_value_row, Material.HOLLOW) {
        Name(R.string.specimen_idle)
        ValueRow(title, value) {}
        Name(R.string.specimen_pressed)
        ValueRow(title, value, interaction = remember { Held() }) {}
        Name(R.string.specimen_disabled)
        ValueRow(title, value, enabled = false) {}
    }
}

/** A bare hollow. */
@Composable
internal fun Hollows() {
    Shelf(R.string.specimen_hollow, Material.HOLLOW) {
        Box(Modifier.fillMaxWidth().height(DS.Touch.target).hollow(DS.Touch.target / 2))
    }
}

/** A veil as a sheet on the ground, and as a small float over a photo. */
@Composable
internal fun Veils() {
    Shelf(R.string.specimen_veil, Material.VEIL) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_sheet)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).veil(DS.SheetStyle.radius).padding(DS.Space.m)) {
                    Label(stringResource(R.string.settings), role = TextRole.TITLE)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Name(R.string.specimen_float)
                Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2).background(photo), contentAlignment = Alignment.Center) {
                    Box(Modifier.veil(DS.Corner.card).padding(horizontal = DS.Space.m, vertical = DS.Space.s)) {
                        Figure(readout(stringResource(R.string.specimen_plus), EV, stringResource(R.string.specimen_widest)))
                    }
                }
            }
        }
    }
}

/**
 * A step's head: Back on its bar, the title as a Headline, the step's place on its grey line; the head as one bar, the
 * title beside Back; on its side, Back alone.
 */
@Composable
internal fun StepHeaders() {
    Shelf(R.string.specimen_step_header, null, shown = false) {
        StepHead(stringResource(R.string.prepare_title), stringResource(R.string.step_of, 1, 2), {})
        BarHead(stringResource(R.string.prepare_title), {})
        BackKey({})
    }
}

/** The one sheet, risen and laid in place: its handle, its title and ×, a few rows of what it holds. */
@Composable
internal fun SheetShelf() {
    Shelf(R.string.specimen_sheet_shelf, Material.VEIL) {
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

/** A question on the card's chrome over the ground it dims, its keys of one width, laid in place as the shots lay it. */
@Composable
internal fun DialogShelf() {
    Shelf(R.string.specimen_dialog, Material.VEIL) {
        Box(Modifier.height(IntrinsicSize.Min)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                Dialog(stringResource(R.string.not_measured), stringResource(R.string.not_measured_note), {}) {
                    Key(stringResource(R.string.prepare_again)) {}
                    Key(stringResource(R.string.close)) {}
                    Discard(stringResource(R.string.stop_discard)) {}
                }
            }
        }
        // Two answers of one width side by side, the first said at the end.
        EqualKeys(Modifier.fillMaxWidth()) {
            Button(stringResource(R.string.share), icon = Icons.share) {}
            Button(stringResource(R.string.view)) {}
        }
        // The quiet key a card offers beside its blue, its words in grey.
        TextKey(stringResource(R.string.share_log), icon = Icons.share) {}
    }
}

/** A passing fact's capsule, the engine's words under Details, then a fault's card over the ground it dims, laid in place. */
@Composable
internal fun NoticeShelf() {
    Shelf(R.string.specimen_notice, Material.VEIL) {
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
    Shelf(R.string.specimen_chips, Material.HOLLOW) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s), verticalAlignment = Alignment.CenterVertically) {
            Chip(stringResource(R.string.specimen_idle), false)
            Chip(stringResource(R.string.specimen_pressed), true)
            ResetKey(true, stringResource(R.string.specimen_rest)) {}
        }
    }
}

/** A value's figures as a counter turns them. */
@Composable
internal fun Counters() {
    Shelf(R.string.specimen_counters, null, shown = false) {
        Odometer(stringResource(R.string.specimen_plus), textStyle(TextRole.CAPTION))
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
            Box(Modifier.weight(1f).veil(DS.SheetStyle.radius).padding(DS.Space.m)) {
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
        TextField("", stringResource(R.string.stock_search), leading = Icons.search, round = true) {}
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
    }
}

/** A screen's head, then a sheet risen with its close keycap, body and foot, and a lazy one with its actions. */
@Composable
internal fun Sheets() {
    val block = stringResource(R.string.specimen_block)
    Shelf(R.string.specimen_sheets, Material.VEIL) {
        Head(stringResource(R.string.step_of, 1, 2), stringResource(R.string.prepare_title))
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 8)) {
            Sheet(
                stringResource(R.string.export),
                Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                closed = {},
                foot = { Button(stringResource(R.string.stop), Modifier.fillMaxWidth(), kind = ButtonKind.NEUTRAL) {} },
            ) {
                Note(stringResource(R.string.export_footer), Modifier.part(Part.CONTROL))
                Tabs(listOf(stringResource(R.string.jpeg), stringResource(R.string.tiff)), 0) {}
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
            ) {
                items(3) { ValueRow(block, stringResource(R.string.specimen_stock_value)) {} }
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
            Print(stringResource(R.string.strip_count, 12, 36))
        }
        // A tile's corner while some are being picked: not yet, then taken.
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m), verticalAlignment = Alignment.CenterVertically) {
            for (picked in listOf(false, true)) PickMark(picking = true, picked)
        }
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

/** A pile of one print, a pile of three, and the drawn negative of a roll never read. */
@Composable
internal fun Prints() {
    val tiles = remember { List(3) { swatch(DS.Touch.target.value.toInt() * 6, DS.Touch.target.value.toInt() * 4, it / 3f) } }
    Shelf(R.string.specimen_prints, null, shown = false) {
        // Home's mark, as its compact head lays it.
        Mark()
        Name(R.string.specimen_printed)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.columnGap)) {
            for ((name, shown) in listOf(R.string.specimen_single to 1, R.string.specimen_contact to 3, R.string.specimen_bare to 0)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                    Name(name)
                    Pile(if (shown == 0) listOf(PilePrint.Drawn) else tiles.take(shown).map { PilePrint.Photo(it, false) }, name)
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
    Shelf(R.string.specimen_dock, Material.KEYCAP) {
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
        AccessCard(AccessState(Phase.REFUSED), {})
    }
}
