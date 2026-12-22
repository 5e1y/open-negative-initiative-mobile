package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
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
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PaneColumn
import fr.courtillon.onimobile.ds.PaperChoice
import fr.courtillon.onimobile.ds.Part
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketColours
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketSticker
import fr.courtillon.onimobile.ds.PocketStudioStyle
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.PocketTint
import fr.courtillon.onimobile.ds.ShapeChoice
import fr.courtillon.onimobile.ds.Stack
import fr.courtillon.onimobile.ds.StepHead
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.TwoPane
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.part
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.sideBySide
import fr.courtillon.onimobile.ds.slack
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.steadyTop
import fr.courtillon.onimobile.ds.taut
import fr.courtillon.onimobile.roll.RollModel
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Roll `path`'s pocket, dressed by hand (owner, 2026-12-22): it stands large over what it is made of, its shape, its paper
 * and its colour, each tried on it at once and kept as it is picked, so nothing is confirmed. Reached from the roll's
 * menu on Home alone, never as a roll is made; laid over Home while `path` is one.
 */
@Composable
fun PocketStudio(m: RollModel, path: String?, covers: Covers = { p, least -> cover(m, p, least) }, close: () -> Unit) {
    // The roll it was last up for, drawn while it leaves.
    var last by remember { mutableStateOf(path) }
    if (path != null) last = path
    BackHandler(path != null) { close() }
    Appear(path != null, Modifier.fillMaxSize()) {
        last?.let { Dressing(m, it, covers, close) }
    }
}

/** The roll's own prints, film and look, read for the screen that draws them. */
@Composable
private fun Dressing(m: RollModel, path: String, covers: Covers, close: () -> Unit) {
    val facts = pileFacts(m, path)
    val tiles = covers(path, with(LocalDensity.current) { PocketStudioStyle.most.roundToPx() })
    // Its colours are the sticker's reading of the film, the same for every small pocket under it.
    val sticker = rememberSticker(facts?.stock, facts?.film, PocketStudioStyle.most)
    val count = m.meta(path)?.count?.takeIf { it > 0 }?.toString()
    DressingBody(m.looks.of(path), File(path).name, count, pileShown(m, path, tiles, facts), sticker, { m.looks.set(path, it) }, close)
}

/** The pocket over its choices; on the phone's side, beside them. */
@Composable
internal fun DressingBody(look: PocketLook, name: String, count: String?, shown: PileShown, sticker: PocketSticker?, dress: (PocketLook) -> Unit, close: () -> Unit) {
    val s = PocketStudioStyle
    val film = sticker?.colours ?: PocketStyle.plain
    val head = @Composable { wide: Boolean ->
        StepHead(stringResource(R.string.pocket_title), null, close, wide = wide) {
            val haptics = LocalHaptics.current
            TextKey(stringResource(R.string.pocket_shuffle)) {
                haptics.tick()
                dress(PocketLook.drawn())
            }
        }
    }
    val held = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier.gutters(), contentAlignment = Alignment.Center) {
            // As large as the tallest of the shapes lets it be, so one tried after another never changes its size.
            val wide = min(min(maxWidth, s.most), (maxHeight - s.air * 2) * (PocketStyle.wide / PocketShape.tallest))
            // Every shape stands on the one line, so its foot never moves either.
            Box(Modifier.width(wide).height(wide * (PocketShape.tallest / PocketStyle.wide)), contentAlignment = Alignment.BottomCenter) {
                HeldPocket(name, look, count, shown, sticker, Modifier.fillMaxWidth())
            }
        }
    }
    // Every touch its own: nothing of Home under it answers.
    BoxWithConstraints(Modifier.fillMaxSize().background(DS.Colour.ground).pointerInput(Unit) { detectDragGestures { _, _ -> } }) {
        if (sideBySide(maxWidth, maxHeight)) TwoPane(
            film = { held(Modifier.fillMaxSize().padding(top = steadyTop())) },
            column = {
                PaneColumn(foot = {}, Modifier.padding(top = steadyTop())) {
                    head(true)
                    Choices(look, film, Modifier.footKeys(), dress)
                }
            },
        ) else Column(Modifier.fillMaxSize().padding(top = steadyTop())) {
            head(false)
            held(Modifier.weight(1f).fillMaxWidth())
            Choices(look, film, Modifier.footKeys(), dress)
        }
    }
}

