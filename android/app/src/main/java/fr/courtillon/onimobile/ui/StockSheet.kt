package fr.courtillon.onimobile.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.GridSheet
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.SeekHead
import fr.courtillon.onimobile.ds.Shortcuts
import fr.courtillon.onimobile.ds.StockStyle
import fr.courtillon.onimobile.ds.Tabs
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.placed
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.roll.kindName
import fr.courtillon.onimobile.roll.shelves
import fr.courtillon.onimobile.roll.shortName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/**
 * Every stock of the film type as a dense grid of canisters: the ones used last (`recent`) first, then each maker's
 * under its name, the makers in a row over the grid that leads to each and follows the scroll. The search opens in the
 * title's place. A pick lands, then the sheet goes. With `films`, the type's tabs lead, a single photo's film read again.
 */
@Composable
internal fun StockSheet(
    open: Boolean,
    film: Film,
    brands: List<Brand>,
    chosen: String?,
    close: () -> Unit,
    recent: (Film) -> List<String>,
    films: List<Film>? = null,
    chooseFilm: (Film) -> Unit = {},
    searched: String? = null,
    choose: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val focus = LocalFocusManager.current
    var landed by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf(searched.orEmpty()) }
    var seeking by rememberSaveable { mutableStateOf(searched != null) }
    // Read as the sheet opens, never as it goes: a pick moves nothing under the finger.
    var lately by remember(film) { mutableStateOf(recent(film)) }
    LaunchedEffect(open) {
        if (open) lately = recent(film) else {
            landed = null
            query = ""
            seeking = false
        }
    }
    val leave = {
        seeking = false
        query = ""
    }
    val shown = remember(brands, lately, query) { shelves(brands, lately, query) }
    val searching = query.isNotBlank()
    // Where each shelf's name lies in the grid: after the names and the stocks before it.
    val heads = remember(shown) { shown.runningFold(0) { at, shelf -> at + 1 + shelf.stocks.size } }
    val grid = rememberLazyGridState()
    val over = with(LocalDensity.current) { StockStyle.over.roundToPx() }
    // A maker asked for, or the chosen stock's, stays lit until the finger scrolls: the last ones never reach the top.
    var asked by remember(shown) { mutableStateOf<Int?>(null) }
    LaunchedEffect(open, brands, lately, query) {
        if (!open) return@LaunchedEffect
        val shelf = if (searching) 0 else shown.indexOfFirst { s -> s.stocks.any { it.key == chosen } }
        // The chosen stock among the last used is in sight from the top; elsewhere the list opens on it.
        asked = shelf.takeIf { it > 0 }
        if (shelf <= 0) grid.scrollToItem(0)
        else grid.scrollToItem(heads[shelf] + 1 + shown[shelf].stocks.indexOfFirst { it.key == chosen }, -over)
    }
    val dragged by grid.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) asked = null }
    val at by remember(shown) {
        derivedStateOf {
            asked ?: if (grid.canScrollBackward && !grid.canScrollForward) shown.lastIndex
            else shown.indices.lastOrNull { heads[it] <= grid.firstVisibleItemIndex } ?: 0
        }
    }
    val pick = { key: String ->
        landed = key
        choose(key)
        haptics.tick()
        focus.clearFocus()
        scope.launch {
            delay(DS.SheetStyle.pickedMs)
            close()
        }
        Unit
    }
    val last = stringResource(R.string.stock_recent)
    val names = shown.map { it.brand ?: last }
    val title = stringResource(if (films != null || film == Film.DIGITAL) R.string.stock else if (film == Film.MONOCHROME) R.string.bw_negative else R.string.colour_negative)
    // A cell grows with the system's font size, so a name's longest word still holds in it.
    val cell = StockStyle.cell * LocalDensity.current.fontScale.coerceAtLeast(1f)
    GridSheet(
        open, title, close, grid, GridCells.Adaptive(cell), StockStyle.side,
        // While a search is open, × gives the title back; the next one closes the sheet.
        closed = if (seeking) leave else close,
        head = {
            if (LocalOnBackPressedDispatcherOwner.current != null) BackHandler(open && seeking, leave)
            SeekHead(
                title, stringResource(R.string.stock_search), seeking, query,
                seek = { seeking = true },
                // One stock left is the one meant: the keyboard's key takes it.
                done = { shown.flatMap { it.stocks }.singleOrNull()?.let { pick(it.key) } ?: focus.clearFocus() },
            ) { query = it }
        },
        over = {
            if (films != null) {
                Tabs(films.map { stringResource(kindName(it)) }, films.indexOf(film), Modifier.padding(horizontal = StockStyle.side)) { chooseFilm(films[it]) }
            }
            Fold(!seeking) {
                Shortcuts(names, at) { i ->
                    asked = i
                    scope.launch { grid.settleTo(heads[i]) }
                }
            }
        },
    ) {
        if (shown.isEmpty() && searching) item(key = NONE, span = { GridItemSpan(maxLineSpan) }) {
            Label(stringResource(R.string.stock_none_found), Modifier.padding(horizontal = StockStyle.brandStart, vertical = StockStyle.brandTop), tone = Tone.INK2, wrap = true)
        }
        for (shelf in shown) {
            val lead = shelf.brand ?: LAST
            item(key = "$HEAD$lead", span = { GridItemSpan(maxLineSpan) }, contentType = HEAD) {
                Label(
                    shelf.brand ?: last,
                    placed(true).padding(start = StockStyle.brandStart, top = StockStyle.brandTop, bottom = StockStyle.brandBottom).semantics { heading() },
                    role = TextRole.CAPTION, tone = Tone.INK2, emphasis = true,
                )
            }
            items(shelf.stocks.size, key = { "$lead/${shelf.stocks[it].key}" }, contentType = { CELL }) { i ->
                val s = shelf.stocks[i]
                val brand = shelf.brand ?: brands.firstOrNull { b -> b.stocks.any { it.key == s.key } }?.name.orEmpty()
                StockCell(s, shortName(brand, s.name), film, s.key == chosen, landed == s.key) { pick(s.key) }
            }
        }
    }
}

