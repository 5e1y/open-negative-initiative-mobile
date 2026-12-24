package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.ImageBitmap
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
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Popover
import fr.courtillon.onimobile.ds.PopoverRow
import fr.courtillon.onimobile.ds.Stand
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.WindowClass
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.folder
import fr.courtillon.onimobile.ds.palette
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.revealBy
import fr.courtillon.onimobile.ds.veiled
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** A photo up in the head's pocket, and its picture once read. */
internal typealias Up = Pair<Risen, Picture?>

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

/** The roll's pocket for its head: made at rest and in the bar, so it is sharp at both ends, and what it is made of. */
internal class HeadPocket(val pocket: RollPocket, val large: PocketCast?, val small: PocketCast?, val wide: Int, val behind: List<PilePrint>, val fontScale: Float)

/** Roll `path`'s pocket as `plan` stands it, `home` the width Home gives it. */
@Composable
internal fun headPocket(m: RollModel, plan: HeadPlan, home: Dp): HeadPocket? {
    val path = m.folder ?: return null
    val pocket = rollPocket(m, path, home)
    val scale = LocalDensity.current.fontScale
    val cast = @Composable { wide: Int ->
        val art = rememberPocketArt(pocket.recipe(wide, scale))
        remember(art, pocket.sticker) { art?.let { PocketCast(it, pocket.sticker, wide.toFloat()) } }
    }
    val large = if (plan.flat) null else cast(plan.wide)
    // Read through a derived state: a tile landing elsewhere in the roll changes the map, not the pocket.
    val tiles by remember(m) { derivedStateOf { m.pile().take(PocketStyle.prints).map { m.tiles[it] } } }
    val pile = remember(tiles) { tiles.map { t -> t?.let { PilePrint.Photo(it, false) } ?: PilePrint.Blank } }
    return HeadPocket(pocket, large, cast(plan.small), plan.wide, pile, scale)
}

/** How far this grid is scrolled up, in pixels, read off any tile laid: `plan` has the way from one row to the next. */
internal fun LazyGridState.gone(plan: HeadPlan): Float =
    layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.index / plan.columns * plan.pitch - it.offset.y } ?: 0f

/**
 * The head of an open roll (owner, 2026-12-23): its own pocket, open and empty over its photos, which goes up into the bar
 * with them and fills there with those gone under it, all of it moved by the finger alone (`gone` pixels up). Back and the
 * `keys` lie on its first line, the roll's name in their place once in the bar; the pocket itself opens the menu of `rows`.
 * `under`, what is being done to the roll, comes below its name, and `end` before the pocket.
 */
