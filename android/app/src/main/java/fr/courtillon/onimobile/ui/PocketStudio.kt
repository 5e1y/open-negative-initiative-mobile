package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.min
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.PaperChoice
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PocketColours
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketRecipe
import fr.courtillon.onimobile.ds.PocketReel
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketSticker
import fr.courtillon.onimobile.ds.PocketStudioStyle
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.ReelStyle
import fr.courtillon.onimobile.ds.ShapeChoice
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.StepHead
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.pictured
import fr.courtillon.onimobile.ds.pocketKept
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.rememberPocketMaker
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.ds.slack
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.sweepTo
import fr.courtillon.onimobile.ds.taut
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.ds.windowed
import fr.courtillon.onimobile.roll.RollModel
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Roll `path`'s pocket, dressed by hand (owner, 2026-12-22): it stands large over what it is made of, its shape and its
 * paper, each tried on it at once and kept as it is picked, so nothing is confirmed. Reached from the roll's menu on Home
 * alone, never as a roll is made; laid over Home while `path` is one. It comes from its place there and goes back to it.
 */
@Composable
fun PocketStudio(m: RollModel, path: String?, covers: Covers = { p, least -> cover(m, p, least) }, close: () -> Unit) {
    val shop = LocalWorkshop.current ?: remember { Workshop() }
    val reduced = reducedMotion() || LocalInspectionMode.current
    // The roll it was last up for, drawn while it leaves.
    var last by remember { mutableStateOf(path) }
    if (path != null) last = path
    LaunchedEffect(path) { if (path != null) shop.open(path, reduced) else shop.close() }
    BackHandler(path != null) { close() }
    val come = fade(path != null)
    val here by remember { derivedStateOf { shop.path != null || come.value > 0f } }
    if (path == null && !here) return
    // A pocket that flies brings its screen with it; one that does not comes and goes with the whole of it.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (shop.face != null) 1f else come.value }) {
        last?.let { key(it) { Dressing(m, it, covers, shop, path != null, close) } }
    }
}

/** The roll's own prints, film and look, read for the screen that draws them. */
@Composable
private fun Dressing(m: RollModel, path: String, covers: Covers, shop: Workshop, held: Boolean, close: () -> Unit) {
    val facts = pileFacts(m, path)
    val tiles = covers(path, with(LocalDensity.current) { PocketStudioStyle.most.roundToPx() })
    val large = pileShown(m, path, tiles, facts)
    // Until its own prints and canister are read, those Home drew it with.
    val face = shop.face
    val shown = if (tiles.isEmpty() && face != null) PileShown(face.prints, large.stock, large.film, large.stockName) else large
    val raw = unlaid(m.meta(path), large)
    // Its colours are the sticker's reading of the film, the same for every small pocket under it.
    val sticker = if (raw) null else rememberSticker(large.stock, large.film, PocketStudioStyle.most) ?: face?.sticker
    val film = if (raw) null else sticker?.colours ?: PocketStyle.plain
    val count = m.meta(path)?.count?.takeIf { it > 0 }?.toString()
    DressingBody(m.looks.of(path), File(path).name, count, shown, sticker, film, { m.looks.set(path, it) }, close, shop, held)
}

