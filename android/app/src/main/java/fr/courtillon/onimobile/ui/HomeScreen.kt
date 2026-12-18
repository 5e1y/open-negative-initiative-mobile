package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ONI's mark over its one key, then the roll left last as a wide cover to go back into, the others in a grid of
 * covers, each one press away; a phone with no roll yet is told what a roll is. While access is `asking`, the key is grey.
 */
@Composable
fun HomeScreen(
    m: RollModel,
    pick: () -> Unit,
    resume: (String) -> Unit,
    asking: Boolean = false,
    acts: RollActs = RollActs(),
    menu: String? = null,
    gone: String? = null,
    grid: LazyGridState = rememberLazyGridState(),
) {
    // A roll whose folder is gone, moved or its card out, stays in its place as a ghost; looked at each time the app comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { m.look() }
    val rolls = listed(m)
    // The cover whose menu is up and the ghost whose sheet is: `menu` and `gone` lay them from the start, for a shot.
    val held = remember { Held(menu, gone) }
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
                Box(Modifier.dimmed(held)) { Masthead() }
                // A ghost's sheet holds the one blue while it is up.
                Box(Modifier.dimmed(held)) { Lead(m, pick, asking || held.sheet != null) }
            }
            WideRolls(m, rolls, held, acts, pick, resume, grid, PaddingValues(start = OnItsSide.gutterWide, end = OnItsSide.gutterWide, top = top, bottom = bottom), Modifier.weight(1f))
        } else {
            Rolls(m, rolls, held, acts, DS.HomeStyle.columns, DS.HomeStyle.heroRatio, pick, resume, grid, PaddingValues(start = DS.Touch.edge, end = DS.Touch.edge, top = top, bottom = bottom), Modifier.fillMaxSize()) {
                item(key = "mast", span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.dimmed(held)) { Masthead() } }
                item(key = "lead", span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.dimmed(held)) { Lead(m, pick, asking || held.sheet != null) } }
            }
        }
        RollLayers(m, held, acts, maxWidth > maxHeight)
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
    held: Held,
    acts: RollActs,
    columns: Int,
    hero: Float,
    pick: () -> Unit,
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
    // The hero's own cover lights the grid behind it; a ghost's sheds none.
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier.halo(m, rolls.firstOrNull()?.takeIf { m.gone(it) == null }, state, padding),
        state = state,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.gap),
        verticalArrangement = Arrangement.spacedBy(DS.HomeStyle.gap),
    ) {
        head()
        if (rolls.isEmpty()) {
            // The bare film opens a roll as the key does, and is held exactly when the key is.
            item(key = "empty", span = whole) { Empty(hero, pick, enabled = !m.busy) }
        } else {
            val first = rolls.first()
            // The hero is the roll left last whatever became of its folder: a ghost there, never another roll in its place.
            item(span = whole, key = "hero:$first") {
                Box(Modifier.animateItem(placementSpec = RollStyle.place).place(m, held, first)) {
                    Hero(m, first, named(first, rolls), hero, !m.busy, held, acts) { held.tap(m, first, resume) }
                }
            }
            if (rolls.size > 1) item(key = "rolls", span = whole) {
                RollsHead(Modifier.animateItem(placementSpec = RollStyle.place).dimmed(held))
            }
            // The grid closes over a roll taken off, and opens again for it undone.
            items(rolls.drop(1), key = { it }) { path ->
                Box(Modifier.animateItem(placementSpec = RollStyle.place).place(m, held, path)) {
                    Card(m, path, named(path, rolls), card, !m.busy, held, acts) { held.tap(m, path, resume) }
                }
            }
        }
    }
}

/** The heading over the other rolls' covers. */
@Composable
private fun RollsHead(modifier: Modifier = Modifier) {
    Label(stringResource(R.string.rolls), modifier.padding(top = DS.Space.s), role = TextRole.SECTION, tone = Tone.SECONDARY)
}

/**
 * The rolls on a phone on its side: the last roll a band measured to the room, so the first row of covers under it is
 * whole at rest; once scrolled, the grid's ends melt into the canvas.
 */
