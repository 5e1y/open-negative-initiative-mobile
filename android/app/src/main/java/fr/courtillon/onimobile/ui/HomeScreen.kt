package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import fr.courtillon.onimobile.ds.LocalAccentHeld
import fr.courtillon.onimobile.ds.animateSettle
import fr.courtillon.onimobile.ds.noticeRoom
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Masthead
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ONI's mark over its one key, then the roll left last as a wide cover to go back into, the others in a grid of
 * covers, each one press away; a phone with no roll yet is told what a roll is. While access is `asking`, the key is a cap.
 */
@Composable
fun HomeScreen(m: RollModel, pick: () -> Unit, resume: (String) -> Unit, asking: Boolean = false) {
    // A roll whose folder is gone, moved or its card out, is not offered; looked at again each time the app comes back.
    var back by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { back++ }
    val rolls = remember(m.rolls, back) { m.rolls.filter { File(it).isDirectory } }
    // One scroll for both layouts, so turning the phone keeps the roll in view.
    val grid = rememberLazyGridState()
    // The covers run on under the system's bars, the mark and the last cover kept clear of them.
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val (top, bottom) = DS.HomeStyle.top + safe.calculateTopPadding() to DS.HomeStyle.foot + safe.calculateBottomPadding()
    val side = gutter()
    // A notice on Home lies between the mark and the key, an even air above and below it, the tagline giving way.
    val noticed = m.noticeHere() != null
    val room by animateSettle(if (noticed) DS.NoticeStyle.height + DS.NoticeStyle.below * 2 else DS.Space.none)
    CompositionLocalProvider(LocalAccentHeld provides (LocalAccentHeld.current || asking)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // On its side the mark and its key hold the left, the rolls scroll on the right under the thumb.
            if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxHeight().fillMaxWidth(DS.HomeStyle.sideShare).padding(start = side, top = top, bottom = bottom),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Masthead(stringResource(R.string.tagline), Modifier.padding(bottom = DS.HomeStyle.under))
                    Column {
                        // Its notices at the key column's start, just above the key.
                        Box(Modifier.fillMaxWidth().height(room).noticeRoom(middle = true, start = true))
                        Lead(m, pick)
                    }
                }
                Rolls(m, rolls, DS.HomeStyle.wideColumns, DS.HomeStyle.heroWideRatio, resume, grid, PaddingValues(start = side, end = side, top = top, bottom = bottom), Modifier.weight(1f)) {}
            } else {
                Rolls(m, rolls, DS.HomeStyle.columns, DS.HomeStyle.heroRatio, resume, grid, PaddingValues(start = side, end = side, top = top, bottom = bottom), Modifier.fillMaxSize()) {
                    item(key = "lead", span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            // The room runs from the mark's foot to the key's top, at least the notice's height and its air.
                            val under = DS.HomeStyle.under + DS.HomeStyle.gap
                            val held = Modifier.noticeRoom(middle = true).padding(bottom = under).heightIn(min = (room - under).coerceAtLeast(DS.Space.none))
                            Masthead(stringResource(R.string.tagline), quiet = noticed, room = held)
                            Lead(m, pick)
                        }
                    }
                }
            }
        }
    }
}

/** The one key that opens a roll, its progress under it while one opens. */
@Composable
private fun Lead(m: RollModel, pick: () -> Unit) {
    Stack {
        // The access dialog's Autoriser, or a trouble card's key, is then the screen's one blue (see LocalAccentHeld).
        Button(stringResource(R.string.open_roll), Modifier.fillMaxWidth(), icon = Icons.plus, kind = ButtonKind.ACCENT, enabled = !m.busy) { pick() }
        // Laid while idle too, so the column never jumps as a roll opens.
        Progress(null, Modifier.fillMaxWidth().alpha(if (m.busy) 1f else 0f))
    }
}

/** The roll left last as a wide cover, the others in a grid under it; what a roll is when there is none. */
@Composable
private fun Rolls(
    m: RollModel,
    rolls: List<String>,
    columns: Int,
    hero: Float,
    resume: (String) -> Unit,
    state: LazyGridState,
    padding: PaddingValues,
    modifier: Modifier,
    head: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit,
) {
    val whole: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    // A card is at most a column of the screen wide, in pixels: its cover is read no larger.
    val card = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp / columns).roundToPx() }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier,
        state = state,
        contentPadding = padding,
        horizontalArrangement = Arranged.covers,
        verticalArrangement = Arranged.covers,
    ) {
        head()
        if (rolls.isEmpty()) {
            item(key = "empty", span = whole) { Empty(hero) }
        } else {
            val first = rolls.first()
            item(span = whole, key = "hero:$first") { Hero(m, first, named(first, rolls), hero, !m.busy) { resume(first) } }
            if (rolls.size > 1) item(key = "rolls", span = whole) {
                Label(stringResource(R.string.rolls), Modifier.padding(top = DS.HomeStyle.under), role = TextRole.HEADING, tone = Tone.SECONDARY)
            }
            items(rolls.drop(1), key = { it }) { path -> Card(m, path, named(path, rolls), card, !m.busy) { resume(path) } }
        }
    }
}

