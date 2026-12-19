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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import fr.courtillon.onimobile.ds.DS

/** Home ↔ grid, all of it read off the flight's one progress (draw phase only): what it alone measures. */
private object GridFlightStyle {
    /** Tiles further than this many cells from the landing one arrive with the last ring. */
    const val reach = 4
    /** The progress at which the landing tile starts, and what each cell further waits on top. */
    const val firstRing = 0.2f
    const val ringStep = 0.1f
    /** The share of the progress a tile takes to arrive, from this scale to whole. */
    const val arrive = 0.35f
    const val tileFrom = 0.92f
    /** Home sinking back as the grid comes: this much smaller once the print has landed, gone by `homeGone`. */
    const val homeDepth = 0.06f
    const val homeGone = 0.55f
    /** The pile's other prints spreading out as its top one leaves, gone by `pileGone`. */
    const val pileSpread = 0.14f
    const val pileGone = 0.45f
    /** The grid collapsing into its pile: this much of it left at the end of the way, gone by `gridGone`; Home in over
     *  `homeIn` from `homeFrom`, a fade-through with the tile in the air between them. */
    const val gridLeft = 0.35f
    const val gridGone = 0.2f
    const val homeFrom = 0.1f
    const val homeIn = 0.3f
}

/** The Home ↔ grid flight's progress for roll `key`, 0 to 1, if one flies that way (`out` leaving the pile). */
private fun Flight.between(key: String, out: Boolean): Float? = aloft()?.takeIf { it.first == key && it.second == out }?.let { progress() }

/** A grid tile's place, the landing one's, and the grid's column count: how far it lies, in rings of cells. */
internal class Cell(val at: Int, val landing: Int, val columns: Int) {
    /** How far this cell lies from the landing one, in cells and straight, so the tiles arrive as one round wave. */
    val ring: Float get() {
        if (landing < 0 || columns <= 0) return 0f
        val rows = (at / columns - landing / columns).toFloat()
        val cols = (at % columns - landing % columns).toFloat()
        return min(GridFlightStyle.reach.toFloat(), kotlin.math.hypot(rows, cols))
    }
}

/**
 * A grid tile as the roll arrives from Home: the landing one is where the print lands, unseen while it flies; the rest
 * come ring by ring outward, fading and growing to whole, all read off the flight's one progress.
 */
@Composable
internal fun Modifier.gridArrival(m: RollModel, i: Int, cell: Cell): Modifier {
    val flight = LocalFlight.current
    val key = flightKey(m.folder)
    if (i == m.photo?.index?.toInt() && m.grid) return this.flightTarget(key).flightHidden(flight, key)
    val s = GridFlightStyle
    val start = s.firstRing + s.ringStep * cell.ring
    val drift = DS.Space.s
    return graphicsLayer {
        // A print under the pile's top one flies to this place: it stands for the tile until it lands.
        if (flight.awaitedPlace(key, i)) {
            alpha = 0f
            return@graphicsLayer
        }
        val p = flight.between(key, out = true) ?: return@graphicsLayer
        val k = ((p - start) / s.arrive).coerceIn(0f, 1f)
        alpha = k
        val g = s.tileFrom + (1f - s.tileFrom) * k
        scaleX = g
        scaleY = g
        translationY = drift.toPx() * (1f - k)
    }
}

/** Home sinking back, slightly smaller and fading, as a roll's print leaves it for the grid. */
@Composable
internal fun Modifier.homeDepth(): Modifier {
    val flight = LocalFlight.current
    if (LocalMotion.current.reduced) return this
    return graphicsLayer {
        val p = flight.aloft()?.takeIf { it.second }?.let { flight.progress() } ?: return@graphicsLayer
        val s = GridFlightStyle
        val d = 1f - s.homeDepth * p
        scaleX = d
        scaleY = d
        alpha = 1f - (p / s.homeGone).coerceIn(0f, 1f)
    }
}

/** A pile's other prints spreading out and fading as its top print leaves for the grid. */
@Composable
internal fun Modifier.pileDispersing(key: String): Modifier {
    val flight = LocalFlight.current
    return graphicsLayer {
        val p = flight.between(key, out = true) ?: return@graphicsLayer
        val s = GridFlightStyle
        val g = 1f + s.pileSpread * p
        scaleX = g
        scaleY = g
        alpha = 1f - (p / s.pileGone).coerceIn(0f, 1f)
    }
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

/** The open photo's tile on the grid, its rect and picture (as it left the editor, else its preview, else the tile): what flies back to the pile. */
private fun Flight.tileLeaving(m: RollModel): Triple<String, Rect, androidx.compose.ui.graphics.ImageBitmap>? {
    val key = flightKey(m.folder)
    val i = m.photo?.index?.toInt() ?: return null
    if (m.roll?.prepared?.getOrNull(i) != true || !able()) return null
    val at = target(key) ?: return null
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
