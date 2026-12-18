package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import android.os.SystemClock
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Note
import fr.courtillon.onimobile.ds.RollStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.again
import fr.courtillon.onimobile.ds.cardOut
import fr.courtillon.onimobile.ds.find
import fr.courtillon.onimobile.ds.folder
import fr.courtillon.onimobile.ds.folderLost
import fr.courtillon.onimobile.ds.safeBottom
import fr.courtillon.onimobile.ds.takeOff
import fr.courtillon.onimobile.ds.veil
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A roll's own actions the system does for the home screen: prepared again, looked for again, shown in Files. */
class RollActs(
    val again: (String) -> Unit = {},
    val relink: (String) -> Unit = {},
    /** What shows roll `path` in the system's Files, or null when nothing on the phone can. */
    val files: (String) -> (() -> Unit)? = { null },
)

/** One of a roll's own actions: a row of its menu, and the same to a screen reader. */
internal class RollRow(val label: String, val glyph: ImageVector, val act: () -> Unit)

/** What the home screen holds over its covers: the roll whose menu is up, the ghost whose sheet is, where each cover lies. */
@Stable
internal class RollHold(menu: String?, sheet: String?) {
    var menu by mutableStateOf(menu)
        private set
    var sheet by mutableStateOf(sheet)
        private set
    /** The roll each was last up for, drawn while it leaves. */
    var menuOf by mutableStateOf(menu)
        private set
    var sheetOf by mutableStateOf(sheet)
        private set
    val covers = mutableMapOf<String, LayoutCoordinates>()

    fun lift(path: String) {
        menu = path
        menuOf = path
    }

    fun drop() {
        menu = null
    }

    fun ask(path: String) {
        sheet = path
        sheetOf = path
    }

    fun close() {
        sheet = null
    }

    /** A cover tapped: a ghost says where it went, any other roll opens. */
    fun tap(m: RollModel, path: String, resume: (String) -> Unit) = if (m.gone(path) != null) ask(path) else resume(path)
}

/** Why roll `path` is out of reach, or null while its folder is there. */
internal fun RollModel.gone(path: String): Presence? = presence[path]?.takeIf { it != Presence.LIVE }

/** The rolls the home screen lists: all but the one taken off, which first folds away in its place. */
@Composable
internal fun listed(m: RollModel): List<String> {
    var folded by remember { mutableStateOf(m.removed) }
    LaunchedEffect(m.removed) {
        if (m.removed != null) delay(RollStyle.collapseMs.toLong())
        folded = m.removed
    }
    return remember(m.rolls, folded) { m.rolls.filter { it != folded } }
}

/** Roll `path`'s own actions, fewer for one that is `gone`: find it, or take it off. */
@Composable
internal fun rollRows(m: RollModel, path: String, gone: Boolean, acts: RollActs): List<RollRow> {
    val files = remember(path, gone, acts) { if (gone) null else acts.files(path) }
    val rows = mutableListOf<RollRow>()
    if (gone) {
        rows += RollRow(stringResource(R.string.find_it), Icons.find) { acts.relink(path) }
    } else {
        rows += RollRow(stringResource(R.string.prepare_again), Icons.again) { acts.again(path) }
        if (files != null) rows += RollRow(stringResource(R.string.show_in_files), Icons.folder, files)
    }
    // In ink, never red: it undoes, and no file is touched.
    rows += RollRow(stringResource(R.string.remove_home), Icons.takeOff) { m.remove(path) }
    return rows
}

/** Roll `path`'s cover held: a soft word under the finger, then its menu. */
@Composable
internal fun holding(held: RollHold, path: String): () -> Unit {
    val haptics = LocalHaptics.current
    return {
        haptics.hold()
        held.lift(path)
    }
}

/** A ghost's share of its light: dimmed `to` at once as its folder goes, lit again slowly as it comes back, in silence. */
@Composable
internal fun ghostDim(gone: Presence?, to: Float = RollStyle.missing): Float {
    val dim by animateFloatAsState(if (gone != null) to else 1f, if (gone != null) snap() else RollStyle.heal, label = "ghost")
    return dim
}

