package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R

/** Each surface with the three inks and the accent's words on it, as the floors are checked. */
@Composable
internal fun InkShelf() {
    Shelf(R.string.specimen_inks, null, shown = false) {
        for ((surface, name) in listOf(DS.Colour.ground to R.string.specimen_ground, DS.Colour.surface to R.string.specimen_surface, DS.Colour.control to R.string.specimen_control)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(DS.Corner.band)).background(surface).padding(DS.Rhythm.rowText),
                horizontalArrangement = Arrangement.spacedBy(DS.Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(stringResource(name), Modifier.weight(1f), emphasis = true)
                Label(stringResource(name), tone = Tone.INK2)
                Label(stringResource(name), tone = Tone.OFF)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            for (c in listOf(DS.Colour.chosen, DS.Colour.switchOn, DS.Colour.warning, DS.Colour.destructive, DS.Colour.filmInk)) {
                Box(Modifier.size(DS.Touch.target).clip(RoundedCornerShape(DS.Corner.well)).background(c))
            }
        }
    }
}

/** The commit key, accent and neutral, at rest, pressed, disabled and at work; the destructive and the text key. */
@Composable
internal fun CommitShelf() {
    Shelf(R.string.specimen_commit_keys, Material.KEYCAP) {
        val label = stringResource(R.string.export)
        for ((kind, called) in listOf(ButtonKind.ACCENT to R.string.specimen_accent, ButtonKind.NEUTRAL to R.string.specimen_neutral)) {
            Name(called)
            Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Button(label, kind = kind) {}
                Button(label, kind = kind, interaction = remember { Held() }) {}
                Button(label, kind = kind, enabled = false) {}
            }
            Button(label, Modifier.fillMaxWidth(), icon = Icons.export, kind = kind, working = stringResource(R.string.specimen_progress_words)) {}
        }
        Name(R.string.specimen_destructive)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(stringResource(R.string.stop), kind = ButtonKind.DESTRUCTIVE) {}
            Button(stringResource(R.string.stop), kind = ButtonKind.DESTRUCTIVE, interaction = remember { Held() }) {}
        }
        Name(R.string.specimen_text_key)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            TextKey(stringResource(R.string.close)) {}
            TextKey(stringResource(R.string.close), interaction = remember { Held() }) {}
            TextKey(stringResource(R.string.share_the_log), icon = Icons.share, enabled = false) {}
        }
        Name(R.string.specimen_sunk)
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            Button(label, size = ButtonSize.SMALL, sunk = true) {}
            Button(label, size = ButtonSize.SMALL, on = true) {}
        }
    }
}

/** A glyph key at rest, pressed and disabled; the close disc at rest and disabled. */
@Composable
internal fun GlyphShelf() {
    Shelf(R.string.specimen_glyph_keys, null, shown = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val help = stringResource(R.string.undo)
            GlyphKey(Icons.undo, help) {}
            GlyphKey(Icons.undo, help, interaction = remember { Held() }) {}
            GlyphKey(Icons.undo, help, enabled = false) {}
            Box(Modifier.width(DS.Space.l))
            CloseDisc {}
            CloseDisc(enabled = false) {}
            Box(Modifier.width(DS.Space.l))
            CheckDisc(help) {}
        }
    }
}

/** Two, three and four equal choices in the hollow, none and each taken on its flat face, and idle. */
@Composable
internal fun SegmentedShelf() {
    Shelf(R.string.specimen_segmented, Material.FLAT) {
        val two = listOf(stringResource(R.string.export_photo), stringResource(R.string.export_roll))
        val four = listOf("JPEG", "TIFF", "DNG", "PNG")
        Tabs(two, -1) {}
        Tabs(two, 0) {}
        Tabs(two, 1) {}
        Tabs(four.take(3), 1) {}
        Tabs(four, 3) {}
        Name(R.string.specimen_disabled)
        Tabs(two, 0, enabled = false) {}
        // Where names do not fit one row of the hollow (the editor's zone): the wheel, turned by a finger or its chevrons.
        Wheel(
            stringResource(R.string.stock), listOf("Portra 160", stringResource(R.string.specimen_stock_value), "Ektar 100", "HP5 Plus"), 1,
            stringResource(R.string.choice_previous), stringResource(R.string.choice_next), Modifier.fillMaxWidth().height(DS.Touch.target),
        ) {}
        // Where names lead to places in a list (the stocks' makers): the row scrolls, its pill under the place in sight.
        Shortcuts(listOf("Kodak", "Fujifilm", "Ilford", "CineStill", "Lomography", "Agfa"), 1) {}
        // The crop's formats: each its shape, the one held standing the other way up, a free frame first.
        Formats(listOf(FormatFace(stringResource(R.string.crop_free), null), FormatFace("1:1", 1f), FormatFace("4:5", 0.8f), FormatFace("16:9", 16 / 9f)), 2) {}
    }
}

