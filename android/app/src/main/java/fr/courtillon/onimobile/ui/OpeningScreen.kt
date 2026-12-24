package fr.courtillon.onimobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.util.lerp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.MarkMove
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.Pocket
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.StepSaid
import fr.courtillon.onimobile.ds.StepWords
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.fade
import fr.courtillon.onimobile.ds.gutter
import fr.courtillon.onimobile.ds.reading
import fr.courtillon.onimobile.ds.rememberPocketArt
import fr.courtillon.onimobile.ds.saidLast
import fr.courtillon.onimobile.ds.saidLate
import fr.courtillon.onimobile.ds.waited
import fr.courtillon.onimobile.ds.wholeInRoot
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlin.math.pow

/** The line comes in as its pocket nears the middle, never under one still on its way. */
private const val LINE_AFTER = 12

/**
 * A roll still to prepare, opened cold: the bare ground, then, past its grace, the roll's own pocket, its fan opening as
 * its photos are read, and what the engine does under it, until Prepare's first step comes in.
 */
@Composable
internal fun OpeningScreen(m: RollModel, said: Boolean = false) {
    val path = m.folder ?: return
    val late = waited(true) || said
    val shown = fade(late)
    val now = said(m)
    WaitingPocket(m, path, late, now?.share, saidLate(late, now), moveOf(saidLast(now)), { shown.value }, Modifier)
}

/**
 * Over Home, a roll read before it goes to Prepare: past a wait's grace its pocket leaves its place for the middle of the
 * screen, the others gone under the ground, and Prepare takes it from there; a stop sends it back.
 */
@Composable
internal fun HomeWait(m: RollModel, wait: Wait?) {
    val perches = LocalPerches.current
    val arrival = LocalArrival.current
    val path = wait?.opening?.path?.takeIf { it != m.apart && arrival?.holds(it) != true }
    if (path == null && m.step == Step.HOME) SideEffect { perches.middle = null }
    val last = remember { arrayOfNulls<String>(1) }
    if (path != null) last[0] = path
    val p = last[0] ?: return
    // Made from the tap on, and shown once it is, so it never comes in blank.
    var made by remember(p) { mutableStateOf(false) }
    val on = path != null && wait.shown && made
    val shown = fade(on)
    val went = animateChrome(if (on) 1f else 0f)
    if (path == null && shown.value == 0f && went.value == 0f) {
        last[0] = null
        return
    }
    DisposableEffect(p) { onDispose { if (perches.waiting == p) perches.waiting = null } }
    val out = on || shown.value > 0f || went.value > 0f
    SideEffect { perches.waiting = p.takeIf { out } }
    val from = remember(p) { perches.at[p] }
    var at by remember(p) { mutableStateOf<Rect?>(null) }
    val now = said(m).takeIf { wait?.live == true }
    Box(Modifier.fillMaxSize().drawBehind { if (shown.value > 0f) drawRect(DS.Colour.ground, alpha = shown.value) }) {
        WaitingPocket(
            m, p, on, now?.share, saidLate(on, now), moveOf(saidLast(now)), { shown.value * went.value.coerceIn(0f, 1f).pow(LINE_AFTER) },
            Modifier.onGloballyPositioned {
                at = it.wholeInRoot()
                if (on) perches.middle = p to it.wholeInRoot()
            }.graphicsLayer {
                val end = at
                alpha = if (perches.taken == p || end == null || !out) 0f else if (from == null) shown.value else 1f
                if (from == null || end == null || end.isEmpty) return@graphicsLayer
                val left = 1f - went.value
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = lerp(1f, from.width / end.width, left)
                scaleY = scaleX
                translationX = (from.left - end.left) * left
                translationY = (from.top - end.top) * left
            },
        ) { made = true }
    }
}

/** Roll `path`'s pocket in the middle, its fan as the `share` read has opened it, and `step` under it, `shown` as they come. */
@Composable
private fun WaitingPocket(m: RollModel, path: String, waiting: Boolean, share: Float?, step: StepSaid?, move: MarkMove, shown: () -> Float, pocketed: Modifier, made: () -> Unit = {}) {
    val facts = pileFacts(m, path)
    // The roll's own negatives once their previews are kept, else blank prints.
    val prints = pileShown(m, path, cover(m, path), facts).prints.ifEmpty { List(PileStyle.unread) { PilePrint.Blank } }
    val s = DS.HomeStyle
    val opened = reading(waiting, share)
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = gutter()), contentAlignment = Alignment.Center) {
        val side = if (maxHeight < s.shortBelow) s.emptyPocketShort else s.emptyPocket
        val pocket = rollPocket(m, path, side)
        val ready = rememberPocketArt(pocket.recipe(with(LocalDensity.current) { side.roundToPx() }, LocalDensity.current.fontScale)) != null
        if (ready) SideEffect(made)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(if (pocketed == Modifier) Modifier.graphicsLayer { alpha = shown() } else pocketed) {
                Pocket(
                    prints, pocket.name, pocket.count, pocket.sticker, Modifier.width(side).clearAndSetSemantics {},
                    look = pocket.look, film = pocket.film, open = { opened.value },
                )
            }
            Spacer(Modifier.height(s.stillGap))
            StepWords(step, Modifier.graphicsLayer { alpha = shown() }, move = move)
        }
    }
}