/** `value` while there is one, then the last there was: what leaves is still drawn as it fades. */
@Composable
private fun <T : Any> lasting(value: T?): T? {
    val kept = remember { arrayOfNulls<Any>(1) }
    if (value != null) kept[0] = value
    @Suppress("UNCHECKED_CAST")
    return kept[0] as T?
}

/** The disc in a ghost cover's corner, its glyph saying why: a card out, a folder moved. It fades as the roll comes back. */
@Composable
internal fun GhostDisc(gone: Presence?, modifier: Modifier = Modifier) {
    val why = lasting(gone)
    AnimatedVisibility(gone != null, modifier, enter = EnterTransition.None, exit = fadeOut(tween(RollStyle.markMs))) {
        Box(Modifier.padding(RollStyle.discInset).size(RollStyle.disc).background(RollStyle.discFill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (why == Presence.CARD_OUT) Icons.cardOut else Icons.folderLost, Modifier.size(RollStyle.glyph), RollStyle.glyphInk)
        }
    }
}

/** A cover's last line: what the roll `holds` in `tone`, with its lock, or why it is out of reach, one fading into the other. */
@Composable
internal fun GhostMeta(gone: Presence?, holds: String, role: TextRole, tone: Tone, locked: Boolean = false) {
    Crossfade(gone, animationSpec = tween(RollStyle.markMs), label = "meta") { why ->
        when (why) {
            null, Presence.LIVE -> RollMeta(holds, locked, role, tone)
            Presence.CARD_OUT -> Label(stringResource(R.string.roll_card_out), role = TextRole.CAPTION, tone = Tone.TERTIARY)
            Presence.MOVED -> Label(stringResource(R.string.roll_moved), role = TextRole.CAPTION, tone = Tone.TERTIARY)
        }
    }
}

/** An empty sleeve's dashed outline, corners `radius`: a ghost whose frames were never seen. */
internal fun Modifier.sleeve(radius: Dp): Modifier = drawBehind {
    val line = RollStyle.sleeveLine.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(RollStyle.sleeveDash.toPx(), RollStyle.sleeveGap.toPx()))
    drawRoundRect(
        RollStyle.sleeve,
        Offset(line / 2, line / 2),
        Size(size.width - line, size.height - line),
        CornerRadius(radius.toPx() - line / 2),
        style = Stroke(line, pathEffect = dashes),
    )
}

/** How much light is left to what lies under a cover's menu while one is up; all of it to `path`'s own cover. */
@Composable
private fun dim(held: RollHold, path: String?): State<Float> =
    animateFloatAsState(if (held.menu != null && held.menu != path) RollStyle.dimmed else 1f, tween(RollStyle.dimMs), label = "dim")

/** Dimmed while a cover's menu is up. */
@Composable
internal fun Modifier.dimmed(held: RollHold): Modifier {
    val dim = dim(held, null)
    return graphicsLayer { alpha = dim.value }
}

/**
 * Roll `path`'s cover in its place in the grid: where it lies kept for its menu, dimmed under another's, and folded
 * away as the roll is taken off.
 */
@Composable
internal fun Modifier.place(m: RollModel, held: RollHold, path: String): Modifier {
    val fold by animateFloatAsState(if (m.removed == path) 0f else 1f, tween(RollStyle.collapseMs), label = "fold")
    val dim = dim(held, path)
    DisposableEffect(path) { onDispose { held.covers.remove(path) } }
    return onPlaced { held.covers[path] = it }.graphicsLayer {
        alpha = fold * dim.value
        val scale = RollStyle.collapse + (1f - RollStyle.collapse) * fold
        scaleX = scale
        scaleY = scale
    }
}

/**
 * What lies over the home's covers, on a phone `wide` or upright: the held cover's menu, a ghost's sheet, and the
 * undo of a roll taken off, kept as the screen is left.
 */
@Composable
internal fun RollLayers(m: RollModel, held: RollHold, acts: RollActs, wide: Boolean) {
    DisposableEffect(m) { onDispose { m.keepRemoval() } }
    // A ghost come back while its sheet is up needs no finding.
    val asked = held.sheet
    LaunchedEffect(asked, asked?.let { m.gone(it) }) { if (asked != null && m.gone(asked) == null) held.close() }
    RemovedNotice(m, wide)
    RollMenu(m, held, acts)
    GoneSheet(m, held, acts)
}

