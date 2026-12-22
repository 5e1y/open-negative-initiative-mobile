package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.GlyphKey
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.Shortcuts
import fr.courtillon.onimobile.ds.StockStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.ToolsStyle
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.shortName
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** Whether the open effect shows its stocks in a row of their own to try on the photo: a digital photo's film alone. */
internal fun triesFilms(m: RollModel, open: Effect?): Boolean = open == Effect.Stock && m.photo?.laidFilm == Film.DIGITAL

/** A stock of the row: its name without its maker's, its place under its maker, and whether it opens that maker's run. */
internal class Tried(val stock: Stock, val name: String, val maker: Int, val leads: Boolean)

/** Every maker's stocks in one run, in the list's own order. */
internal fun tried(brands: List<Brand>): List<Tried> =
    brands.flatMapIndexed { b, brand -> brand.stocks.mapIndexed { i, s -> Tried(s, shortName(brand.name, s.name), b, leads = b > 0 && i == 0) } }

/** Where the row of films stands, kept from one photo to the next, and the maker a tap asked for or a pick stands under, lit until a finger scrolls. */
@Stable
internal class FilmsState {
    val list = LazyListState()
    var asked by mutableStateOf<Int?>(null)
}

/** The makers over the row of films, the one it stands at lit, a tap leading to its first; the whole list and its search at the end. */
@Composable
internal fun FilmMakers(m: RollModel, state: FilmsState, modifier: Modifier = Modifier) {
    val brands = m.looseBrands
    val films = remember(brands) { tried(brands) }
    val scope = rememberCoroutineScope()
    val at by remember(films) {
        derivedStateOf {
            val list = state.list
            // Before the row's first layout, the maker of the photo's film.
            state.asked ?: if (list.layoutInfo.totalItemsCount == 0) films.firstOrNull { it.stock.key == m.stockLit }?.maker ?: 0
            else films.getOrNull(if (list.canScrollBackward && !list.canScrollForward) films.lastIndex else list.firstVisibleItemIndex)?.maker ?: 0
        }
    }
    Row(modifier.fillMaxWidth().semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        Shortcuts(brands.map { it.name }, at, Modifier.weight(1f)) { b ->
            state.asked = b
            scope.launch { state.list.settleTo(films.indexOfFirst { it.maker == b }) }
        }
        FilmSearch(m)
    }
}

/** The whole stock list and its search. */
@Composable
internal fun FilmSearch(m: RollModel) = GlyphKey(Icons.search, stringResource(R.string.stock_search)) { m.stockShown = true }

/**
 * A digital photo's films to try (owner's call, 2026-12-22), a second row of swatches `tall` over the effects': a tap lays
 * the film on the photo at once, the row staying under the finger for the next one. `shown`, it is dealt
 * from its end, each swatch from further than the last.
 */
@Composable
internal fun FilmRow(m: RollModel, state: FilmsState, shown: Boolean, tall: Dp, modifier: Modifier = Modifier) {
    val light = fade(shown)
    val dealt = animateChrome(if (shown) 1f else 0f)
    // Gone once faded: it takes no touch meant for the control in its place.
    val there by remember { derivedStateOf { light.value > 0f } }
    if (shown) DisposableEffect(m) {
        m.filmsShown(true)
        onDispose { m.filmsShown(false) }
    }
    if (!shown && !there) return
    val films = remember(m.looseBrands) { tried(m.looseBrands) }
    val list = state.list
    val chosen = films.indexOfFirst { it.stock.key == m.stockLit }.takeIf { it >= 0 }
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val reduced = reducedMotion()
    val ring = rememberRingTravel(chosen, list)
    val peek = with(density) { ToolsStyle.filmPeek.roundToPx() }
    val travel = with(density) { ToolsStyle.filmTravel.toPx() }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) state.asked = null }
    // Laid on the photo's film from its first frame, the one before it in sight; then a pick, an undo or another photo brings it whole, its neighbour in sight.
    val laid = remember(films) { chosen.also { if (it != null) list.requestScrollToItem(it, -with(density) { tall.roundToPx() }) } }
    var was by remember(films) { mutableStateOf(laid) }
    LaunchedEffect(films, chosen) {
        state.asked = chosen?.let { films[it].maker }
        if (chosen == null || chosen == was) return@LaunchedEffect
        was = chosen
        list.reveal(chosen, glide = !reduced, beside = peek)
    }
    var landed by remember { mutableStateOf<String?>(null) }
    EdgeFelt(list)
    LazyRow(
        modifier
            .fillMaxWidth()
            .height(tall)
            .semantics {
                collectionInfo = CollectionInfo(1, films.size)
                isTraversalGroup = true
            }
            .graphicsLayer { alpha = light.value }
            .drawWithContent {
                drawContent()
                travellingRing(ring, list, tall.toPx(), tall.toPx(), vertical = false)
            },
        state = list,
        contentPadding = PaddingValues(horizontal = ToolsStyle.swatchEnds),
        verticalAlignment = Alignment.Top,
        userScrollEnabled = shown,
    ) {
        itemsIndexed(films, key = { _, f -> f.stock.key }) { i, f ->
            val place = Modifier.graphicsLayer {
                val left = 1f - dealt.value
                if (left > 0f) translationX = travel * left * (1f + (i - list.firstVisibleItemIndex).coerceIn(0, ToolsStyle.filmSteps) * ToolsStyle.filmLag)
            }
            FilmSwatch(f, i, films.size, i == chosen, landed == f.stock.key, tall, place, ringed = { !ring.travelling }) {
                if (shown && i != chosen) {
                    landed = f.stock.key
                    haptics.tick()
                    m.chooseLooseStock(f.stock.key)
                }
            }
        }
    }
}

