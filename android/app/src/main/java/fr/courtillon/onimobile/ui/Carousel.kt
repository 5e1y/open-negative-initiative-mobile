package fr.courtillon.onimobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.effectIcon
import fr.courtillon.onimobile.ds.cap
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.passing
import fr.courtillon.onimobile.ds.pressDepth
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.ds.travelTo
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.ValueWords
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.id
import fr.courtillon.onimobile.roll.valueOf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Glyph
import uniffi.oni_mobile_ffi.Lit

/** The air before effect `i` in the carousel: none first, a group's gap at a change of category, else a tile's. */
internal fun gapBefore(effects: List<Effect>, i: Int): Dp {
    val prev = effects.getOrNull(i - 1) ?: return DS.EditorStyle.flush
    return if (prev.category != effects[i].category) ToolsStyle.groupGap else ToolsStyle.tileGap
}

/** Where tile `key` lies in the carousel's own box, in px, the air before it left out; none while it is out of view. */
internal fun LazyListState.tileRect(key: String, gap: (Int) -> Float, tall: Float): Rect? {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    val left = item.offset - info.viewportStartOffset + gap(item.index)
    val top = (info.viewportSize.height - tall) / 2f
    return Rect(left, top, item.offset - info.viewportStartOffset + item.size.toFloat(), top + tall)
}

/** The travel from tile `key`'s centre to the carousel's centre, in px; none while the tile is out of view. */
internal fun LazyListState.toCentre(key: String, gap: (Int) -> Float): Float? {
    val r = tileRect(key, gap, 0f) ?: return null
    return r.center.x - layoutInfo.viewportSize.width / 2f
}

/** The open ring's travel: how far it still lies from the open tile, in place and width. */
private class RingTravel {
    val dx = motionShare(0f)
    val dw = motionShare(0f)
    var key: String? = null
}

/**
 * The effects carousel (direction §4.9): keycap tiles in the engine's order, a group's gap between categories, a
 * hairline at a change of tab; one ring travels to the open tile. Scrolling only browses; a tap opens (`opened`).
 */
@Composable
internal fun Carousel(m: RollModel, effects: List<Effect>, open: Int, list: LazyListState, size: ToolsSize, opened: (Effect) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val reduced = reducedMotion()
    val gaps = remember(effects, density) { effects.indices.map { with(density) { gapBefore(effects, it).toPx() } } }
    val gap = { i: Int -> gaps.getOrElse(i) { 0f } }
    val tallPx = with(density) { size.tile.toPx() }
    val ring = remember { RingTravel() }
    val openKey = effects.getOrNull(open)?.key
    // The ring leaves the last open tile, or from past the side it lay off screen, and lands on the new one.
    LaunchedEffect(openKey) {
        val was = ring.key
        ring.key = openKey
        if (openKey == null) return@LaunchedEffect
        val from = was?.let { list.tileRect(it, gap, tallPx) }
        val to = snapshotFlow { list.tileRect(openKey, gap, tallPx) }.filterNotNull().first()
        if (was == null || reduced) {
            ring.dx.snapTo(0f)
            ring.dw.snapTo(0f)
            return@LaunchedEffect
        }
        val outside = with(density) { ToolsStyle.fade.toPx() }
        val before = effects.indexOfFirst { it.key == was } < open
        val start = from ?: Rect(
            if (before) -outside - to.width else list.layoutInfo.viewportSize.width + outside,
            to.top, if (before) -outside else list.layoutInfo.viewportSize.width + outside + to.width, to.bottom,
        )
        ring.dx.snapTo(start.left - to.left)
        ring.dw.snapTo(start.width - to.width)
        coroutineScope {
            launch { ring.dx.travelTo(0f, reduced) }
            launch { ring.dw.travelTo(0f, reduced) }
        }
    }
    EdgeFelt(list)
    val n = effects.size
    LazyRow(
        modifier
            .fillMaxWidth()
            .height(size.carousel)
            .semantics { collectionInfo = CollectionInfo(1, n) }
            .drawWithContent {
                drawContent()
                val key = openKey ?: return@drawWithContent
                val r = list.tileRect(key, gap, tallPx) ?: return@drawWithContent
                val out = (if (size.compact) ToolsStyle.ringOutsetCompact else ToolsStyle.ringOutset).toPx()
                val stroke = ToolsStyle.ring.toPx()
                val left = r.left + ring.dx.value - out
                val wide = r.width + ring.dw.value + 2 * out
                val radius = ToolsStyle.tileRadius.toPx() + out
                drawRoundRect(
                    DS.Colour.ink,
                    Offset(left + stroke / 2, r.top - out + stroke / 2),
                    Size(wide - stroke, r.height + 2 * out - stroke),
                    CornerRadius(radius - stroke / 2),
                    style = Stroke(stroke),
                )
            },
        state = list,
        contentPadding = PaddingValues(horizontal = ToolsStyle.side),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(effects, key = { _, e -> e.key }) { i, e ->
            val prev = effects.getOrNull(i - 1)
            val divider = prev?.block != null && e.block != null && prev.block?.tab != e.block?.tab
            Tile(m, e, i, n, i == open, size, gapBefore(effects, i), divider, passing(reduced)) { opened(e) }
        }
    }
}