/** Asks for all-files access, which the roll's files are read through in place; `allowed` opens the system's page. */
@Composable
fun AccessDialog(dismissed: () -> Unit, allowed: () -> Unit) {
    Dialog(stringResource(R.string.access_title), stringResource(R.string.access_note), dismissed) {
        Key(stringResource(R.string.allow), ButtonKind.ACCENT) { allowed() }
    }
}

/** A roll by its folder's name; two rolls of one name are told apart by the folder holding them. */
private fun named(path: String, rolls: List<String>): String {
    val name = File(path).name
    val twin = rolls.count { File(it).name == name } > 1
    return if (twin) "${File(path).parentFile?.name ?: ""}/$name" else name
}

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs; none for a roll never left.
 */
@Composable
private fun cover(m: RollModel, path: String, least: Int = Int.MAX_VALUE): List<ImageBitmap> {
    val context = LocalContext.current
    val tiles by produceState(emptyList<ImageBitmap>(), path, m.covered, least) {
        value = withContext(Dispatchers.IO) {
            val dir = coverOf(context, path)
            (0 until COVER_TILES).mapNotNull { k -> File(dir, "$k.jpg").takeIf { it.isFile }?.let { decoded(it, least) } }
        }
    }
    return tiles
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side: a card holds no hero's cover whole. */
private fun decoded(file: File, least: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/** Shrinks a hair under the finger, as a print pressed on the table. */
@Composable
private fun Modifier.pressable(enabled: Boolean, pressed: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val depth by pressDepth(down)
    val scale = 1f - (1f - DS.HomeStyle.pressed) * depth
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(touch, null, enabled = enabled, onClick = pressed)
}

/** The tiles laid as a contact print: the photo left open wide, two more stacked beside it; a bare film when none. */
@Composable
private fun Mosaic(tiles: List<ImageBitmap>, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).background(DS.FilmStyle.base)) {
        when {
            tiles.isEmpty() -> Box(Modifier.fillMaxSize().drawBehind { perforations() })
            tiles.size < 3 -> Image(tiles[0], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arranged.seams) {
                Image(tiles[0], null, Modifier.weight(2f).fillMaxHeight(), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arranged.seams) {
                    Image(tiles[1], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop)
                    Image(tiles[2], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

/** A film's sprocket holes along both edges, for a roll whose frames are not yet seen. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.perforations() {
    val (w, h) = DS.FilmStyle.holeWidth.toPx() to DS.FilmStyle.holeHeight.toPx()
    val pitch = DS.FilmStyle.holePitch.toPx()
    val rail = DS.FilmStyle.rail.toPx()
    val round = CornerRadius(DS.FilmStyle.holeRadius.toPx())
    // Only whole holes, kept a card's radius in from either side so no corner cuts one, the row centred between.
    val clear = DS.HomeStyle.cardRadius.toPx()
    val run = size.width - 2 * clear
    val n = ((run - w) / pitch).toInt().coerceAtLeast(0) + 1
    var x = clear + (run - (n - 1) * pitch - w) / 2
    repeat(n) {
        drawRoundRect(DS.FilmStyle.hole, Offset(x, (rail - h) / 2), Size(w, h), round)
        drawRoundRect(DS.FilmStyle.hole, Offset(x, size.height - (rail + h) / 2), Size(w, h), round)
        x += pitch
    }
}

/** What a roll holds, as it was left: its photos, or that it waits to be prepared. */
@Composable
private fun said(m: RollModel, path: String): String {
    val (count, ready) = m.meta(path) ?: return ""
    return if (ready == 0) stringResource(R.string.roll_unprepared) else pluralStringResource(R.plurals.photos, count, count)
}

/** The roll left last, wide, its name over its cover: the way back in. */
@Composable
private fun Hero(m: RollModel, path: String, name: String, ratio: Float, enabled: Boolean, open: () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).pressable(enabled, open)) {
        Mosaic(cover(m, path), Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).background(
                Brush.verticalGradient(DS.HomeStyle.shadeFrom to Color.Transparent, 1f to DS.HomeStyle.shade),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(DS.Touch.edge)) {
            Label(stringResource(R.string.carry_on), role = TextRole.CAPTION, tone = Tone.SECONDARY, emphasis = true)
            Label(name, role = TextRole.Z_SCREEN, wrap = true)
            Label(said(m, path), role = TextRole.CAPTION, tone = Tone.SECONDARY)
        }
    }
}

/** Another roll: its cover, its name and what it holds. */
@Composable
private fun Card(m: RollModel, path: String, name: String, wide: Int, enabled: Boolean, open: () -> Unit) {
    Column(Modifier.pressable(enabled, open), verticalArrangement = Arranged.lines) {
        Mosaic(cover(m, path, wide), Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio))
        Label(name, emphasis = true)
        Label(said(m, path), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** No roll yet: a bare film, what a roll is and where to begin. */
@Composable
private fun Empty(ratio: Float) {
    Stack(Modifier.padding(top = DS.HomeStyle.top)) {
        Mosaic(emptyList(), Modifier.fillMaxWidth().aspectRatio(ratio).part(Part.CONTROL))
        Label(stringResource(R.string.empty_title), Modifier.part(Part.TITLE), role = TextRole.Z_TITLE)
        Note(stringResource(R.string.empty_note))
    }
}
