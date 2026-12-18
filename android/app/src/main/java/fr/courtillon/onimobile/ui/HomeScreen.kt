package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ONI's mark over its one key, then the roll left last as a wide cover to go back into, the others in a grid of
 * covers, each one press away; a phone with no roll yet is told what a roll is. While access is `asking`, the key is grey.
 */
@Composable
fun HomeScreen(m: RollModel, pick: () -> Unit, resume: (String) -> Unit, asking: Boolean = false, grid: LazyGridState = rememberLazyGridState()) {
    // A roll whose folder is gone, moved or its card out, is not offered; looked at again each time the app comes back.
    var back by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { back++ }
    val rolls = remember(m.rolls, back) { m.rolls.filter { File(it).isDirectory } }
    // The covers run on under the system's bars, the mark and the last cover kept clear of them.
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val (top, bottom) = DS.HomeStyle.top + safe.calculateTopPadding() to DS.Space.l + safe.calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // One `grid` scroll for both layouts, so turning the phone keeps the roll in view.
        // On its side the mark and its key hold the left, the rolls scroll on the right under the thumb.
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxHeight().fillMaxWidth(DS.HomeStyle.sideShare).padding(start = DS.Touch.edge, top = top).footKeys(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Masthead()
                Lead(m, pick, asking)
            }
            WideRolls(m, rolls, resume, grid, PaddingValues(start = OnItsSide.gutterWide, end = OnItsSide.gutterWide, top = top, bottom = bottom), Modifier.weight(1f))
        } else {
            Rolls(m, rolls, DS.HomeStyle.columns, DS.HomeStyle.heroRatio, resume, grid, PaddingValues(start = DS.Touch.edge, end = DS.Touch.edge, top = top, bottom = bottom), Modifier.fillMaxSize()) {
                item(key = "mast", span = { GridItemSpan(maxLineSpan) }) { Masthead() }
                item(key = "lead", span = { GridItemSpan(maxLineSpan) }) { Lead(m, pick, asking) }
            }
        }
    }
}

/** The one key that opens a roll, its progress under it while one opens; a keycap while access is `asking`. */
@Composable
private fun Lead(m: RollModel, pick: () -> Unit, asking: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(DS.Space.s)) {
        // The access dialog's Autoriser is then the screen's one blue.
        val kind = if (asking) ButtonKind.KEYCAP else ButtonKind.ACCENT
        Button(stringResource(R.string.open_roll), Modifier.fillMaxWidth(), icon = Icons.plus, kind = kind, enabled = !m.busy) { pick() }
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
    wide: Int? = null,
    head: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit,
) {
    val whole: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    // A card's cover is read no larger than the card: `wide` pixels where measured, else a column of the screen.
    val card = wide ?: with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp / columns).roundToPx() }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier,
        state = state,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.gap),
        verticalArrangement = Arrangement.spacedBy(DS.HomeStyle.gap),
    ) {
        head()
        if (rolls.isEmpty()) {
            item(key = "empty", span = whole) { Empty(hero) }
        } else {
            val first = rolls.first()
            item(span = whole, key = "hero:$first") { Hero(m, first, named(first, rolls), hero, !m.busy) { resume(first) } }
            if (rolls.size > 1) item(key = "rolls", span = whole) { RollsHead() }
            items(rolls.drop(1), key = { it }) { path -> Card(m, path, named(path, rolls), card, !m.busy) { resume(path) } }
        }
    }
}

/** The heading over the other rolls' covers. */
@Composable
private fun RollsHead() {
    Label(stringResource(R.string.rolls), Modifier.padding(top = DS.Space.s), role = TextRole.SECTION, tone = Tone.SECONDARY)
}

/**
 * The rolls on a phone on its side: the last roll a band measured to the room, so the first row of covers under it is
 * whole at rest; once scrolled, the grid's ends melt into the canvas.
 */
