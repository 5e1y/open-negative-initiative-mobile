package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FilmStepStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketStudioStyle
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.StickerAt
import fr.courtillon.onimobile.ds.StockStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.TripStyle
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.airborne
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.flown
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.sticker
import fr.courtillon.onimobile.ds.wholeInRoot
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.first

/** A roll as Prepare's first step draws it, whole, so nothing of it goes while the step leaves. */
@Immutable
internal class FilmRoll(val path: String, val pocket: RollPocket, val prints: List<PilePrint>, val chosen: FilmCan?)

/**
 * Prepare's first step (owner, 2026-12-22): the roll's own pocket, its negatives out of it, over three canisters and a
 * key to all of them, the frame's `format` under them, left to its scans, and the one key. The film picked is stuck on
 * the pocket, which takes its colours: no words say it.
 * `leap` is how many seconds it has gone toward the measuring window, whose frame lies at `frame` in the root.
 */
@Composable
internal fun FilmBody(
    roll: FilmRoll,
    scene: FilmScene,
    row: List<FilmCan>,
    few: List<FilmCan>,
    wide: Boolean,
    still: Boolean,
    back: () -> Unit,
    pick: (FilmCan) -> Unit,
    all: () -> Unit,
    leap: () -> Float,
    frame: () -> Rect,
    format: @Composable (Modifier) -> Unit,
    end: @Composable () -> Unit,
    reason: @Composable () -> Unit,
    foot: @Composable () -> Unit,
) {
    val s = FilmStepStyle
    // The canisters and the key come once a roll just chosen has its pocket up; the head as soon as the step does.
    var up by remember { mutableStateOf(still || scene.landing == null && scene.perch == null) }
    var laid by remember { mutableStateOf(up) }
    LaunchedEffect(scene) {
        up = true
        scene.landing?.let { l -> snapshotFlow { l.over || l.t >= s.rowComes }.first { it } }
        laid = true
    }
    val head by fade(up)
    val rows by fade(laid)
    val gone = { 1f - span(leap(), 0f, s.away) }
    val risen = Modifier.graphicsLayer {
        alpha = rows * gone()
        translationY = (1f - rows) * DS.Space.l.toPx()
    }
    val keyed = Modifier.graphicsLayer {
        alpha = rows * (1f - span(leap(), s.windowFrom, s.windowBy))
        translationY = (1f - rows) * DS.Space.l.toPx()
    }
    val bar = Modifier.graphicsLayer { alpha = head * gone() }
    val pocket = @Composable { modifier: Modifier -> FilmPocket(roll, scene, still, all, leap, modifier) }
    val cans = @Composable { CanRow(scene, row, few, pick, all, risen) }
    Box(Modifier.fillMaxSize()) {
        if (wide) Box(Modifier.fillMaxSize().safeVertical()) {
            TwoPane(
                film = { pocket(Modifier.fillMaxSize()) },
                column = {
                    PaneColumn(foot = { Box(keyed) { foot() } }, arranged = Arrangement.SpaceBetween) {
                        Column(bar.fillMaxWidth().clearsCutout().padding(top = DS.PaneStyle.headTop, end = DS.StepHeadStyle.textEdge)) {
                            Box(Modifier.align(Alignment.End)) { end() }
                            reason()
                        }
                        Column {
                            cans()
                            format(risen)
                        }
                    }
                },
            )
            BackKey(back, bar.clearsCutout().padding(start = DS.EditorStyle.railEnd, top = DS.EditorStyle.railEnd))
        } else Column(Modifier.fillMaxSize().safeVertical()) {
            Row(
                bar.fillMaxWidth().clearsCutout().heightIn(min = DS.StepHeadStyle.bar).padding(start = DS.StepHeadStyle.keyEdge, end = DS.StepHeadStyle.textEdge),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackKey(back)
                Spacer(Modifier.weight(1f))
                end()
            }
            Box(bar) { reason() }
            pocket(Modifier.weight(1f).fillMaxWidth())
            cans()
            format(risen)
            Box(keyed) { foot() }
        }
        Aloft(roll, scene, leap, frame)
    }
}

/** The roll's pocket while it wears `can`. */
@Composable
private fun FilmRoll.wearing(can: FilmCan?, wide: Dp): RollPocket = pocket.wearing(can?.let { FilmWorn(it.key, it.film) }, wide)

/** What this pocket is made from at its own width where it lies. */
@Composable
private fun RollPocket.recipe(wide: Dp): PocketRecipe = with(LocalDensity.current) { recipe(wide.roundToPx(), fontScale) }

