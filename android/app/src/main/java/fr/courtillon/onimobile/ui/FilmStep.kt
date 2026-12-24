package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.BackKey
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.DrawerStyle
import fr.courtillon.onimobile.ds.FilmStepStyle
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.Picture
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketCast
import fr.courtillon.onimobile.ds.PocketPose
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStudioStyle
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.SpineStyle
import fr.courtillon.onimobile.ds.StickerAt
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.TripStyle
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.airborne
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.flown
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.safeVertical
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.sticker
import fr.courtillon.onimobile.ds.wholeInRoot
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** A roll as Prepare's first step draws it, whole, so nothing of it goes while the step leaves. */
@Immutable
internal class FilmRoll(val path: String, val pocket: RollPocket, val prints: List<PilePrint>, val chosen: FilmCan?)

/**
 * Prepare's first step (owner, 2026-12-22 and 24, « Tranches »): the roll's own pocket, its negatives out of it, over its
 * film's name and two keys: change it, or go on. Changed, the pocket lies down under the head, its spine alone, over the
 * films' `drawers`; the canister picked flies into the spine, whose colours follow, and the pocket stands up again.
 * `leap` is how many seconds it has gone toward the measuring window, whose frame lies at `frame` in the root.
 */
@Composable
internal fun FilmBody(
    roll: FilmRoll,
    scene: FilmScene,
    drawn: Boolean,
    picked: Boolean,
    wide: Boolean,
    still: Boolean,
    back: () -> Unit,
    open: () -> Unit,
    shut: () -> Unit,
    worn: () -> Unit,
    leap: () -> Float,
    frame: () -> Rect,
    drawers: @Composable (() -> Float) -> Unit,
    seek: @Composable RowScope.() -> Unit,
    end: @Composable () -> Unit,
    reason: @Composable () -> Unit,
    foot: @Composable () -> Unit,
) {
    val s = FilmStepStyle
    // The name and the keys come once a roll just chosen has its pocket up; the head as soon as the step does.
    var up by remember { mutableStateOf(still || scene.landing == null && scene.perch == null) }
    var laid by remember { mutableStateOf(up) }
    LaunchedEffect(scene) {
        up = true
        scene.landing?.let { l -> snapshotFlow { l.over || l.t >= s.rowComes }.first { it } }
        laid = true
    }
    val came = remember(scene) { motionShare(if (drawn) 1f else 0f) }
    LaunchedEffect(scene, drawn && !picked) {
        if (drawn && !picked) {
            if (!still) delay(s.drawersMs)
            came.easeTo(1f, DrawerStyle.comesMs, still, Curve.LINEAR)
        } else came.easeTo(0f, DrawerStyle.leavesMs, still, Curve.LINEAR)
    }
    LaunchedEffect(scene, drawn, wide) { scene.lies.springTo(if (drawn && !wide) 1f else 0f, s.lieDamping, (2 * PI.toFloat() * s.lieSwings).pow(2), still) }
    val shown by remember(came) { derivedStateOf { came.value > 0f } }
    val head by fade(up)
    val rows by fade(laid && !drawn)
    val sought by fade(drawn)
    val gone = { 1f - span(leap(), 0f, s.away) }
    val risen = Modifier.graphicsLayer {
        alpha = rows * gone()
        translationY = (1f - rows) * DS.Space.l.toPx()
    }
    val keyed = Modifier.graphicsLayer {
        alpha = rows * (1f - span(leap(), s.windowFrom, s.windowBy))
        translationY = (1f - rows) * DS.Space.l.toPx()
    }.then(if (drawn) Modifier.clearAndSetSemantics {} else Modifier)
    val bar = Modifier.graphicsLayer { alpha = head * gone() }
    val name = @Composable {
        Label((scene.coming ?: scene.worn)?.whole.orEmpty(), risen.fillMaxWidth().padding(top = s.nameAir).clearAndSetSemantics {}, role = TextRole.LABEL, centred = true, wrap = true)
    }
    val pocket = @Composable { modifier: Modifier -> FilmPocket(roll, scene, still, if (drawn) null else open, worn, leap, modifier, name) }
    // What the head holds at its end, the search in its place over the drawers.
    val ends = @Composable { modifier: Modifier ->
        Box(modifier, contentAlignment = Alignment.CenterEnd) {
            if (sought < 1f) Box(Modifier.graphicsLayer { alpha = 1f - sought }) { end() }
            if (drawn || sought > 0f) Row(Modifier.fillMaxWidth().graphicsLayer { alpha = sought }, verticalAlignment = Alignment.CenterVertically, content = seek)
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (wide) Box(Modifier.fillMaxSize().safeVertical()) {
            TwoPane(
                film = { pocket(Modifier.fillMaxSize()) },
                column = {
                    Column(Modifier.fillMaxSize()) {
                        ends(bar.fillMaxWidth().clearsCutout().padding(top = DS.PaneStyle.headTop, end = DS.StepHeadStyle.textEdge))
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            PaneColumn(foot = { Box(keyed) { foot() } }, arranged = Arrangement.SpaceBetween) {
                                Box(risen) { reason() }
                            }
                            if (drawn || shown) Box(Modifier.padding(top = DrawerStyle.under)) { drawers { came.value } }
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
                ends(Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { scene.bar = it.positionInRoot().y }) {
                Column(Modifier.fillMaxSize()) {
                    Box(risen) { reason() }
                    pocket(Modifier.weight(1f).fillMaxWidth())
                    Box(keyed) { foot() }
                }
                if (drawn || shown) Column(Modifier.fillMaxSize()) {
                    // The spine lies here: a tap stands the pocket up again.
                    val said = roll.said()
                    val does = stringResource(R.string.close)
                    Spacer(
                        Modifier.fillMaxWidth().height(s.spineAir + scene.wide * (SpineStyle.deep / PocketStyle.wide) + DrawerStyle.under)
                            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = does, role = Role.Button, onClick = shut)
                            .semantics { contentDescription = said },
                    )
                    drawers { came.value }
                }
            }
        }
        Aloft(roll, scene, leap, frame)
    }
}

/** What is read aloud of the roll's pocket: its name, and its film once it has one. */
@Composable
private fun FilmRoll.said(): String = chosen?.let { stringResource(R.string.a11y_pocket_film, pocket.name, it.whole) } ?: pocket.name

/** The roll's pocket while it wears `can`. */
@Composable
private fun FilmRoll.wearing(can: FilmCan?, wide: Dp): RollPocket = pocket.wearing(can?.let { FilmWorn(it.key, it.film) }, wide)

/** What this pocket is made from at its own width where it lies. */
@Composable
private fun RollPocket.recipe(wide: Dp): PocketRecipe = with(LocalDensity.current) { recipe(wide.roundToPx(), fontScale) }

/** The pocket in the room given, at Home's own width where the room allows; a tap on it opens the films, none while they are. */
@Composable
private fun FilmPocket(roll: FilmRoll, scene: FilmScene, still: Boolean, all: (() -> Unit)?, worn: () -> Unit, leap: () -> Float, modifier: Modifier, name: @Composable () -> Unit) {
    val s = FilmStepStyle
    val dressed by rememberUpdatedState(worn)
    val density = LocalDensity.current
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
    LaunchedEffect(scene, roll.chosen) {
        scene.wear(roll.chosen, still) { haptics.tick() }
        dressed()
    }
    val said = roll.said()
    val does = stringResource(R.string.choose_stock)
    BoxWithConstraints(modifier.gutters(), contentAlignment = Alignment.Center) {
        val shape = roll.pocket.look.shape
        val wide = min(min(maxWidth, PocketStudioStyle.most), (maxHeight - s.nameRoom * density.fontScale) * (PocketStyle.wide / shape.tall))
        // The place kept, from which what moves is measured; the pocket moves inside it.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.width(wide).aspectRatio(PocketStyle.wide / shape.tall)
                    .onGloballyPositioned {
                        scene.place = it.wholeInRoot()
                        scene.window = it.findRootCoordinates().size.height.toFloat()
                        scene.wide = wide
                    }
                    .then(
                        if (all == null) Modifier.clearAndSetSemantics {}
                        else Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = all).clearAndSetSemantics {
                            contentDescription = said
                            role = Role.Button
                            onClick(does) { all(); true }
                        },
                    ),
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
                        translationY += lerp(0f, scene.bar + s.spineAir.toPx() - scene.foot(unit, shape), eased(scene.lies.value))
                        val from = scene.perch?.place ?: return@graphicsLayer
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
                            if (coming) Modifier.spreading(scene, unit, shape) else Modifier,
                            look = pocket.look,
                            film = pocket.film,
                            open = { (scene.landing?.open ?: 1f) * (1f - eased(scene.lies.value, 0f, s.shuts)) },
                            tilt = { scene.tilt(density, unit) },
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
            name()
        }
    }
}

/** What is drawn shown only as far as the film's colours have spread from its canister, on the front or in the spine. */
private fun Modifier.spreading(scene: FilmScene, unit: Float, shape: PocketShape): Modifier = drawWithContent {
    val spread = scene.spreads.value
    if (spread <= 0f) return@drawWithContent
    val from = Offset((size.width - PocketStyle.across * unit) / 2, shape.room * unit) + (if (scene.lies.value > 0.5f) Offset(PocketStyle.across - SpineStyle.canEnd, shape.front + SpineStyle.deep / 2) else shape.stickerAt) * unit
    // The prints and the lean of the pocket pass its box: the colours go as far.
    val radius = lerp(PocketStyle.stickerTall * unit * FilmStepStyle.spreadFrom, hypot(size.width, size.height) * FilmStepStyle.spreadTo, spread)
    clipPath(Path().apply { addOval(Rect(from, radius)) }) { this@drawWithContent.drawContent() }
}

/** What flies over the step: a canister on its way to the pocket or into its spine, or the top print on its way to the window's frame. */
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
                // Offered with no drawer open, it comes from under the screen, as the pocket did.
                val to = if (scene.lies.value > 0.5f) c.slid(PocketPose(Offset(box.center.x, scene.bar + s.spineAir.toPx() - origin.y), 1f, scene.tilt(this, c.unit))) else c.pressed(stand, pose)
                val start = scene.from?.translate(-origin.x, -origin.y) ?: Rect(Offset(box.center.x, size.height + to.tall), to.tall)
                val arc = sin(PI.toFloat() * e)
                val at = lerp(start.center, to.at, e) - Offset(0f, s.arc.toPx() * arc)
                val tall = lerp(start.height * (PileStyle.artBottom - PileStyle.artTop), to.tall, e) * (1f + s.swells * arc)
                sticker(cut, StickerAt(at, tall, to.lean * e))
            },
    )
}

private fun lerp(a: Offset, b: Offset, k: Float) = a + (b - a) * k
