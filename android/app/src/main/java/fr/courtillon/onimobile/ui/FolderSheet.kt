package fr.courtillon.onimobile.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.FolderStyle
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PickMark
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.PrintTrip
import fr.courtillon.onimobile.ds.ReadingMark
import fr.courtillon.onimobile.ds.Screens
import fr.courtillon.onimobile.ds.Spinner
import fr.courtillon.onimobile.ds.StageSheet
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animatePress
import fr.courtillon.onimobile.ds.cardOut
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.folder
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.saidLate
import fr.courtillon.onimobile.ds.travels
import fr.courtillon.onimobile.ds.waited
import fr.courtillon.onimobile.roll.Drive
import fr.courtillon.onimobile.roll.FANNED
import fr.courtillon.onimobile.roll.Folders
import fr.courtillon.onimobile.roll.FolderView
import java.io.File
import uniffi.oni_mobile_ffi.Act

/**
 * ONI's own way to a roll or a photo, over Home: folders as rows, their first photos fanned; a folder's photos as tiles.
 * A tap opens a photo alone, a long press picks several, the accent key opens them or the folder as a roll. Annuler never
 * moves and puts the whole of it away; Back goes up one folder. `chosen` hears the photos, none for the folder itself.
 */
@Composable
internal fun FolderSheet(f: Folders, chosen: (List<String>) -> Unit) {
    val scrolls = remember { HashMap<String, LazyGridState>() }
    val trip = remember { PrintTrip() }
    val shelf = f.shelf
    val grid = { s: FolderView? -> scrolls.getOrPut(s?.path.orEmpty()) { LazyGridState() } }
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Another folder asked for: its prints leave from where these lie.
    val go: (String) -> Unit = { trip.leave(); f.go(it) }
    val up = {
        if (f.picked.isEmpty()) trip.leave()
        f.up()
    }
    // Shown where there is a choice, and out of the way of a folder's photos.
    val disks = f.drives.size > 1 && (shelf == null || shelf.photos.isEmpty())
    val turn: (Drive) -> Unit = { trip.leave(); f.turnTo(it) }
    StageSheet(
        f.open, stringResource(if (f.whole) R.string.open_any else R.string.add_photos), f::close, grid(shelf),
        head = {
            if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(f.open && (f.deep || f.picked.isNotEmpty())) { up() }
            DisposableEffect(f) {
                onDispose {
                    f.forget()
                    scrolls.clear()
                }
            }
            FolderHead(f, disks) { up() }
            if (wide && disks) Disks(f, Modifier.widthIn(max = FolderStyle.disksMost), turn)
        },
        over = { if (!wide) Fold(disks) { Disks(f, Modifier.padding(horizontal = gutter()), turn) } },
        foot = { FolderKeys(f, chosen) },
    ) { body ->
        Box(body) {
            Screens(shelf, Modifier.fillMaxSize(), still = trip.from.isNotEmpty() && shelf != null) { s ->
                if (s != null) FolderBody(f, s, grid(s), trip, go, chosen)
            }
        }
    }
}

/** Where one stands: Back but at a disk's root, the folder's name, and its photos counted, or its disk where no tab says it. */
@Composable
private fun RowScope.FolderHead(f: Folders, disks: Boolean, up: () -> Unit) {
    val s = f.shelf
    val drive = f.drive
    Appear(f.deep) { BackKey(up) }
    Column(Modifier.weight(1f).padding(vertical = FolderStyle.headAir), verticalArrangement = Arranged.lines) {
        val disk = drive?.let { named(it) }.orEmpty()
        Label(if (f.deep && s != null) File(s.path).name else disk, role = TextRole.TITLE)
        val under = when {
            s == null || s.out -> null
            s.photos.isNotEmpty() -> pluralStringResource(R.plurals.folder_photos, s.photos.size, s.photos.size)
            f.deep && !disks -> disk
            else -> null
        }
        if (under != null) Label(under, role = TextRole.CAPTION, tone = Tone.INK2)
    }
}

/** A disk by its name; one unplugged before its name was ever read, as a disk. */
@Composable
private fun named(d: Drive): String = d.name.ifEmpty { stringResource(R.string.drive_other) }

@Composable
private fun Disks(f: Folders, modifier: Modifier, turn: (Drive) -> Unit) {
    val at = f.drives.indexOf(f.drive).coerceAtLeast(0)
    Tabs(f.drives.map { named(it) }, at, modifier) { turn(f.drives[it]) }
}

