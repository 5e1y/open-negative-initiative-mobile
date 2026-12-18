package fr.courtillon.onimobile.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.timed
import fr.courtillon.onimobile.ds.styled
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.springTo
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.NoticeCapsule
import fr.courtillon.onimobile.ds.OrientStyle
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.roll.Offer
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Turn
import fr.courtillon.onimobile.roll.Wave
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What an offer says at each of its three moments: offered, taken, taken back. */
private enum class OrientSaid { OFFER, DONE, UNDONE }

private fun said(o: Offer) = when {
    o.undone != null -> OrientSaid.UNDONE
    o.turned != null -> OrientSaid.DONE
    else -> OrientSaid.OFFER
}

/**
 * The roll's orientation in the notice's place: the open photo's offered to the others, Apply at its end;
 * then how many photos it turned, Undo at its end; then what Undo took back. A commit is felt as the roll turns.
 */
@Composable
internal fun OrientNotice(m: RollModel, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    // The value it starts on is skipped, so a screen laid again never replays a turn already felt.
    LaunchedEffect(m, haptics) { snapshotFlow { m.offer?.turned }.drop(1).filterNotNull().collect { haptics.commit() } }
    val still = reducedMotion()
    val (slide, exit) = with(LocalDensity.current) { DS.NoticeStyle.slide.roundToPx() to DS.NoticeStyle.exit.roundToPx() }
    AnimatedContent(
        m.offer,
        modifier,
        transitionSpec = {
            val ms = if (targetState == null) DS.NoticeStyle.exitMs else DS.NoticeStyle.swapMs
            val enter = if (still) fadeIn(Motion.timed(ms, false))
            else slideInVertically(Motion.styled(OrientStyle.damping, OrientStyle.stiffness)) { slide } + fadeIn(Motion.timed(DS.Motion.fadeInMs, false))
            val leave = if (still) fadeOut(Motion.timed(ms, false)) else slideOutVertically(Motion.timed(ms, false)) { exit } + fadeOut(Motion.timed(ms, false))
            (enter togetherWith leave).using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.BottomCenter,
        label = "orient",
        // One capsule for each moment: an offer following a new turn stays in place.
        contentKey = { it?.let(::said) },
    ) { o ->
        if (o == null) return@AnimatedContent Box(Modifier)
        // The glyph lies as the open photo does, so the capsule shows the orientation it offers.
        val glyph = remember(o.turns, o.mirrored) { Icons.rotate.laid(Turn.between(0, false, o.turns, o.mirrored)) }
        // OrientSaid anew, the same words begin their life again.
        key(o.serial) {
            when (said(o)) {
                OrientSaid.OFFER -> NoticeCapsule(
                    pluralStringResource(R.plurals.orient_offer, o.apart, o.apart), glyph, stringResource(R.string.orient_apply),
                    { m.orientRoll() }, { m.dismiss(o) },
                )
                OrientSaid.DONE -> NoticeCapsule(
                    pluralStringResource(R.plurals.orient_done, o.turned ?: 0, o.turned ?: 0), glyph, stringResource(R.string.undo),
                    { m.unorient() }, { m.dismiss(o) },
                    life = OrientStyle.doneMs,
                )
                OrientSaid.UNDONE -> NoticeCapsule(stringResource(R.string.orient_undone, o.undone.orEmpty()), Icons.undo, null, {}, { m.dismiss(o) })
            }
        }
    }
}

/** The glyph flipped left to right if `by` says so, then turned its degrees about its centre. */
private fun ImageVector.laid(by: Turn): ImageVector =
    ImageVector.Builder(name, defaultWidth, defaultHeight, viewportWidth, viewportHeight, tintColor, tintBlendMode, autoMirror).apply {
        addGroup(rotate = by.degrees, pivotX = viewportWidth / 2, pivotY = viewportHeight / 2, scaleX = if (by.flipped) -1f else 1f)
        copy(root)
        clearGroup()
    }.build()

private fun ImageVector.Builder.copy(group: VectorGroup) {
    for (node in group) when (node) {
        is VectorPath -> addPath(
            node.pathData, node.pathFillType, node.name, node.fill, node.fillAlpha, node.stroke, node.strokeAlpha, node.strokeLineWidth,
            node.strokeLineCap, node.strokeLineJoin, node.strokeLineMiter, node.trimPathStart, node.trimPathEnd, node.trimPathOffset,
        )
        is VectorGroup -> {
            addGroup(node.name, node.rotation, node.pivotX, node.pivotY, node.scaleX, node.scaleY, node.translationX, node.translationY, node.clipPathData)
            copy(node)
            clearGroup()
        }
    }
}

/**
 * Strip tile `i` through the roll's turn: its old bitmap turns in its cell, each tile a moment after the one before it
 * from the `first` in view, and the fresh one crosses over it once drawn, cut to the cell. Out of a turn, `steady`.
 */
@Composable
internal fun Turning(m: RollModel, i: Int, tile: ImageBitmap, first: () -> Int, modifier: Modifier = Modifier, steady: @Composable () -> Unit) {
    // The wave already played as this cell came into view is not its own to play.
    val came = remember { m.wave?.serial }
    var held by remember { mutableStateOf<Wave?>(null) }
    val turn = remember { motionShare(0f) }
    val cross = remember { motionShare(0f) }
    val still = reducedMotion()
    // A wave let go by the model plays on to its end here: only a later one takes its place.
    LaunchedEffect(m, i) {
        snapshotFlow { m.wave }.filterNotNull().filter { it.serial != came }.collectLatest { wave ->
            held = null
            val old = wave.old[i] ?: return@collectLatest
            turn.snapTo(0f)
            cross.snapTo(0f)
            held = wave
            val turned = wave.by != null && !still
            if (turned) {
                delay(max(0, i - first()) * OrientStyle.staggerMs)
                turn.springTo(1f, OrientStyle.damping, OrientStyle.stiffness, still)
            }
            snapshotFlow { m.tiles[i] }.first { it !== old }
            cross.easeTo(1f, if (turned) OrientStyle.handoverMs else OrientStyle.stillMs, still)
            held = null
        }
    }
    val old = held?.old?.get(i)
    if (old == null) return steady()
    val by = held?.by?.takeIf { !still }
    Box(modifier.fillMaxSize()) {
        Image(
            old,
            null,
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f - cross.value
                if (by == null) return@graphicsLayer
                val at = turn.value
                // Lying on its side, the photo is scaled to fit the same cell.
                val upright = min(size.width / old.width, size.height / old.height)
                val sideways = min(size.width / old.height, size.height / old.width)
                val fit = if (abs(by.degrees) == OrientStyle.quarter) 1f + (sideways / upright - 1f) * at else 1f
                rotationZ = by.degrees * at
                scaleX = fit * if (by.flipped) 1f - 2f * at else 1f
                scaleY = fit
            },
            contentScale = ContentScale.Fit,
        )
        if (tile !== old) Image(tile, null, Modifier.fillMaxSize().graphicsLayer { alpha = cross.value }, contentScale = ContentScale.Crop)
    }
}
