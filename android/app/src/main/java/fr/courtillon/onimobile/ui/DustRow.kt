package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Icon
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.moved
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleOn
import fr.courtillon.onimobile.ds.squircle
import fr.courtillon.onimobile.roll.RollModel
import uniffi.oni_mobile_ffi.Spot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The open photo's dust, each defect seen close in a case of its own, `tall` high, in the open control's place: they come
 * as the search finds them, a tap brings one close on the photo, its check leaves it out or gives it back.
 */
@Composable
internal fun DustRow(m: RollModel, places: DustPlaces, shown: Boolean, tall: Dp, modifier: Modifier = Modifier) {
    val d = m.dusting
    val light = fade(shown)
    val there by remember { derivedStateOf { light.value > 0f } }
    if (!shown && !there) return
    val reduced = reducedMotion()
    val list = rememberLazyListState()
    val peek = with(LocalDensity.current) { ToolsStyle.filmPeek.roundToPx() }
    val spots = d.spots
    // The last one found in sight; once all are, or once all are gone, the first.
    LaunchedEffect(d.searching, if (d.searching) spots.size else 0) {
        if (spots.isNotEmpty()) list.reveal(if (d.searching) spots.lastIndex else 0, glide = !reduced)
    }
    LaunchedEffect(d.met) { d.met?.id?.let { id -> list.reveal(d.spots.indexOfFirst { it.id == id }, glide = !reduced, beside = peek) } }
    LaunchedEffect(d.taking) {
        val going = d.taking ?: return@LaunchedEffect
        val next = if (going.done == going.total) 0 else d.spots.indexOfFirst { it.id in d.leaving }
        list.reveal(next, glide = !reduced, beside = peek)
    }
    EdgeFelt(list)
    // The checks come once there is something to choose from.
    val checks = animateChrome(if (d.searching) 0f else 1f)
    Box(modifier.fillMaxWidth().height(tall).graphicsLayer { alpha = light.value }, contentAlignment = Alignment.CenterStart) {
        LazyRow(
            Modifier.fillMaxWidth().height(tall).semantics {
                collectionInfo = CollectionInfo(1, spots.size)
                isTraversalGroup = true
            },
            state = list,
            contentPadding = PaddingValues(start = ToolsStyle.swatchEnds),
            userScrollEnabled = shown,
        ) {
            itemsIndexed(spots, key = { _, s -> s.id }) { i, s ->
                DustCase(m, places, s, i, spots.size, shown, tall, { checks.value }, moved(!reduced))
            }
        }
        val empty by fade(shown && d.searched && !d.searching && spots.isEmpty())
        if (empty > 0f) Label(stringResource(R.string.dust_empty), Modifier.graphicsLayer { alpha = empty }.padding(horizontal = DS.DustStyle.emptySide), role = TextRole.BODY, tone = Tone.INK2, wrap = true)
    }
}

/** One defect seen close, its check in its corner; it comes grown from a little under its size. */
@Composable
private fun DustCase(m: RollModel, places: DustPlaces, s: Spot, i: Int, n: Int, shown: Boolean, tall: Dp, checks: () -> Float, modifier: Modifier) {
    val d = m.dusting
    val st = DS.DustStyle
    val haptics = LocalHaptics.current
    val reduced = reducedMotion()
    LaunchedEffect(s.id) { d.close(s.id) }
    // One the hand found waits for its bubble to land; laid again, a case stands at rest.
    val flying = d.caught?.id == s.id
    val come = remember { motionShare(if (d.searching || flying) 0f else 1f) }
    LaunchedEffect(flying) { if (!flying) come.settleOn(1f, reduced) else come.snapTo(0f) }
    val picture = d.pictures[s.id]?.picture
    val drawn = fade(picture != null)
    val near = d.shown?.id == s.id
    val lit = fade(near)
    val checked = d.checked(s)
    val gone = s.gone && s.id !in d.leaving
    val dim = fade(!near && gone)
    val open = fade(!near && !checked)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val said = stringResource(R.string.dust_spot, i + 1, n)
    val state = stringResource(if (gone) R.string.dust_spot_gone else R.string.dust_spot_there)
    Box(
        modifier
            .size(st.case, tall)
            .then(if (flying) Modifier.onGloballyPositioned { places.berth = it.boundsInWindow() } else Modifier)
            .graphicsLayer {
                alpha = come.value.coerceIn(0f, 1f)
                val k = if (reduced) 1f else st.caseFrom + (1f - st.caseFrom) * come.value
                scaleX = k
                scaleY = k
            }
            .drawBehind {
                if (drawn.value < 1f) swatchGround(size)
                val ink = 1f - (1f - st.goneInk) * dim.value - (1f - st.keptInk) * open.value
                if (picture != null) filling(picture, press.held, drawn.value * ink)
                if (lit.value > 0f) swatchRing(Offset.Zero, size, lit.value)
            }
            .clickable(interaction, null, enabled = shown && !d.searching) {
                haptics.tick()
                d.look(s)
            }
            .semantics {
                role = Role.Button
                selected = near
                contentDescription = said
                stateDescription = state
                collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
            },
    ) { DustCheck(checked, gone, i, shown && !d.searching, checks, Modifier.align(Alignment.TopEnd)) { haptics.tick(); d.check(s) } }
}

/** The check of a case: a light disc where its defect goes, fainter once it is gone, an open ring where the hand leaves it. */
@Composable
private fun DustCheck(checked: Boolean, gone: Boolean, i: Int, live: Boolean, share: () -> Float, modifier: Modifier, changed: () -> Unit) {
    val st = DS.DustStyle
    val said = stringResource(R.string.dust_spot_check, i + 1)
    val full = fade(checked)
    val done = fade(gone)
    Box(
        modifier
            .size(st.checkReach)
            .toggleable(checked, remember { MutableInteractionSource() }, null, enabled = live, role = Role.Checkbox) { changed() }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.TopEnd,
    ) {
        Box(
            Modifier.padding(st.checkOff).size(st.check).graphicsLayer { scaleX = share(); scaleY = share() }.drawBehind {
                val r = size.minDimension / 2
                val edge = st.checkEdge.toPx()
                if (full.value < 1f) {
                    drawCircle(st.checkOpen, r)
                    drawCircle(st.checkEdgeInk, r - edge / 2, style = Stroke(edge))
                }
                drawCircle(lerp(DS.Colour.ink, st.checkGone, done.value), r, alpha = full.value)
            },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.check, Modifier.size(st.checkGlyph).graphicsLayer { alpha = full.value }, DS.Colour.ground) }
    }
}

/** `picture` filling the case about its middle, `scale` of itself, in the swatches' corners. */
private fun DrawScope.filling(picture: ImageBitmap, scale: Float, alpha: Float) {
    val inset = ToolsStyle.swatchInset.toPx()
    val box = Size(size.width - inset * 2, size.height - inset * 2).times(scale).let { Rect(Offset(center.x - it.width / 2, center.y - it.height / 2), it) }
    val k = max(box.width / picture.width, box.height / picture.height)
    val cut = Size(box.width / k, box.height / k)
    clipPath(squircle(box, minOf(ToolsStyle.swatchCorner.toPx(), box.minDimension / 2))) {
        drawImage(
            picture,
            IntOffset(((picture.width - cut.width) / 2).roundToInt(), ((picture.height - cut.height) / 2).roundToInt()),
            IntSize(cut.width.roundToInt(), cut.height.roundToInt()),
            IntOffset(box.left.roundToInt(), box.top.roundToInt()),
            IntSize(box.width.roundToInt(), box.height.roundToInt()),
            alpha,
        )
    }
}
