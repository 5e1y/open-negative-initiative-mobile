package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Screens
import fr.courtillon.onimobile.ds.SplitStyle
import fr.courtillon.onimobile.ds.TextKey
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.footKeys
import fr.courtillon.onimobile.ds.gutters
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Split
import kotlin.math.max
import kotlin.math.roundToInt

/** The scans that hold several photos, over whatever screen they came in on, until the hand has answered. */
@Composable
fun SplitScreen(m: RollModel) = Screens(m.splits.open, Modifier.fillMaxSize()) { s ->
    if (s != null) SplitPage(m, s, remember(s) { SplitHold() })
}

/** What a picture of the screen stands it at: `at` seconds in, `flying` more of the flight, scan `near` up close. */
internal class SplitHold(val at: Float? = null, val flying: Float? = null, val near: Int? = null)

/** The scan up close, and the photo of it the finger was on. */
private class Near(val scan: Int, val photo: Int)

@Composable
internal fun SplitPage(m: RollModel, s: Split, hold: SplitHold) {
    val still = reducedMotion() || LocalInspectionMode.current && hold.at == null
    val scene = remember(s) { SplitScene(s, still).also { if (hold.at != null) it.hold(hold.at, hold.flying) } }
    val haptics = LocalHaptics.current
    var near by remember(s) { mutableStateOf(hold.near?.let { Near(it, 0) }) }
    // How far the scan up close has come, 0 on the table: the table fades out under it.
    var close by remember(s) { mutableStateOf<() -> Float>({ 0f }) }
    val part = { if (!scene.ready) scene.skip() else if (scene.left == null) scene.fly() }
    val keep = { if (scene.left == null) m.leaveWhole() }
    BackHandler { if (near == null) keep() }
    if (hold.at == null) LaunchedEffect(scene) { scene.run() }
    LaunchedEffect(scene, scene.left) {
        if (scene.left == null || hold.at != null) return@LaunchedEffect
        m.part(s)
        scene.flight(s.count)
        haptics.done()
        s.flown = true
    }
    Box(
        Modifier.fillMaxSize().background(DS.Colour.ground).pointerInput(Unit) { detectTapGestures { } }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val wide = maxWidth > maxHeight
            var foot by remember { mutableStateOf(0) }
            val top = WindowInsets.safeDrawing.getTop(density) + with(density) { SplitStyle.gap.roundToPx() }
            val (side, gap) = with(density) { SplitStyle.side.toPx() to SplitStyle.gap.toPx() }
            val room = Size(constraints.maxWidth - 2 * side, (constraints.maxHeight - top - foot).toFloat())
            val columns = max(1, (maxWidth / SplitStyle.column).toInt())
            val laid = remember(s, room, columns) { SplitLaid.of(s.scans.map { it.aspect }, room.width, room.height, columns, gap) }
            val scroll = rememberScrollState()
            val sunk = max(0f, (room.height - laid.tall) / 2)
            val at = { k: Int -> laid.rects[k].translate(side, top + sunk - scroll.value) }
            val rises = with(density) { SplitStyle.rises.toPx() }

            if (scene.left == null) {
                Column(Modifier.fillMaxSize()) {
                    SplitTable(
                        laid, top + sunk, foot, Modifier.weight(1f).verticalScroll(scroll, enabled = near == null),
                        Modifier.padding(horizontal = SplitStyle.side),
                    ) { k ->
                        val scan = s.scans[k]
                        val said = stringResource(R.string.split_scan, k + 1, pluralStringResource(R.plurals.folder_photos, scan.count, scan.count))
                        Spacer(
                            Modifier.semantics { contentDescription = said }
                                .graphicsLayer {
                                    val up = scene.risen(k)
                                    alpha = up * if (near?.scan == k) 0f else 1f - span(close(), 0f, SplitStyle.clears)
                                    translationY = rises * (1f - up)
                                }
                                .opens(scene, near == null) { p ->
                                    haptics.tick()
                                    near = Near(k, scan.nearest(p) ?: 0)
                                }
                                .drawBehind { scan(scan, scan.picture, Rect(Offset.Zero, size), film(scene, k)) { scene.light(k, it) } },
                        )
                    }
                }
                SplitFoot(s, scene, wide, Modifier.align(Alignment.BottomCenter).onSizeChanged { foot = it.height }.graphicsLayer { alpha = 1f - span(close(), 0f, SplitStyle.clears) }, near == null, part, keep)
            } else SplitFlight(s, scene, at)

            near?.let { n ->
                SplitNear(m, s.scans[n.scan], n.photo, { at(n.scan) }, still || hold.near != null, { close = it }) {
                    close = { 0f }
                    near = null
                }
            }
        }
    }
}

