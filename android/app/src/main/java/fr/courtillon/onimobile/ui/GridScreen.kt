package fr.courtillon.onimobile.ui

import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.ReadingMark
import fr.courtillon.onimobile.ds.fade
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.LookStyle
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.revealBy
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.flow.first

/** Photo `i`'s number on the edge print, from 1 in the roll's order; the flat-field has none and takes none. */
internal fun frameNumber(i: Int, flat: Int?): Int? = when {
    i == flat -> null
    flat != null && flat < i -> i
    else -> i + 1
}

/** A grid tile's corner mark: retouched, or a picture never read. */
internal enum class GridMark { NONE, EDITED, UNREAD }

/**
 * The open roll's photos as the Photos app lays them: square tiles edge to edge under its own pocket (`RollHead`); a tap
 * opens that photo in the editor. Tiles are the strip's own, drawn by its worker; no RAW is read for one. It `unfolds`
 * when its Prepare ends on it: the pocket comes down out of the bar that screen kept it in. `held`, a shot has the head that
 * much of its way up into the bar, its `menu` open.
 */
@Composable
internal fun GridScreen(m: RollModel, back: () -> Unit, acts: RollActs = RollActs(), unfolds: () -> Boolean = { false }, held: Float? = null, menu: Boolean = false, open: (Int) -> Unit) {
    val roll = m.roll
    val frames = remember(roll, m.flat) { roll?.photos?.indices?.filter { it != m.flat } ?: emptyList() }
    // The photo the editor stands on, an open still pending included: its tile is the one flown to.
    val at = m.onStage()
    val arrival = LocalArrival.current
    val reduced = reducedMotion()
    val haptics = LocalHaptics.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val home = min(maxWidth - gutter() * 2, PileStyle.mostCell)
        val plan = headPlan(m, frames.size, home, Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()))
        val unfolding = remember { unfolds() }
        // A roll opened from Home or just prepared shows its pocket; one come back to from a photo shows that photo.
        val fresh = remember { if (unfolding || held != null || arrival?.active == true) plan.window else null }
        val first = remember { plan.first(if (held != null) held * plan.travel else if (unfolding) plan.travel else if (fresh != null) 0f else plan.start(frames.indexOf(at))) }
        val state = rememberLazyGridState(first.first, first.second)
        LaunchedEffect(state, at, frames, plan.window) {
            val i = frames.indexOf(at)
            // A tile tapped is on its way to the editor: the grid it leaves stays where the finger found it.
            if (i < 0 || fresh == plan.window || !m.grid) return@LaunchedEffect
            snapshotFlow { state.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
            if (plan.sees(i, state.gone(plan))) return@LaunchedEffect
            plan.first(plan.start(i)).let { (tile, up) -> state.scrollToItem(tile, up) }
        }
        LaunchedEffect(state) { if (unfolding) state.revealBy(-plan.travel, reduced) }
        LaunchedEffect(m) { m.retryFailed() }
        LaunchedEffect(state, frames) {
            snapshotFlow { state.layoutInfo.visibleItemsInfo.let { v -> v.firstOrNull()?.index to v.lastOrNull()?.index } }.collect { (a, b) ->
                if (a == null || b == null || frames.isEmpty()) return@collect
                val seen = frames[a.coerceIn(frames.indices)]..frames[b.coerceIn(frames.indices)]
                m.want(seen.first, seen)
            }
        }
        if (held == null) Settles(state, plan, reduced)
        val (keys, rows) = headActs(m, acts)
        val brush = remember { LookBrush() }
        // Armed, a photo tapped takes the held look instead of opening.
        val tapped = { i: Int -> if (!brush.armed) open(i) else if (m.pass(i)) { haptics.tick(); m.layPassed() } }
        PhotoGrid(frames, state, plan) { k, i -> GridTile(m, i, k, tapped) }
        RollHead(m, plan, headPocket(m, plan, home), state, back, keys, rows, picture = { k -> frames.getOrNull(k)?.let { m.leftEditor[it] ?: m.tiles[it] } }, menu = menu)
        LookBubble(m, brush, state, frames, plan.bar)
        ExportOverGrid(m, frames)
    }
}

/** Where the open roll's grid and pocket stand in `window`; `shut`, the pocket stays in the bar. */
@Composable
internal fun headPlan(m: RollModel, count: Int, home: Dp, window: Size, shut: Boolean = false): HeadPlan {
    val density = LocalDensity.current
    val shape = m.headShape()
    // The held look's disc at the foot leaves the last row its own room.
    val disc = if (m.copied != null) with(density) { (LookStyle.bubble + LookStyle.bubbleFoot * 2).toPx() } else 0f
    val (top, foot) = WindowInsets.statusBars.getTop(density).toFloat() to WindowInsets.navigationBars.getBottom(density) + disc
    return remember(count, home, window, shut, density, shape, top, foot) { HeadPlan(window, top, foot, density, with(density) { home.toPx() }, shape, count, shut) }
}

/** The roll's export over its grid, its photos leaving from the open one's tile and going back to it; the editor's own waits under it. */
@Composable
private fun ExportOverGrid(m: RollModel, frames: List<Int>) {
    val gf = LocalGridFlight.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        ExportRoom(m, m.exportShown && m.grid, m.step == Step.EDITOR, sideBySide(maxWidth, maxHeight), { null }, { m.onStage()?.let { gf?.reckoned(it, frames) } }) { m.exportShown = false }
    }
}

/** The roll's photos in square cells edge to edge, by place and photo, under the head `plan` keeps clear. */
@Composable
internal fun PhotoGrid(frames: List<Int>, state: LazyGridState, plan: HeadPlan, modifier: Modifier = Modifier, scrolls: Boolean = true, tile: @Composable LazyGridItemScope.(k: Int, i: Int) -> Unit) {
    val density = LocalDensity.current
    LazyVerticalGrid(
        GridCells.Fixed(plan.columns),
        modifier.fillMaxSize(),
        state = state,
        contentPadding = with(density) { PaddingValues(top = plan.tall.toDp(), bottom = plan.under.toDp()) },
        horizontalArrangement = Arranged.grid,
        verticalArrangement = Arranged.grid,
        userScrollEnabled = scrolls,
    ) {
        itemsIndexed(frames, key = { _, i -> i }) { k, i -> tile(k, i) }
    }
}

@Composable
private fun GridTile(m: RollModel, i: Int, k: Int, open: (Int) -> Unit) {
    // Read through derived states: a tile landing elsewhere in the roll changes the maps, not this tile.
    val gf = LocalGridFlight.current
    val tile by remember(m, gf, i) { derivedStateOf { m.dressed[i] ?: gf?.left?.invoke(i) ?: m.tiles[i] } }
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
    val base = Modifier.arrivalTile(k).gridArrival(m, i).gridTile(i).passed(m, i).fillMaxWidth().aspectRatio(1f)
        .drawBehind { drawRect(DS.StripStyle.skeleton) }
        .clickable(role = Role.Button) { open(i) }.semantics { contentDescription = said }
    // A tile that comes while its cell is in sight fades in; one already made when the cell is laid shows at once.
    val shown = fade(tile != null)
    val reads by remember(m, i) { derivedStateOf { m.reads(i) } }
    // Beside the tile, unseen itself until its photo lands on it.
    Box(contentAlignment = Alignment.Center) {
        Box(base.gridMark(mark)) {
            tile?.let { t -> Image(t, null, Modifier.matchParentSize().graphicsLayer { alpha = shown.value }, contentScale = ContentScale.Crop) }
        }
        ReadingMark(reads)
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
