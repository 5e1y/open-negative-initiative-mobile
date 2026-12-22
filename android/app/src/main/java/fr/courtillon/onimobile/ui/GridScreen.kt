package fr.courtillon.onimobile.ui

import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.fade
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.roll.RollModel
import java.io.File
import kotlinx.coroutines.flow.first
import kotlin.math.max
import kotlin.math.roundToInt

/** Photo `i`'s number on the edge print, from 1 in the roll's order; the flat-field has none and takes none. */
internal fun frameNumber(i: Int, flat: Int?): Int? = when {
    i == flat -> null
    flat != null && flat < i -> i
    else -> i + 1
}

/** A grid tile's corner mark: retouched, or a picture never read. */
internal enum class GridMark { NONE, EDITED, UNREAD }

/**
 * The open roll's photos as the Photos app lays them: square tiles edge to edge under its name and Back; a tap opens
 * that photo in the editor. Tiles are the strip's own, drawn by its worker; no RAW is read for one.
 */
@Composable
internal fun GridScreen(m: RollModel, back: () -> Unit, open: (Int) -> Unit) {
    val roll = m.roll
    val frames = remember(roll, m.flat) { roll?.photos?.indices?.filter { it != m.flat } ?: emptyList() }
    // The photo the editor stands on, an open still pending included: its tile is the one flown to.
    val at = m.onStage()
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = max(0, frames.indexOf(at)))
    // The open photo stands in the grid's middle unless it is in sight whole: paged in the editor, its tile is where it lands.
    LaunchedEffect(state, at, frames) {
        val i = frames.indexOf(at)
        if (i < 0) return@LaunchedEffect
        // Measured first: before its first layout the grid has no height to centre the tile in.
        snapshotFlow { state.layoutInfo.viewportSize.height }.first { it > 0 }
        val info = state.layoutInfo
        val seen = info.visibleItemsInfo.firstOrNull { it.index == i }
        if (seen != null && seen.offset.y >= 0 && seen.offset.y + seen.size.height <= info.viewportEndOffset) return@LaunchedEffect
        val cell = info.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
        state.scrollToItem(i, -(info.viewportSize.height - cell) / 2)
    }
    LaunchedEffect(m) { m.retryFailed() }
    LaunchedEffect(state, frames) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.let { v -> v.firstOrNull()?.index to v.lastOrNull()?.index } }.collect { (a, b) ->
            if (a == null || b == null || frames.isEmpty()) return@collect
            val seen = frames[a.coerceIn(frames.indices)]..frames[b.coerceIn(frames.indices)]
            m.want(seen.first, seen)
        }
    }
    Column(Modifier.fillMaxSize()) {
        RollHead(m, back)
        PhotoGrid(frames, state) { k, i -> GridTile(m, i, k, open) }
    }
}

/**
 * The open roll's one bar over its photos: Back, its name, its canister at the end. `under`, what is being done to it,
 * comes below its name, which moves up for it; `end` lies before the canister.
 */
@Composable
internal fun RollHead(m: RollModel, back: () -> Unit, under: String? = null, words: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    val s = DS.GridStyle
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = s.bar).padding(horizontal = s.barEdge), verticalAlignment = Alignment.CenterVertically) {
        BackKey(back)
        Column(Modifier.weight(1f).padding(start = DS.StepHeadStyle.titleGap)) {
            Label(m.folder?.let { File(it).name }.orEmpty(), role = TextRole.TITLE)
            val shown by animateChrome(if (under != null) 1f else 0f)
            val last = remember { arrayOf("") }.also { if (under != null) it[0] = under }
            if (under != null || shown > 0f) Label(
                last[0],
                words.layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    layout(p.width, (p.height * shown).roundToInt()) { p.place(0, 0) }
                }.graphicsLayer { alpha = shown },
                role = TextRole.CAPTION, tone = Tone.INK2, figures = true,
            )
        }
        end()
        HeadSticker(m, Modifier.arrivalHead())
    }
}

/** The roll's photos in square cells edge to edge, by place and photo. */
@Composable
internal fun PhotoGrid(frames: List<Int>, state: LazyGridState, modifier: Modifier = Modifier, scrolls: Boolean = true, tile: @Composable LazyGridItemScope.(k: Int, i: Int) -> Unit) {
    val s = DS.GridStyle
    BoxWithConstraints(modifier.fillMaxSize()) {
        val columns = max(s.columnsLeast, (maxWidth / s.cellMost).toInt())
        LazyVerticalGrid(
            GridCells.Fixed(columns),
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
            horizontalArrangement = Arranged.grid,
            verticalArrangement = Arranged.grid,
            userScrollEnabled = scrolls,
        ) {
            itemsIndexed(frames, key = { _, i -> i }) { k, i -> tile(k, i) }
        }
    }
}

@Composable
private fun GridTile(m: RollModel, i: Int, k: Int, open: (Int) -> Unit) {
    // Read through derived states: a tile landing elsewhere in the roll changes the maps, not this tile.
    val gf = LocalGridFlight.current
    val tile by remember(m, gf, i) { derivedStateOf { gf?.left?.invoke(i) ?: m.tiles[i] } }
    val mark by remember(m, i) {
        derivedStateOf {
            when {
                i in m.failed -> GridMark.UNREAD
                m.marks.getOrNull(i)?.edited == true -> GridMark.EDITED
                else -> GridMark.NONE
            }
        }
    }
    val number = frameNumber(i, m.flat) ?: (i + 1)
    val said = listOfNotNull(
        stringResource(R.string.grid_frame, number),
        when (mark) {
            GridMark.UNREAD -> stringResource(R.string.tile_mark_unread)
            GridMark.EDITED -> stringResource(R.string.tile_mark_edited)
            GridMark.NONE -> null
        },
    ).joinToString(", ")
    val base = Modifier.arrivalTile(k).gridArrival(m, i).gridTile(i).fillMaxWidth().aspectRatio(1f)
        .drawBehind { drawRect(DS.StripStyle.skeleton) }
        .clickable(role = Role.Button) { open(i) }.semantics { contentDescription = said }
    // A tile that comes while its cell is in sight fades in; one already made when the cell is laid shows at once.
    val shown = fade(tile != null)
    Box(base.gridMark(mark)) {
        tile?.let { t -> Image(t, null, Modifier.matchParentSize().graphicsLayer { alpha = shown.value }, contentScale = ContentScale.Crop) }
    }
}

/** The strip's corner badge, small in the tile's top-right corner: a dot retouched, '!' unread. */
internal fun Modifier.gridMark(mark: GridMark): Modifier = if (mark == GridMark.NONE) this else drawWithContent {
    drawContent()
    val st = DS.StripStyle
    val r = st.markDisc.toPx() / 2
    val inset = DS.GridStyle.markInset.toPx()
    val c = Offset(size.width - inset - r, inset + r)
    drawCircle(st.markRimInk, r + st.markRim.toPx(), c)
    drawCircle(st.markFace, r, c)
    if (mark == GridMark.EDITED) drawCircle(st.markGlyph, st.dot.toPx() / 2, c)
    else {
        val w = st.checkStroke.toPx()
        drawLine(st.markUnread, Offset(c.x, c.y - r * 0.5f), Offset(c.x, c.y + r * 0.1f), w, StrokeCap.Round)
        drawCircle(st.markUnread, w * 0.6f, Offset(c.x, c.y + r * 0.5f))
    }
}