/** The pocket over its choices; on the phone's side, beside them. While it is not `held` it is on its way back: Home answers again. */
@Composable
internal fun DressingBody(
    look: PocketLook, name: String, count: String?, shown: PileShown, sticker: PocketSticker?, film: PocketColours?, dress: (PocketLook) -> Unit, close: () -> Unit,
    shop: Workshop = remember { Workshop() }, held: Boolean = true,
) {
    val s = PocketStudioStyle
    val haptics = LocalHaptics.current
    val reduced = reducedMotion() || LocalInspectionMode.current
    val reel = remember { PocketReel(look) }
    var wide by remember { mutableIntStateOf(0) }
    val recipe = PocketRecipe(look, film, name, count, wide, LocalDensity.current.fontScale)
    // Drawn ahead, so its pockets are made before they are asked for.
    val next = remember(look) { PocketLook.drawn(from = look) }
    Making(reel, recipe, sticker, next, shop)
    val hand = remember { Grip() }
    var shut by rememberSaveable { mutableStateOf(false) }
    var hurried by remember { mutableStateOf(false) }
    val fold = remember { motionShare(if (shut) 1f else 0f) }
    val folds by rememberUpdatedState(look.shape.flap > 0f)
    LaunchedEffect(shut) {
        val to = if (shut) 1f else 0f
        val ms = (if (folds) PocketStyle.foldMs else PocketStyle.sinkMs) * if (hurried) s.hurried else 1f
        fold.easeTo(to, (ms * abs(to - fold.value)).toInt(), reduced, Curve.LINEAR)
    }
    if (shop.moving) LaunchedEffect(shop) { shop.run(reel, { fold.value }) { haptics.tick() } }
    // It goes back open, as Home shows it.
    if (!held && shut) {
        hurried = true
        shut = false
    }
    var drawn by remember { mutableStateOf(false) }
    val change = { looks: List<PocketLook> ->
        hurried = true
        shut = false
        drawn = looks.size > 1
        val to = looks.last()
        reel.go(looks, if (to.shape.ordinal < look.shape.ordinal) -1 else 1, reduced)
        shop.wake()
        dress(to)
    }
    val head = @Composable { side: Boolean ->
        StepHead(stringResource(R.string.pocket_title), null, close, Modifier.tool(shop, ReelStyle.headFrom) { 0 }, wide = side) {
            TextKey(stringResource(R.string.pocket_shuffle)) {
                haptics.tick()
                change(next)
            }
        }
    }
    val stage = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier.gutters(), contentAlignment = Alignment.Center) {
            // As large as the tallest of the shapes lets it be, so one tried after another never changes its size.
            val across = min(min(maxWidth, s.most), (maxHeight - s.air * 2) * (PocketStyle.wide / PocketShape.tallest))
            // Every shape stands on the one line, so its foot never moves either.
            Box(Modifier.width(across).height(across * (PocketShape.tallest / PocketStyle.wide)), contentAlignment = Alignment.BottomCenter) {
                HeldPocket(
                    name, look, shut, hand,
                    Modifier.fillMaxWidth().aspectRatio(PocketStyle.wide / look.shape.tall).onGloballyPositioned {
                        wide = it.size.width
                        shop.laid(it.wholeInRoot())
                    },
                ) {
                    hurried = false
                    shut = !shut
                }
            }
        }
    }
    val choices = @Composable { modifier: Modifier ->
        Choices(reel.facing, look, reel.worn, drawn, film, shop, modifier) { change(listOf(it)) }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind { drawRect(DS.Colour.ground, alpha = shop.covers()) }
            // Every touch its own: nothing of Home under it answers.
            .then(if (held) Modifier.pointerInput(Unit) { detectDragGestures { _, _ -> } } else Modifier),
    ) {
        ReelCanvas(shop, reel, hand, { fold.value }, shown.prints)
        if (sideBySide(maxWidth, maxHeight)) TwoPane(
            film = { stage(Modifier.fillMaxSize().onGloballyPositioned { shop.room = it.wholeInRoot() }.padding(top = steadyTop())) },
            column = {
                PaneColumn(foot = {}, Modifier.padding(top = steadyTop())) {
                    head(true)
                    choices(Modifier.footKeys())
                }
            },
        ) else Column(Modifier.fillMaxSize().padding(top = steadyTop())) {
            SideEffect { shop.room = null }
            head(false)
            stage(Modifier.weight(1f).fillMaxWidth())
            choices(Modifier.footKeys())
        }
    }
}