@Composable
private fun WideRolls(
    m: RollModel, rolls: List<String>, held: Held, acts: RollActs, pick: () -> Unit, resume: (String) -> Unit, state: LazyGridState, padding: PaddingValues, modifier: Modifier,
) {
    if (rolls.isEmpty()) {
        // What a roll is, in the middle of the pane's height; it scrolls only in a window too low to hold it.
        Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding), verticalArrangement = Arrangement.Center) {
            // The bare film opens a roll as the key does, and is held exactly when the key is.
            Empty(OnItsSide.heroWideMax, pick, enabled = !m.busy, modifier = Modifier)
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
            subcompose(columns) { for (path in others.take(columns)) CardFace(named(path, rolls), m.gone(path), said(m, path), m.locked(path), Modifier) { Mosaic(emptyList(), it) } }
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
            Rolls(m, rolls, held, acts, fit.columns, fit.ratio, pick, resume, state, padding, ends, card(fit.columns)) {}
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

/** Covers laid by hand in place of the cache's and read at once: a shot draws one frame, before any file is read. */
internal val LocalCovers = staticCompositionLocalOf<((String) -> List<ImageBitmap>)?> { null }

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs; none for a roll never left.
 */
@Composable
private fun cover(m: RollModel, path: String, least: Int = Int.MAX_VALUE): List<ImageBitmap> {
    LocalCovers.current?.let { return it(path) }
    val context = LocalContext.current
    val tiles by produceState(-1 to emptyList<ImageBitmap>(), path, m.covered, least) {
        val count = m.covered
        value = count to withContext(Dispatchers.IO) {
            val dir = coverOf(context, path)
            (0 until COVER_TILES).mapNotNull { k -> File(dir, "$k.jpg").takeIf { it.isFile }?.let { decoded(it, least) } }
        }
    }
    // The open roll's photo as the screen last showed it is its cover until the one written since has been read.
    val own = m.lastCover?.second?.takeIf { path == m.folder && tiles.first <= m.coveredAt }
    return remember(own, tiles) { if (own != null) listOf(own) + tiles.second.drop(1) else tiles.second }
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side: a card holds no hero's cover whole. */
private fun decoded(file: File, least: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/**
 * Shrinks a hair under the finger, as a print pressed on the table; `held` a moment, it is `lifted` off it on a spring.
 * Its `rows` are the roll's own actions, said to a screen reader as they are laid in its menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(enabled: Boolean, lifted: Boolean = false, rows: List<RollRow> = emptyList(), held: (() -> Unit)? = null, pressed: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down && !lifted) DS.HomeStyle.pressed else 1f, tween(DS.Motion.quickMs.toInt()), label = "press")
    val lift by animateFloatAsState(if (lifted) 1f else 0f, RollStyle.grab, label = "lift")
    return graphicsLayer {
        val size = scale + lift * (RollStyle.lift - 1f)
        scaleX = size
        scaleY = size
        translationY = lift * RollStyle.liftY.toPx()
    }
        .semantics {
            customActions = rows.map { row ->
                CustomAccessibilityAction(row.label) {
                    row.act()
                    true
                }
            }
        }
        .combinedClickable(touch, null, enabled = enabled, onLongClick = held, onClick = pressed)
}

/**
 * The tiles laid as a contact print: the photo left open wide, two more stacked beside it; a bare film when none,
 * and under each tile `develop` still brings up from its negative.
 */
@Composable
private fun Mosaic(
    tiles: List<ImageBitmap>,
    modifier: Modifier,
    sleeve: Boolean = false,
    source: String? = null,
    shade: Brush? = null,
    develop: Developing = Developing.Printed,
) {
    // A ghost never seen is an empty sleeve, not a film: no base, its holes in the sleeve's own line.
    val empty = sleeve && tiles.isEmpty()
    val ground = if (empty) Modifier.sleeve(DS.HomeStyle.cardRadius) else Modifier.background(DS.FilmStyle.base)
    Box(modifier.clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).then(ground).drawBehind { if (tiles.isNotEmpty() && develop.wet) perforations() }) {
        when {
            tiles.isEmpty() -> Box(Modifier.fillMaxSize().drawBehind { perforations(if (empty) RollStyle.sleeve else DS.FilmStyle.hole) })
            tiles.size < 3 -> Image(
                tiles[0], null, Modifier.fillMaxSize().coverSource(source, tiles.size, shade), contentScale = ContentScale.Crop,
                alpha = develop.alpha(0), colorFilter = develop.filter(0),
            )
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
                Image(
                    tiles[0], null, Modifier.weight(2f).fillMaxHeight().coverSource(source, tiles.size, shade), contentScale = ContentScale.Crop,
                    alpha = develop.alpha(0), colorFilter = develop.filter(0),
                )
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
                    Image(tiles[1], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop, alpha = develop.alpha(1), colorFilter = develop.filter(1))
                    Image(tiles[2], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop, alpha = develop.alpha(2), colorFilter = develop.filter(2))
                }
            }
        }
    }
}

