package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleTo

/**
 * Looks to try on the photo, in the open control's place: `items` in swatches `wide` by `tall`, one ring passing to the
 * `chosen`, which is brought whole with its neighbour in sight. `shown`, they are dealt from the row's end, each from further than the last.
 * Laid anew as `laid` changes, it stands on the chosen, or with a `from` on that one, gliding back to it once on the screen.
 */
@Composable
internal fun <T> SwatchRow(
    list: LazyListState, items: List<T>, key: (T) -> Any, chosen: Int?, shown: Boolean, wide: Dp, tall: Dp, modifier: Modifier = Modifier, ends: Dp = ToolsStyle.swatchEnds,
    laid: Any = items, from: Int? = null,
    swatch: @Composable (i: Int, item: T, place: Modifier, ringed: () -> Boolean) -> Unit,
) {
    val light = fade(shown)
    val dealt = animateChrome(if (shown) 1f else 0f)
    // Gone once faded: it takes no touch meant for the control in its place.
    val there by remember { derivedStateOf { light.value > 0f } }
    if (!shown && !there) return
    val density = LocalDensity.current
    val reduced = reducedMotion()
    // By its key: an item come before the chosen moves its place, not the choice.
    val id = chosen?.let { items.getOrNull(it) }?.let(key)
    val ring = rememberRingTravel(chosen, list, id)
    val peek = with(density) { ToolsStyle.filmPeek.roundToPx() }
    val travel = with(density) { ToolsStyle.filmTravel.toPx() }
    // Laid on the photo's own from its first frame, the one before it in sight; then a pick, an undo or another photo brings it whole, its neighbour in sight.
    val first = remember { laid }
    var was by remember(laid) {
        if (from == null) chosen?.let { list.requestScrollToItem(it, -with(density) { wide.roundToPx() }) }
        else if (laid == first) list.requestScrollToItem(from)
        mutableStateOf(id)
    }
    LaunchedEffect(laid) { if (from != null && laid != first) list.settleTo(from) }
    LaunchedEffect(laid, id) {
        if (id == null || id == was) return@LaunchedEffect
        was = id
        list.reveal(chosen, glide = !reduced, beside = peek)
    }
    EdgeFelt(list)
    LazyRow(
        modifier
            .fillMaxWidth()
            .height(tall)
            .semantics {
                collectionInfo = CollectionInfo(1, items.size)
                isTraversalGroup = true
            }
            .graphicsLayer { alpha = light.value }
            .drawWithContent {
                drawContent()
                travellingRing(ring, list, wide.toPx(), tall.toPx(), vertical = false)
            },
        state = list,
        contentPadding = PaddingValues(start = ToolsStyle.swatchEnds, end = ends),
        verticalAlignment = Alignment.Top,
        userScrollEnabled = shown,
    ) {
        itemsIndexed(items, key = { _, item -> key(item) }) { i, item ->
            val place = Modifier.graphicsLayer {
                val left = 1f - dealt.value
                if (left > 0f) translationX = travel * left * (1f + (i - list.firstVisibleItemIndex).coerceIn(0, ToolsStyle.filmSteps) * ToolsStyle.filmLag)
            }
            swatch(i, item, place) { !ring.travelling }
        }
    }
}
