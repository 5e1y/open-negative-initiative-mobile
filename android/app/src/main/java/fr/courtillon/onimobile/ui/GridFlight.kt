package fr.courtillon.onimobile.ui

import androidx.activity.BackEventCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.flightHidden
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightTarget
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/** Grid → Home, read off the flight's one progress (draw phase only): what it alone measures. */
private object GridFlightStyle {
    /** The grid collapsing into its pile: this much of it left at the end of the way, gone by `gridGone`; Home in over
     *  `homeIn` from `homeFrom`, a fade-through with the tile in the air between them. */
    const val gridLeft = 0.35f
    const val gridGone = 0.2f
    const val homeFrom = 0.1f
    const val homeIn = 0.3f
}

/** The Home ↔ grid flight's progress for roll `key`, 0 to 1, if one flies that way (`out` leaving the pile). */
internal fun Flight.between(key: String, out: Boolean): Float? = aloft()?.takeIf { it.first == key && it.second == out }?.let { progress() }

/** The tile of the photo on the pile's top print: where the flight back to Home leaves from, unseen while it flies. */
@Composable
internal fun Modifier.gridArrival(m: RollModel, i: Int): Modifier {
    val flight = LocalFlight.current
    val key = flightKey(m.folder)
    return if (i == m.pileTop() && m.grid) this.flightTarget(key).flightHidden(flight, key) else this
}

/** The grid collapsing toward its roll's pile as its print flies back onto it, the swipe's or the flight's progress. */
@Composable
internal fun Modifier.gridCollapsing(m: RollModel): Modifier {
    val flight = LocalFlight.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (LocalMotion.current.reduced) return this
    return onGloballyPositioned { origin = it.positionInRoot() }.graphicsLayer {
        val key = flightKey(m.folder)
        val p = flight.between(key, out = false) ?: return@graphicsLayer
        val pile = flight.sources[key] ?: return@graphicsLayer
        if (size.width <= 0f || size.height <= 0f) return@graphicsLayer
        val c = pile.center - origin
        transformOrigin = TransformOrigin(c.x / size.width, c.y / size.height)
        val g = 1f - (1f - GridFlightStyle.gridLeft) * p
        scaleX = g
        scaleY = g
        alpha = 1f - (p / GridFlightStyle.gridGone).coerceIn(0f, 1f)
    }
}

/** Home over the grid as the roll's print flies back onto its pile, after the grid has gone. */
internal fun Flight.homeOverGrid(m: RollModel): Float =
    if (!m.grid) 0f else between(flightKey(m.folder), out = false)?.let { ((it - GridFlightStyle.homeFrom) / GridFlightStyle.homeIn).coerceIn(0f, 1f) } ?: 0f

/** The pile's top photo's tile on the grid, its rect and picture (as it left the editor, else its preview, else the tile): what flies back to the pile. */
private fun Flight.tileLeaving(m: RollModel): Triple<String, Rect, androidx.compose.ui.graphics.ImageBitmap>? {
    val key = flightKey(m.folder)
    // The pile's own top photo goes back onto it, so the pile keeps its face (owner, r31).
    val i = m.pileTop() ?: return null
    if (m.roll?.prepared?.getOrNull(i) != true || !able()) return null
    // Out of the grid's sight its tile is reckoned on the grid's pitch, brought to the nearest edge in sight.
    val at = target(key) ?: reckon?.invoke(key) ?: return null
    val picture = m.leftEditor[i] ?: m.tiles[i] ?: return null
    return Triple(key, at, picture)
}

/** The grid's Back: its open photo's tile flies onto its pile's top print as Home comes; with none to fly, Home at once. */
internal fun Flight.gridBack(m: RollModel) {
    ask()
    tileLeaving(m)?.let { (key, at, picture) -> back(key, picture, at) }
    m.home()
}

/**
 * The grid's back swipe: the tile held and scrubbed toward its pile as the grid collapses after it and Home comes;
 * let go, it flies on, cancelled, it springs back.
 */
internal suspend fun Flight.gridSwipe(m: RollModel, progress: Flow<BackEventCompat>) {
    var held = false
    var first = true
    try {
        progress.collect {
            if (first) held = tileLeaving(m)?.let { (key, at, picture) -> peek(key, picture, at, ask()) } == true
            first = false
            if (held) scrub(it.progress)
        }
        if (held && release() && m.step == Step.EDITOR) m.home() else if (m.step == Step.EDITOR) gridBack(m)
    } catch (e: CancellationException) {
        if (held) recall()
        throw e
    }
}