/** Annuler, always there at the foot's start; the accent key at its end once there is something to open, over it where one row does not hold both. */
@Composable
private fun FolderKeys(f: Folders, chosen: (List<String>) -> Unit) {
    val s = f.shelf
    val picks = f.picked.size
    val any = s != null && s.photos.isNotEmpty() && (f.whole || picks > 0)
    // Its words stand while it fades, the picks let go.
    val said = remember { arrayOf(0) }
    if (any) said[0] = picks
    Layout({
        Button(stringResource(R.string.base_cancel), size = ButtonSize.DOCK) { f.close() }
        Appear(any) {
            val words = when (val n = said[0]) {
                0 -> stringResource(R.string.folder_open_roll)
                1 -> stringResource(R.string.folder_open_photo)
                else -> pluralStringResource(R.plurals.folder_open_photos, n, n)
            }
            Button(words, kind = ButtonKind.ACCENT, size = ButtonSize.DOCK) { if (any) chosen(f.chosen()) }
        }
    }) { keys, c ->
        val gap = FolderStyle.keyGap.roundToPx()
        val laid = keys.map { it.measure(Constraints(maxWidth = c.maxWidth)) }
        val (away, go) = laid.first() to laid.getOrNull(1)
        val beside = go == null || away.width + gap + go.width <= c.maxWidth
        val tall = if (beside) laid.maxOf { it.height } else laid.sumOf { it.height } + gap
        layout(c.maxWidth, tall) {
            away.placeRelative(0, tall - away.height)
            go?.placeRelative(c.maxWidth - go.width, if (beside) tall - go.height else 0)
        }
    }
}

/** A folder: its own folders as rows, then its photos as tiles edge to edge; nothing to open, or its disk gone, in words. */
@Composable
private fun FolderBody(f: Folders, s: FolderView, state: LazyGridState, trip: PrintTrip, go: (String) -> Unit, chosen: (List<String>) -> Unit) {
    if (s.out) return Said(Icons.cardOut, stringResource(R.string.drive_out), stringResource(R.string.drive_out_line))
    if (s.folders.isEmpty() && s.photos.isEmpty()) return Said(Icons.folder, stringResource(R.string.folder_nothing), null)
    LaunchedEffect(f, s, state) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String } to f.shelf }.collect { (keys, now) -> if (now === s) f.sight(keys) }
    }
    LaunchedEffect(s) {
        withFrameNanos {}
        withFrameNanos {}
        trip.landed()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val g = DS.GridStyle
        val columns = maxOf(g.columnsLeast, ((maxWidth + g.gap) / (g.cellMost + g.gap)).toInt())
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.fillMaxSize(), state, PaddingValues(top = DS.SheetStyle.headFade, bottom = FolderStyle.end),
            horizontalArrangement = Arranged.grid, verticalArrangement = Arranged.grid,
        ) {
            items(s.folders, key = { it }, span = { GridItemSpan(maxLineSpan) }, contentType = { 0 }) { path -> FolderRow(f, path, trip) { go(path) } }
            if (s.folders.isNotEmpty() && s.photos.isNotEmpty()) item(key = 0, span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.padding(top = FolderStyle.between)) }
            itemsIndexed(s.photos, key = { _, it -> it }, contentType = { _, _ -> 1 }) { i, path -> FolderTile(f, i, path, trip, chosen) }
        }
    }
}

/** A folder to go into: its fan, its name and its count; it gives under the finger. */
@Composable
private fun FolderRow(f: Folders, path: String, trip: PrintTrip, go: () -> Unit) {
    val s = FolderStyle
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val glance by remember(f, path) { derivedStateOf { f.glances[path] } }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interaction, null, role = Role.Button, onClick = go)
            .padding(horizontal = gutter(), vertical = s.rowPad)
            .graphicsLayer {
                scaleX = press.held
                scaleY = press.held
            },
        horizontalArrangement = s.row,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Fan(f, glance?.first.orEmpty(), trip)
        val waits = waited(f.asked == path)
        val step = saidLate(waits, said(Act.WAITING))
        Column(Modifier.weight(1f), verticalArrangement = Arranged.lines) {
            Label(File(path).name, role = TextRole.LABEL, lines = 2)
            val g = glance
            val said = when {
                waits && step != null -> step.name
                g == null -> ""
                g.photos > 0 -> pluralStringResource(R.plurals.folder_photos, g.photos, g.photos)
                g.folders > 0 -> pluralStringResource(R.plurals.folder_folders, g.folders, g.folders)
                else -> stringResource(R.string.folder_nothing)
            }
            Handover(said) { Label(it, Modifier.semantics { if (waits) liveRegion = LiveRegionMode.Polite }, role = TextRole.CAPTION, tone = Tone.INK2) }
        }
        Appear(waits) { Spinner() }
    }
}