/** The pocket in the room given, at Home's own width where the room allows; a tap on it opens every stock. */
@Composable
private fun FilmPocket(roll: FilmRoll, scene: FilmScene, still: Boolean, all: () -> Unit, leap: () -> Float, modifier: Modifier) {
    val s = FilmStepStyle
    val haptics = LocalHaptics.current
    val prints by rememberUpdatedState(roll.prints)
    val perches = LocalPerches.current
    DisposableEffect(scene) { onDispose { perches.taken = null } }
    LaunchedEffect(scene) {
        snapshotFlow { scene.stands }.first { it }
        perches.taken = roll.path
        scene.landing?.run({ prints.getOrNull(it) is PilePrint.Photo }) { haptics.tick() }
    }
    LaunchedEffect(scene) {
        snapshotFlow { scene.stands }.first { it }
        scene.comes.springTo(1f, s.comeDamping, (2 * PI.toFloat() * s.comeSwings).pow(2), reduced = still)
    }
    LaunchedEffect(scene, roll.chosen) { scene.wear(roll.chosen, still) { haptics.tick() } }
    val said = roll.chosen?.let { stringResource(R.string.a11y_pocket_film, roll.pocket.name, it.whole) } ?: roll.pocket.name
    val does = stringResource(R.string.choose_stock)
    BoxWithConstraints(modifier.gutters(), contentAlignment = Alignment.Center) {
        val shape = roll.pocket.look.shape
        val wide = min(min(maxWidth, PocketStudioStyle.most), maxHeight * (PocketStyle.wide / shape.tall))
        // The place kept, from which what moves is measured; the pocket moves inside it.
        Box(
            Modifier.width(wide).aspectRatio(PocketStyle.wide / shape.tall)
                .onGloballyPositioned {
                    scene.place = it.wholeInRoot()
                    scene.window = it.findRootCoordinates().size.height.toFloat()
                }
                .clickable(remember { MutableInteractionSource() }, null, onClick = all)
                .clearAndSetSemantics {
                    contentDescription = said
                    role = Role.Button
                    onClick(does) { all(); true }
                },
        ) {
            val unit = with(LocalDensity.current) { wide.toPx() } / PocketStyle.wide
            val high = { scene.place.top / unit + PocketStyle.printTall * 2 }
            Box(
                Modifier.fillMaxSize().arrivalParts(roll.path).graphicsLayer {
                    val under = scene.window - scene.place.top
                    val t = leap()
                    translationY = eased(t, s.sinksFrom, s.sinksFrom + s.sinks) * under
                    scene.landing?.let { translationY += (1f - it.risen) * under + it.knock * unit }
                    val press = scene.spreads.value
                    if (scene.coming != null && press > 0f) translationY += s.pressed * unit * sin(PI.toFloat() * (press * 2.4f).coerceAtMost(1f))
                    val from = scene.perch ?: return@graphicsLayer
                    val left = 1f - scene.comes.value
                    translationX = (from.center.x - scene.place.center.x) * left
                    translationY += (from.center.y - scene.place.center.y) * left
                    lerp(1f, from.width / scene.place.width.coerceAtLeast(1f), left).let { scaleX = it; scaleY = it }
                },
            ) {
                for (can in if (scene.coming == null) listOf(scene.worn) else listOf(scene.worn, scene.coming)) key(can?.key) {
                    val pocket = roll.wearing(can, wide)
                    val sticker = pocket.sticker
                    val recipe = pocket.recipe(wide)
                    val coming = can != null && can == scene.coming
                    val made = rememberPocketArt(recipe) != null && (can == null || sticker != null)
                    if (coming) SideEffect { scene.made = made }
                    else if (can == scene.worn) SideEffect {
                        if (made) scene.stands = true
                        scene.face = { PocketFace(recipe, prints, sticker, open = 1f, Tilt()) }
                    }
                    Pocket(
                        roll.prints, pocket.name, pocket.count, sticker,
                        if (coming) Modifier.spreading(scene, unit, shape.stickerAt, shape.room) else Modifier,
                        look = pocket.look,
                        film = pocket.film,
                        open = { scene.landing?.open ?: 1f },
                        away = { k ->
                            val t = leap()
                            val left = scene.landing?.left(k) ?: 0f
                            val climb = if (k == 0) span(t, 0f, s.climbs).let { it * it * (1.6f - 0.6f * it) } else 0f
                            // Out of sight while it waits to fall, and once it flies on its own.
                            if (left == 1f || climb == 1f) Float.POSITIVE_INFINITY else (if (climb > 0f) scene.climb() * climb else 0f) + left * high()
                        },
                    )
                }
            }
        }
    }
}