/** How bright scan `k`'s film is under its photos: whole until it is cut, and where it stays whole. */
private fun film(scene: SplitScene, k: Int) = if (scene.split.scans[k].whole) 1f else 1f - (1f - SplitStyle.film) * scene.dark(k)

/** A tap opens the scan under it, at the share of it the finger is on. */
@Composable
private fun Modifier.opens(scene: SplitScene, enabled: Boolean, open: (Offset) -> Unit): Modifier {
    val at = remember { floatArrayOf(HALF, HALF) }
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.firstOrNull()?.position?.let {
                at[0] = it.x / size.width
                at[1] = it.y / size.height
            }
        }
    }.clickable(remember { MutableInteractionSource() }, null, enabled = enabled, role = Role.Button) {
        if (scene.ready) open(Offset(at[0], at[1])) else scene.skip()
    }
}

private const val HALF = 0.5f

/** The scans at `laid`'s places in a page that scrolls, `top` under its head and `foot` over its keys. */
@Composable
private fun SplitTable(laid: SplitLaid, top: Float, foot: Int, page: Modifier, inner: Modifier, scan: @Composable (Int) -> Unit) = Box(page) {
    Layout({ laid.rects.indices.forEach { scan(it) } }, inner.fillMaxWidth()) { cells, c ->
        val put = cells.mapIndexed { k, cell -> laid.rects[k].let { cell.measure(Constraints.fixed(it.width.roundToInt(), it.height.roundToInt())) to it.topLeft } }
        layout(c.maxWidth, (top + laid.tall).roundToInt() + foot) { put.forEach { (p, o) -> p.place(o.x.roundToInt(), (top + o.y).roundToInt()) } }
    }
}

/** The one key, counting the photos as they are told apart, and the word that leaves the scans as they are. */
@Composable
private fun SplitFoot(s: Split, scene: SplitScene, wide: Boolean, modifier: Modifier, enabled: Boolean, part: () -> Unit, keep: () -> Unit) {
    val n = scene.said()
    val words = if (scene.ready) pluralStringResource(R.plurals.split_photos, n, n) else pluralStringResource(R.plurals.folder_photos, n, n)
    val key = @Composable { m: Modifier -> Button(words, m, kind = ButtonKind.ACCENT, wide = true) { if (enabled) part() } }
    val whole = @Composable { m: Modifier -> TextKey(pluralStringResource(R.plurals.split_keep, s.scans.size), m) { if (enabled) keep() } }
    val base = modifier.fillMaxWidth().background(DS.Colour.ground).gutters().padding(top = SplitStyle.footOver).footKeys()
    if (wide) Row(base, verticalAlignment = Alignment.CenterVertically) {
        whole(Modifier)
        key(Modifier.weight(1f).padding(start = SplitStyle.footOver))
    } else Column(base, horizontalAlignment = Alignment.CenterHorizontally) {
        key(Modifier.fillMaxWidth())
        whole(Modifier)
    }
}

/** The photos on their way from the scans at `at` to the grid they are to lie in, their count coming in over it. */
@Composable
private fun SplitFlight(s: Split, scene: SplitScene, at: (Int) -> Rect) {
    val density = LocalDensity.current
    val head = WindowInsets.safeDrawing.getTop(density) + with(density) { SplitStyle.head.toPx() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val (w, h) = constraints.maxWidth.toFloat() to constraints.maxHeight.toFloat()
        val (gap, most) = with(density) { DS.GridStyle.gap.toPx() to DS.GridStyle.cellMost.toPx() }
        val from = remember(scene) { s.scans.indices.map(at) }
        val prints = remember(scene, w) {
            val columns = max(DS.GridStyle.columnsLeast, (w / most).toInt())
            val cell = (w - gap * (columns - 1)) / columns
            s.scans.flatMapIndexed { k, scan ->
                scan.kept.ifEmpty { listOf(Rect(0f, 0f, 1f, 1f)) }.map { Triple(scan, it, from[k].part(it)) }
            }.mapIndexed { i, (scan, place, lies) ->
                SplitPrint(scan, place, lies, Rect(Offset(i % columns * (cell + gap), head + i / columns * (cell + gap)), Size(cell, cell)))
            }
        }
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                s.scans.forEachIndexed { k, scan -> if (!scan.whole && scene.gone < 1f) laid(scan.picture, from[k], SplitStyle.film * (1f - scene.gone)) }
                // The first photo lies over the next as they leave: it is the first to land.
                for (i in prints.indices.reversed()) prints[i].run { if (to.top < h || scene.flown(i, prints.size) < 1f) draw(scene.flown(i, prints.size)) }
            },
        )
        Box(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).height(SplitStyle.head).gutters()
                .graphicsLayer { alpha = scene.counted },
            contentAlignment = Alignment.CenterStart,
        ) { Label(pluralStringResource(R.plurals.folder_photos, prints.size, prints.size), role = TextRole.HEADLINE) }
    }
}
