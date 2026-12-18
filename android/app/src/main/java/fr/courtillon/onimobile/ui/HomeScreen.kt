package fr.courtillon.onimobile.ui

import android.graphics.BitmapFactory
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Appear
import fr.courtillon.onimobile.ds.Arranged
import fr.courtillon.onimobile.ds.Band
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.HaloStyle
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Dock
import fr.courtillon.onimobile.ds.Handover
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.Mark
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.OnItsSide
import fr.courtillon.onimobile.ds.Print
import fr.courtillon.onimobile.ds.PrintLayout
import fr.courtillon.onimobile.ds.Progress
import fr.courtillon.onimobile.ds.Rise
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.Tagline
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.animateHandover
import fr.courtillon.onimobile.ds.animatePop
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.fadeEnds
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.rememberDockState
import fr.courtillon.onimobile.ds.runTo
import fr.courtillon.onimobile.ds.settleSize
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.shake
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Look
import fr.courtillon.onimobile.roll.Meta
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.Promise
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slip
import fr.courtillon.onimobile.roll.coverOf
import fr.courtillon.onimobile.roll.dismissed
import fr.courtillon.onimobile.roll.promise
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A roll's cover tiles for a print at most `least` pixels wide. */
typealias Covers = @Composable (path: String, least: Int) -> List<ImageBitmap>

/**
 * ONI's mark, the roll left last as a print to go back into, the others in a grid of prints, and the one key that opens
 * a roll docked under the thumb; on its side the mark and the key hold the left. A roll opening waits on what was
 * pressed, the rest dimmed and still, a Stop offered there. An open that found no roll leaves its slip in a band under
 * the key, whose own key `browse`s at a folder. Access missing is said by its card (`allow` asks for it, then runs what
 * is given); while that card or a band holds the blue, the key is a plain keycap. `covers` reads a roll's tiles, `grid`
 * holds the scroll across a turn of the phone, `waits` an open's clock. While Home is the first screen, a line under the
 * mark says how the last run ended, its link to Prepare again or the log's `details`.
 */
@Composable
fun HomeScreen(
    m: RollModel,
    pick: () -> Unit,
    resume: (String, From) -> Unit,
    grid: LazyGridState = rememberLazyGridState(),
    covers: Covers = { path, least -> cover(m, path, least) },
    waits: Waits = remember { Waits() },
    browse: (String) -> Unit = {},
    allow: (String?) -> Unit = {},
    details: () -> Unit = {},
    held: Boolean = false,
    acts: RollActs = RollActs(),
    menu: String? = null,
    gone: String? = null,
) {
    val wait = waits.of(m.opening)
    // The cover whose menu is up and the ghost whose sheet is: `menu` and `gone` lay them from the start, for a shot.
    val hold = remember { RollHold(menu, gone) }
    val haptics = LocalHaptics.current
    val stop: () -> Unit = {
        waits.kept = null
        m.cancelOpen()
    }
    // Back is a neutral key pressed: felt as one, as the Stop keycap is under the finger.
    BackHandler(m.opening != null) {
        haptics.tick()
        stop()
    }
    val dim = dimmed(wait?.shown == true)
    // A roll whose folder is gone, moved or its card out, stays in its place as a ghost; looked at each time the app comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { m.look() }
    val rolls = listed(m)
    val access = m.access
    // Refused among rolls, the card takes the blue: the key then points at it, swelling it, rather than ask again;
    // the card lies first after the head, so the grid's top shows it.
    val carded = access.phase == Phase.REFUSED && rolls.isNotEmpty()
    var beats by remember { mutableIntStateOf(0) }
    // Home tells the last run's end only as the first screen: none while the launch's own open is under way.
    val told = m.ended?.takeIf { m.roll == null && !m.busy }
    val line: @Composable (Modifier) -> Unit = { at ->
        val last = remember { arrayOfNulls<Ended>(1) }
        if (told != null) last[0] = told
        Appear(told != null, at) {
            last[0]?.let { t -> ToldLine(t, { (t as? Ended.Prepare)?.let { m.prepareAgain(it.path) } }, details) }
        }
    }
    val breath = breath(told != null)
    // Carded from the start, the card is simply there; carded while seen, it rises in.
    val cardIn = remember { carded }
    val scope = rememberCoroutineScope()
    val key: () -> Unit = {
        if (carded) scope.launch {
            grid.settleTo(0)
            beats++
        } else pick()
    }
    // A question over Home, a ghost's sheet or a roll's menu holds the one blue while it is up.
    val asked = held || hold.sheet != null || hold.menu != null
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val (top, bar) = safe.calculateTopPadding() to safe.calculateBottomPadding()
    val side = gutter()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < DS.HomeStyle.compactFrom
        val across = maxWidth
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            Column(
                // Wide enough for the key's longest words, whatever state it is in, so the rolls never shift aside.
                Modifier.fillMaxHeight().width(maxOf(across * DS.HomeStyle.sideShare, minOf(DS.HomeStyle.sideColumn, across * DS.HomeStyle.sideMost)))
                    .padding(start = side, end = DS.HomeStyle.sideEnd, top = top, bottom = max(DS.DockStyle.foot, bar + DS.DockStyle.overBar)),
                verticalArrangement = Arrangement.Center,
            ) {
                Masthead(compact = false, narrow = false, Modifier.alpha(dim), wide = true)
                line(Modifier.padding(top = DS.HomeStyle.toldAbove))
                Spacer(Modifier.height(DS.HomeStyle.sideGap))
                // Side by side the Stop would cut the key's words: it rises above the key instead.
                // The column follows the band's size itself, so the mark and the key make room as it comes.
                Column(Modifier.widthIn(max = DS.HomeStyle.sideKey).settleSize(), horizontalAlignment = Alignment.End) {
                    StopKey(wait?.keyed == true && wait.stoppable, Modifier.padding(bottom = DS.HomeStyle.stopGap), stop)
                    OpenKey(m, key, carded || asked, wait, Modifier.fillMaxWidth())
                    SlipSlot(m, wide = true, browse)
                }
            }
            // The hero's glow is never cut by the pane's edges: its cards lie at least the glow's spill inside them.
            val (glow, rim) = HaloStyle.spill to max(side, HaloStyle.spill)
            val pad = PaddingValues(start = glow, end = rim, top = top + max(DS.HomeStyle.compactTop, glow), bottom = max(DS.DockStyle.foot, bar + DS.DockStyle.overBar))
            Rolls(m, rolls, true, covers, resume, wait, stop, grid, pad, Modifier.weight(1f), Cards(beats, carded, cardIn, side, allow, breath, pick, hold, acts)) {}
        } else Box(Modifier.fillMaxSize()) {
            val dock = rememberDockState()
            val compact = rolls.isNotEmpty()
            val pad = PaddingValues(start = side, end = side, top = top, bottom = dock.reserve)
            Rolls(m, rolls, false, covers, resume, wait, stop, grid, pad, Modifier.fillMaxSize(), Cards(beats, carded, cardIn, side, allow, breath, pick, hold, acts)) {
                item(key = "mast", span = whole) {
                    Moving {
                        Column {
                            Handover(compact, Modifier.alpha(dim)) { signature ->
                                Masthead(signature, narrow, Modifier.padding(top = if (signature) DS.HomeStyle.compactTop else DS.HomeStyle.markTop, bottom = DS.HomeStyle.mastBelow))
                            }
                            line(Modifier.padding(top = DS.HomeStyle.toldUnderMark, bottom = DS.HomeStyle.toldBelow))
                        }
                    }
                }
            }
            if (compact) Pinned(grid, top)
            Dock(dock) {
                KeyAndStop(wait?.keyed == true && wait.stoppable, stop) { OpenKey(m, key, carded || asked, wait) }
                SlipSlot(m, wide = false, browse)
            }
        }
        // A roll tapped without access: the card rises for it over the dimmed home.
        AccessSheet(access, { allow(access.lost) }) { m.access = dismissed(m.access) }
        RollLayers(m, hold, acts, maxWidth > maxHeight)
    }
}