/** What is drawn shown only as far as the film's colours have spread from its sticker, `at` in the front's own units. */
private fun Modifier.spreading(scene: FilmScene, unit: Float, at: Offset, room: Float): Modifier = drawWithContent {
    val spread = scene.spreads.value
    if (spread <= 0f) return@drawWithContent
    val from = Offset((size.width - PocketStyle.across * unit) / 2, room * unit) + at * unit
    // The prints and the lean of the pocket pass its box: the colours go as far.
    val radius = lerp(PocketStyle.stickerTall * unit * FilmStepStyle.spreadFrom, hypot(size.width, size.height) * FilmStepStyle.spreadTo, spread)
    clipPath(Path().apply { addOval(Rect(from, radius)) }) { this@drawWithContent.drawContent() }
}

/** The canisters to lay the roll on, the one it wears on a lifted ground, and the key to every stock at their end. */
@Composable
private fun CanRow(scene: FilmScene, row: List<FilmCan>, few: List<FilmCan>, pick: (FilmCan) -> Unit, all: () -> Unit, modifier: Modifier) {
    val s = FilmStepStyle
    BoxWithConstraints(modifier.fillMaxWidth().clearsCutout()) {
        val card = Modifier.width(s.card(maxWidth))
        Row(Modifier.padding(horizontal = s.side).selectableGroup()) {
            for (can in row) key(can.key) {
                CanCell(
                    can.key, can.film, can.name, can.whole, can == (scene.coming ?: scene.worn), s.can, card,
                    can = Modifier.onGloballyPositioned { scene.cans[can.key] = it.wholeInRoot() }, lines = s.lines,
                ) { pick(can) }
            }
            FewCell(few, card, all)
        }
    }
}

/** The key to every stock: four small canisters where a cell has its one. */
@Composable
private fun FewCell(few: List<FilmCan>, modifier: Modifier, all: () -> Unit) {
    val s = FilmStepStyle
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    Column(
        modifier.clickable(interaction, null, role = Role.Button, onClick = all).padding(StockStyle.pad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.size(s.can).graphicsLayer {
            scaleX = press.held
            scaleY = press.held
        }) {
            for (two in few.chunked(2)) Row {
                for (can in two) CanisterArt(rememberCanister(can.key, can.film, s.few), developed = true, Modifier.size(s.few))
            }
        }
        Label(stringResource(R.string.stock_all), role = TextRole.CAPTION, tone = Tone.INK2, centred = true)
    }
}

/** What flies over the step: a canister on its way to the pocket, or the top print on its way to the window's frame. */
@Composable
private fun Aloft(roll: FilmRoll, scene: FilmScene, leap: () -> Float, frame: () -> Rect) {
    val s = FilmStepStyle
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Nothing flies before the pocket is laid.
    if (scene.place.isEmpty) return
    val wide = with(LocalDensity.current) { scene.place.width.toDp() }
    val worn = scene.worn
    val sticker = scene.coming?.let { roll.wearing(it, wide).sticker }
    val art = rememberPocketArt(roll.wearing(worn, wide).recipe(wide))
    val cast = remember(art, sticker, scene.place.width) { art?.let { PocketCast(it, sticker, scene.place.width) } }
    SideEffect { scene.climb = { cast?.let { it.climb(it.stand(Tilt(), 1f), 0f, roll.prints.size) } ?: 0f } }
    val top = remember((roll.prints.firstOrNull() as? PilePrint.Photo)?.image) { (roll.prints.firstOrNull() as? PilePrint.Photo)?.let { Picture(it.image) } }
    Spacer(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = 1f - span(leap(), s.windowFrom, s.windowBy) }
            .drawBehind {
                val c = cast ?: return@drawBehind
                val box = scene.place.translate(-origin.x, -origin.y)
                val pose = PocketPose(Offset(box.center.x, box.top + c.tall), 1f, Tilt())
                val stand = c.stand(pose.tilt, 1f)
                val t = leap()
                if (t >= s.climbs && !frame().isEmpty) {
                    val (from, climb) = c.clear(stand, pose, 0f, roll.prints.size, 1f)
                    val cell = frame().translate(-origin.x, -origin.y)
                    airborne(top, flown(from, climb, cell, 0f, eased(t, s.climbs, s.climbs + s.flies), c.unit, TripStyle.leaves.toPx(), TripStyle.lands.toPx()), c.unit)
                }
                val coming = scene.coming ?: return@drawBehind
                val cut = sticker ?: return@drawBehind
                if (scene.spreads.value > s.covered) return@drawBehind
                val e = scene.flies.value
                val to = c.pressed(stand, pose)
                val start = scene.cans[coming.key]?.translate(-origin.x, -origin.y) ?: return@drawBehind
                val arc = sin(PI.toFloat() * e)
                val at = lerp(start.center, to.at, e) - Offset(0f, s.arc.toPx() * arc)
                val tall = lerp(start.height * (PileStyle.artBottom - PileStyle.artTop), to.tall, e) * (1f + s.swells * arc)
                sticker(cut, StickerAt(at, tall, to.lean * e))
            },
    )
}

private fun lerp(a: Offset, b: Offset, k: Float) = a + (b - a) * k
