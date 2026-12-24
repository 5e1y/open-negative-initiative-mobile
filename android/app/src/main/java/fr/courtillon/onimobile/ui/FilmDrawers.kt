package fr.courtillon.onimobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.toSize
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.DrawerStyle
import fr.courtillon.onimobile.ds.DrawerStyle.drawer
import fr.courtillon.onimobile.ds.Fold
import fr.courtillon.onimobile.ds.Label
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.StockStyle
import fr.courtillon.onimobile.ds.TextRole
import fr.courtillon.onimobile.ds.Tone
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.eased
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.itemPress
import fr.courtillon.onimobile.ds.shrinks
import fr.courtillon.onimobile.ds.wholeInRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.oni_mobile_ffi.Film

/** The films of one maker, or the ones used last (`maker` none). */
@Immutable
internal class FilmDrawer(val maker: String?, val films: List<FilmCan>)

/**
 * The films as drawers, one a maker (owner, 2026-12-24, « Tranches »): one opens at a time on its canisters, the ones used
 * last first of all and open at once. `sought`, only what a search left is there, every drawer open. `came` is how far
 * they have come up; `lies` hears where each canister lies, for the one picked to fly from.
 */
@Composable
internal fun FilmDrawers(
    drawers: List<FilmDrawer>,
    film: Film,
    chosen: FilmCan?,
    sought: Boolean,
    came: () -> Float,
    lies: (String, Rect) -> Unit,
    modifier: Modifier = Modifier,
    pick: (FilmCan) -> Unit,
) {
    val s = DrawerStyle
    val haptics = LocalHaptics.current
    // The one open: the films used last, else the chosen film's maker.
    var open by rememberSaveable(film) { mutableStateOf(drawers.firstOrNull { it.maker == null || chosen in it.films }?.let { it.maker.orEmpty() }) }
    val scroll = rememberScrollState()
    // Where the open one lies among them, kept in sight as it unrolls and the one before it shuts.
    var at by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(film, sought) { scroll.scrollTo(0) }
    BoxWithConstraints(modifier.fillMaxSize().imePadding()) {
        val high = constraints.maxHeight
        LaunchedEffect(open) {
            if (open != null) withTimeoutOrNull(s.followMs) {
                snapshotFlow { at }.collect { scroll.scrollTo(scroll.value.coerceIn(minOf(it.bottom - high, it.top).toInt().coerceAtLeast(0), it.top.toInt())) }
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).clearsCutout().padding(horizontal = s.side).padding(bottom = s.last),
            verticalArrangement = Arrangement.spacedBy(s.gap),
        ) {
            if (sought && drawers.isEmpty()) Label(stringResource(R.string.stock_none_found), Modifier.padding(DS.Space.s), tone = Tone.INK2, wrap = true)
            drawers.forEachIndexed { i, d ->
                val id = d.maker.orEmpty()
                key(id) {
                    Drawer(
                        d, film, chosen, sought || open == id, lies,
                        Modifier.onGloballyPositioned { if (open == id) at = Rect(it.positionInParent(), it.size.toSize()) }.graphicsLayer {
                            val from = (i * s.apart).coerceAtMost(1f - s.comes)
                            translationY = (1f - eased(came(), from, from + s.comes)) * s.rises.toPx()
                            alpha = span(came(), from, s.shows)
                        },
                        toggled = if (sought) null else ({
                            haptics.tick()
                            open = if (open == id) null else id
                        }),
                        pick = pick,
                    )
                }
            }
        }
    }
}

/** One maker's drawer: its name in its colour, a few of its canisters at the end, all of them under it once `open`. */
@Composable
private fun Drawer(
    d: FilmDrawer, film: Film, chosen: FilmCan?, open: Boolean, lies: (String, Rect) -> Unit, modifier: Modifier, toggled: (() -> Unit)?, pick: (FilmCan) -> Unit,
) {
    val s = DrawerStyle
    val face = d.maker?.let { s.makers[it] ?: filmFace(d.films.first(), film) }
    val ink = s.ink(face)
    val name = d.maker ?: stringResource(R.string.stock_recent)
    val state = stringResource(if (open) R.string.fold_shown else R.string.fold_hidden)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    val shut = fade(!open)
    Column(modifier.fillMaxWidth().drawer(face)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = s.tall)
                .then(if (toggled == null) Modifier else Modifier.clickable(interaction, null, role = Role.Button, onClick = toggled))
                .semantics(mergeDescendants = true) {
                    heading()
                    stateDescription = state
                }
                .graphicsLayer {
                    scaleX = press.held
                    scaleY = press.held
                }
                .padding(start = s.nameAt, end = s.side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { BasicText(name, Modifier.shrinks(), style = s.name.copy(color = ink), maxLines = 1) }
            Row(Modifier.graphicsLayer { alpha = shut.value }) {
                for (can in remember(d) { d.films.few() }) CanisterArt(rememberCanister(can.key, can.film, s.can), developed = true, Modifier.size(s.can))
            }
        }
        Fold(open) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = s.inner).padding(bottom = s.foot)) {
                val across = (maxWidth / (s.cell * LocalDensity.current.fontScale.coerceAtLeast(1f))).toInt().coerceAtLeast(2)
                Column(Modifier.selectableGroup()) {
                    for (row in d.films.chunked(across)) Row {
                        for (can in row) key(can.key) { Can(can, can == chosen, ink, { lies(can.key, it) }, Modifier.weight(1f)) { pick(can) } }
                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A film to pick: its canister, giving under the finger, over its short name in the drawer's `ink`; the chosen one on a ground of that ink. */
@Composable
private fun Can(can: FilmCan, chosen: Boolean, ink: Color, lies: (Rect) -> Unit, modifier: Modifier, picked: () -> Unit) {
    val s = DrawerStyle
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = itemPress(pressed)
    Column(
        modifier
            .background(if (chosen) ink.copy(alpha = s.chosen) else Color.Transparent, RoundedCornerShape(StockStyle.corner))
            .clickable(interaction, null, onClick = picked)
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = chosen
                contentDescription = can.whole
            }
            .padding(StockStyle.pad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CanisterArt(rememberCanister(can.key, can.film, s.canister), developed = true, Modifier.size(s.canister).onGloballyPositioned { lies(it.wholeInRoot()) }.graphicsLayer {
            scaleX = press.held
            scaleY = press.held
        })
        Label(can.name, role = TextRole.CAPTION, centred = true, emphasis = chosen, wrap = true, on = ink)
    }
}

/** The colour of `can`'s own label, read off the main thread; the flat ground until then. */
@Composable
private fun filmFace(can: FilmCan, film: Film): Color? {
    val source = LocalCanisters.current
    if (LocalInspectionMode.current) return remember(can) { filmColours(source, can.key, film).face }
    val face by produceState<Color?>(null, can.key) { value = withContext(Dispatchers.Default) { filmColours(source, can.key, film).face } }
    return face
}

/** The few of a drawer's films seen closed: spread over the whole of it. */
private fun List<FilmCan>.few(): List<FilmCan> = listOf(0, size / 4, size / 2, size - 1).map(::get).distinct().take(DrawerStyle.few)