/** What the grid's items are, apart from any maker's name. */
private const val HEAD = "head:"
private const val CELL = "cell"
private const val LAST = "last:"
private const val NONE = "none"

/** A stock: its canister, which gives under the finger and lands growing once picked, over its short name; chosen, on a lifted ground. */
@Composable
private fun LazyGridItemScope.StockCell(stock: Stock, name: String, film: Film, chosen: Boolean, landed: Boolean, picked: () -> Unit) {
    val pop = remember { motionShare(1f) }
    LaunchedEffect(chosen, landed) {
        if (chosen && landed) {
            pop.snapTo(StockStyle.landFrom)
            pop.popTo(1f)
        }
    }
    CanCell(stock.key, film, name, stock.name, chosen, StockStyle.can, placed(true), grown = { pop.value }, picked = picked)
}

/** A stock to pick: its canister `side` wide, giving under the finger, over its short name; `whole` is what is read aloud. */
@Composable
internal fun CanCell(
    key: String, film: Film, name: String, whole: String, chosen: Boolean, side: Dp, modifier: Modifier = Modifier, can: Modifier = Modifier,
    lines: Int = Int.MAX_VALUE, grown: () -> Float = { 1f }, picked: () -> Unit,
) = PickCell(name, whole, chosen, modifier.fillMaxWidth(), lines, picked) { held ->
    CanisterArt(rememberCanister(key, film, side), developed = true, can.size(side).graphicsLayer {
        scaleX = held() * grown()
        scaleY = held() * grown()
    })
}

/** One of several to pick: what it is, drawn by `art` at the scale a finger holds it to, over its name, on a lifted ground once chosen. */
@Composable
internal fun PickCell(
    name: String, whole: String, chosen: Boolean, modifier: Modifier, lines: Int, picked: () -> Unit, art: @Composable (held: () -> Float) -> Unit,
) {
    val s = StockStyle
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    Column(
        modifier
            .background(if (chosen) DS.Colour.control else Color.Transparent, RoundedCornerShape(s.corner))
            .clickable(interaction, null, onClick = picked)
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = chosen
                contentDescription = whole
            }
            .padding(s.pad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        art { press.held }
        Label(name, role = TextRole.CAPTION, tone = if (chosen) Tone.INK else Tone.INK2, centred = true, emphasis = chosen, wrap = true, lines = lines)
    }
}