/** A folder's first photos, square, the first on top at the start; the folder's own glyph where it holds none. */
@Composable
private fun Fan(f: Folders, first: List<String>, trip: PrintTrip) {
    val s = FolderStyle
    Box(Modifier.size(s.fan, s.tall).clearAndSetSemantics {}, contentAlignment = Alignment.CenterStart) {
        if (first.isEmpty()) Box(
            Modifier.offset(s.lean).size(s.print).background(DS.Colour.control, RoundedCornerShape(s.glyphCorner)), contentAlignment = Alignment.Center,
        ) { Icon(Icons.folder, Modifier.size(s.glyph), DS.Colour.ink2) }
        for (k in first.take(FANNED).indices.reversed()) {
            val path = first[k]
            val shape = RoundedCornerShape(PileStyle.printRadius)
            Box(
                Modifier.offset(s.lean + s.step * k).size(s.print).travels(trip, path, k).graphicsLayer { rotationZ = s.leans[k] }
                    .shadow(PileStyle.printBlur, shape, ambientColor = PileStyle.printShadow, spotColor = PileStyle.printShadow).clip(shape).background(PileStyle.blank),
            ) { Picture(f, path) }
        }
    }
}

/** The photo at `path` once it is read, cropped to its square; nothing until then. */
@Composable
private fun Picture(f: Folders, path: String) {
    val picture by remember(f, path) { derivedStateOf { f.pictures[path] } }
    val there = fade(picture != null)
    picture?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = there.value }, contentScale = ContentScale.Crop) }
}

/** A photo to open at once with a tap; while some are picked, a tap picks it too, sunk in its cell under a check. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTile(f: Folders, i: Int, path: String, trip: PrintTrip, chosen: (List<String>) -> Unit) {
    val haptics = LocalHaptics.current
    val picking = f.picked.isNotEmpty()
    val picked = path in f.picked
    val sunk by animatePress(picked)
    val name = stringResource(R.string.single_photo, File(path).name)
    val pick = {
        haptics.tick()
        f.pick(path)
    }
    Box(
        Modifier.travels(trip, path, i).fillMaxWidth().aspectRatio(1f)
            .combinedClickable(
                role = if (picking) Role.Checkbox else Role.Button,
                onLongClickLabel = stringResource(R.string.pick_photo),
                onLongClick = pick,
            ) { if (picking) pick() else chosen(listOf(path)) }
            .semantics {
                contentDescription = name
                if (picking) selected = picked
            },
    ) {
        Box(
            Modifier.matchParentSize().graphicsLayer {
                val scale = 1f - (1f - DS.GridStyle.picked) * sunk
                scaleX = scale
                scaleY = scale
            }.drawBehind { drawRect(DS.StripStyle.skeleton) },
        ) { Picture(f, path) }
        val reads by remember(f, path) { derivedStateOf { f.reads(path) } }
        ReadingMark(reads, Modifier.align(Alignment.Center))
        PickMark(picking, picked, Modifier.align(Alignment.TopEnd).padding(DS.GridStyle.markInset))
    }
}

/** Nothing to open here: the thing it is about, one line, and what to do about it. */
@Composable
private fun Said(glyph: ImageVector, title: String, line: String?) {
    val s = FolderStyle
    Column(Modifier.fillMaxWidth().padding(top = s.saidOver), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arranged.headed) {
        Icon(glyph, Modifier.size(s.said), DS.Colour.ink2)
        Label(title, Modifier.widthIn(max = s.saidMost), centred = true, wrap = true, emphasis = true)
        if (line != null) Label(line, Modifier.widthIn(max = s.saidMost), tone = Tone.INK2, centred = true, wrap = true)
    }
}