/**
 * What Home lays among its rolls beside them: how often the key pointed at the access card, whether that card shows,
 * the gutter, access's ask, and the hero's scale as it breathes.
 */
@Stable
private class Cards(
    val beats: Int,
    val carded: Boolean,
    val from: Boolean,
    val bleed: Dp,
    val allow: (String?) -> Unit,
    val breath: () -> Float,
    val pick: () -> Unit,
    val held: RollHold,
    val acts: RollActs,
    val told: Boolean = false,
)

/** The access card risen from the foot over a scrim while `state` has lost a roll to it; a tap on the scrim or Back sets it aside. */
@Composable
private fun BoxScope.AccessSheet(state: AccessState, allow: () -> Unit, later: () -> Unit) {
    val shown = state.lost != null
    BackHandler(shown) { later() }
    Appear(shown, Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize().background(DS.AccessStyle.veil).clickable(remember { MutableInteractionSource() }, null) { later() })
    }
    val foot = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val lift = with(LocalDensity.current) { DS.AccessStyle.sheetMax.roundToPx() / 2 }
    Rise(shown, Modifier.align(Alignment.BottomCenter), from = lift) {
        AccessCard(
            state,
            AccessForm.SHEET,
            allow,
            Modifier.widthIn(max = DS.AccessStyle.sheetMax)
                .padding(start = DS.AccessStyle.sheetMargin, end = DS.AccessStyle.sheetMargin, bottom = foot + DS.AccessStyle.sheetMargin)
                .clickable(remember { MutableInteractionSource() }, null) {},
            later,
        )
    }
}

/**
 * The hero's scale, breathing once a moment after the line on the last run shows, so the eye finds the roll it names;
 * once a visit, and never where motion is reduced.
 */
@Composable
private fun breath(shown: Boolean): () -> Float {
    val scale = remember { motionShare(1f) }
    var breathed by rememberSaveable { mutableStateOf(false) }
    val still = LocalMotion.current.reduced
    LaunchedEffect(shown) {
        if (!shown || breathed || still) return@LaunchedEffect
        delay(DS.HomeStyle.breathAfterMs)
        breathed = true
        scale.runTo(DS.HomeStyle.beat, DS.HomeStyle.breathMs)
        scale.runTo(1f, DS.HomeStyle.breathMs)
    }
    return { scale.value }
}

/** An item of the grid, moved to its new place on the release spring as the grid around it changes. */
@Composable
private fun LazyGridItemScope.Moving(content: @Composable () -> Unit) {
    Box(placed()) { content() }
}

private val whole: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/**
 * The one key that opens a roll, docked: the screen's one blue, never greyed, asking access with the roll while it is
 * missing, a plain keycap while access is `carded` among rolls, its sheet is up or a band shows. While the folder it picked opens, it keeps its face and reads it, its plus a turning ring; a press
 * is then ignored, as it is while a cover opens. A folder it picked that holds no roll shakes it.
 */
