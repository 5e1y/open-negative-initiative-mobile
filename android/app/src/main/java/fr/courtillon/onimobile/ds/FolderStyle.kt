package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/** The folder chooser: a folder's row, its first photos fanned at its start, and a disk that is gone. */
object FolderStyle {
    /** Over the title and under what it says of the folder, clear of the sheet's handle and of the disks' names. */
    val headAir = DS.Space.s
    /** A row's fan: its prints square, each `step` past the one over it, the first on top at the start. */
    val print = 48.dp
    val step = DS.Space.sm
    /** The room round the prints their lean turns in. */
    val lean = DS.Space.xs
    val leans = listOf(-5f, 2f, 8f)
    val fan = print + step * (leans.size - 1) + lean * 2
    val tall = print + lean * 2
    /** A folder that holds only folders: its glyph on a square of the prints' size. */
    val glyph = DS.Touch.glyph
    val glyphCorner = DS.Corner.well
    val row = Arrangement.spacedBy(DS.Space.sm)
    val rowPad = DS.Space.s
    /** Under the last row, over the sheet's keys, and between those keys where one stands over the other. */
    val end = DS.Rhythm.content
    val keyGap = DS.Rhythm.keys
    /** From the last folder to the first photo under it, where a folder holds both. */
    val between = DS.Rhythm.label
    /** The tiles no print flies to come one after the other, this far apart, the last of a screen no later than `comeMost`. */
    const val comeMs = 18L
    const val comeMost = 260L
    /** On its side, the disks' names beside the title, as wide as this. */
    val disksMost = 260.dp
    /** A disk gone, or a folder with nothing to open: its glyph, its words' widest, the air over them. */
    val said = 40.dp
    val saidMost = 300.dp
    val saidOver = DS.Space.xxl
}

/**
 * The prints two folders share, carried from one to the other: a row's fan spreads into its folder's first tiles, and
 * gathers back onto its row. Each print notes where it lies; as a folder is left, those places are where the next start.
 */
class PrintTrip {
    internal val places = HashMap<String, Rect>()
    internal var from: Map<String, Rect> = emptyMap()

    /** The folder in sight is left: its prints' places kept. */
    fun leave() {
        from = places.toMap()
        places.clear()
    }

    /** The next folder is laid: a print scrolled into sight later comes from nowhere. */
    fun landed() {
        from = emptyMap()
    }
}

/**
 * The print of the photo at `path`, the `i`th, flying on CHROME from where `trip` last saw it, over its neighbours; one it
 * never saw fades in after those before it. There at once with motion reduced, or scrolled into sight later.
 */
fun Modifier.travels(trip: PrintTrip, path: String, i: Int): Modifier = composed {
    val reduced = LocalMotion.current.reduced
    val start = remember(trip, path) { trip.from[path].takeIf { !reduced } }
    if (start == null) {
        val come = remember(trip, path) { motionShare(if (trip.from.isEmpty() || reduced) 1f else 0f) }
        LaunchedEffect(come) {
            if (come.value == 1f) return@LaunchedEffect
            delay((i * FolderStyle.comeMs).coerceAtMost(FolderStyle.comeMost))
            come.fadeOn(1f)
        }
        return@composed onGloballyPositioned { trip.places[path] = Rect(it.positionInRoot(), it.size.toSize()) }.graphicsLayer { alpha = come.value }
    }
    var at by remember { mutableStateOf<Rect?>(null) }
    val share = remember { motionShare(0f) }
    LaunchedEffect(share) { share.settleOn(1f) }
    zIndex(if (share.value < 1f) 1f else 0f)
        .onGloballyPositioned { c -> Rect(c.positionInRoot(), c.size.toSize()).let { at = it; trip.places[path] = it } }
        .graphicsLayer {
            val end = at
            if (end == null || end.isEmpty) {
                alpha = 0f
                return@graphicsLayer
            }
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = lerp(start.width / end.width, 1f, share.value)
            scaleY = lerp(start.height / end.height, 1f, share.value)
            translationX = lerp(start.left - end.left, 0f, share.value)
            translationY = lerp(start.top - end.top, 0f, share.value)
        }
}
