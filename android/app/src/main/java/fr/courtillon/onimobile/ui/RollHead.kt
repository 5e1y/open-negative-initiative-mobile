package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.HeadStyle
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.ds.Stand
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.folder
import fr.courtillon.onimobile.ds.palette
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.revealBy
import fr.courtillon.onimobile.ds.veiled
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** A print on its way up in a pocket: its slot in the fan from the front, how far it has come, its picture once read. */
@Immutable
internal class Risen(val slot: Float, val share: Float, val picture: Picture?)

/** One of the open roll's actions, a key of its head and a row of its pocket's menu; `why` it is out of use, read aloud; `infos` unfolds its own rows. */
internal class HeadAct(val label: String, val glyph: ImageVector, val why: String? = null, val infos: Boolean = false, val act: () -> Unit)

/** The open roll's own actions, the ones its head shows as keys first (owner, 2026-12-23). */
@Composable
internal fun headActs(m: RollModel, acts: RollActs): Pair<List<HeadAct>, List<HeadAct>> {
    val path = m.folder ?: return emptyList<HeadAct>() to emptyList()
    val files = remember(path, acts) { acts.files(path) }
    val edited by remember(m) { derivedStateOf { m.marks.any { it.edited } } }
    val none = stringResource(R.string.notice_reset_none).takeIf { !edited || m.readOnly != null }
    val keys = listOfNotNull(
        HeadAct(stringResource(R.string.export_whole), Icons.export) { m.exportWhole() },
        acts.look?.let { look -> HeadAct(stringResource(R.string.dress_pocket), Icons.palette) { look(path) } },
        HeadAct(stringResource(R.string.prepare_again), Icons.scan) { m.startPrepare() },
        HeadAct(stringResource(R.string.reset_roll), Icons.restore, none) { m.resetRoll(path) },
    )
    val context = LocalContext.current
    return keys to keys + listOfNotNull(
        files?.let { HeadAct(stringResource(R.string.show_in_files), Icons.folder, act = it) },
        if (m.tells(path)) HeadAct(stringResource(R.string.roll_infos), Icons.info, infos = true) { m.copyInfos(context, path) } else null,
    )
}

/** The roll's pocket for its head, Home's own, and what it is made of. */
internal class HeadPocket(val pocket: RollPocket, val cast: PocketCast?, val behind: List<PilePrint>, val fontScale: Float)

/** Roll `path`'s pocket as `plan` stands it, `home` the width Home gives it. */
@Composable
internal fun headPocket(m: RollModel, plan: HeadPlan, home: Dp): HeadPocket? {
    val path = m.folder ?: return null
    val pocket = rollPocket(m, path, home)
    val scale = LocalDensity.current.fontScale
    val art = rememberPocketArt(pocket.recipe(plan.wide, scale))
    val cast = remember(art, pocket.sticker) { art?.let { PocketCast(it, pocket.sticker, plan.wide.toFloat()) } }
    // Read through a derived state: a tile landing elsewhere in the roll changes the map, not the pocket.
    val tiles by remember(m) { derivedStateOf { m.pile().take(PocketStyle.prints).map { m.tiles[it] } } }
    val pile = remember(tiles) { tiles.map { t -> t?.let { PilePrint.Photo(it, false) } ?: PilePrint.Blank } }
    return HeadPocket(pocket, cast, pile, scale)
}

/** How far this grid is scrolled up, in pixels, read off any tile laid: `plan` has the way from one row to the next. */
internal fun LazyGridState.gone(plan: HeadPlan): Float =
    layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.index / plan.columns * plan.pitch - it.offset.y } ?: 0f

/**
 * The head of an open roll (owner, 2026-12-24): its own pocket, standing empty over its photos, lies down as they go up and
 * is then their title, its spine under the bar's line; all of it moved by the finger alone (`gone` pixels up). Back, the
 * `keys` and `end` never leave that line, and the pocket itself opens the menu of `rows`. `under`, what is being done to
 * the roll, comes beside Back.
 */