/** The carousel or the rail reaching its first or last item under a fling: `edge`, once. */
@Composable
internal fun EdgeFelt(list: LazyListState) {
    val haptics = LocalHaptics.current
    LaunchedEffect(list) {
        var was = list.canScrollBackward to list.canScrollForward
        snapshotFlow { list.canScrollBackward to list.canScrollForward }.collect { now ->
            val reached = (was.first && !now.first) || (was.second && !now.second)
            if (reached && list.isScrollInProgress) haptics.edge()
            was = now
        }
    }
}

/** What a tile says: its name and value, changed or idle, its place among the tiles. */
@Composable
private fun said(e: Effect, name: String, i: Int, n: Int): String {
    val words = ValueWords(stringResource(R.string.switch_on), stringResource(R.string.switch_off), stringResource(R.string.keys_by_hand))
    val position = stringResource(R.string.effect_position, i + 1, n)
    val parts = when (e) {
        is Effect.Live -> listOfNotNull(
            name,
            valueOf(e.control, words),
            if (e.control.why() != null) stringResource(R.string.effect_idle) else null,
            if (!e.control.atRest()) stringResource(R.string.effect_modified) else null,
        )
        is Effect.KeysOf -> listOfNotNull(name, e.slider.keys.firstOrNull { it.pressed }?.label ?: words.byHand)
        is Effect.IdleBlock -> listOf(name, stringResource(R.string.effect_idle), e.idle.said)
        Effect.Base -> listOf(name, stringResource(R.string.base_note_short))
    }
    return (parts + position).joinToString(", ")
}

/**
 * One effect's tile: a keycap of `control` face (flat on the ground while idle or for the film base), its glyph over
 * its label, `ink` and Medium while `open`, a dot at its corner while off its rest, a lock while idle.
 */
