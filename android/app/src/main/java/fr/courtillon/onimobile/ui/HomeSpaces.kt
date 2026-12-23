package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Screens
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.noticeFloor
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.turnTo
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Space
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.flow.drop
import kotlin.math.max
import kotlin.math.min

/** Where Home stands, kept while the editor lies over it: the space in sight, each one's scroll, what the hand has begun there. */
@Stable
class HomeState internal constructor(internal val pager: PagerState, internal val rolls: LazyGridState, internal val photos: LazyGridState) {
    /** What to open, and from where, is being asked. */
    var choosing by mutableStateOf(false)
    /** The single photos picked to be taken out; while there are any a tap picks, it opens none. */
    internal var picked by mutableStateOf(emptySet<String>())

    /** The rolls seen since the app came up: a pocket opens before the eye once, the first time. */
    internal val seen = HashSet<String>()

    /** The space in sight, or the one the swipe or the tab is going to. */
    internal val space: Space get() = Space.entries[pager.targetPage]

    /** Single photo `path`, the `i`th, brought in the grid's sight while the editor hides it: Back lands on its tile. */
    internal fun sight(path: String, i: Int) {
        val info = photos.layoutInfo
        val tile = info.visibleItemsInfo.firstOrNull { it.key == path }
        val foot = info.viewportEndOffset - info.afterContentPadding
        if (tile != null && tile.offset.y >= 0 && tile.offset.y + tile.size.height <= foot) return
        val cell = info.visibleItemsInfo.lastOrNull()?.size?.height ?: 0
        photos.requestScrollToItem(i, -((foot - cell) / 2).coerceAtLeast(0))
    }
}

@Composable
fun rememberHomeState(m: RollModel): HomeState {
    val pager = rememberPagerState(m.space.ordinal) { Space.entries.size }
    val (rolls, photos) = rememberLazyGridState() to rememberLazyGridState()
    val home = remember(pager, rolls, photos) { HomeState(pager, rolls, photos) }
    val away = m.step != Step.HOME
    // Under the editor Home follows with no motion: its space, and the photo paged to.
    LaunchedEffect(home, m.space, away) { if (away) pager.requestScrollToPage(m.space.ordinal) }
    LaunchedEffect(home, away) { if (away) home.picked = emptySet() }
    // Photos just added lie at the grid's head: it is brought there, or its scroll would keep them out of sight.
    LaunchedEffect(home, m.adding) { if (m.adding) photos.requestScrollToItem(0) }
    val open = if (away && m.loose) m.onStage() else null
    LaunchedEffect(home, open) { open?.let { i -> m.singles.paths.getOrNull(i)?.let { home.sight(it, i) } } }
    return home
}

/** The space the model stands on and the page in sight kept one: a tab turns the page, a swipe or a turn caught moves the space. */
@Composable
internal fun Turning(m: RollModel, home: HomeState) {
    val reduced = reducedMotion()
    LaunchedEffect(home, m.space) { if (home.pager.targetPage != m.space.ordinal) home.pager.turnTo(m.space.ordinal, reduced) }
    // Read again as each scroll ends too: a turn caught and drawn back rests on the page it left.
    LaunchedEffect(home) { snapshotFlow { home.pager.isScrollInProgress to home.space }.drop(1).collect { (_, space) -> m.space = space } }
}

/** What Home's keys do: what to open asked, photos added, the open under way stopped; `held`, a question has the screen's blue. */
@Stable
internal class HomeKeys(val roll: () -> Unit, val photos: () -> Unit, val stop: () -> Unit, val stoppable: Boolean, val held: Boolean)

/**
 * Home's foot: the two spaces at its start, never moving, and at its end the one key of the space in sight. Photos being
 * picked, their own two keys in its place.
 */
@Composable
internal fun ColumnScope.HomeFoot(m: RollModel, home: HomeState, keys: HomeKeys, rollAt: KeyAt, photosAt: KeyAt) {
    Screens(home.picked.isNotEmpty()) { picking ->
        if (picking) PickedKeys(m, home) else FootRow(
            spaces = {
                val names = listOf(stringResource(R.string.space_rolls), stringResource(R.string.space_photos))
                Tabs(names, home.space.ordinal, enabled = m.opening == null) { m.space = Space.entries[it] }
            },
            up = when {
                keys.stoppable -> 2
                home.space == Space.ROLLS -> 0
                else -> 1
            },
            { RollKey(m, keys, Modifier.onGloballyPositioned { rollAt.rect = it.boundsInWindow() }) },
            { PhotosKey(m, keys, Modifier.onGloballyPositioned { photosAt.rect = it.boundsInWindow() }) },
            { Button(stringResource(R.string.base_cancel), help = stringResource(R.string.stop_reading), size = ButtonSize.DOCK) { keys.stop() } },
        )
    }
}

