package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.Print
import fr.courtillon.onimobile.ds.PrintLayout
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.Meta
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.coverOf
import fr.courtillon.onimobile.roll.promise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A roll's cover tiles for a print at most `least` pixels wide. */
typealias Covers = @Composable (path: String, least: Int) -> List<ImageBitmap>

/**
 * ONI's mark, the roll left last as a print to go back into, the others in a grid of prints, and the one key that opens
 * a roll docked under the thumb; on its side the mark and the key hold the left. While access is `asking`, the key is
 * a plain keycap. `covers` reads a roll's tiles, `grid` holds the scroll across a turn of the phone.
 */
@Composable
fun HomeScreen(
    m: RollModel,
    pick: () -> Unit,
    resume: (String) -> Unit,
    asking: Boolean = false,
    grid: LazyGridState = rememberLazyGridState(),
    covers: Covers = { path, least -> cover(m, path, least) },
) {
    // A roll whose folder is gone, moved or its card out, is not offered; looked at again each time the app comes back.
    var back by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { back++ }
    val rolls = remember(m.rolls, back) { m.rolls.filter { File(it).isDirectory } }
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val (top, bar) = safe.calculateTopPadding() to safe.calculateBottomPadding()
    val side = gutter()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < DS.HomeStyle.compactFrom
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxHeight().fillMaxWidth(DS.HomeStyle.sideShare)
                    .padding(start = side, end = DS.Rhythm.gutter, top = top, bottom = max(DS.DockStyle.foot, bar + DS.DockStyle.overBar)),
                verticalArrangement = Arrangement.Center,
            ) {
                Masthead(compact = false, narrow = false, wide = true)
                Spacer(Modifier.height(DS.HomeStyle.sideGap))
                OpenKey(pick, asking, Modifier.widthIn(max = DS.HomeStyle.sideKey).fillMaxWidth())
                Spacer(Modifier.height(DS.Rhythm.label))
                // Laid while idle too, so nothing moves as a roll opens.
                Progress(null, Modifier.widthIn(max = DS.HomeStyle.sideKey).height(DS.DockStyle.progress).alpha(if (m.busy) 1f else 0f))
            }
            val pad = PaddingValues(end = side, top = top + DS.HomeStyle.compactTop, bottom = max(DS.DockStyle.foot, bar + DS.DockStyle.overBar))
            Rolls(m, rolls, true, covers, resume, grid, pad, Modifier.weight(1f)) {}
        } else Box(Modifier.fillMaxSize()) {
            val dock = rememberDockState()
            val compact = rolls.isNotEmpty()
            val pad = PaddingValues(start = side, end = side, top = top, bottom = dock.reserve)
            Rolls(m, rolls, false, covers, resume, grid, pad, Modifier.fillMaxSize()) {
                item(key = "mast", span = whole) {
                    Moving {
                        Crossfade(compact, animationSpec = tween(DS.HomeStyle.mastheadMs), label = "masthead") { signature ->
                            Masthead(signature, narrow, Modifier.padding(top = if (signature) DS.HomeStyle.compactTop else DS.HomeStyle.markTop, bottom = DS.Space.s))
                        }
                    }
                }
            }
            if (compact) Pinned(grid, top)
            Dock(dock, working = m.busy) { OpenKey(pick, asking) }
        }
    }
}

/** An item of the grid, moved to its new place on the release spring as the grid around it changes. */
@Composable
private fun LazyGridItemScope.Moving(content: @Composable () -> Unit) {
    Box(Modifier.animateItem(fadeInSpec = null, placementSpec = DS.Spring.pop(IntOffset.VisibilityThreshold), fadeOutSpec = null)) { content() }
}

private val whole: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/**
 * The one key that opens a roll, docked: the screen's one blue, never greyed, a plain keycap while access is `asking`,
 * the app's commit felt as it is let go.
 */