/** The pockets `reel` asks for, made off the main thread in their order, then those of the `next` draw once the hand rests. */
@Composable
private fun Making(reel: PocketReel, recipe: PocketRecipe, sticker: PocketSticker?, next: List<PocketLook>, shop: Workshop) {
    if (recipe.wide == 0) return
    val across = recipe.wide.toFloat()
    if (LocalInspectionMode.current) {
        rememberPocketArt(recipe)?.let { reel.made(recipe.look, it, sticker, across) }
        return
    }
    val make = rememberPocketMaker()
    val of = recipe.copy(look = PocketLook.PLAIN)
    // Home's own pocket, there already, stands in for the large one until it is made.
    val face = shop.face
    remember(face) { if (face != null && !reel.has(face.recipe.look)) pocketKept(face.recipe)?.let { reel.made(face.recipe.look, it, sticker, across) } }
    LaunchedEffect(reel.asked, of, sticker) {
        for (l in reel.asked) {
            reel.made(l, make(of.copy(look = l)), sticker, across)
            shop.wake()
        }
    }
    LaunchedEffect(reel.worn, next, of) {
        delay(PocketStudioStyle.aheadAfter.toLong())
        for (l in next) make(of.copy(look = l))
    }
}

/** The pocket and all that passes in its place, drawn over the whole screen: it comes from Home's side of it. */
@Composable
private fun ReelCanvas(shop: Workshop, reel: PocketReel, hand: Grip, shut: () -> Float, all: List<PilePrint>) {
    val prints = all.take(PocketStyle.prints)
    val pictures = remember(prints.map { (it as? PilePrint.Photo)?.image }) { pictured(prints) }
    val behind = remember(pictures) { windowed(all) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Spacer(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind { shop.run { draw(origin, reel, hand.tilt, shut().coerceIn(0f, 1f), prints, pictures, behind) } },
    )
}

/** Where the pocket is held: a finger turns it, let go it comes back; a tap closes it on its prints and opens it again. */
@Composable
private fun HeldPocket(name: String, look: PocketLook, shut: Boolean, hand: Grip, modifier: Modifier, turn: () -> Unit) {
    val reduced = reducedMotion()
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val said = stringResource(R.string.a11y_pocket, name, stringResource(look.shape.said), stringResource(look.paper.said))
    val does = stringResource(if (shut) R.string.pocket_open else R.string.pocket_close)
    val turned by rememberUpdatedState {
        haptics.tick()
        turn()
    }
    Spacer(
        modifier
            .pointerInput(hand, reduced) {
                val unit = size.width / PocketStyle.wide
                detectDragGestures(
                    onDragStart = { hand.take() },
                    onDragEnd = { scope.launch { hand.back(reduced) } },
                    onDragCancel = { scope.launch { hand.back(reduced) } },
                ) { change, by ->
                    change.consume()
                    hand.turn(by / unit)
                }
            }
            .clickable(remember { MutableInteractionSource() }, null) { turned() }
            .clearAndSetSemantics {
                contentDescription = said
                role = Role.Button
                onClick(does) { turned(); true }
            },
    )
}

/** How the pocket is turned in the hand: less and less as the finger goes further, then back to rest. */
@Stable
private class Grip {
    /** How far it is turned from rest, across and up; let `loose`, only `share` of it is left. */
    private var off by mutableStateOf(Offset.Zero)
    private var loose by mutableStateOf(false)
    private val share = motionShare(1f)
    private var run = Offset.Zero
    private val now get() = if (loose) off * share.value else off

    val tilt: Tilt get() = Tilt(PocketStyle.rest + now.y, now.x)

    /** Taken up where it stands, at rest or on its way back. */
    fun take() {
        off = now
        loose = false
        run = Offset(slack(off.x, PocketStyle.turnMost), slack(off.y, PocketStyle.riseMost))
    }

    fun turn(by: Offset) {
        run += Offset(by.x * PocketStyle.turnTake, -by.y * PocketStyle.riseTake)
        off = Offset(taut(run.x, PocketStyle.turnMost), taut(run.y, PocketStyle.riseMost))
    }

    suspend fun back(reduced: Boolean) {
        share.snapTo(1f)
        loose = true
        share.springTo(0f, PocketStudioStyle.backDamping, PocketStudioStyle.backStiffness, reduced)
    }
}

/**
 * What a pocket is made of, a row for each: its shapes and its papers. The plate lies on what is in front of the eye
 * (`taken`), a choice changes the `look` kept, `drawn` at random or picked, and the small pockets take the paper `worn` once
 * it is there.
 */
@Composable
private fun Choices(taken: PocketLook, look: PocketLook, worn: PocketLook, drawn: Boolean, film: PocketColours?, shop: Workshop, modifier: Modifier, dress: (PocketLook) -> Unit) = Stack(modifier.fillMaxWidth()) {
    ChoiceRow(R.string.pocket_shape, PocketShape.entries, look.shape, drawn, shop, 0) {
        ShapeChoice(stringResource(it.said), PocketLook(it, worn.paper), film, it == taken.shape, abs(it.ordinal - worn.shape.ordinal)) { dress(look.copy(shape = it)) }
    }
    ChoiceRow(R.string.pocket_paper, PocketPaper.entries, look.paper, drawn, shop, 2) {
        PaperChoice(stringResource(it.said), look.copy(paper = it), film, it == taken.paper) { dress(look.copy(paper = it)) }
    }
}

/** One row of choices, scrolled across from edge to edge: the one kept in sight as it opens, reached with the pocket when it is drawn at random. */
@Composable
private fun <T> ChoiceRow(title: Int, all: List<T>, kept: T, drawn: Boolean, shop: Workshop, after: Int, choice: @Composable (T) -> Unit) {
    val state = rememberLazyListState(all.indexOf(kept).minus(1).coerceAtLeast(0))
    LaunchedEffect(kept) {
        val at = all.indexOf(kept)
        val seen = state.layoutInfo
        val item = seen.visibleItemsInfo.firstOrNull { it.index == at }
        if (item != null && item.offset >= 0 && item.offset + item.size <= seen.viewportEndOffset) return@LaunchedEffect
        val to = (at - 1).coerceAtLeast(0)
        if (drawn) state.sweepTo(to, PocketStudioStyle.rowMs) else state.settleTo(to)
    }
    val said = stringResource(title)
    LazyRow(
        Modifier.fillMaxWidth().clearsCutout().part(Part.CONTROL).selectableGroup().semantics { contentDescription = said },
        state = state, contentPadding = PaddingValues(horizontal = gutter()), horizontalArrangement = Arranged.inline,
    ) {
        itemsIndexed(all) { i, it ->
            Box(Modifier.tool(shop, ReelStyle.toolsFrom) { i - state.firstVisibleItemIndex + after }) { choice(it) }
        }
    }
}

private val PocketShape.said: Int
    get() = when (this) {
        PocketShape.NOTCH -> R.string.shape_notch
        PocketShape.TUCK -> R.string.shape_tuck
        PocketShape.ENVELOPE -> R.string.shape_envelope
        PocketShape.STRING -> R.string.shape_string
        PocketShape.WINDOW -> R.string.shape_window
        PocketShape.CLEAR -> R.string.shape_clear
        PocketShape.TEAR -> R.string.shape_tear
        PocketShape.TAB -> R.string.shape_tab
        PocketShape.BIAS -> R.string.shape_bias
        PocketShape.CUFF -> R.string.shape_cuff
        PocketShape.CASE -> R.string.shape_case
        PocketShape.STAMP -> R.string.shape_stamp
        PocketShape.GUSSET -> R.string.shape_gusset
    }

private val PocketPaper.said: Int
    get() = when (this) {
        PocketPaper.WOVE -> R.string.paper_wove
        PocketPaper.KRAFT -> R.string.paper_kraft
        PocketPaper.RECYCLED -> R.string.paper_recycled
        PocketPaper.LAID -> R.string.paper_laid
        PocketPaper.COTTON -> R.string.paper_cotton
        PocketPaper.CANVAS -> R.string.paper_canvas
        PocketPaper.GREYBOARD -> R.string.paper_greyboard
        PocketPaper.GLASSINE -> R.string.paper_glassine
        PocketPaper.TYVEK -> R.string.paper_tyvek
        PocketPaper.CRUMPLED -> R.string.paper_crumpled
        PocketPaper.SATIN -> R.string.paper_satin
    }
