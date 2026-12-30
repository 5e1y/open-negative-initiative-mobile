package fr.courtillon.onimobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.popTo
import fr.courtillon.onimobile.ds.settleTo
import fr.courtillon.onimobile.ds.textStyle
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.shelves
import fr.courtillon.onimobile.roll.shortName
import kotlinx.coroutines.launch
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** Whether the open effect shows its stocks in a row of their own to try on the photo: a digital photo's film alone. */
internal fun triesFilms(m: RollModel, open: Effect?): Boolean = open == Effect.Stock && m.digital

/** A stock of the row: its name without its maker's, the maker whose run it stands in (none, the last used), and whether it opens that run. */
internal class Tried(val stock: Stock, val name: String, val maker: String?, val leads: Boolean) {
    /** One film stands twice, among the last used and under its maker. */
    val key: String get() = if (maker == null) "$LATELY${stock.key}" else stock.key
}

private const val LATELY = "last:"

/** The films used last (`lately`, the newest first), then every maker's stocks in one run, in the list's own order. */
internal fun tried(brands: List<Brand>, lately: List<String> = emptyList()): List<Tried> {
    val makers = brands.flatMap { b -> b.stocks.map { it.key to b.name } }.toMap()
    return shelves(brands, lately, "").flatMapIndexed { r, run ->
        run.stocks.mapIndexed { i, s -> Tried(s, shortName(makers.getValue(s.key), s.name), run.brand, leads = r > 0 && i == 0) }
    }
}

/** Where the row of films stands, kept from one photo to the next. */
@Stable
internal class FilmsState {
    val list = LazyListState()
    /** The film a tap on its maker, or a pick, keeps that run's name lit by until a finger scrolls. */
    var asked by mutableStateOf<Tried?>(null)
    /** The films used last as the row shows them: a pick moves nothing in sight. */
    var lately by mutableStateOf<List<String>>(emptyList())
        private set
    /** Whether the hand last picked under a maker: the ring then stays there, not on the same film among the last used. */
    var underMaker by mutableStateOf(false)
    private var on: Any? = null
    private var laid = 0

    /** Counts the times the row was laid, each photo and each opening: it then starts on the films used last. */
    fun laid(m: RollModel, shown: Boolean): Int {
        val now = if (shown) m.photo?.index to m.looseBrands else null
        if (now != null && now != on) {
            lately = m.recentStocks(Film.DIGITAL)
            underMaker = false
            asked = null
            laid++
        }
        on = now
        return laid
    }

    /** The last used read again while neither they nor what follows them is in sight; whether they changed. */
    fun catchUp(m: RollModel, films: List<Tried>): Boolean {
        if (list.firstVisibleItemIndex <= films.count { it.maker == null }) return false
        val now = m.recentStocks(Film.DIGITAL)
        return (now != lately).also { lately = now }
    }
}

/** The last used then the makers over the row of films, the one it stands at lit, a tap leading to its first; the whole list and its search at the end. */
@Composable
internal fun FilmMakers(m: RollModel, state: FilmsState, modifier: Modifier = Modifier) {
    val brands = m.looseBrands
    val films = remember(brands, state.lately) { tried(brands, state.lately) }
    val now by rememberUpdatedState(films)
    val last = stringResource(R.string.stock_recent)
    val makers = remember(films) { films.map { it.maker }.distinct() }
    val scope = rememberCoroutineScope()
    val at by remember(films) {
        derivedStateOf {
            val list = state.list
            // Before the row's first layout, where it will start: the last used, else the maker of the photo's film.
            val stands = state.asked ?: if (list.layoutInfo.totalItemsCount == 0) films.firstOrNull { it.maker == null || it.stock.key == m.stockLit }
            else films.getOrNull(if (list.canScrollBackward && !list.canScrollForward) films.lastIndex else list.firstVisibleItemIndex)
            makers.indexOf(stands?.maker).coerceAtLeast(0)
        }
    }
    Row(modifier.fillMaxWidth().semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        Shortcuts(remember(makers, last) { makers.map { it ?: last } }, at, Modifier.weight(1f)) { b ->
            val maker = makers[b]
            state.asked = films.first { it.maker == maker }
            scope.launch {
                // The row is laid with them before it is measured for the way there.
                if (state.catchUp(m, films)) withFrameNanos {}
                state.list.settleTo(now.indexOfFirst { it.maker == maker })
            }
        }
        FilmSearch(m)
    }
}

/** The whole stock list and its search. */
@Composable
internal fun FilmSearch(m: RollModel) = GlyphKey(Icons.search, stringResource(R.string.stock_search)) { m.stockShown = true }

/**
 * A digital photo's films to try (owner's call, 2026-12-22), a second row of swatches `tall` over the effects': a tap lays
 * the film on the photo at once, the row staying under the finger for the next one. It opens on the six used last (owner's
 * call, 2026-12-30), each still standing under its maker.
 */
@Composable
internal fun FilmRow(m: RollModel, state: FilmsState, shown: Boolean, tall: Dp, modifier: Modifier = Modifier) {
    if (shown) DisposableEffect(m) {
        m.filmsShown(true)
        onDispose { m.filmsShown(false) }
    }
    val laid = state.laid(m, shown)
    val films = remember(m.looseBrands, state.lately) { tried(m.looseBrands, state.lately) }
    val lit = m.stockLit
    val chosen = films.indices.filter { films[it].stock.key == lit }.let { if (state.underMaker) it.lastOrNull() else it.firstOrNull() }
    val ring = chosen?.let { films[it] }
    val haptics = LocalHaptics.current
    val dragged by state.list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) {
        if (!dragged) return@LaunchedEffect
        state.asked = null
        state.catchUp(m, films)
    }
    val recent = films.firstOrNull()?.maker == null && films.isNotEmpty()
    // Laid on the last used, the row lights their name, wherever the photo's film stands; then the film's own run.
    var fresh by remember(laid) { mutableStateOf(recent) }
    LaunchedEffect(laid, ring?.key) {
        if (!fresh) state.asked = ring
        fresh = false
    }
    var landed by remember { mutableStateOf<String?>(null) }
    SwatchRow(state.list, films, { it.key }, chosen, shown, tall, tall, modifier, laid = laid, from = if (recent) 0 else null) { i, f, place, ringed ->
        // The chosen film is ringed at both its places; the ring travels to the one picked.
        FilmSwatch(f, i, films.size, f.stock.key == lit, landed == f.key, tall, place, { ringed() || i != chosen && f.stock.key == lit }) {
            if (shown && f.stock.key != lit) {
                landed = f.key
                state.underMaker = f.maker != null
                haptics.tick()
                m.chooseLooseStock(f.stock.key)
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