@Composable
private fun OpenKey(pick: () -> Unit, asking: Boolean, modifier: Modifier = Modifier) {
    // The access dialog's Autoriser is then the screen's one blue; the accent key's commit is felt as it is let go.
    val kind = if (asking) ButtonKind.KEYCAP else ButtonKind.ACCENT
    Button(stringResource(R.string.open_roll), modifier, icon = Icons.plusBold, kind = kind, size = ButtonSize.DOCK) { pick() }
}

/** The roll left last as a print, the others in a grid under their section's title; what a roll is when there is none. */
@Composable
private fun Rolls(
    m: RollModel,
    rolls: List<String>,
    wide: Boolean,
    covers: Covers,
    resume: (String) -> Unit,
    state: LazyGridState,
    padding: PaddingValues,
    modifier: Modifier,
    head: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit,
) {
    val columns = if (wide) DS.HomeStyle.wideColumns else DS.HomeStyle.columns
    // A card is at most a column of the screen wide, in pixels: its cover is read no larger.
    val card = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp / columns).roundToPx() }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier,
        state = state,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.columnGap),
    ) {
        head()
        if (rolls.isEmpty()) {
            item(key = "empty", span = whole) { Moving { Empty(wide) } }
            return@LazyVerticalGrid
        }
        val first = rolls.first()
        item(span = whole, key = "hero:$first") {
            Moving { Hero(m, first, covers(first, Int.MAX_VALUE), twin(first, rolls), wide, !m.busy) { resume(first) } }
        }
        if (rolls.size > 1) item(key = "rolls", span = whole) { Moving { Heading(rolls.size - 1) } }
        items(rolls.drop(1), key = { it }) { path ->
            Moving { Card(m, path, covers(path, card), twin(path, rolls), !m.busy, Modifier.padding(bottom = DS.HomeStyle.rowGap)) { resume(path) } }
        }
    }
}

/** Asks for all-files access, which the roll's files are read through in place; `allowed` opens the system's page. */
@Composable
fun AccessDialog(dismissed: () -> Unit, allowed: () -> Unit) {
    Dialog(stringResource(R.string.access_title), stringResource(R.string.access_note), dismissed) {
        Button(stringResource(R.string.allow), kind = ButtonKind.ACCENT) { allowed() }
    }
}

/** Where a roll lies, by its last folders, when another roll has its name; none when its name is its own. */
private fun twin(path: String, rolls: List<String>): String? {
    val name = File(path).name
    if (rolls.count { File(it).name == name } < 2) return null
    return generateSequence(File(path).parentFile) { it.parentFile }.take(DS.HomeStyle.twinDepth).map { it.name }.filter { it.isNotEmpty() }
        .toList().reversed().joinToString(File.separator)
}

/** ONI's mark in the title face at `size`. */
@Composable
private fun Mark(size: TextUnit, track: TextUnit, modifier: Modifier = Modifier) {
    BasicText("ONI", modifier, style = TextStyle(fontFamily = DS.Type.brandFamily, fontWeight = FontWeight.Black, fontSize = size, lineHeight = size, letterSpacing = track, color = DS.Ink.primary))
}

@Composable
private fun Tagline(modifier: Modifier = Modifier) {
    Label(stringResource(R.string.tagline), modifier, role = TextRole.CAPTION, tone = Tone.TERTIARY, tracking = DS.HomeStyle.taglineTrack)
}

/**
 * The mark alone over its tagline while there is no roll, `wide` in a phone on its side's column; once there are
 * rolls, a signature: the mark smaller, the
 * tagline on its baseline beside it, under it when the row is too short for both, and none on a `narrow` phone.
 */