@Composable
private fun OpenKey(m: RollModel, pick: () -> Unit, carded: Boolean, wait: Wait?, modifier: Modifier = Modifier) {
    // The access card's key, or the band's, is then the screen's one blue; the accent's commit is felt as it is let go.
    // So does the link to Prepare again under the mark.
    val linked = m.ended is Ended.Prepare && m.roll == null && !m.busy
    val kind = if (carded || linked || m.access.lost != null || m.slip != null) ButtonKind.KEYCAP else ButtonKind.ACCENT
    val words = stringResource(if (m.access.phase == Phase.GRANTED) R.string.open_roll else R.string.allow_and_open)
    val working = if (wait?.keyed == true) stringResource(R.string.prep_reading) else null
    val told = if (wait?.keyed == true) Modifier.told(wait.opening) else Modifier
    val shaken = Modifier.shake(if (m.slip?.from == From.KEY) m.refused else 0)
    Button(words, modifier.then(shaken).then(told), icon = Icons.plusBold, kind = kind, size = ButtonSize.DOCK, working = working) {
        if (m.opening == null) pick()
    }
}

/**
 * The band of the last open's slip coming and going under the key: upright it opens its room as it comes, on its side
 * the column follows the band's size itself; it keeps its words while it leaves.
 */
@Composable
private fun SlipSlot(m: RollModel, wide: Boolean, browse: (String) -> Unit) {
    val slip = m.slip
    val told = remember { arrayOfNulls<Slip>(1) }
    if (slip != null) told[0] = slip
    Appear(slip != null, Modifier.fillMaxWidth().then(if (wide) Modifier else Modifier.settleSize())) {
        told[0]?.let { SlipBand(it, Modifier.padding(top = DS.HomeStyle.bandAbove), { m.slip = null }, browse) }
    }
}

/**
 * A slip's band: a folder of rolls opens the picker inside it, a folder of nothing readable the picker beside it, with
 * what it holds instead.
 */
@Composable
private fun SlipBand(slip: Slip, modifier: Modifier, done: () -> Unit, browse: (String) -> Unit) {
    val open = { at: String ->
        done()
        browse(at)
    }
    when (slip) {
        is Slip.Rolls -> Band(
            pluralStringResource(R.plurals.slip_rolls, slip.count, slip.count),
            stringResource(R.string.slip_rolls_action),
            { open(slip.path) },
            done,
            modifier,
        )
        is Slip.Nothing -> Band(
            stringResource(R.string.slip_nothing, File(slip.path).name),
            stringResource(R.string.slip_nothing_action),
            { open(File(slip.path).parent ?: slip.path) },
            done,
            modifier,
            detail = found(slip.look),
        )
    }
}

/** What a folder of nothing readable holds, its commonest kinds counted; none when the look could not read it. */
@Composable
private fun found(look: Look): String? {
    if (!look.read) return null
    if (look.found.isEmpty()) return stringResource(R.string.slip_empty)
    val kinds = look.found.entries.mapIndexed { i, (kind, n) ->
        if (i == 0) pluralStringResource(R.plurals.slip_found_first, n, n, kind) else stringResource(R.string.slip_found_more, n, kind)
    }
    return stringResource(R.string.slip_found, kinds.joinToString(", "))
}

/** The shake of the print roll `path` is, while the last open from it found no roll there. */
private fun Modifier.shaken(m: RollModel, path: String): Modifier =
    shake(m.slip?.takeIf { it.path == path && (it.from == From.HERO || it.from == From.CARD) }?.let { m.refused } ?: 0)

/**
 * The open key and, once the open it began offers one, its Stop beside it: the key gives up the Stop's width from its
 * end, its start unmoved, the pair as wide as the key alone was.
 */
@Composable
private fun KeyAndStop(stopShown: Boolean, stop: () -> Unit, key: @Composable () -> Unit) {
    val share by animatePop(if (stopShown) 1f else 0f)
    val natural = remember { IntArray(1) }
    val gap = with(LocalDensity.current) { DS.HomeStyle.stopGap.roundToPx() }
    Layout({
        key()
        if (share > 0f) StopKey(true, Modifier.graphicsLayer { alpha = share.coerceIn(0f, 1f) }, stop)
    }) { parts, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val stopped = parts.getOrNull(1)?.measure(loose)
        val give = stopped?.let { ((it.width + gap) * share).roundToInt() } ?: 0
        val keyed = if (give <= 0 || natural[0] == 0) parts[0].measure(loose).also { natural[0] = it.width }
        else parts[0].measure(loose.copy(minWidth = (natural[0] - give).coerceAtLeast(0), maxWidth = (natural[0] - give).coerceAtLeast(0)))
        val width = if (give <= 0) keyed.width else natural[0]
        val height = maxOf(keyed.height, stopped?.height ?: 0)
        layout(width, height) {
            keyed.place(0, (height - keyed.height) / 2)
            stopped?.place(width - stopped.width, (height - stopped.height) / 2)
        }
    }
}

/** The Stop of an open under way: a neutral keycap, never the accent, scaling in a hair from under its size. */
@Composable
private fun StopKey(shown: Boolean, modifier: Modifier, stop: () -> Unit) {
    Appear(shown, modifier) {
        Button(stringResource(R.string.stop), kind = ButtonKind.KEYCAP, size = ButtonSize.SMALL) { stop() }
    }
}

/** What is not opening, faded while a roll opens. */
@Composable
private fun dimmed(dim: Boolean): Float =
    animateHandover(if (dim) DS.HomeStyle.dimmed else 1f).value

