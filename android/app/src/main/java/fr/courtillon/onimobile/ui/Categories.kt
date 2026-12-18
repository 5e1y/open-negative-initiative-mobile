package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.MenuCard
import fr.courtillon.onimobile.ds.MenuRow
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsSize
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleBy
import fr.courtillon.onimobile.ds.travelTo
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.atRest
import fr.courtillon.onimobile.roll.categoryKey
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Block

/** How many of a block's controls stand off their rest. */
internal fun moved(block: Block): Int = block.controls.count { !it.atRest() }

/** The underline's travel: how far it still lies from the current label, in place and width. */
private class Underline {
    val dx = motionShare(0f)
    val dw = motionShare(0f)
    var key: String? = null
}

/** Where category `key`'s label lies in the rail's own box, left and width in px; none while it is out of view. */
private fun LazyListState.labelAt(key: String, pad: Float, widths: Map<String, Int>): Pair<Float, Float>? {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    return (item.offset - layoutInfo.viewportStartOffset + pad) to (widths[key] ?: return null).toFloat()
}

/**
 * The category rail (direction §4.9): the engine's blocks as words, the `current` one in Medium over a flat 2 dp
 * underline that slides on CHROME, a dot after one whose values moved, a hairline at a change of tab. A tap goes to
 * the category (`tapped`), a long press opens its block menu (`held`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Categories(
    m: RollModel,
    blocks: List<Block>,
    current: String?,
    list: LazyListState,
    size: ToolsSize,
    tapped: (Block) -> Unit,
    held: (Block) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val reduced = reducedMotion()
    val pad = with(density) { ToolsStyle.railPad.toPx() }
    val widths = remember { mutableStateMapOf<String, Int>() }
    val line = remember { Underline() }
    LaunchedEffect(current) {
        val was = line.key
        line.key = current
        if (current == null) return@LaunchedEffect
        val to = snapshotFlow { list.labelAt(current, pad, widths) }.filterNotNull().first()
        val from = was?.let { list.labelAt(it, pad, widths) }
        if (from == null || reduced) {
            line.dx.snapTo(0f)
            line.dw.snapTo(0f)
        } else coroutineScope {
            line.dx.snapTo(from.first - to.first)
            line.dw.snapTo(from.second - to.second)
            launch { line.dx.travelTo(0f, reduced) }
            launch { line.dw.travelTo(0f, reduced) }
        }
    }
    // The current label glides into view, clear of the fades.
    LaunchedEffect(current) {
        val key = current ?: return@LaunchedEffect
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == key }
        val clear = with(density) { ToolsStyle.fade.toPx() }
        if (item == null) {
            blocks.indexOfFirst { categoryKey(it) == key }.takeIf { it >= 0 }?.let { list.scrollToItem(it) }
            return@LaunchedEffect
        }
        val left = item.offset - info.viewportStartOffset
        val right = left + item.size
        val width = info.viewportSize.width
        val by = when {
            left < clear -> left - clear
            right > width - clear -> right - (width - clear)
            else -> 0f
        }
        if (by != 0f) list.settleBy(by.toFloat())
    }
    EdgeFelt(list)
    LazyRow(
        modifier
            .fillMaxWidth()
            .height(size.rail)
            .selectableGroup()
            .drawWithContent {
                drawContent()
                val key = current
                val at = key?.let { list.labelAt(it, pad, widths) }
                if (at != null) {
                    val thick = ToolsStyle.underline.toPx()
                    val y = this.size.height - (ToolsStyle.rail - ToolsStyle.underlineTop).toPx()
                    drawRoundRect(DS.Colour.ink, Offset(at.first + line.dx.value, y), Size(at.second + line.dw.value, thick), CornerRadius(thick / 2))
                }
                // A ground fade at either edge where more lies.
                val fade = ToolsStyle.fade.toPx()
                val ground = DS.Colour.ground
                if (list.canScrollBackward) drawRect(Brush.horizontalGradient(listOf(ground, Color.Transparent), 0f, fade), size = Size(fade, this.size.height))
                if (list.canScrollForward) drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, ground), this.size.width - fade, this.size.width),
                    Offset(this.size.width - fade, 0f),
                    Size(fade, this.size.height),
                )
            },
        state = list,
        contentPadding = PaddingValues(horizontal = ToolsStyle.side - ToolsStyle.railPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(blocks, key = { _, b -> categoryKey(b) }) { i, b ->
            val key = categoryKey(b)
            val divider = i > 0 && blocks[i - 1].tab != b.tab
            Category(b, key == current, divider, { widths[key] = it }, { tapped(b) }, { held(b) }) { m.restBlock(b) }
        }
    }
}

/** One category: its name, a dot after it while its values moved, a hairline before it at a change of tab. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Category(b: Block, current: Boolean, divider: Boolean, measured: (Int) -> Unit, tapped: () -> Unit, held: () -> Unit, reset: () -> Unit) {
    val haptics = LocalHaptics.current
    val n = moved(b)
    val dot by fade(n > 0)
    val said = if (n > 0) b.name + ", " + pluralStringResource(R.plurals.block_moved, n, n) else b.name
    val resetWord = stringResource(R.string.block_reset)
    val menuWord = stringResource(R.string.more_options)
    Box(
        Modifier
            .fillMaxHeight()
            .drawBehind {
                if (!divider) return@drawBehind
                val tall = ToolsStyle.dividerHeight.toPx()
                drawRect(DS.Colour.hairline, Offset(0f, (size.height - tall) / 2), Size(DS.Stroke.hairline.toPx(), tall))
            }
            .combinedClickable(
                remember { MutableInteractionSource() },
                null,
                onLongClick = {
                    haptics.tick()
                    held()
                },
            ) {
                haptics.tick()
                tapped()
            }
            .clearAndSetSemantics {
                role = Role.Tab
                selected = current
                contentDescription = said
                onClick { tapped(); true }
                onLongClick(menuWord) { held(); true }
                if (n > 0) customActions = listOf(CustomAccessibilityAction(resetWord) { reset(); true })
            }
            .padding(horizontal = ToolsStyle.railPad),
        contentAlignment = Alignment.CenterStart,
    ) {
        Label(
            b.name,
            Modifier
                .onSizeChanged { measured(it.width) }
                .drawWithContent {
                    drawContent()
                    if (dot <= 0f) return@drawWithContent
                    val r = ToolsStyle.mark.toPx() / 2
                    drawCircle(DS.Colour.ink.copy(alpha = dot), r, Offset(size.width + ToolsStyle.dotPast.toPx() + r, size.height * CAP_LINE))
                },
            tone = if (current) Tone.INK else Tone.INK2,
            emphasis = current,
        )
    }
}

/** Where a label's capitals stand, a share of its line from the top. */
private const val CAP_LINE = 0.32f

/** The block menu (G1): its one row puts every value of `block` back where Prepare laid it, one undo step. */
@Composable
internal fun BlockMenu(m: RollModel, block: Block, closed: () -> Unit) {
    val n = moved(block)
    MenuCard(docked = true) {
        MenuRow(
            stringResource(R.string.block_reset),
            Icons.restore,
            trailing = if (n > 0) pluralStringResource(R.plurals.block_moved, n, n) else block.name,
            enabled = n > 0,
            why = if (n > 0) null else stringResource(R.string.block_at_rest),
        ) {
            closed()
            m.restBlock(block)
        }
    }
}
