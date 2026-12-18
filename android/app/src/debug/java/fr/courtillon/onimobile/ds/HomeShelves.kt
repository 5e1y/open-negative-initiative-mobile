package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.ui.AccessCard
import fr.courtillon.onimobile.ui.AccessForm

/** A stand-in photo `w` by `h`: a warm sky over a dark ground, `shift` turning its hue a little, so tiles differ. */
private fun swatch(w: Int, h: Int, shift: Float): ImageBitmap {
    val image = ImageBitmap(w, h)
    val sky = Brush.verticalGradient(listOf(DS.Ramp.blue.copy(alpha = 1f - shift), DS.Ramp.yellow, DS.Colour.lifted), 0f, h.toFloat())
    Canvas(image).drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { sky.applyTo(Size(w.toFloat(), h.toFloat()), this, 1f) })
    return image
}

/** A cover alone with its words' shade, a contact print of three, and the bare film of a roll never seen. */
@Composable
internal fun Prints() {
    val tiles = remember { List(3) { swatch(DS.Touch.target.value.toInt() * 6, DS.Touch.target.value.toInt() * 4, it / 3f) } }
    Shelf(R.string.specimen_prints, null, shown = false) {
        // Home's mark and tagline, as its compact head lays them.
        Mark(DS.HomeStyle.pinnedMark, DS.HomeStyle.compactMarkTrack)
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
            Spinner(Modifier.size(DS.ButtonStyle.icon), DS.Ink.secondary)
            Button(stringResource(R.string.open_roll), Modifier.weight(1f), icon = Icons.plus, kind = ButtonKind.KEYCAP, working = stringResource(R.string.prep_reading)) {}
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