@Composable
internal fun RollHead(
    m: RollModel, plan: HeadPlan, pocket: HeadPocket?, grid: LazyGridState, back: () -> Unit,
    keys: List<HeadAct> = emptyList(), rows: List<HeadAct> = emptyList(), picture: (Int) -> ImageBitmap? = { null },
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
    val share = { p.share(gone()) }
    var asked by remember { mutableStateOf(menu) }
    val at = remember { KeyAt() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val depth by pressDepth(down)
    val drawn = remember(m) { HashMap<Int, Picture>() }

    val up = {
        p.risen(gone()).map { r -> r to picture(r.k)?.let { i -> drawn[r.k]?.takeIf { it.image === i } ?: Picture(i).also { drawn[r.k] = it } } }
    }
    val seat = { PocketPose(p.pose(gone()).foot + origin, p.pose(gone()).scale, p.pose(gone()).tilt) }
    SideEffect { arrival?.heads { m.folder?.let { HeadSeat(it, seat(), p.wide.toFloat(), up) } } }
    if (pocket != null) StandsInHead(m.folder) {
        val pose = seat()
        val small = p.share(gone()) >= 1f
        val wide = (if (small) p.small else p.wide).toFloat()
        val tall = PocketStyle.foot * wide / PocketStyle.wide
        PocketFace(pocket.pocket.recipe(wide.roundToInt(), pocket.fontScale), pocket.behind, pocket.pocket.sticker, 1f, pose.tilt) to
            Rect(Offset(pose.foot.x - wide / 2, pose.foot.y - wide), Size(wide, wide + tall))
    }

    // A drag begun on the head scrolls the photos, as one begun on them.
    val drags = Modifier.scrollable(grid, Orientation.Vertical, reverseDirection = true)
    Box(Modifier.fillMaxSize().onGloballyPositioned { if (home?.holds(m.folder) != true) origin = it.positionInRoot() }) {
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                // The photos go under the bar, never seen through it.
                drawRect(DS.Colour.ground, size = Size(size.width, p.bar))
                val shows = arrival?.pocketShown() ?: 1f
                if (pocket == null || shows <= 0f || shop?.holds(m.folder.orEmpty()) == true || home?.holds(m.folder) == true) return@drawBehind
                val pose = p.pose(gone()).let { it.copy(scale = it.scale * lerp(1f, DS.HomeStyle.pressed, depth)) }
                if (shows < 1f) veiled(shows) { stood(pocket, pose, up()) } else stood(pocket, pose, up())
            },
        )
        val barred by remember { derivedStateOf { share() >= 1f } }
        // Under the bar the photos are out of reach.
        if (barred) Spacer(Modifier.fillMaxWidth().height(with(density) { plan.bar.toDp() }).then(drags).pointerInput(Unit) {})
        if (pocket != null && rows.isNotEmpty()) {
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
                    .clickable(touch, null, onClickLabel = stringResource(R.string.roll_options), role = Role.Button) {
                        haptics.tick()
                        asked = true
                    }
                    .semantics { contentDescription = said },
            )
        }
        val aside = with(density) { plan.small.toDp() } + h.smallEnd + h.smallAir
        val wideEnough = plan.flat && with(density) { plan.window.width.toDp() } >= WindowClass.medium
        Row(
            Modifier.fillMaxWidth().padding(top = with(density) { plan.top.toDp() }).height(if (under == null) h.line else h.bar).padding(start = DS.GridStyle.barEdge, end = aside),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackKey(back)
            Column(
                Modifier.weight(1f).padding(horizontal = DS.StepHeadStyle.titleGap).graphicsLayer {
                    val n = if (p.flat) 1f else ((share() - h.nameFrom) / (1f - h.nameFrom)).coerceIn(0f, 1f)
                    alpha = n
                    translationY = (1f - n) * h.nameRise.toPx()
                },
            ) {
                Label(m.folder?.let { File(it).name }.orEmpty(), role = TextRole.TITLE)
                Under(under)
            }
            end()
            if (wideEnough) Keys(m, keys, arrival) { 1f }
        }
        val reach by remember { derivedStateOf { !p.flat && share() < h.keysGone } }
        if (reach && keys.isNotEmpty()) Box(
            Modifier.align(Alignment.TopEnd).padding(top = with(density) { plan.top.toDp() }, end = DS.GridStyle.barEdge).height(h.line),
            contentAlignment = Alignment.Center,
        ) { Keys(m, keys, arrival) { 1f - eased(share(), h.keysFrom, h.keysGone) } }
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

/** The pocket standing at `pose`, the photos `up` in it; from its small drawing once it is no larger. */
private fun DrawScope.stood(pocket: HeadPocket, pose: PocketPose, up: List<Up>) {
    val across = pose.scale * pocket.wide
    val small = pocket.small?.takeIf { pocket.large == null || across <= it.wide * SMALL }
    val cast = small ?: pocket.large ?: return
    val at = pose.copy(scale = across / cast.wide)
    cast.run {
        val stand = stand(at.tilt, 1f)
        standing(at) {
            stand.run { behind(windowed(pocket.behind)) }
            raised(cast, stand, up)
            stand.run { front() }
        }
    }
}

/** The photos `up` in `cast`'s pocket, back to front, each as far out of it as it has come, in a fan of `n`. */
internal fun DrawScope.raised(cast: PocketCast, stand: Stand, up: List<Up>, n: Int = PocketStyle.prints) {
    val h = HeadStyle
    val shape = cast.art.look.shape
    // It starts no lower than the front hides; behind a short or a clear one it also fades in.
    val low = minOf(h.sunk, shape.front - h.clears - shape.sunk)
    cast.run {
        for ((r, picture) in up) {
            if (r.share <= 0f) continue
            val come = if (low < h.sunk) (r.share / h.shows).coerceAtMost(1f) else 1f
            val lay = { print(picture, stand, r.slot, n, lerp(h.fanFrom, 1f, r.share), down = low * (1f - r.share)) }
            if (come < 1f) veiled(come) { lay() } else lay()
        }
    }
}

/** The pocket's small drawing is taken from this much over its own size on. */
private const val SMALL = 1.02f

/** The head's keys, as much as `shown`; none answers while they go. */
@Composable
private fun Keys(m: RollModel, keys: List<HeadAct>, arrival: Arrival?, shown: () -> Float) =
    Row(Modifier.graphicsLayer { alpha = shown() * (arrival?.keysShown() ?: 1f) }, Arranged.discs) {
        for (key in keys) GlyphKey(key.glyph, key.label, enabled = m.live && key.why == null, disc = true, clicked = key.act)
    }

/** What is being done to the roll, under its name, which moves up for it. */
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