/** The held cover's menu: a card under it, or over it where the screen's foot is near, each row one of its actions. */
@Composable
private fun RollMenu(m: RollModel, held: RollHold, acts: RollActs) {
    val up = held.menu != null
    val path = held.menuOf ?: return
    val scale = remember { Animatable(if (up) 1f else RollStyle.menuFrom) }
    val alpha = remember { Animatable(if (up) 1f else 0f) }
    LaunchedEffect(up) {
        if (up) {
            // It grows from its anchor each time it opens, never from where it was left.
            if (alpha.value == 0f) scale.snapTo(RollStyle.menuFrom)
            launch { alpha.animateTo(1f, tween(DS.Motion.fadeInMs)) }
            scale.animateTo(1f, RollStyle.pop)
        } else {
            launch { alpha.animateTo(0f, tween(DS.Motion.fadeOutMs)) }
            scale.animateTo(RollStyle.menuTo, tween(DS.Motion.fadeOutMs))
        }
    }
    BackHandler(up) { held.drop() }
    // A touch anywhere else lets the menu go: a tap beside it, or a scroll's first move.
    if (up) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().also { held.drop() } } })
    if (!up && alpha.value == 0f) return
    val rows = rollRows(m, path, m.gone(path) != null, acts)
    var above by remember { mutableStateOf(false) }
    val safe = WindowInsets.safeDrawing
    Layout(
        {
            MenuCard(
                rows,
                Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0f, if (above) 1f else 0f)
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                },
            ) { row ->
                held.drop()
                row.act()
            }
        },
        Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val card = measurables.first().measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val cover = held.covers[path]?.takeIf { it.isAttached } ?: return@layout
            val box = coordinates?.localBoundingBoxOf(cover, clipBounds = false) ?: return@layout
            val edge = DS.Touch.edge.roundToPx()
            val (top, foot) = safe.getTop(this@Layout) + edge to constraints.maxHeight - safe.getBottom(this@Layout)
            val gap = RollStyle.menuGap.roundToPx()
            val under = box.bottom.roundToInt() + gap
            above = foot - under < card.height + RollStyle.menuRoom.roundToPx()
            val y = if (above) box.top.roundToInt() - gap - card.height else under
            val x = box.left.roundToInt().coerceIn(edge, max(edge, constraints.maxWidth - card.width - edge))
            card.place(x, y.coerceIn(top, max(top, foot - edge - card.height)))
        }
    }
}

@Composable
private fun MenuCard(rows: List<RollRow>, modifier: Modifier, chosen: (RollRow) -> Unit) {
    Column(modifier.width(RollStyle.menuWidth).veil(RollStyle.menuRadius).padding(RollStyle.menuPadding)) {
        for (row in rows) {
            val touch = remember(row.label) { MutableInteractionSource() }
            val down by touch.collectIsPressedAsState()
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(RollStyle.row)
                    .background(if (down) RollStyle.rowPressed else Color.Transparent, RoundedCornerShape(RollStyle.rowRadius))
                    .clickable(touch, null, role = Role.Button) { chosen(row) }
                    .padding(horizontal = RollStyle.rowInset),
                horizontalArrangement = Arrangement.spacedBy(RollStyle.rowGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(row.glyph, Modifier.size(RollStyle.rowGlyph), DS.Ink.primary)
                Label(row.label)
            }
        }
    }
}