@Composable
internal fun RollHead(
    m: RollModel, plan: HeadPlan, pocket: HeadPocket?, grid: LazyGridState, back: () -> Unit,
    keys: List<HeadAct> = emptyList(), rows: List<HeadAct> = emptyList(),
    under: (@Composable () -> Unit)? = null, menu: Boolean = false, end: @Composable () -> Unit = {},
) {
    val h = HeadStyle
    val arrival = LocalArrival.current
    val shop = LocalWorkshop.current
    val home = LocalHomeward.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val p by rememberUpdatedState(plan)
    val gone = { grid.gone(p) }
    var asked by remember { mutableStateOf(menu) }
    val at = remember { KeyAt() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val depth by pressDepth(down)

    val seat = { p.pose(gone()).let { it.copy(foot = it.foot + origin) } }
    SideEffect { arrival?.heads { m.folder?.let { HeadSeat(it, seat(), p.wide.toFloat()) } } }
    if (pocket != null) StandsInHead(m.folder) {
        val pose = seat()
        val wide = p.wide * pose.scale
        val tall = PocketStyle.foot * wide / PocketStyle.wide
        PocketFace(pocket.pocket.recipe(p.wide, pocket.fontScale), pocket.behind, pocket.pocket.sticker, 1f, pose.tilt) to
            Rect(Offset(pose.foot.x - wide / 2, pose.foot.y - wide), Size(wide, wide + tall))
    }

    // A drag begun on the head scrolls the photos, as one begun on them.
    val drags = Modifier.scrollable(grid, Orientation.Vertical, reverseDirection = true)
    Box(Modifier.fillMaxSize().onGloballyPositioned { if (home?.holds(m.folder) != true) origin = it.positionInRoot() }) {
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                // The photos go under the bar, never seen through it, and melt into the ground as they reach it.
                drawRect(DS.Colour.ground, size = Size(size.width, p.bar))
                val fade = (gone() - if (p.flat) 0f else p.travel).coerceIn(0f, h.fade.toPx())
                if (fade > 0f) drawRect(Brush.verticalGradient(listOf(DS.Colour.ground, DS.Colour.ground.copy(alpha = 0f)), p.bar, p.bar + fade), Offset(0f, p.bar), Size(size.width, fade))
                val shows = arrival?.pocketShown() ?: 1f
                val cast = pocket?.cast
                if (cast == null || shows <= 0f || shop?.holds(m.folder.orEmpty()) == true || home?.holds(m.folder) == true) return@drawBehind
                val pose = p.pose(gone()).let { it.copy(scale = it.scale * lerp(1f, DS.HomeStyle.pressed, depth)) }
                if (shows < 1f) veiled(shows) { stood(cast, pose, pocket.behind) } else stood(cast, pose, pocket.behind)
            },
        )
        val barred by remember { derivedStateOf { p.share(gone()) >= 1f } }
        // Under the bar the photos are out of reach.
        if (barred) Spacer(Modifier.fillMaxWidth().height(with(density) { plan.bar.toDp() }).then(drags).pointerInput(Unit) {})
        if (pocket != null) {
            val said = pocket.pocket.name
            Spacer(
                Modifier
                    .layout { measurable, _ ->
                        val r = p.touched(gone())
                        val placed = measurable.measure(Constraints.fixed(r.width.roundToInt(), r.height.roundToInt()))
                        layout(placed.width, placed.height) { placed.place(r.left.roundToInt(), r.top.roundToInt()) }
                    }
                    .onGloballyPositioned { at.rect = it.boundsInWindow() }
                    .then(drags)
                    .then(
                        if (rows.isEmpty()) Modifier else Modifier.clickable(touch, null, onClickLabel = stringResource(R.string.roll_options), role = Role.Button) {
                            haptics.tick()
                            asked = true
                        },
                    )
                    .semantics { contentDescription = said },
            )
        }
        // On its side the spine takes the line's end, before the keys.
        val aside = if (plan.side) with(density) { (plan.wide * plan.pose(0f).scale).toDp() } + h.keysRoom else DS.GridStyle.barEdge
        Row(
            Modifier.fillMaxWidth().padding(top = with(density) { plan.top.toDp() }).height(h.line).padding(start = DS.GridStyle.barEdge, end = aside),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackKey(back)
            Box(Modifier.weight(1f).padding(horizontal = DS.StepHeadStyle.titleGap)) { Under(under) }
            if (!plan.side) end()
        }
        Row(
            Modifier.align(Alignment.TopEnd).padding(top = with(density) { plan.top.toDp() }, end = DS.GridStyle.barEdge).height(h.line)
                .graphicsLayer { alpha = arrival?.keysShown() ?: 1f },
            Arranged.discs, Alignment.CenterVertically,
        ) {
            for (key in keys) GlyphKey(key.glyph, key.label, enabled = m.live && key.why == null, disc = true, clicked = key.act)
            if (plan.side) end()
        }
        // It grows from the pocket, wherever that stands.
        Popover(asked, stringResource(R.string.roll_options), { asked = false }, anchor = { at.rect }) {
            RollRows(m, m.folder, { asked = false }) { more ->
                for (row in rows) PopoverRow(row.label, row.glyph, enabled = m.live && row.why == null, why = row.why) {
                    if (row.infos) return@PopoverRow more()
                    asked = false
                    row.act()
                }
            }
        }
    }
}