@Composable
private fun Masthead(compact: Boolean, narrow: Boolean, modifier: Modifier = Modifier, wide: Boolean = false) {
    val (size, track) = when {
        compact -> DS.HomeStyle.compactMark to DS.HomeStyle.compactMarkTrack
        wide -> DS.HomeStyle.wideMark to DS.HomeStyle.wideMarkTrack
        else -> DS.HomeStyle.mark to DS.HomeStyle.markTrack
    }
    Layout({ Mark(size, track); Tagline() }, modifier) { (mark, tagline), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val m = mark.measure(loose)
        val t = tagline.measure(loose)
        val width = constraints.maxWidth
        val besides = compact && m.width + DS.HomeStyle.taglineGap.roundToPx() + t.width <= width
        when {
            compact && narrow -> {
                val row = maxOf(DS.HomeStyle.compactRow.roundToPx(), m.height)
                layout(width, row) { m.place(0, (row - m.height) / 2) }
            }
            besides -> {
                val row = maxOf(DS.HomeStyle.compactRow.roundToPx(), m.height)
                val y = (row - m.height) / 2
                layout(width, row) {
                    m.place(0, y)
                    t.place(m.width + DS.HomeStyle.taglineGap.roundToPx(), y + m[FirstBaseline] - t[FirstBaseline])
                }
            }
            else -> {
                // Under the mark's baseline, not its line box: the capitals have no descent to keep room for.
                val y = m[FirstBaseline] + DS.HomeStyle.taglineUnder.roundToPx()
                layout(width, maxOf(m.height, y + t.height)) {
                    m.place(0, 0)
                    t.place(0, y)
                }
            }
        }
    }
}

/** Once the masthead has scrolled away, the mark pinned small over the ground, fading the grid under it. */
@Composable
private fun Pinned(grid: LazyGridState, top: Dp) {
    val after = with(LocalDensity.current) { DS.HomeStyle.pinnedAfter.roundToPx() }
    val pinned by remember(grid) { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > after } }
    val shown by animateFloatAsState(if (pinned) 1f else 0f, tween(DS.HomeStyle.pinnedMs, easing = FastOutSlowInEasing), label = "pinned")
    if (shown <= 0f) return
    val ground = DS.Colour.ground.copy(alpha = DS.HomeStyle.pinnedOver)
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = shown }) {
        Box(Modifier.fillMaxWidth().height(top + DS.HomeStyle.pinned).background(ground).padding(start = gutter(), top = top), contentAlignment = Alignment.CenterStart) {
            Mark(DS.HomeStyle.pinnedMark, DS.HomeStyle.compactMarkTrack)
        }
        Box(Modifier.fillMaxWidth().height(DS.HomeStyle.pinnedFade).background(Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)))))
    }
}