/** A ghost's sheet: where its roll went, the key that looks for it, and the way to take it off the home screen. */
@Composable
private fun GoneSheet(m: RollModel, held: RollHold, acts: RollActs) {
    val up = held.sheet != null
    val seen = remember { MutableTransitionState(up) }.apply { targetState = up }
    val path = held.sheetOf ?: return
    val why = lasting(m.gone(path))
    BackHandler(up) { held.close() }
    AnimatedVisibility(seen, enter = fadeIn(tween(DS.Motion.fadeInMs)), exit = fadeOut(tween(DS.Motion.fadeOutMs))) {
        Box(Modifier.fillMaxSize().background(DS.Colour.scrim).pointerInput(Unit) { detectTapGestures { held.close() } })
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val slide = tween<IntOffset>(DS.Motion.slideMs.toInt())
        AnimatedVisibility(seen, enter = slideInVertically(slide) { it }, exit = slideOutVertically(slide) { it }) {
            Column(
                Modifier
                    .widthIn(max = RollStyle.sheetMaxWidth)
                    .fillMaxWidth()
                    .veil(RollStyle.sheetRadius, docked = true)
                    .clip(RoundedCornerShape(topStart = RollStyle.sheetRadius, topEnd = RollStyle.sheetRadius))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .safeBottom()
                    .padding(start = DS.SheetStyle.padding, end = DS.SheetStyle.padding, top = DS.Space.s, bottom = DS.Space.s),
                verticalArrangement = Arrangement.spacedBy(DS.SheetStyle.gap),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(RollStyle.handleWidth, RollStyle.handleHeight)
                        .background(RollStyle.handleInk, CircleShape),
                )
                Label(stringResource(R.string.roll_gone_title), role = TextRole.HEADING, wrap = true)
                Note(stringResource(if (why == Presence.CARD_OUT) R.string.roll_gone_card else R.string.roll_gone_moved))
                Button(stringResource(R.string.find_it), Modifier.fillMaxWidth(), kind = ButtonKind.ACCENT) {
                    held.close()
                    acts.relink(path)
                }
                Label(
                    stringResource(R.string.remove_home),
                    Modifier
                        .fillMaxWidth()
                        .height(DS.Touch.target)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                            held.close()
                            m.remove(path)
                        }
                        .wrapContentHeight(),
                    tone = Tone.TERTIARY,
                    centred = true,
                )
            }
        }
    }
}

/** How often the undo's time is counted down: a finger on it stops the count within this. */
private const val COUNT_MS = 100L

/**
 * A roll taken off, and its undo in reach awhile: a capsule at the screen's foot, under the rolls on a phone `wide`.
 * A finger on it holds the time, a swipe up sends it away; no accent, the open key keeps the one blue.
 */
@Composable
private fun RemovedNotice(m: RollModel, wide: Boolean) {
    val removed = m.removed
    var touched by remember { mutableStateOf(false) }
    var pull by remember { mutableFloatStateOf(0f) }
    val left = remember(removed) { longArrayOf(RollStyle.undoMs) }
    // Each capsule starts at rest, wherever a swipe sent the last one.
    LaunchedEffect(removed) { if (removed != null) pull = 0f }
    LaunchedEffect(removed, touched) {
        if (removed == null || touched) return@LaunchedEffect
        while (left[0] > 0) {
            val began = SystemClock.uptimeMillis()
            delay(min(left[0], COUNT_MS))
            left[0] -= SystemClock.uptimeMillis() - began
        }
        m.keepRemoval()
    }
    val seen = remember { MutableTransitionState(removed != null) }.apply { targetState = removed != null }
    Row(Modifier.fillMaxSize()) {
        if (wide) Spacer(Modifier.fillMaxWidth(DS.HomeStyle.sideShare))
        Box(Modifier.weight(1f).fillMaxHeight().safeBottom().padding(bottom = RollStyle.noticeGap), contentAlignment = Alignment.BottomCenter) {
            val rise = with(LocalDensity.current) { RollStyle.noticeRise.roundToPx() }
            androidx.compose.animation.AnimatedVisibility(
                seen,
                enter = fadeIn(tween(DS.Motion.slideMs.toInt())) + slideInVertically(tween(DS.Motion.slideMs.toInt())) { rise },
                exit = fadeOut(tween(DS.Motion.fadeOutMs)),
            ) {
                Row(
                    Modifier
                        .offset { IntOffset(0, pull.roundToInt()) }
                        .heightIn(min = RollStyle.noticeHeight)
                        .veil(RollStyle.noticeHeight / 2)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                touched = true
                                while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) Unit
                                touched = false
                            }
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(onDragCancel = { pull = 0f }, onDragEnd = { if (pull < 0f) m.keepRemoval() }) { _, by ->
                                pull = min(0f, pull + by)
                            }
                        }
                        .padding(start = RollStyle.noticePadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(stringResource(R.string.removed_home))
                    Label(
                        stringResource(R.string.undo),
                        Modifier
                            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { m.undoRemove() }
                            .heightIn(min = RollStyle.noticeHeight)
                            .wrapContentHeight()
                            .padding(horizontal = RollStyle.noticePadding),
                        emphasis = true,
                    )
                }
            }
        }
    }
}