/** The opening thing tells a screen reader, politely, which roll opens. */
@Composable
private fun Modifier.told(opening: Opening): Modifier {
    val said = stringResource(R.string.opening_named, File(opening.path).name)
    return semantics {
        liveRegion = LiveRegionMode.Polite
        stateDescription = said
    }
}

/** What an opening roll is doing, in words: its scans read, or the roll read when its count is not known. */
@Composable
private fun reading(m: RollModel, path: String): String {
    val count = m.meta(path)?.count ?: return stringResource(R.string.prep_reading)
    return pluralStringResource(R.plurals.opening_scans, count, count)
}

/** `said`, handing over to `words` while they are given; the box keeps the wider of the two. */
@Composable
private fun Said(said: String, words: String?, role: TextRole, tone: Tone) {
    val t by animateHandover(if (words != null) 1f else 0f)
    // The words fade out as they came, once they are no longer given.
    val last = remember { arrayOfNulls<String>(1) }
    if (words != null) last[0] = words
    if (said.isEmpty() && t == 0f) return
    Box {
        if (t < 1f) Label(said, Modifier.alpha(1f - t), role = role, tone = tone)
        last[0]?.takeIf { t > 0f }?.let { Label(it, Modifier.alpha(t), role = role, tone = tone) }
    }
}

/**
 * The opening print's track along its foot, clear of its corners: the film's sprocket holes shrunk to dashes and running
 * right to left at its pitch, as film past a gate; still where motion is reduced.
 */
@Composable
private fun Modifier.track(shown: Boolean): Modifier {
    val alpha by fade(shown)
    val still = LocalMotion.current.reduced
    val run = remember { mutableFloatStateOf(0f) }
    // Seconds since the track showed, read only where it is drawn: each frame redraws it, nothing is laid again.
    if (shown && !still) LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { run.floatValue = (it - start) / 1000f }
    }
    return drawWithCache {
        val h = DS.HomeStyle.trackHeight.toPx()
        val inset = DS.HomeStyle.trackInset.toPx()
        val at = Offset(inset, size.height - DS.HomeStyle.trackFoot.toPx() - h)
        val bar = Size(size.width - 2 * inset, h)
        val dash = Size(DS.HomeStyle.dashWidth.toPx(), h)
        val corner = CornerRadius(DS.HomeStyle.dashRadius.toPx())
        val pitch = DS.HomeStyle.dashPitch.toPx()
        val speed = DS.HomeStyle.dashSpeed * density
        val clip = Path().apply { addRoundRect(RoundRect(at.x, at.y, at.x + bar.width, at.y + h, CornerRadius(h / 2))) }
        onDrawWithContent {
            drawContent()
            if (alpha == 0f || bar.width <= 0f) return@onDrawWithContent
            clipPath(clip) {
                drawRect(DS.HomeStyle.trackFill, at, bar, alpha = alpha)
                var x = at.x - (run.floatValue * speed) % pitch
                while (x < at.x + bar.width) {
                    drawRoundRect(DS.HomeStyle.dash, Offset(x, at.y), dash, corner, alpha = alpha)
                    x += pitch
                }
            }
        }
    }
}

/** The roll left last as a print, the others in a grid under their section's title; what a roll is when there is none. */
@Composable
private fun Rolls(
    m: RollModel,
    rolls: List<String>,
    wide: Boolean,
    covers: Covers,
    resume: (String, From) -> Unit,
    wait: Wait?,
    stop: () -> Unit,
    state: LazyGridState,
    padding: PaddingValues,
    modifier: Modifier,
    cards: Cards,
    head: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit,
) {
    val columns = if (wide) DS.HomeStyle.wideColumns else DS.HomeStyle.columns
    // A card is at most a column of the screen wide, in pixels: its cover is read no larger.
    val card = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp / columns).roundToPx() }
    // The hero's own cover lights the grid behind it; a ghost's sheds none.
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier.halo(m, rolls.firstOrNull()?.takeIf { m.gone(it) == null }, state, padding),
        state = state,
        contentPadding = padding,
        horizontalArrangement = Arranged.columns,
    ) {
        head()
        if (rolls.isEmpty()) {
            item(key = "empty", span = whole) { Moving { Empty(m, wide, cards) } }
            return@LazyVerticalGrid
        }
        if (cards.carded) item(key = "access", span = whole) {
            Moving { Compact(m.access, cards, Modifier.padding(bottom = DS.HomeStyle.accessBelow)) }
        }
        val first = rolls.first()
        item(span = whole, key = "hero:$first") {
            Moving {
                val breath = cards.breath
                Box(Modifier.place(m, cards.held, first).graphicsLayer {
                    scaleX = breath()
                    scaleY = breath()
                }) { Hero(m, first, covers(first, Int.MAX_VALUE), twin(first, rolls), wide, wait, stop, cards) { cards.held.tap(m, first) { resume(it, From.HERO) } } }
            }
        }
        if (rolls.size > 1) item(key = "rolls", span = whole) { Moving { Heading(rolls.size - 1, Modifier.alpha(dimmed(wait?.shown == true))) } }
        items(rolls.drop(1), key = { it }) { path ->
            Moving {
                Box(Modifier.place(m, cards.held, path)) {
                    Card(m, path, covers(path, card), twin(path, rolls), wait, stop, cards, Modifier.padding(bottom = DS.HomeStyle.rowGap)) { cards.held.tap(m, path) { resume(it, From.CARD) } }
                }
            }
        }
    }
}