/** The key that opens a photo or a roll: the screen's one blue, a plain keycap while a question holds it or a roll opens. */
@Composable
private fun RollKey(m: RollModel, keys: HomeKeys, modifier: Modifier) {
    val kind = if (keys.held || m.opening != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT
    Button(stringResource(R.string.key_open), modifier, icon = Icons.plusBold, help = stringResource(R.string.open_any), kind = kind, size = ButtonSize.DOCK) {
        if (m.opening == null) keys.roll()
    }
}

/** The key that adds photos, from the gallery or the files; it says so while those picked are laid on their films. */
@Composable
private fun PhotosKey(m: RollModel, keys: HomeKeys, modifier: Modifier) {
    val adding = if (m.adding) stringResource(R.string.photos_adding) else null
    val kind = if (keys.held || m.adding || m.opening != null) ButtonKind.NEUTRAL else ButtonKind.ACCENT
    Button(
        stringResource(R.string.key_add), modifier,
        icon = Icons.plusBold, help = stringResource(R.string.add_photos), kind = kind, size = ButtonSize.DOCK, working = adding,
    ) { if (m.opening == null) keys.photos() }
}

/** The photos picked, let go or taken out: a plain key, never red, as no file is touched and it is undone at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickedKeys(m: RollModel, home: HomeState) {
    // The count stands as the keys leave, never falling to none under the eye.
    val kept = remember { intArrayOf(1) }
    if (home.picked.isNotEmpty()) kept[0] = home.picked.size
    // One over the other where the row does not hold both, as in large text.
    FlowRow(Modifier.noticeFloor(DS.NoticeStyle.aboveKey), Arranged.keysCentred, Arranged.keys) {
        Button(stringResource(R.string.base_cancel), size = ButtonSize.DOCK) { home.picked = emptySet() }
        Button(pluralStringResource(R.plurals.take_out, kept[0], kept[0]), icon = Icons.takeOff, size = ButtonSize.DOCK) {
            m.takeOut(home.picked)
            home.picked = emptySet()
        }
    }
}

/**
 * The spaces and the key `up` of `keys` on one row, as wide as the widest key asks so the spaces never move; the key over
 * the spaces where the row does not hold them, as in large text.
 */
@Composable
private fun FootRow(spaces: @Composable () -> Unit, up: Int, vararg keys: @Composable () -> Unit) {
    val alphas = keys.indices.map { fade(it == up) }
    Layout(
        listOf(spaces) + keys.mapIndexed { i, key ->
            {
                val quiet = if (i == up) Modifier else Modifier.clearAndSetSemantics {}
                Box(Modifier.graphicsLayer { alpha = alphas[i].value }.then(quiet)) { key() }
            }
        },
        Modifier.noticeFloor(DS.NoticeStyle.aboveKey),
    ) { slots, c ->
        val gap = DS.HomeStyle.keyGap.roundToPx()
        val laid = slots.drop(1).map { it.first().measure(Constraints(maxWidth = c.maxWidth)) }
        val slot = laid.maxOf { it.width }
        val tabs = slots.first().first()
        val room = c.maxWidth - gap - slot
        val names = tabs.maxIntrinsicWidth(c.maxHeight)
        val beside = room >= names
        val wide = min(if (beside) room else c.maxWidth, max(names, DS.HomeStyle.spacesMost.roundToPx()))
        val choice = tabs.measure(Constraints.fixedWidth(wide))
        val key = laid.maxOf { it.height }
        // The key in force lies over the one leaving, so it alone takes the finger.
        val order = laid.indices.filter { it != up && alphas[it].value > 0f } + up
        if (beside) {
            val height = max(key, choice.height)
            layout(wide + gap + slot, height) {
                choice.placeRelative(0, (height - choice.height) / 2)
                for (i in order) laid[i].placeRelative(wide + gap + slot - laid[i].width, (height - laid[i].height) / 2)
            }
        } else {
            val width = max(wide, slot)
            layout(width, key + gap + choice.height) {
                for (i in order) laid[i].placeRelative((width - laid[i].width) / 2, 0)
                choice.placeRelative((width - wide) / 2, key + gap)
            }
        }
    }
}

/**
 * Whether a grid's items glide to a new place: as their neighbours come or go, never as the grid is laid at another
 * `cell`, the foot measured or the phone turned.
 */
@Composable
internal fun settledAt(cell: Dp): Boolean {
    var settled by remember(cell) { mutableStateOf(false) }
    LaunchedEffect(cell) {
        withFrameNanos {}
        settled = true
    }
    return settled
}