/** A film's sprocket holes along both edges, for a roll whose frames are not yet seen. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.perforations(ink: Color = DS.FilmStyle.hole) {
    val (w, h) = DS.FilmStyle.holeWidth.toPx() to DS.FilmStyle.holeHeight.toPx()
    val pitch = DS.FilmStyle.holePitch.toPx()
    val rail = DS.FilmStyle.rail.toPx()
    val round = CornerRadius(DS.FilmStyle.holeRadius.toPx())
    // Only whole holes, the row centred so its first and last stand as far from either edge.
    val n = ((size.width - w) / pitch).toInt().coerceAtLeast(0) + 1
    var x = (size.width - (n - 1) * pitch - w) / 2
    repeat(n) {
        drawRoundRect(ink, Offset(x, (rail - h) / 2), Size(w, h), round)
        drawRoundRect(ink, Offset(x, size.height - (rail + h) / 2), Size(w, h), round)
        x += pitch
    }
}

/** What a roll holds, as it was left: its photos, or that it waits to be prepared. */
@Composable
private fun said(m: RollModel, path: String): String {
    val (count, ready) = m.meta(path) ?: return ""
    return if (ready == 0) stringResource(R.string.roll_unprepared) else pluralStringResource(R.plurals.photos, count, count)
}

/**
 * Roll `path`'s last export as its last visit left it, read again as its cover is: the day, or the photos changed since,
 * in words that fit, the shorter after the longer.
 */
@Composable
private fun exported(m: RollModel, path: String): List<String> {
    val record = remember(path, m.covered) { m.exportedRecord(path) } ?: return emptyList()
    val locale = LocalConfiguration.current.locales[0]
    val words = LocalContext.current.resources
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "dMMM") }
    val day = { at: Long -> day(at, pattern, locale) }
    val on = { d: String -> words.getString(R.string.exported_on, d) }
    return listOf(R.plurals.exported_changed_since, R.plurals.exported_changed).map { id ->
        exportedSaid(record.first, record.second, day, on) { words.getQuantityString(id, it, it) }
    }.distinct()
}

/** A roll's export on its cover: a quiet pill on the keycap's grey, in the first of `said` its width holds. */
@Composable
private fun Pill(said: List<String>, modifier: Modifier = Modifier) {
    if (said.isEmpty()) return
    val style = textStyle(TextRole.CAPTION, Tone.SECONDARY)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth - 2 * with(LocalDensity.current) { DS.HomeStyle.pillPadding.roundToPx() }
        val text = said.firstOrNull { measurer.measure(it, style).size.width <= room } ?: said.last()
        Box(
            Modifier.height(DS.HomeStyle.pill).clip(RoundedCornerShape(DS.HomeStyle.pill / 2)).background(DS.HomeStyle.pillFill)
                .padding(horizontal = DS.HomeStyle.pillPadding),
            contentAlignment = Alignment.Center,
        ) { Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY) }
    }
}

/** The roll left last, wide, its name over its cover: the way back in. */
@Composable
private fun Hero(m: RollModel, path: String, name: String, ratio: Float, enabled: Boolean, held: Held, acts: RollActs, open: () -> Unit) {
    // A ghost keeps its cover, dimmed, and says in the roll's own lines why it is out of reach and what brings it back.
    val gone = m.gone(path)
    val tiles = cover(m, path)
    val seen = gone == null || tiles.isNotEmpty()
    val flight = LocalFlight.current
    val context = LocalContext.current
    val shade = remember { Brush.verticalGradient(DS.HomeStyle.shadeFrom to Color.Transparent, 1f to DS.HomeStyle.shade) }
    // The words wait for the photo flown back to be down on the cover, then come over it.
    val worded by animateFloatAsState(if (flight.flies(flightKey(path))) 0f else 1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing), label = "words")
    // A roll within reach flies its cover to the photo's place; a ghost asks where it went instead.
    val entered = {
        if (gone == null) flight.arm(m, context, path, tiles, true, shade)
        open()
    }
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).pressable(enabled, held.menu == path, rollRows(m, path, gone != null, acts), holding(held, path), entered)) {
        // A ghost's cover is its print at once: it develops only once the roll is back within reach.
        Developed(m, path, tiles, Modifier.fillMaxSize().alpha(if (seen) ghostDim(gone) else 1f), develops = gone == null) { shown, laid, develop ->
            Mosaic(shown, laid, sleeve = gone != null, source = path.takeIf { gone == null }, shade = shade, develop = develop)
        }
        if (seen) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).background(shade))
        GhostDisc(gone, Modifier.align(Alignment.TopEnd))
        Column(Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = worded }.padding(DS.SectionStyle.inset), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
            Label(stringResource(if (gone != null) R.string.roll_ghost_hint else R.string.carry_on), role = TextRole.CAPTION, tone = Tone.SECONDARY)
            Label(name, Modifier.alpha(ghostDim(gone, RollStyle.ghostName)), role = TextRole.HEADING, wrap = true)
            GhostMeta(gone, said(m, path), TextRole.VALUE, Tone.SECONDARY, m.locked(path))
            if (gone == null) Pill(exported(m, path), Modifier.padding(top = DS.Space.xs))
        }
    }
}