/** Where a roll lies, by its last folders, when another roll has its name; none when its name is its own. */
private fun twin(path: String, rolls: List<String>): String? {
    val name = File(path).name
    if (rolls.count { File(it).name == name } < 2) return null
    return generateSequence(File(path).parentFile) { it.parentFile }.take(DS.HomeStyle.twinDepth).map { it.name }.filter { it.isNotEmpty() }
        .toList().reversed().joinToString(File.separator)
}

/**
 * The mark alone over its tagline while there is no roll, `wide` in a phone on its side's column; once there are
 * rolls, a signature: the mark smaller, the
 * tagline on its baseline beside it, under it when the row is too short for both, and none on a `narrow` phone.
 */
@Composable
private fun Masthead(compact: Boolean, narrow: Boolean, modifier: Modifier = Modifier, wide: Boolean = false) {
    val (size, track) = when {
        compact -> DS.HomeStyle.compactMark to DS.HomeStyle.compactMarkTrack
        wide -> DS.HomeStyle.wideMark to DS.HomeStyle.wideMarkTrack
        else -> DS.HomeStyle.mark to DS.HomeStyle.markTrack
    }
    Layout({ Mark(size, track); Tagline(stringResource(R.string.tagline)) }, modifier) { (mark, tagline), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val m = mark.measure(loose)
        val t = tagline.measure(loose)
        val width = constraints.maxWidth
        val besides = compact && m.width + DS.HomeStyle.taglineGap.roundToPx() + t.width <= width
        when {
            compact && narrow -> {
                val row = maxOf(DS.HomeStyle.compactRow.roundToPx(), m.height)
                layout(width, row) { m.place(0, (row - m.height) / 2) }
            }
            besides -> {
                val row = maxOf(DS.HomeStyle.compactRow.roundToPx(), m.height)
                val y = (row - m.height) / 2
                layout(width, row) {
                    m.place(0, y)
                    t.place(m.width + DS.HomeStyle.taglineGap.roundToPx(), y + m[FirstBaseline] - t[FirstBaseline])
                }
            }
            else -> {
                // Under the mark's baseline, not its line box: the capitals have no descent to keep room for.
                val y = m[FirstBaseline] + DS.HomeStyle.taglineUnder.roundToPx()
                layout(width, maxOf(m.height, y + t.height)) {
                    m.place(0, 0)
                    t.place(0, y)
                }
            }
        }
    }
}

/** Once the masthead has scrolled away, the mark pinned small over the ground, fading the grid under it. */
@Composable
private fun Pinned(grid: LazyGridState, top: Dp) {
    val after = with(LocalDensity.current) { DS.HomeStyle.pinnedAfter.roundToPx() }
    val pinned by remember(grid) { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > after } }
    val shown by fade(pinned)
    if (shown <= 0f) return
    val ground = DS.Colour.ground.copy(alpha = DS.HomeStyle.pinnedOver)
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = shown }) {
        Box(Modifier.fillMaxWidth().height(top + DS.HomeStyle.pinned).background(ground).padding(start = gutter(), top = top), contentAlignment = Alignment.CenterStart) {
            Mark(DS.HomeStyle.pinnedMark, DS.HomeStyle.compactMarkTrack)
        }
        Box(Modifier.fillMaxWidth().height(DS.HomeStyle.pinnedFade).background(Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)))))
    }
}