/** The pocket in the hand: a finger turns it, let go it comes back; a tap closes it on its prints and opens it again. */
@Composable
private fun HeldPocket(name: String, look: PocketLook, count: String?, shown: PileShown, sticker: PocketSticker?, modifier: Modifier) {
    val s = PocketStudioStyle
    val reduced = reducedMotion()
    val still = reduced || LocalInspectionMode.current
    val hand = remember { Grip(if (still) Tilt() else Tilt(turn = s.comes)) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(hand) { hand.back(reduced) }
    var shut by rememberSaveable { mutableStateOf(false) }
    val fold = remember { motionShare(if (shut) 1f else 0f) }
    val folds by rememberUpdatedState(look.shape.flap > 0f)
    LaunchedEffect(shut) {
        val to = if (shut) 1f else 0f
        fold.easeTo(to, ((if (folds) PocketStyle.foldMs else PocketStyle.sinkMs) * abs(to - fold.value)).toInt(), reduced, Curve.LINEAR)
    }
    val haptics = LocalHaptics.current
    val said = stringResource(R.string.a11y_pocket, name, stringResource(look.shape.said), stringResource(look.paper.said))
    val does = stringResource(if (shut) R.string.pocket_open else R.string.pocket_close)
    val turn = {
        haptics.tick()
        shut = !shut
    }
    Pocket(
        shown.prints, name, count, sticker,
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
            .clickable(remember { MutableInteractionSource() }, null, onClick = turn)
            .clearAndSetSemantics {
                contentDescription = said
                role = Role.Button
                onClick(does) { turn(); true }
            },
        look = look,
        shut = { fold.value },
        tilt = { hand.tilt },
    )
}

/** How the pocket is turned in the hand: less and less as the finger goes further, then back to rest. */
@Stable
private class Grip(first: Tilt) {
    /** How far it is turned from rest, across and up; let `loose`, only `share` of it is left. */
    private var off by mutableStateOf(Offset(first.turn, first.rise - PocketStyle.rest))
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

/** What a pocket is made of, a row for each: its shapes, its papers, its three colours. */
@Composable
private fun Choices(look: PocketLook, film: PocketColours, modifier: Modifier, dress: (PocketLook) -> Unit) = Stack(modifier.fillMaxWidth()) {
    ChoiceRow(R.string.pocket_shape, PocketShape.entries, look.shape) {
        ShapeChoice(stringResource(it.said), look.copy(shape = it), film, it == look.shape) { dress(look.copy(shape = it)) }
    }
    ChoiceRow(R.string.pocket_paper, PocketPaper.entries, look.paper) {
        PaperChoice(stringResource(it.said), look.copy(paper = it), film, it == look.paper) { dress(look.copy(paper = it)) }
    }
    val tints = PocketTint.entries
    Tabs(tints.map { stringResource(it.said) }, tints.indexOf(look.tint), Modifier.gutters().part(Part.FOOT)) { dress(look.copy(tint = tints[it])) }
}

/** One row of choices, scrolled across from edge to edge, the one taken in sight as it opens or is drawn at random. */
@Composable
private fun <T> ChoiceRow(title: Int, all: List<T>, taken: T, choice: @Composable (T) -> Unit) {
    val state = rememberLazyListState(all.indexOf(taken).minus(1).coerceAtLeast(0))
    val at by rememberUpdatedState(all.indexOf(taken))
    LaunchedEffect(taken) {
        val seen = state.layoutInfo
        val item = seen.visibleItemsInfo.firstOrNull { it.index == at }
        if (item != null && item.offset >= 0 && item.offset + item.size <= seen.viewportEndOffset) return@LaunchedEffect
        state.settleTo((at - 1).coerceAtLeast(0))
    }
    val said = stringResource(title)
    LazyRow(
        Modifier.fillMaxWidth().clearsCutout().part(Part.CONTROL).selectableGroup().semantics { contentDescription = said },
        state = state, contentPadding = PaddingValues(horizontal = gutter()), horizontalArrangement = Arranged.inline,
    ) { items(all) { choice(it) } }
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

private val PocketTint.said: Int
    get() = when (this) {
        PocketTint.FILM -> R.string.pocket_tint_film
        PocketTint.BARE -> R.string.pocket_tint_bare
        PocketTint.BLACK -> R.string.pocket_tint_black
    }