@Composable
private fun Tile(m: RollModel, e: Effect, i: Int, n: Int, open: Boolean, size: ToolsSize, gap: Dp, divider: Boolean, modifier: Modifier, tapped: () -> Unit) {
    val compact = size.compact
    val name = when (e) {
        is Effect.Live -> e.control.tileName()
        is Effect.KeysOf -> e.slider.label
        is Effect.IdleBlock -> e.block.name
        Effect.Base -> stringResource(R.string.base_tile)
    }
    val idle = e is Effect.IdleBlock || (e is Effect.Live && e.control.why() != null)
    val flat = idle || e is Effect.Base
    val changed = when (e) {
        is Effect.Live -> !e.control.atRest() && !idle
        is Effect.KeysOf -> e.slider.keys.any { it.departed }
        is Effect.IdleBlock -> false
        Effect.Base -> true
    }
    val lit by fade(open)
    val dot by fade(changed)
    val ink = when {
        e is Effect.Base -> DS.Colour.ink
        idle -> DS.Colour.ink2
        else -> lerp(DS.Colour.ink2, DS.Colour.ink, lit)
    }
    val glyphInk = if (idle) DS.Colour.inkOff else ink
    val interaction = remember { MutableInteractionSource() }
    val down by pressDepth(interaction.collectIsPressedAsState().value && !flat)
    val wide = tileWidth(name, compact)
    val description = said(e, name, i, n)
    val reset = stringResource(R.string.effect_reset)
    Box(
        modifier
            .drawBehind {
                if (!divider) return@drawBehind
                val tall = ToolsStyle.dividerHeight.toPx()
                drawRect(DS.Colour.hairline, Offset(gap.toPx() / 2, (this.size.height - tall) / 2), Size(DS.Stroke.hairline.toPx(), tall))
            }
            .padding(start = gap),
    ) {
        Box(
            Modifier
                .width(wide)
                .height(size.tile)
                .drawBehind {
                    val r = ToolsStyle.tileRadius.toPx()
                    if (flat) {
                        val line = DS.Stroke.hairline.toPx()
                        drawRoundRect(DS.Colour.hairline, Offset(line / 2, line / 2), Size(this.size.width - line, this.size.height - line), CornerRadius(r - line / 2), style = Stroke(line))
                    } else cap(DS.Colour.control, Offset.Zero, this.size, r, down)
                }
                .clickable(interaction, null) { if (!open) tapped() }
                .clearAndSetSemantics {
                    role = Role.Tab
                    selected = open
                    contentDescription = description
                    collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                    onClick { if (!open) tapped(); true }
                    if (e is Effect.Live && changed) customActions = listOf(CustomAccessibilityAction(reset) { m.rest(e.control.id()); true })
                },
        ) {
            val glyph = if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph
            val glyphTop = if (compact) ToolsStyle.glyphTopCompact else ToolsStyle.glyphTop
            val gapUnder = if (compact) ToolsStyle.labelGapCompact else ToolsStyle.labelGap
            Box(Modifier.align(Alignment.TopCenter).padding(top = glyphTop).size(glyph), contentAlignment = Alignment.Center) {
                val control = when (e) {
                    Effect.Base -> null
                    is Effect.Live -> e.control
                    is Effect.KeysOf -> Control.Keys(e.slider.id, e.slider.label, e.slider.keys, true, false)
                    is Effect.IdleBlock -> e.block.controls.first()
                }
                val named = control?.let { m.glyphs[it.id()] }
                when {
                    control == null -> Icon(Icons.info, Modifier.size(glyph), DS.Colour.ink)
                    named == CANISTER && control is Control.Choice ->
                        CanisterArt(rememberCanister(control.chosen, null, glyph), !idle, Modifier.size(glyph))
                    else -> named?.let(::effectIcon)?.let { Icon(it, Modifier.size(glyph), glyphInk) } ?: Miniature(control, glyphInk)
                }
            }
            val lines = if (compact) 1 else 2
            val captionLine = with(LocalDensity.current) { DS.Type.caption.lineHeight.toDp() }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = glyphTop + glyph + gapUnder, start = ToolsStyle.labelPad, end = ToolsStyle.labelPad)
                    .height(captionLine * lines),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    name,
                    style = textStyle(TextRole.CAPTION, Tone.INK, centred = true, emphasis = open).copy(color = ink),
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val inset = if (compact) ToolsStyle.markInsetCompact else ToolsStyle.markInset
            if (idle) Icon(
                Icons.lock,
                Modifier.align(Alignment.TopEnd).padding(top = ToolsStyle.lockInset, end = ToolsStyle.lockInset).size(ToolsStyle.lock),
                DS.Colour.ink2,
            ) else if (dot > 0f) Canvas(Modifier.align(Alignment.TopEnd).padding(top = inset - ToolsStyle.mark / 2, end = inset - ToolsStyle.mark / 2).size(ToolsStyle.mark)) {
                drawCircle(DS.Colour.ink.copy(alpha = dot))
            }
        }
    }
}

/** A control's name as its tile reads it. */
private fun Control.tileName(): String = when (this) {
    is Control.Slider -> label
    is Control.Choice -> label
    is Control.Switch -> label
    is Control.Keys -> label
}

/**
 * A tile's width for `label`: from its least, wider a step at a time until the label stands on two lines at most, no
 * word cut; compact, one line, as wide as it takes.
 */
@Composable
private fun tileWidth(label: String, compact: Boolean): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = textStyle(TextRole.CAPTION, emphasis = true)
    return remember(label, compact, density, style) {
        with(density) {
            val pad = ToolsStyle.labelPad * 2
            if (compact) {
                val w = measurer.measure(label, style, maxLines = 1, softWrap = false).size.width.toDp() + pad
                return@remember maxOf(ToolsStyle.tileLeastCompact, w)
            }
            val words = label.split(' ').map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }
            var w = ToolsStyle.tileLeast
            while (w < ToolsStyle.tileMost) {
                val inner = (w - pad).roundToPx()
                val laid = measurer.measure(label, style, constraints = Constraints(maxWidth = inner.coerceAtLeast(1)))
                if (words.all { it <= inner } && laid.lineCount <= 2) break
                w += ToolsStyle.tileStep
            }
            minOf(w, ToolsStyle.tileMost)
        }
    }
}