/** The value row at rest, pressed, disabled and named over it; then on a sheet. */
@Composable
internal fun RowShelf() {
    val title = stringResource(R.string.stock)
    val value = stringResource(R.string.specimen_stock_value)
    Shelf(R.string.specimen_value_row, null, shown = false) {
        Column(Modifier.fillMaxWidth()) {
            ValueRow(title, value) {}
            ValueRow(title, value, interaction = remember { Held() }) {}
            ValueRow(title, value, enabled = false) {}
            ValueRow(title, value, labelled = false) {}
        }
        Name(R.string.specimen_on_sheet)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(DS.Corner.card)).background(DS.Colour.surface)) {
            ValueRow(title, value, raised = true, interaction = remember { Held() }) {}
        }
    }
}

/** A wait's words, with a count and without, and the mark with one. */
@Composable
internal fun ProgressV3Shelf() {
    Shelf(R.string.specimen_progress, null, shown = false) {
        ProgressLine(stringResource(R.string.specimen_progress_words), 4f / 23f, time = stringResource(R.string.specimen_progress_time))
        ProgressLine(stringResource(R.string.specimen_progress_wait), null)
        RunWords(stringResource(R.string.export_at, 12, 36), listOf(R.string.step_reading, R.string.step_demosaicing, R.string.step_rendering, R.string.step_jpeg, R.string.step_writing).map { stringResource(it) }, 1, 12f / 36f)
        StepWords(StepSaid(stringResource(R.string.step_black), stringResource(R.string.step_count, 3, 6), 2f / 6f, MarkMove.APERTURE), under = true)
        StepCapsule(StepSaid(stringResource(R.string.step_reading), move = MarkMove.FILM))
        Name(R.string.specimen_known)
        Spinner(fraction = 0.4f)
        ReadingMark(true)
    }
}

/** Strip tiles at their true aspect, the number line, and their marks. */
@Composable
internal fun StripShelf() {
    val s = DS.StripStyle
    val tiles = remember { List(5) { swatch(78, 52, it / 5f) } }
    Shelf(R.string.specimen_strip, null, shown = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.xs), verticalAlignment = Alignment.Bottom) {
            tiles.forEachIndexed { i, tile ->
                val open = i == 2
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
                    Box(Modifier.padding(DS.Space.xs)) {
                        Image(tile, null, Modifier.height(s.tile).width(s.tile).clip(RoundedCornerShape(s.radius)), contentScale = ContentScale.Crop)
                        if (i == 4) Icon(Icons.check, Modifier.align(Alignment.TopEnd).padding(DS.Space.xs).size(DS.Space.sm), DS.Colour.ink)
                    }
                    Label((i + 11).toString(), role = TextRole.CAPTION, tone = if (open) Tone.INK else Tone.INK2, emphasis = open)
                }
            }
        }
    }
}

/** A roll as its pocket, its fan open then shut, the shapes and papers one is chosen in, and as its pile: prepared, still to prepare, and gone missing. */
@Composable
internal fun RollObjectShelf() {
    val prints = remember { List(3) { swatch(120, 80, it / 3f) } }
    val name = stringResource(R.string.specimen_roll_name)
    Shelf(R.string.specimen_roll_object, null, shown = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            for (open in listOf(1f, 0f)) Pocket(prints.map { PilePrint.Photo(it, false) }, name, prints.size.toString(), null, Modifier.weight(1f), open = { open })
        }
        var look by remember { mutableStateOf(PocketLook.PLAIN) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            for (shape in PocketShape.entries) ShapeChoice(shape.name, look.copy(shape = shape), PocketStyle.plain, shape == look.shape) { look = look.copy(shape = shape) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
            for (paper in PocketPaper.entries) PaperChoice(paper.name, look.copy(paper = paper), PocketStyle.plain, paper == look.paper) { look = look.copy(paper = paper) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DS.Space.m)) {
            Pile(prints.map { PilePrint.Photo(it, false) }, name.hashCode(), Modifier.weight(1f))
            Pile(List(3) { PilePrint.Blank }, name.hashCode() + 1, Modifier.weight(1f))
            Pile(prints.take(2).map { PilePrint.Photo(it, false) }, name.hashCode() + 2, Modifier.weight(1f).alpha(RollStyle.missing))
        }
    }
}