/** The pocket `cast` at `pose` with no print in it, `behind` those a windowed one shows. */
private fun DrawScope.stood(cast: PocketCast, pose: PocketPose, behind: List<PilePrint>) = cast.run {
    val stand = stand(pose.tilt, 1f)
    standing(pose) {
        stand.run {
            behind(windowed(behind))
            front()
        }
    }
}

/** The prints `up` in `cast`'s pocket, back to front, each as far out of it as it has come, in a fan of `n`. */
internal fun DrawScope.raised(cast: PocketCast, stand: Stand, up: List<Risen>, n: Int = PocketStyle.prints) {
    val h = HeadStyle
    val shape = cast.art.look.shape
    // It starts no lower than the front hides; behind a short or a clear one it also fades in.
    val low = minOf(h.sunk, shape.front - h.clears - shape.sunk)
    cast.run {
        for (r in up) {
            if (r.share <= 0f) continue
            val come = if (low < h.sunk) (r.share / h.shows).coerceAtMost(1f) else 1f
            val lay = { print(r.picture, stand, r.slot, n, lerp(h.fanFrom, 1f, r.share), down = low * (1f - r.share)) }
            if (come < 1f) veiled(come) { lay() } else lay()
        }
    }
}

/** What is being done to the roll, beside Back. */
@Composable
private fun Under(under: (@Composable () -> Unit)?) {
    val shown by animateChrome(if (under != null) 1f else 0f)
    val last = remember { arrayOf<@Composable () -> Unit>({}) }.also { if (under != null) it[0] = under }
    if (under != null || shown > 0f) Box(
        Modifier.layout { measurable, constraints ->
            val p = measurable.measure(constraints)
            layout(p.width, (p.height * shown).roundToInt()) { p.place(0, 0) }
        }.graphicsLayer { alpha = shown },
    ) { last[0]() }
}

/** Let go between its two places, the head goes on to the nearer one; at once with the animations off. */
@Composable
internal fun Settles(grid: LazyGridState, plan: HeadPlan, reduced: Boolean) = LaunchedEffect(grid, plan, reduced) {
    if (plan.flat) return@LaunchedEffect
    snapshotFlow { grid.isScrollInProgress }.filter { !it }.collect {
        delay(HeadStyle.settleMs)
        val s = grid.gone(plan)
        if (grid.isScrollInProgress || s <= 0.5f || s >= plan.travel - 0.5f) return@collect
        val by = (if (s < plan.travel * HeadStyle.settlesDown) 0f else plan.travel) - s
        // On its own: a finger that takes the grid ends this move, never the watch.
        launch { grid.revealBy(by, reduced) }
    }
}
