package fr.courtillon.onimobile.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FilmStepStyle
import fr.courtillon.onimobile.ds.FrameFormatStyle
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.clearsCutout
import fr.courtillon.onimobile.ds.fade
import kotlin.math.min
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat

/** What the row offers, in its order: left to the scans first, then from the most common to the rarest. */
private val FORMATS = listOf(null) + FilmFormat.values()

/** A format's name, none being the one its scans tell. */
internal fun formatName(f: FilmFormat?): Int = when (f) {
    null -> R.string.frame_auto
    FilmFormat.FULL -> R.string.frame_full
    FilmFormat.HALF -> R.string.frame_half
    FilmFormat.SIX_FOUR_FIVE -> R.string.frame_six_four_five
    FilmFormat.SIX_SIX -> R.string.frame_six_six
    FilmFormat.SIX_SEVEN -> R.string.frame_six_seven
    FilmFormat.SIX_NINE -> R.string.frame_six_nine
    FilmFormat.PANORAMIC -> R.string.frame_panoramic
}

/**
 * The frame the roll's photos hold, on the canisters' own cells (owner, 2026-12-24), in a row that slides: Auto stands
 * taken, the formats after it for scans that fool it, each a piece of `film`.
 */
@Composable
internal fun FormatRow(chosen: FilmFormat?, film: Film, modifier: Modifier = Modifier, pick: (FilmFormat?) -> Unit) {
    val s = FrameFormatStyle
    val said = stringResource(R.string.a11y_frame_format)
    BoxWithConstraints(modifier.fillMaxWidth().clearsCutout().padding(vertical = s.over)) {
        val card = FilmStepStyle.card(maxWidth)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = s.side).selectableGroup().semantics {
                contentDescription = said
                collectionInfo = CollectionInfo(1, FORMATS.size)
            },
        ) {
            FORMATS.forEachIndexed { i, f -> key(f) { FormatCell(f, film, i, f == chosen, card) { pick(f) } } }
        }
    }
}

/** One format on a canister's cell, brought whole into the row once taken. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FormatCell(format: FilmFormat?, film: Film, i: Int, taken: Boolean, wide: Dp, picked: () -> Unit) {
    val haptics = LocalHaptics.current
    val place = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    // Brought in with the row's end beside it: the last one never stands against the screen's edge.
    LaunchedEffect(taken) { if (taken) place.bringIntoView(with(density) { Rect(-FrameFormatStyle.side.toPx(), 0f, (wide + FrameFormatStyle.side).toPx(), 1f) }) }
    val name = stringResource(formatName(format))
    // Too long for its card at a large type, a name breaks after its hyphen or between two syllables.
    val broken = remember(name) { hyphenated(name).replace("-", "-\u200B") }
    PickCell(
        broken, if (format == null) stringResource(R.string.a11y_frame_auto) else name, taken,
        Modifier.bringIntoViewRequester(place).width(wide).semantics { collectionItemInfo = CollectionItemInfo(0, 1, i, 1) },
        FilmStepStyle.lines,
        picked = {
            if (!taken) haptics.tick()
            picked()
        },
    ) { held ->
        val lit = fade(taken)
        Spacer(
            Modifier.size(FrameFormatStyle.room).graphicsLayer { scaleX = held(); scaleY = held() }
                .drawWithCache { if (format == null) finder { lerp(DS.Colour.ink2, DS.Colour.ink, lit.value) } else piece(FrameFormatStyle.piece(format), FrameFormatStyle.inks(film)) },
        )
    }
}

/** A finder's four corners, for the frames the scans are to tell. */
private fun CacheDrawScope.finder(ink: () -> Color): DrawResult {
    val s = FrameFormatStyle
    val whole = Size(s.finder.width * density, s.finder.height * density)
    val box = Rect(Offset((size.width - whole.width) / 2, (size.height - whole.height) / 2), whole)
    val (arm, round) = s.finderArm.toPx() to s.finderCorner.toPx()
    val path = Path()
    for ((x, right) in listOf(box.left to 1f, box.right to -1f)) for ((y, down) in listOf(box.top to 1f, box.bottom to -1f)) {
        path.moveTo(x, y + down * arm)
        path.lineTo(x, y + down * round)
        path.quadraticBezierTo(x, y, x + right * round, y)
        path.lineTo(x + right * arm, y)
    }
    val stroke = Stroke(s.finderStroke.toPx(), cap = StrokeCap.Round)
    return onDrawBehind { drawPath(path, ink(), style = stroke) }
}

/** `p` in the middle of the box, its perforations cut through, one scene in each of its frames. */
private fun CacheDrawScope.piece(p: FrameFormatStyle.Piece, inks: FrameFormatStyle.Inks): DrawResult {
    val s = FrameFormatStyle
    val mm = min(s.wide.toPx() / p.long, s.tall.toPx() / p.film)
    val whole = Size((p.long * mm).roundToInt().toFloat(), (p.film * mm).roundToInt().toFloat())
    val at = Offset(((size.width - whole.width) / 2).roundToInt().toFloat(), ((size.height - whole.height) / 2).roundToInt().toFloat())
    val film = Path().apply {
        fillType = PathFillType.EvenOdd
        addRoundRect(RoundRect(Rect(at, whole), CornerRadius(s.corner.toPx())))
        if (!p.perforated) return@apply
        val holes = (p.long / s.pitch).roundToInt()
        val (wide, high) = s.hole.width * mm to s.hole.height * mm
        repeat(holes) { i ->
            val x = at.x + (i + 0.5f) * whole.width / holes - wide / 2
            for (y in listOf(at.y + s.holeEdge * mm, at.y + whole.height - s.holeEdge * mm - high)) {
                addRoundRect(RoundRect(Rect(Offset(x, y), Size(wide, high)), CornerRadius(s.holeCorner.toPx())))
            }
        }
    }
    val frames = List(p.frames) { i ->
        Rect(Offset(at.x + (s.gap / 2 + i * (p.frame.width + s.gap)) * mm, at.y + (whole.height - p.frame.height * mm) / 2), p.frame * mm)
    }
    val base = Brush.linearGradient(listOf(inks.lit, inks.base), at, at + Offset(whole.width, whole.height))
    val scenes = frames.map { f -> f to s.ridges.map { ridge(it, f) } }
    return onDrawBehind {
        drawPath(film, base)
        for ((f, ridges) in scenes) clipRect(f.left, f.top, f.right, f.bottom) {
            drawRect(Brush.verticalGradient(listOf(inks.sky, inks.horizon), f.top, f.center.y), f.topLeft, f.size)
            ridges.forEachIndexed { i, r -> drawPath(r, inks.ridges[i]) }
        }
    }
}

/** The ground under a ridge's `line`, a smooth curve through its points, as `frame` shows the middle of the scene. */
private fun ridge(line: FloatArray, frame: Rect) = Path().apply {
    val wide = frame.height * FrameFormatStyle.scene
    val left = frame.center.x - wide / 2
    val step = wide / (line.size - 1)
    val y = line.map { frame.top + it * frame.height }
    moveTo(left, y[0])
    for (i in 1 until line.size) {
        val x = left + i * step
        cubicTo(x - step / 2, y[i - 1], x - step / 2, y[i], x, y[i])
    }
    lineTo(left + wide, frame.bottom)
    lineTo(left, frame.bottom)
    close()
}