/** Another roll: its cover, its name and what it holds. */
@Composable
private fun Card(m: RollModel, path: String, name: String, wide: Int, enabled: Boolean, held: Held, acts: RollActs, open: () -> Unit) {
    val gone = m.gone(path)
    val tiles = cover(m, path, wide)
    val seen = gone == null || tiles.isNotEmpty()
    val flight = LocalFlight.current
    val context = LocalContext.current
    val entered = {
        if (gone == null) flight.arm(m, context, path, tiles, false, null)
        open()
    }
    val pressed = Modifier.pressable(enabled, held.menu == path, rollRows(m, path, gone != null, acts), holding(held, path), entered)
    CardFace(name, gone, said(m, path), m.locked(path), pressed, if (gone == null) exported(m, path) else emptyList()) { laid ->
        Developed(m, path, tiles, laid.alpha(if (seen) ghostDim(gone) else 1f), develops = gone == null) { shown, inside, develop ->
            Mosaic(shown, inside, sleeve = gone != null, source = path.takeIf { gone == null }, develop = develop)
        }
    }
}

/** A card's face: its `cover` over its name and what it holds, or why it is out of reach; as high with no tile as with them. */
@Composable
private fun CardFace(
    name: String,
    gone: Presence?,
    said: String,
    locked: Boolean,
    modifier: Modifier,
    pill: List<String> = emptyList(),
    cover: @Composable (Modifier) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DS.Space.xs)) {
        Box {
            cover(Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio))
            GhostDisc(gone, Modifier.align(Alignment.TopEnd))
            Pill(pill, Modifier.align(Alignment.BottomStart).padding(DS.Space.s))
        }
        Label(name, Modifier.alpha(ghostDim(gone, RollStyle.ghostName)), role = TextRole.LABEL, weight = DS.Type.strong)
        GhostMeta(gone, said, TextRole.CAPTION, Tone.TERTIARY, locked)
    }
}

/**
 * No roll yet: a bare film that opens a roll as the key does, what a roll is and where to begin, then how scans reach
 * the phone, folded until asked (`told`).
 */
@Composable
internal fun Empty(ratio: Float, pick: () -> Unit, enabled: Boolean, told: Boolean = false, modifier: Modifier = Modifier.padding(top = DS.Space.l)) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
        // Pressed like a cover; TalkBack keeps the Open key as the one stop for this action.
        Mosaic(emptyList(), Modifier.fillMaxWidth().aspectRatio(ratio).clearAndSetSemantics {}.pressable(enabled, pressed = pick))
        Label(stringResource(R.string.empty_title), role = TextRole.HEADING)
        Column {
            Note(stringResource(R.string.empty_note))
            NoScans(told)
        }
    }
}

/** "No scans on this phone?" as a quiet underlined question, its answer unfolding in place under it and folding again. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoScans(told: Boolean) {
    var open by rememberSaveable { mutableStateOf(told) }
    val state = stringResource(if (open) R.string.fold_shown else R.string.fold_hidden)
    // The answer kept in view as it unfolds, the pane's foot margin under it, where the pane ends (a phone on its side).
    val seen = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val foot = with(LocalDensity.current) { DS.Space.l.toPx() }
    Column(
        Modifier.bringIntoViewRequester(seen).onSizeChanged { size ->
            if (open) scope.launch { seen.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + foot)) }
        },
    ) {
        Row(
            Modifier
                .heightIn(min = DS.Touch.target)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { open = !open }
                .semantics { stateDescription = state },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The underline is its only mark: never the accent, which stays the Open key's.
            BasicText(stringResource(R.string.empty_no_scans), style = textStyle(TextRole.CAPTION, Tone.SECONDARY).copy(textDecoration = TextDecoration.Underline))
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)) + fadeIn(tween(DS.Motion.fadeInMs)),
            exit = shrinkVertically(spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)) + fadeOut(tween(DS.Motion.fadeOutMs)),
        ) {
            Label(stringResource(R.string.empty_no_scans_how), Modifier.padding(top = DS.Space.xs), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
    }
}
