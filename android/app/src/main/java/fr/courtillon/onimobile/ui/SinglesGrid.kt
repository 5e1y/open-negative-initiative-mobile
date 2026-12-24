package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.LoosePrintStyle
import fr.courtillon.onimobile.ds.PickMark
import fr.courtillon.onimobile.ds.animatePress
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.loosePaper
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.isCut
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The grid's columns for `n` photos in a pane that holds `natural` tiles across, `roomy` larger ones: the larger while
 * two rows of them hold every photo, so a few are looked at rather than lost in a corner.
 */
internal fun photoColumns(n: Int, natural: Int, roomy: Int): Int = if (n > 2 * roomy) natural else n.coerceIn(1, roomy)

/**
 * The single photos, Home's other space (owner, 2026-12-24): each a print of its own on the ground, square, the latest added first,
 * under what `lead` says; a tap opens a photo, a long press picks it to be taken out. A lone photo stands at the middle.
 */
@Composable
internal fun SinglesGrid(m: RollModel, home: HomeState, padding: PaddingValues, lead: (@Composable () -> Unit)?, open: (String) -> Boolean) {
    val s = DS.GridStyle
    val gap = LoosePrintStyle.gap
    val photos = m.singles.shown
    val state = home.photos
    BackHandler(home.picked.isNotEmpty()) { home.picked = emptySet() }
    LaunchedEffect(state, m) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String } to m.singles.shown }.collect { (keys, all) ->
            val seen = keys.map(all::indexOf).filter { it >= 0 }
            if (seen.isNotEmpty()) m.singles.want(seen.min()..seen.max())
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dir = LocalLayoutDirection.current
        val (start, end) = padding.calculateStartPadding(dir) + LoosePrintStyle.side to padding.calculateEndPadding(dir) + LoosePrintStyle.side
        val pane = maxWidth - start - end
        fun across(cell: Dp) = ((pane + gap) / (cell + gap)).toInt()
        val natural = max(s.columnsLeast, across(s.cellMost))
        val columns = photoColumns(photos.size, natural, max(s.roomyLeast, across(s.cellRoomy)))
        // A few, laid larger, are still seen whole between the status bar and the foot, as on the phone's side.
        val band = maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding()
        val cell = min((pane - gap * (columns - 1)) / columns, if (columns < natural) min(s.cellAlone, band.coerceAtLeast(s.cellMost)) else pane)
        val inset = ((pane - cell * columns - gap * (columns - 1)) / 2).coerceAtLeast(DS.Space.none)
        val moves = settledAt(cell)
        val laid = PaddingValues(start = start + inset, end = end + inset, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.fillMaxSize(), state = state, contentPadding = laid,
            horizontalArrangement = Arranged.prints,
            verticalArrangement = if (photos.size == 1 && lead == null) Arrangement.Center else Arranged.prints,
        ) {
            if (lead != null) item(key = LEAD, span = { GridItemSpan(maxLineSpan) }) {
                Box(placed(moves).padding(horizontal = gutter()).padding(bottom = DS.HomeStyle.toldBelow), contentAlignment = Alignment.Center) {
                    Box(Modifier.widthIn(max = DS.HomeStyle.toldMax)) { lead() }
                }
            }
            itemsIndexed(photos, key = { _, path -> path }) { i, path -> SingleTile(m, home, i, path, moves, open) }
        }
    }
}

/** What leads the grid's key: no photo's path. */
private const val LEAD = 0

/** Single photo `path`'s tile: the quiet square until it is converted, never its film as shot; picked, it sinks in its cell under a check. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LazyGridItemScope.SingleTile(m: RollModel, home: HomeState, i: Int, path: String, moves: Boolean, open: (String) -> Boolean) {
    val gf = LocalGridFlight.current
    val flight = LocalFlight.current
    val haptics = LocalHaptics.current
    // Read through derived states: another tile landing changes the maps, not this tile.
    val tile by remember(m, path) { derivedStateOf { m.singles.tiles[path] } }
    val unread by remember(m, path) { derivedStateOf { path in m.singles.unread } }
    val picking = home.picked.isNotEmpty()
    val picked = path in home.picked
    val sunk by animatePress(picked)
    val shown = fade(tile != null)
    val mark = if (unread) GridMark.UNREAD else GridMark.NONE
    val name = stringResource(R.string.single_photo, File(path).name.let { if (isCut(it)) bare(it) else it })
    val said = if (unread) name + ", " + stringResource(R.string.tile_mark_unread) else name
    val out = stringResource(R.string.remove_home)
    val pick = { home.picked = if (picked) home.picked - path else home.picked + path }
    Box(
        placed(moves).fillMaxWidth().aspectRatio(1f)
            .combinedClickable(
                role = if (picking) Role.Checkbox else Role.Button,
                onLongClickLabel = stringResource(R.string.pick_photo),
                onLongClick = {
                    haptics.tick()
                    pick()
                },
            ) {
                when {
                    picking -> {
                        haptics.tick()
                        pick()
                    }
                    // One tile at a time goes in; a photo still on its way home holds back no tap.
                    gf != null && gf.flying && !gf.homebound() -> {}
                    else -> {
                        val picture = m.singles.tiles[path]
                        if (open(path)) gf?.open(i, picture) { m.sharp(i, flight) }
                    }
                }
            }
            .semantics {
                contentDescription = said
                if (picking) selected = picked
                customActions = listOf(CustomAccessibilityAction(out) { home.picked -= path; m.takeOut(listOf(path)); true })
            },
    ) {
        Box(
            Modifier.matchParentSize().graphicsLayer {
                val scale = 1f - (1f - DS.GridStyle.picked) * sunk
                scaleX = scale
                scaleY = scale
            }.drawBehind { drawRect(DS.StripStyle.skeleton) }.loosePaper { shown.value }.gridMark(mark),
        ) {
            // The picture alone flies to the editor and back: its paper stays.
            tile?.let { t -> Image(t, null, Modifier.matchParentSize().bordered().gridTile(i).graphicsLayer { alpha = shown.value }, contentScale = ContentScale.Crop) }
                ?: Spacer(Modifier.matchParentSize().bordered().gridTile(i))
        }
        PickMark(picking, picked, Modifier.align(Alignment.TopEnd).padding(DS.GridStyle.markInset))
    }
}

/** Inside a loose print's paper edge. */
private fun Modifier.bordered() = layout { it, c ->
    val edge = (c.maxWidth * LoosePrintStyle.border).roundToInt()
    val p = it.measure(Constraints.fixed(c.maxWidth - 2 * edge, c.maxHeight - 2 * edge))
    layout(c.maxWidth, c.maxHeight) { p.place(edge, edge) }
}