/** The glyph the engine gives a film stock choice: its tile and list rows show the stock's canister. */
internal val CANISTER = Glyph.CANISTER.name

/**
 * The live miniature of a control (until the engine names its glyph): a slider's line lit as its track with its rest
 * tick and its knob where it stands; a choice's three bars; a switch's pill; keys, an A in a key.
 */
@Composable
private fun Miniature(c: Control, ink: Color) {
    val measurer = rememberTextMeasurer()
    val letter = textStyle(TextRole.CAPTION, emphasis = true).copy(color = ink)
    Canvas(Modifier.size(ToolsStyle.glyph)) {
        val mid = center
        when (c) {
            is Control.Slider -> slider(c, ink, mid)
            is Control.Choice -> {
                val bar = ToolsStyle.miniBar.toPx()
                val step = bar + ToolsStyle.miniBarGap.toPx()
                val chosen = c.options.indexOfFirst { it.key == c.chosen }.coerceAtLeast(0) % 3
                for (k in 0 until 3) {
                    val long = (if (k == chosen) ToolsStyle.miniLine else ToolsStyle.miniKey).toPx()
                    val y = mid.y + (k - 1) * step
                    drawLine(ink, Offset(mid.x - long / 2, y), Offset(mid.x + long / 2, y), bar, StrokeCap.Round)
                }
            }
            is Control.Switch -> {
                val w = ToolsStyle.miniPill.toPx()
                val h = ToolsStyle.miniPillTall.toPx()
                val line = ToolsStyle.miniStroke.toPx()
                drawRoundRect(ink, Offset(mid.x - w / 2, mid.y - h / 2), Size(w, h), CornerRadius(h / 2), style = Stroke(line))
                val r = h / 2 - line * 1.5f
                drawCircle(ink, r, Offset(if (c.on) mid.x + w / 2 - h / 2 else mid.x - w / 2 + h / 2, mid.y))
            }
            is Control.Keys -> {
                val side = ToolsStyle.miniKey.toPx()
                val line = ToolsStyle.miniStroke.toPx()
                drawRoundRect(ink, Offset(mid.x - side / 2, mid.y - side / 2), Size(side, side), CornerRadius(side / 4), style = Stroke(line))
                val a = measurer.measure("A", letter)
                drawText(a, topLeft = Offset(mid.x - a.size.width / 2f, mid.y - a.size.height / 2f))
            }
        }
    }
}

/** A slider's miniature: its line in its track's hues at 60 %, the rest's tick, its knob at its place. */
private fun DrawScope.slider(c: Control.Slider, tint: Color, mid: Offset) {
    val long = ToolsStyle.miniLine.toPx()
    val line = ToolsStyle.miniStroke.toPx()
    val left = mid.x - long / 2
    val muted = MINIATURE_HUE
    val brush = when (val lit = c.lit) {
        is Lit.Bipolar -> Brush.horizontalGradient(listOf(ink(lit.low).copy(alpha = muted), ink(lit.high).copy(alpha = muted)), left, left + long)
        is Lit.Ramp -> Brush.horizontalGradient(listOf(tint.copy(alpha = muted), ink(lit.hue).copy(alpha = muted)), left, left + long)
        else -> Brush.horizontalGradient(listOf(tint.copy(alpha = muted), tint.copy(alpha = muted)))
    }
    drawLine(brush, Offset(left, mid.y), Offset(left + long, mid.y), line, StrokeCap.Round)
    val tick = ToolsStyle.miniTick.toPx()
    val restX = left + long * c.rest
    drawLine(tint, Offset(restX, mid.y - tick / 2), Offset(restX, mid.y + tick / 2), ToolsStyle.miniBar.toPx())
    drawCircle(tint, ToolsStyle.miniDot.toPx() / 2, Offset(left + long * c.position.coerceIn(0f, 1f), mid.y))
}

/** A miniature's track at this share of its hues. */
private const val MINIATURE_HUE = 0.6f