@Composable
private fun WideRolls(m: RollModel, rolls: List<String>, resume: (String) -> Unit, state: LazyGridState, padding: PaddingValues, modifier: Modifier) {
    if (rolls.isEmpty()) {
        // What a roll is, in the middle of the pane's height; it scrolls only in a window too low to hold it.
        Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding), verticalArrangement = Arrangement.Center) {
            Empty(OnItsSide.heroWideMax, Modifier)
        }
        return
    }
    val others = rolls.drop(1)
    SubcomposeLayout(modifier) { constraints ->
        val gap = DS.HomeStyle.gap.toPx()
        val width = constraints.maxWidth - (padding.calculateLeftPadding(layoutDirection) + padding.calculateRightPadding(layoutDirection)).toPx()
        val room = constraints.maxHeight - (padding.calculateTopPadding() + padding.calculateBottomPadding()).toPx()
        val card = { columns: Int -> ((width - (columns - 1) * gap) / columns).toInt().coerceAtLeast(0) }
        val header = if (others.isEmpty()) 0 else subcompose("header") { RollsHead() }.maxOf { it.measure(Constraints(maxWidth = width.toInt().coerceAtLeast(0))).height }
        // The first row as its columns lay it, measured bare: a cover's tiles add nothing to its height.
        val fit = homeFit(width, room, header.toFloat(), gap, OnItsSide.cardMinWide.toPx(), others.size) { columns ->
            subcompose(columns) { for (path in others.take(columns)) CardFace(emptyList(), named(path, rolls), said(m, path), Modifier) }
                .maxOf { it.measure(Constraints.fixedWidth(card(columns))).height }.toFloat()
        }
        val grid = subcompose("grid") {
            // An end melts only while covers lie past it; until the grid is laid, the fit says whether any lie under.
            val more by remember(state, fit, others.size) {
                derivedStateOf { if (state.layoutInfo.totalItemsCount == 0) !fit.whole || others.size > fit.columns else state.canScrollForward }
            }
            val scrolled by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 } }
            val above by animateFloatAsState(if (scrolled) 1f else 0f, tween(if (scrolled) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "above")
            val below by animateFloatAsState(if (more) 1f else 0f, tween(if (more) DS.Motion.fadeInMs else DS.Motion.fadeOutMs), label = "below")
            val ends = Modifier.fillMaxSize().fadeEnds(vertical = true, above, below, OnItsSide.homeFade)
            Rolls(m, rolls, fit.columns, fit.ratio, resume, state, padding, ends, card(fit.columns)) {}
        }.first().measure(constraints)
        layout(grid.width, grid.height) { grid.place(0, 0) }
    }
}

/** Asks for all-files access, which the roll's files are read through in place; `allowed` opens the system's page. */
@Composable
fun AccessDialog(dismissed: () -> Unit, allowed: () -> Unit) {
    Dialog(stringResource(R.string.access_title), stringResource(R.string.access_note), dismissed) {
        Button(stringResource(R.string.allow), kind = ButtonKind.ACCENT) { allowed() }
    }
}

/** A roll by its folder's name; two rolls of one name are told apart by the folder holding them. */
private fun named(path: String, rolls: List<String>): String {
    val name = File(path).name
    val twin = rolls.count { File(it).name == name } > 1
    return if (twin) "${File(path).parentFile?.name ?: ""}/$name" else name
}

@Composable
private fun Masthead() {
    Column(Modifier.padding(bottom = DS.Space.s)) {
        BasicText(
            "ONI",
            style = TextStyle(
                fontFamily = DS.Type.brandFamily,
                fontWeight = FontWeight.Black,
                fontSize = DS.HomeStyle.mark,
                lineHeight = DS.HomeStyle.markLine,
                letterSpacing = DS.HomeStyle.markTrack,
                color = DS.Ink.primary,
            ),
        )
        Label(stringResource(R.string.tagline), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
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
    val scale by animateFloatAsState(if (down) DS.HomeStyle.pressed else 1f, tween(DS.Motion.quickMs.toInt()), label = "press")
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
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
                Image(tiles[0], null, Modifier.weight(2f).fillMaxHeight(), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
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
    // Only whole holes, the row centred so its first and last stand as far from either edge.
    val n = ((size.width - w) / pitch).toInt().coerceAtLeast(0) + 1
    var x = (size.width - (n - 1) * pitch - w) / 2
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
        Column(Modifier.align(Alignment.BottomStart).padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Label(stringResource(R.string.carry_on), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            Label(name, role = TextRole.HEADING, wrap = true)
            Label(said(m, path), role = TextRole.VALUE, tone = Tone.SECONDARY)
        }
    }
}

/** Another roll: its cover, its name and what it holds. */
@Composable
private fun Card(m: RollModel, path: String, name: String, wide: Int, enabled: Boolean, open: () -> Unit) {
    CardFace(cover(m, path, wide), name, said(m, path), Modifier.pressable(enabled, open))
}

/** A card's face: its `tiles` as a cover over its name and what it holds; as high with no tile as with them. */
@Composable
private fun CardFace(tiles: List<ImageBitmap>, name: String, said: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        Mosaic(tiles, Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio))
        Label(name, role = TextRole.LABEL, weight = DS.Type.strong)
        Label(said, role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** No roll yet: a bare film, what a roll is and where to begin. */
@Composable
private fun Empty(ratio: Float, modifier: Modifier = Modifier.padding(top = DS.Space.l)) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
        Mosaic(emptyList(), Modifier.fillMaxWidth().aspectRatio(ratio))
        Label(stringResource(R.string.empty_title), role = TextRole.HEADING)
        Note(stringResource(R.string.empty_note))
    }
}