/** A film to try: its canister, giving under the finger and landing once picked, over its short name on the swatches' ground. */
@Composable
private fun FilmSwatch(f: Tried, i: Int, n: Int, chosen: Boolean, landed: Boolean, tall: Dp, modifier: Modifier, ringed: () -> Boolean, picked: () -> Unit) {
    val t = ToolsStyle
    val lit = fade(chosen)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val pop = remember { motionShare(1f) }
    LaunchedEffect(chosen, landed) {
        if (chosen && landed) {
            pop.snapTo(StockStyle.landFrom)
            pop.popTo(1f)
        }
    }
    val can = if (tall < t.carousel) t.filmCanCompact else t.filmCan
    val gap = if (f.leads) t.groupGap else DS.EditorStyle.flush
    val position = stringResource(R.string.effect_position, i + 1, n)
    Box(
        modifier.drawBehind {
            if (!f.leads) return@drawBehind
            val hair = DS.Stroke.hairline.toPx()
            val line = t.divider.toPx()
            drawRect(t.dividerInk, Offset(gap.toPx() / 2, size.height / 2 - line / 2), Size(hair, line))
        }.padding(start = gap),
    ) {
        Box(
            Modifier
                .size(tall)
                .drawBehind {
                    swatchGround(size)
                    if (ringed() && lit.value > 0f) swatchRing(Offset.Zero, size, lit.value)
                }
                .clickable(interaction, null, onClick = picked)
                .clearAndSetSemantics {
                    role = Role.RadioButton
                    selected = chosen
                    contentDescription = "${f.stock.name}, $position"
                    collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                    onClick { picked(); true }
                },
        ) {
            CanisterArt(
                rememberCanister(f.stock.key, Film.DIGITAL, can), developed = true,
                Modifier.align(Alignment.TopCenter).padding(top = t.filmTop).size(can).graphicsLayer {
                    scaleX = press.held * pop.value
                    scaleY = press.held * pop.value
                },
            )
            val style = rowLabel(textStyle(TextRole.CAPTION, Tone.INK, centred = true))
            val french = LocalConfiguration.current.locales[0].language == "fr"
            val name = remember(f, french) { if (french) hyphenated(f.name) else f.name }
            val measurer = rememberTextMeasurer(0)
            val density = LocalDensity.current
            // The effects' air beside a name, less only for one it would push past its two lines.
            val pad = remember(name, style, tall, density) {
                val room = with(density) { (tall - t.labelPad * 2).roundToPx() }
                if (measurer.measure(name, style, constraints = Constraints(maxWidth = room)).lineCount > t.labelLines) t.filmPad else t.labelPad
            }
            Box(
                Modifier.fillMaxSize().padding(top = t.filmTop + can, bottom = t.filmFoot, start = pad, end = pad),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    name,
                    Modifier.wrapContentHeight(unbounded = true),
                    style = style,
                    color = { lerp(DS.Colour.ink2, DS.Colour.ink, lit.value) },
                    maxLines = t.labelLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