/** The section's title over the other rolls, their count on its baseline. */
@Composable
private fun Heading(count: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = DS.HomeStyle.sectionAbove, bottom = DS.HomeStyle.sectionBelow), horizontalArrangement = Arranged.count) {
        Label(stringResource(R.string.rolls), Modifier.alignByBaseline(), role = TextRole.HEADING)
        Label(stringResource(R.string.rolls_count, count), Modifier.alignByBaseline(), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** Covers laid by hand in place of the cache's and read at once: a shot draws one frame, before any file is read. */
internal val LocalCovers = staticCompositionLocalOf<((String) -> List<ImageBitmap>)?> { null }

/**
 * A roll's cover tiles as its last visit kept them, read off the main thread, each no larger than `least` pixels on its
 * long side needs; none for a roll never left.
 */
@Composable
private fun cover(m: RollModel, path: String, least: Int = Int.MAX_VALUE): List<ImageBitmap> {
    LocalCovers.current?.let { return it(path) }
    val context = LocalContext.current
    val tiles by produceState(-1 to emptyList<ImageBitmap>(), path, m.covered, least) {
        val count = m.covered
        value = count to withContext(Dispatchers.IO) {
            val dir = coverOf(context, path)
            (0 until COVER_TILES).mapNotNull { k -> File(dir, "$k.jpg").takeIf { it.isFile }?.let { decoded(it, least) } }
        }
    }
    // The open roll's photo as the screen last showed it is its cover until the one written since has been read.
    val own = m.lastCover?.second?.takeIf { path == m.folder && tiles.first <= m.coveredAt }
    return remember(own, tiles) { if (own != null) listOf(own) + tiles.second.drop(1) else tiles.second }
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side: a card holds no hero's cover whole. */
private fun decoded(file: File, least: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/**
 * Sinks a hair under the finger on the press spring, as a print pressed on the table, stays so while `held`; held a
 * moment, it is `lifted` off it on a spring. Its `rows` are the roll's own actions, said to a screen reader as its menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(
    enabled: Boolean,
    held: Boolean,
    lifted: Boolean = false,
    rows: List<RollRow> = emptyList(),
    hold: (() -> Unit)? = null,
    pressed: () -> Unit,
): Modifier {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val sunk = (down || held) && !lifted
    val depth by pressDepth(sunk)
    val lift by animateFloatAsState(if (lifted) 1f else 0f, RollStyle.grab, label = "lift")
    return graphicsLayer {
        val scale = 1f + (DS.HomeStyle.pressed - 1f) * depth + lift * (RollStyle.lift - 1f)
        scaleX = scale
        scaleY = scale
        translationY = lift * RollStyle.liftY.toPx()
    }
        .semantics {
            customActions = rows.map { row ->
                CustomAccessibilityAction(row.label) {
                    row.act()
                    true
                }
            }
        }
        .combinedClickable(touch, null, enabled = enabled, onLongClick = hold, onClick = pressed)
}

/** What a tap on a roll promises, in a line: where it opens, what is ready, or that it waits to be prepared. */
@Composable
private fun said(meta: Meta?, short: Boolean): String {
    meta ?: return ""
    return when (promise(meta)) {
        Promise.AT -> stringResource(if (short) R.string.roll_at_short else R.string.roll_at, meta.pos ?: 0, meta.count)
        Promise.PARTIAL -> stringResource(if (short) R.string.roll_ready_short else R.string.roll_ready, meta.ready, meta.count)
        Promise.PREPARE -> pluralStringResource(R.plurals.roll_scans, meta.count, meta.count).let {
            if (short) stringResource(R.string.roll_said, stringResource(R.string.roll_prepare), it) else it
        }
        Promise.COUNT -> pluralStringResource(R.plurals.photos, meta.count, meta.count)
        Promise.OPEN -> ""
    }
}

/**
 * The roll left last, wide: the very photo a tap lands on, alone, its name over it with where it opens; on a phone on
 * its side a wide band. Read as one sentence by a screen reader.
 */
@Composable
private fun Hero(m: RollModel, path: String, tiles: List<ImageBitmap>, twin: String?, wide: Boolean, wait: Wait?, stop: () -> Unit, cards: Cards, open: () -> Unit) {
    // A ghost keeps its cover, dimmed, and says in the roll's own lines why it is out of reach and what brings it back.
    val gone = m.gone(path)
    val seen = gone == null || tiles.isNotEmpty()
    val flight = LocalFlight.current
    val context = LocalContext.current
    val shade = remember { Brush.verticalGradient(DS.HomeStyle.shadeFrom to Color.Transparent, 1f to DS.HomeStyle.shade) }
    // The words wait for the photo flown back to be down on the cover, then come over it.
    val worded by animateFloatAsState(if (flight.flies(flightKey(path))) 0f else 1f, tween(DS.Motion.fadeInMs, easing = LinearOutSlowInEasing), label = "words")
    // A roll within reach flies its cover to the photo's place; a ghost asks where it went instead.
    val entered = {
        if (gone == null) flight.arm(m, context, path, tiles, true, shade)
        open()
    }
    val mine = wait?.holds(path) == true
    val shown = mine && wait!!.shown
    val meta = m.meta(path)
    val eyebrow = stringResource(if (gone != null) R.string.roll_ghost_hint else if (promise(meta) == Promise.PREPARE) R.string.roll_prepare else R.string.roll_open)
    val name = File(path).name
    val line = said(meta, short = false)
    val held = cards.held
    val told = if (line.isEmpty()) stringResource(R.string.roll_said, eyebrow, name) else stringResource(R.string.roll_told, eyebrow, name, line)
    val ratio = if (wide) DS.HomeStyle.heroWideRatio else DS.HomeStyle.heroRatio
    // The Stop lies beside the print's own semantics, which speak for all it shows.
    Box(Modifier.shaken(m, path).fillMaxWidth().aspectRatio(ratio).alpha(dimmed(wait?.shown == true && !mine))) {
        Box(
            Modifier.matchParentSize()
                .pressable(m.opening == null, mine, held.menu == path, rollRows(m, path, gone != null, cards.acts), holding(held, path), entered)
                .then(if (shown) Modifier.told(wait!!.opening) else Modifier).clearAndSetSemantics { contentDescription = told },
        ) {
            // A ghost's cover is its print at once: it develops only once the roll is back within reach.
            // The track runs over the shade, in the film's lower rail, clear of the words.
            Developed(m, path, tiles.take(1), Modifier.fillMaxSize().alpha(if (seen) ghostDim(gone) else 1f).track(shown), develops = gone == null) { laid, inside, develop ->
                Mosaic(laid, inside, sleeve = gone != null, source = path.takeIf { gone == null }, shade = shade, develop = develop)
            }
            if (seen && tiles.isNotEmpty()) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).background(shade))
            GhostDisc(gone, Modifier.align(Alignment.TopEnd))
            Column(
                Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = worded }.padding(DS.HomeStyle.heroPad),
                verticalArrangement = Arranged.heroLines,
            ) {
                // The name leads; what a tap does shares the grey line under it.
                BasicText(
                    name,
                    Modifier.alpha(ghostDim(gone, RollStyle.ghostName)),
                    style = textStyle(TextRole.HEADING),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (gone != null || m.locked(path)) {
                    GhostMeta(gone, line, TextRole.CAPTION, Tone.SECONDARY, m.locked(path))
                    Label(eyebrow, role = TextRole.CAPTION, tone = Tone.SECONDARY)
                } else {
                    val promised = if (line.isEmpty()) eyebrow else stringResource(R.string.roll_said, eyebrow, line)
                    Said(promised, if (mine && wait!!.phase >= WaitPhase.WORDS) reading(m, path) else null, TextRole.CAPTION, Tone.SECONDARY)
                }
                if (gone == null) Pill(exported(m, path), Modifier.padding(top = DS.Space.xs))
                if (twin != null) Label(stringResource(R.string.roll_twin, twin), role = TextRole.CAPTION, tone = Tone.TERTIARY)
            }
        }
        StopKey(mine && wait!!.stoppable, Modifier.align(Alignment.TopEnd).padding(top = DS.HomeStyle.stopTop, end = DS.HomeStyle.heroPad), stop)
    }
}

/** Another roll: its contact print, its name and what a tap on it promises, where it lies when another has its name. */
@Composable
private fun Card(m: RollModel, path: String, tiles: List<ImageBitmap>, twin: String?, wait: Wait?, stop: () -> Unit, cards: Cards, modifier: Modifier, open: () -> Unit) {
    val mine = wait?.holds(path) == true
    val shown = mine && wait!!.shown
    val gone = m.gone(path)
    val seen = gone == null || tiles.isNotEmpty()
    val flight = LocalFlight.current
    val context = LocalContext.current
    val held = cards.held
    val entered = {
        if (gone == null) flight.arm(m, context, path, tiles, false, null)
        open()
    }
    Column(
        modifier.shaken(m, path).alpha(dimmed(wait?.shown == true && !mine))
            .pressable(m.opening == null, mine, held.menu == path, rollRows(m, path, gone != null, cards.acts), holding(held, path), entered)
            .then(if (shown) Modifier.told(wait!!.opening) else Modifier),
        verticalArrangement = Arranged.cardLines,
    ) {
        Box {
            val print = Modifier.fillMaxWidth().aspectRatio(DS.HomeStyle.coverRatio).alpha(if (seen) ghostDim(gone) else 1f).track(shown)
            Developed(m, path, tiles, print, develops = gone == null) { laid, inside, develop ->
                Mosaic(laid, inside, sleeve = gone != null, source = path.takeIf { gone == null }, develop = develop)
            }
            GhostDisc(gone, Modifier.align(Alignment.TopEnd))
            if (gone == null) Pill(exported(m, path), Modifier.align(Alignment.BottomStart).padding(DS.Space.s))
            StopKey(mine && wait!!.stoppable, Modifier.align(Alignment.TopEnd).padding(top = DS.HomeStyle.stopTop, end = DS.HomeStyle.stopEnd), stop)
        }
        Spacer(Modifier.height(DS.HomeStyle.cardGap - DS.Space.xxs))
        BasicText(
            File(path).name,
            Modifier.alpha(ghostDim(gone, RollStyle.ghostName)),
            style = textStyle(TextRole.BODY, emphasis = true),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (gone != null || m.locked(path)) GhostMeta(gone, said(m.meta(path), short = true), TextRole.CAPTION, Tone.TERTIARY, m.locked(path))
        else Said(said(m.meta(path), short = true), if (mine && wait!!.phase >= WaitPhase.WORDS) reading(m, path) else null, TextRole.CAPTION, Tone.TERTIARY)
        if (twin != null) Label(stringResource(R.string.roll_twin, twin), role = TextRole.CAPTION, tone = Tone.TERTIARY)
    }
}

/** No roll yet: a film's leader where the first will be, then the three steps to it, access first. */
@Composable
private fun Empty(m: RollModel, wide: Boolean, cards: Cards) {
    // On its side the leader tops the pane as the hero would; upright it keeps the masthead's air.
    Column(if (wide) Modifier else Modifier.padding(top = DS.HomeStyle.sideGap), verticalArrangement = Arranged.titled) {
        // The bare film opens a roll as the key does; TalkBack keeps the Open key as the one stop for this action.
        Leader(cards.bleed, Modifier.padding(bottom = DS.HomeStyle.leaderBelow).clearAndSetSemantics {}.pressable(m.opening == null, false, pressed = cards.pick))
        Label(stringResource(R.string.empty_title), role = TextRole.HEADING)
        AccessCard(m.access, AccessForm.FULL, { cards.allow(null) })
        NoScans(cards.told)
    }
}

/**
 * Access refused among rolls: its card over them, rising in as it comes, swelling a beat each time the key points at
 * it, its key asking again for what was asked.
 */
@Composable
private fun Compact(state: AccessState, cards: Cards, modifier: Modifier = Modifier) {
    val beat = remember { motionShare(1f) }
    LaunchedEffect(cards.beats) {
        if (cards.beats == 0) return@LaunchedEffect
        beat.popTo(DS.HomeStyle.beat)
        beat.popTo(1f)
    }
    val lift = with(LocalDensity.current) { DS.HomeStyle.accessRise.roundToPx() }
    // Carded from the start, the card is simply there; carded while seen, it rises in.
    var up by remember { mutableStateOf(cards.from) }
    LaunchedEffect(Unit) { up = true }
    Rise(up, modifier, from = lift) {
        AccessCard(
            state,
            AccessForm.COMPACT,
            { cards.allow(state.pending) },
            Modifier.widthIn(max = DS.HomeStyle.accessCardMax).graphicsLayer {
                scaleX = beat.value
                scaleY = beat.value
            },
        )
    }
}

/**
 * The tiles laid as a contact print: the photo left open wide, two more stacked beside it; a bare film when none,
 * and under each tile `develop` still brings up from its negative.
 */
@Composable
private fun Mosaic(
    tiles: List<ImageBitmap>,
    modifier: Modifier,
    sleeve: Boolean = false,
    source: String? = null,
    shade: Brush? = null,
    develop: Developing = Developing.Printed,
) {
    // A ghost never seen is an empty sleeve, not a film: no base, its holes in the sleeve's own line.
    val empty = sleeve && tiles.isEmpty()
    val ground = if (empty) Modifier.sleeve(DS.HomeStyle.cardRadius) else Modifier.background(if (tiles.isEmpty()) DS.HomeStyle.blank else DS.FilmStyle.base)
    Box(modifier.clip(RoundedCornerShape(DS.HomeStyle.cardRadius)).then(ground).drawBehind { if (tiles.isNotEmpty() && develop.wet) perforations() }) {
        when {
            tiles.isEmpty() -> Box(Modifier.fillMaxSize().drawBehind { perforations(if (empty) RollStyle.sleeve else DS.FilmStyle.hole) })
            tiles.size < 3 -> Image(
                tiles[0], null, Modifier.fillMaxSize().coverSource(source, tiles.size, shade), contentScale = ContentScale.Crop,
                alpha = develop.alpha(0), colorFilter = develop.filter(0),
            )
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
                Image(
                    tiles[0], null, Modifier.weight(2f).fillMaxHeight().coverSource(source, tiles.size, shade), contentScale = ContentScale.Crop,
                    alpha = develop.alpha(0), colorFilter = develop.filter(0),
                )
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(DS.Stroke.emphasis)) {
                    Image(tiles[1], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop, alpha = develop.alpha(1), colorFilter = develop.filter(1))
                    Image(tiles[2], null, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Crop, alpha = develop.alpha(2), colorFilter = develop.filter(2))
                }
            }
        }
    }
}

/** A film's sprocket holes along both edges, for a roll whose frames are not yet seen. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.perforations(ink: Color = DS.FilmStyle.hole) {
    val (w, h) = DS.FilmStyle.holeWidth.toPx() to DS.FilmStyle.holeHeight.toPx()
    val pitch = DS.FilmStyle.holePitch.toPx()
    val rail = DS.FilmStyle.rail.toPx()
    val round = CornerRadius(DS.FilmStyle.holeRadius.toPx())
    // Only whole holes, the row centred so its first and last stand as far from either edge.
    val n = ((size.width - w) / pitch).toInt().coerceAtLeast(0) + 1
    var x = (size.width - (n - 1) * pitch - w) / 2
    repeat(n) {
        drawRoundRect(ink, Offset(x, (rail - h) / 2), Size(w, h), round)
        drawRoundRect(ink, Offset(x, size.height - (rail + h) / 2), Size(w, h), round)
        x += pitch
    }
}

/**
 * Roll `path`'s last export as its last visit left it, read again as its cover is: the day, or the photos changed since,
 * in words that fit, the shorter after the longer.
 */
@Composable
private fun exported(m: RollModel, path: String): List<String> {
    val record = remember(path, m.covered) { m.exportedRecord(path) } ?: return emptyList()
    val locale = LocalConfiguration.current.locales[0]
    val words = LocalContext.current.resources
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "dMMM") }
    val day = { at: Long -> day(at, pattern, locale) }
    val on = { d: String -> words.getString(R.string.exported_on, d) }
    return listOf(R.plurals.exported_changed_since, R.plurals.exported_changed).map { id ->
        exportedSaid(record.first, record.second, day, on) { words.getQuantityString(id, it, it) }
    }.distinct()
}