/** The tags on a photo. */
@Composable
internal fun TagShelf() {
    Shelf(R.string.specimen_tags, null, shown = false) {
        val photo = remember { swatch(240, 96, 0.6f) }
        Box(Modifier.fillMaxWidth().height(DS.Touch.target * 2)) {
            Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(Modifier.padding(DS.TagStyle.margin), horizontalArrangement = Arrangement.spacedBy(DS.Space.s)) {
                Tag(stringResource(R.string.tag_before))
                Tag(stringResource(R.string.percent, 100), figure = true)
            }
        }
    }
}

/** The menu grown from its key, open in its own room: two groups under their captions, a row out of use. */
@Composable
internal fun PopoverShelf() {
    Shelf(R.string.specimen_popover, null) {
        Box(Modifier.fillMaxWidth().height(PopoverStyle.row * 6)) {
            Popover(true, stringResource(R.string.menu_title), {}, anchor = { null }, back = false) {
                PopoverCaption(stringResource(R.string.menu_scope_photo), first = true)
                PopoverRow(stringResource(R.string.share_tiffs), Icons.share) {}
                PopoverRow(stringResource(R.string.rotate), Icons.rotate) {}
                PopoverCaption(stringResource(R.string.menu_scope_roll))
                PopoverRow(stringResource(R.string.share_as_jpeg), Icons.export, enabled = false, why = stringResource(R.string.not_measured)) {}
            }
        }
    }
}

/** A slider's face alone, its contents handed over on it: opened from its centre, and at rest. */
@Composable
internal fun BlobShelf() {
    Shelf(R.string.specimen_blob, Material.HOLLOW) {
        BlobFace(Modifier.fillMaxWidth().height(BlobStyle.tall), opening = true) { Label(stringResource(R.string.specimen_plus)) }
        BlobFace(Modifier.fillMaxWidth().height(BlobStyle.tall)) { Label(stringResource(R.string.specimen_zero)) }
    }
}

/** A snackbar alone and with its action. */
@Composable
internal fun SnackbarShelf() {
    Shelf(R.string.specimen_snackbar, null, shown = false) {
        NoticeCapsule(stringResource(R.string.notice_base_set), Icons.check, null, {}, {})
        NoticeCapsule(stringResource(R.string.notice_base_set), Icons.check, stringResource(R.string.undo), {}, {})
    }
}

/** A fault said whole, laid in place over the ground. */
@Composable
internal fun FaultShelf() {
    Shelf(R.string.specimen_fault, Material.VEIL) {
        Box(Modifier.height(IntrinsicSize.Min)) {
            CompositionLocalProvider(LocalDialogInPlace provides true) {
                TroubleCard(
                    stringResource(R.string.trouble_other_title),
                    stringResource(R.string.trouble_other_kept),
                    stringResource(R.string.specimen_reason),
                    stringResource(R.string.prepare_again),
                    {},
                    {},
                    onShare = {},
                )
            }
        }
    }
}

/** A stand-in photo `w` by `h`: a cold sky over a warm ground, `shift` turning its hue a little, so tiles differ. */
internal fun swatch(w: Int, h: Int, shift: Float): ImageBitmap {
    val image = ImageBitmap(w, h)
    val sky = Brush.verticalGradient(listOf(DS.Ramp.blue.copy(alpha = 1f - shift), DS.Ramp.yellow, DS.Colour.control), 0f, h.toFloat())
    Canvas(image).drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { sky.applyTo(Size(w.toFloat(), h.toFloat()), this, 1f) })
    return image
}