/** The section's title over the other rolls, their count on its baseline. */
@Composable
private fun Heading(count: Int) {
    Row(Modifier.padding(top = DS.HomeStyle.sectionAbove, bottom = DS.HomeStyle.sectionBelow), horizontalArrangement = Arrangement.spacedBy(DS.HomeStyle.countGap)) {
        BasicText(
            stringResource(R.string.rolls),
            Modifier.alignByBaseline(),
            style = textStyle(TextRole.SECTION).copy(fontSize = DS.HomeStyle.section, lineHeight = DS.HomeStyle.sectionLine),
        )
        Label(stringResource(R.string.rolls_count, count), Modifier.alignByBaseline(), role = TextRole.CAPTION, tone = Tone.TERTIARY, figures = true)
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

/** Sinks a hair under the finger on the press spring, as a print pressed on the table, and comes back on the release's. */
@Composable
private fun Modifier.pressable(enabled: Boolean, pressed: () -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val spring = if (down) DS.Spring.press<Float>() else DS.Spring.pop()
    val scale by animateFloatAsState(if (down) DS.HomeStyle.pressed else 1f, spring, label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(touch, null, enabled = enabled, onClick = pressed)
}

/** What a tap on a roll promises, in a line: where it opens, what is ready, or that it waits to be prepared. */
@Composable
private fun said(meta: Meta?, short: Boolean): String {
    meta ?: return ""
    return when (promise(meta)) {
        Promise.AT -> stringResource(if (short) R.string.roll_at_short else R.string.roll_at, meta.pos ?: 0, meta.count)
        Promise.PARTIAL -> stringResource(if (short) R.string.roll_ready_short else R.string.roll_ready, meta.ready, meta.count)
        Promise.PREPARE -> pluralStringResource(R.plurals.roll_scans, meta.count, meta.count).let {
            if (short) stringResource(R.string.roll_said, stringResource(R.string.roll_prepare), it) else it
        }
        Promise.COUNT -> pluralStringResource(R.plurals.photos, meta.count, meta.count)
        Promise.OPEN -> ""
    }
}

/**
 * The roll left last, wide: the very photo a tap lands on, alone, its name over it with where it opens; on a phone on
 * its side a wide band. Read as one sentence by a screen reader.
 */
@Composable
private fun Hero(m: RollModel, path: String, tiles: List<ImageBitmap>, twin: String?, wide: Boolean, enabled: Boolean, open: () -> Unit) {
    val meta = m.meta(path)
    val eyebrow = stringResource(if (promise(meta) == Promise.PREPARE) R.string.roll_prepare else R.string.roll_open)
    val name = File(path).name
    val line = said(meta, short = false)
    val told = if (line.isEmpty()) stringResource(R.string.roll_said, eyebrow, name) else stringResource(R.string.roll_told, eyebrow, name, line)
    val ratio = if (wide) DS.HomeStyle.heroWideRatio else DS.HomeStyle.heroRatio
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).pressable(enabled, open).clearAndSetSemantics { contentDescription = told }) {
        Print(tiles.take(1), DS.HomeStyle.heroRadius, PrintLayout.SINGLE, scrim = true, modifier = Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.BottomStart).padding(DS.HomeStyle.heroPad), verticalArrangement = Arrangement.spacedBy(DS.HomeStyle.heroLines)) {
            Label(eyebrow, role = TextRole.CAPTION, tone = Tone.SECONDARY, weight = FontWeight.Medium, tracking = DS.HomeStyle.track)
            BasicText(
                name,
                style = textStyle(TextRole.HEADING).copy(
                    fontSize = if (wide) DS.HomeStyle.heroWideName else DS.HomeStyle.heroName,
                    lineHeight = if (wide) DS.HomeStyle.heroWideNameLine else DS.HomeStyle.heroNameLine,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (line.isNotEmpty()) Label(line, role = TextRole.CAPTION, tone = Tone.SECONDARY, figures = true)
            if (twin != null) Label(stringResource(R.string.roll_twin, twin), role = TextRole.CAPTION, tone = Tone.TERTIARY)
        }
    }
}

/** Another roll: its contact print, its name and what a tap on it promises, where it lies when another has its name. */
@Composable
private fun Card(m: RollModel, path: String, tiles: List<ImageBitmap>, twin: String?, enabled: Boolean, modifier: Modifier, open: () -> Unit) {
    Column(modifier.pressable(enabled, open), verticalArrangement = Arrangement.spacedBy(DS.Space.xxs)) {
        Print(tiles, DS.HomeStyle.cardRadius, PrintLayout.CONTACT, scrim = false, modifier = Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio))
        Spacer(Modifier.height(DS.HomeStyle.cardGap - DS.Space.xxs))
        BasicText(
            File(path).name,
            style = textStyle(TextRole.LABEL).copy(fontSize = DS.HomeStyle.cardName, lineHeight = DS.HomeStyle.cardNameLine, fontWeight = DS.Type.strong),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val line = said(m.meta(path), short = true)
        if (line.isNotEmpty()) Label(line, role = TextRole.CAPTION, tone = Tone.TERTIARY, figures = true)
        if (twin != null) Label(stringResource(R.string.roll_twin, twin), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** No roll yet: a bare film where the hero will be, what a roll is and where to begin. */
@Composable
private fun Empty(wide: Boolean) {
    // On its side the film tops the pane as the hero would; upright it keeps the masthead's air.
    Column(if (wide) Modifier else Modifier.padding(top = DS.HomeStyle.sideGap), verticalArrangement = Arrangement.spacedBy(DS.Space.m)) {
        val ratio = if (wide) DS.HomeStyle.heroWideRatio else DS.HomeStyle.heroRatio
        Print(emptyList(), DS.HomeStyle.heroRadius, PrintLayout.SINGLE, scrim = false, modifier = Modifier.fillMaxWidth().aspectRatio(ratio))
        Label(stringResource(R.string.empty_title), role = TextRole.HEADING)
        Note(stringResource(R.string.empty_note))
    }
}