/** A roll's export on its cover: a quiet pill on the keycap's grey, in the first of `said` its width holds. */
@Composable
private fun Pill(said: List<String>, modifier: Modifier = Modifier) {
    if (said.isEmpty()) return
    val style = textStyle(TextRole.CAPTION, Tone.SECONDARY)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth - 2 * with(LocalDensity.current) { DS.HomeStyle.pillPadding.roundToPx() }
        val text = said.firstOrNull { measurer.measure(it, style).size.width <= room } ?: said.last()
        Box(
            Modifier.height(DS.HomeStyle.pill).clip(RoundedCornerShape(DS.HomeStyle.pill / 2)).background(DS.HomeStyle.pillFill)
                .padding(horizontal = DS.HomeStyle.pillPadding),
            contentAlignment = Alignment.Center,
        ) { Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY) }
    }
}

/** "No scans on this phone?" as a quiet underlined question, its answer unfolding in place under it and folding again. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoScans(told: Boolean) {
    var open by rememberSaveable { mutableStateOf(told) }
    val state = stringResource(if (open) R.string.fold_shown else R.string.fold_hidden)
    // The answer kept in view as it unfolds, the pane's foot margin under it, where the pane ends (a phone on its side).
    val seen = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val foot = with(LocalDensity.current) { DS.Space.l.toPx() }
    Column(
        Modifier.bringIntoViewRequester(seen).onSizeChanged { size ->
            if (open) scope.launch { seen.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + foot)) }
        },
    ) {
        Row(
            Modifier
                .heightIn(min = DS.Touch.target)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { open = !open }
                .semantics { stateDescription = state },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The underline is its only mark: never the accent, which stays the Open key's.
            BasicText(stringResource(R.string.empty_no_scans), style = textStyle(TextRole.CAPTION, Tone.SECONDARY).copy(textDecoration = TextDecoration.Underline))
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)) + fadeIn(tween(DS.Motion.fadeInMs)),
            exit = shrinkVertically(spring(DS.Motion.settleDamping, DS.Motion.settleStiffness)) + fadeOut(tween(DS.Motion.fadeOutMs)),
        ) {
            Label(stringResource(R.string.empty_no_scans_how), Modifier.padding(top = DS.Space.xs), role = TextRole.CAPTION, tone = Tone.SECONDARY, wrap = true)
        }
    }
}
