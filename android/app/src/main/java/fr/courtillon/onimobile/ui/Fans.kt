package fr.courtillon.onimobile.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import fr.courtillon.onimobile.ds.Curve
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.PocketLayout
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.Share
import fr.courtillon.onimobile.ds.animateChrome
import fr.courtillon.onimobile.ds.easeTo
import fr.courtillon.onimobile.ds.motionShare
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.Tilt
import fr.courtillon.onimobile.ds.pocketOpen
import fr.courtillon.onimobile.ds.reducedMotion
import fr.courtillon.onimobile.ds.swing
import kotlinx.coroutines.delay

/**
 * How Home's pockets stand as their list scrolls: each fan opens as its pocket nears the screen's middle, and every
 * print leans together with the scroll's speed. Read as they are drawn, so a scroll recomposes none.
 */
@Stable
internal class Fans(private val grid: LazyGridState, private val across: Boolean, private val still: Boolean, private val shot: Boolean, private val seen: MutableSet<String>) {
    var sway by mutableFloatStateOf(0f)
        private set

    /** Home's first sight of its rolls: they open one after the other, until `follow` has seen them out. */
    private var first = seen.isEmpty()

    /** How open roll `path`'s fan is where it lies now; whole and still when motion is reduced on a list held upright. */
    fun open(path: String): Float {
        val s = PocketStyle
        val info = grid.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == path } ?: return 1f
        if (still) return 1f
        return if (across) {
            val at = item.offset.x - info.viewportStartOffset + item.size.width / 2f
            pocketOpen(at / info.viewportSize.width.coerceAtLeast(1), s.nearAcross, s.plateauAcross, s.fallAcross)
        } else {
            val at = item.offset.y - info.viewportStartOffset + item.size.height / 2f
            pocketOpen(at / info.viewportSize.height.coerceAtLeast(1), s.near, s.plateau, s.fall)
        }
    }

    /**
     * How the eye sees roll `path`'s pocket where it lies: from above near the head, more from its foot near the screen's,
     * as pockets on a table would; all alike and still when motion is reduced, or in a row across.
     */
    fun tilt(path: String): Tilt {
        val info = grid.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == path }
        if (still || across || item == null) return Tilt()
        val at = (item.offset.y - info.viewportStartOffset + item.size.height / 2f) / info.viewportSize.height.coerceAtLeast(1)
        return Tilt(PocketStyle.rest - PocketStyle.restReach * (at - 0.5f).coerceIn(-0.7f, 0.7f))
    }

    /** Roll `path`, the `i`th, coming in sight: how long it waits before its fan opens, or none when it was seen before. */
    fun coming(path: String, i: Int): Long? {
        if (!seen.add(path) || still || shot) return null
        return if (first) i * PocketStyle.enterLagMs.toLong() else 0L
    }

    /** The first rolls are in sight: the ones a scroll brings after them wait for no other. */
    suspend fun greet() {
        delay(PocketStyle.enterMs.toLong())
        first = false
    }

    /** The prints led by the scroll for as long as Home shows, on a spring that never passes its place. */
    suspend fun follow(density: Float) {
        if (still) return
        snapshotFlow { grid.isScrollInProgress }.collect { moving ->
            if (!moving) return@collect
            var was = place()
            swing(PocketStyle.swayStiffness, PocketStyle.swayDamping, sway, { dt ->
                val moved = was?.let { (i, at) -> grid.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }?.let { at - along(it.offset.x, it.offset.y) } } ?: 0
                was = place()
                if (!grid.isScrollInProgress) null
                else if (dt <= 0f) 0f
                else (moved / density / dt * PocketStyle.swayTake).coerceIn(-PocketStyle.swayMost, PocketStyle.swayMost)
            }) { sway = it }
        }
    }

    private fun along(x: Int, y: Int) = if (across) x else y

    /** The first thing in sight and where it lies: how far the list has gone since is read off it. */
    private fun place(): Pair<Int, Int>? = grid.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.index to along(it.offset.x, it.offset.y) }
}

@Composable
internal fun rememberFans(home: HomeState, across: Boolean): Fans {
    // A shot draws one frame: its pockets stand open where they lie, none on its way.
    val shot = LocalInspectionMode.current
    val reduced = reducedMotion()
    val fans = remember(home, across, reduced) { Fans(home.rolls, across, reduced, shot, home.seen) }
    val density = LocalDensity.current.density
    LaunchedEffect(fans) { fans.greet() }
    LaunchedEffect(fans, density) { fans.follow(density) }
    return fans
}

/** How far roll `path`'s pocket has come in the first time it is seen, 0 to 1; whole at once under a photo flying home. */
@Composable
internal fun entrance(fans: Fans, path: String, i: Int): Share {
    val flight = LocalFlight.current
    val lag = remember(path) { fans.coming(path, i).takeIf { flight.phase == Flight.Phase.IDLE } }
    val share = remember(path) { motionShare(if (lag == null) 1f else 0f) }
    // The app's opening brings the fans out itself.
    val opened = LocalOverture.current?.active == true
    LaunchedEffect(share, opened) {
        if (opened) share.snapTo(1f)
        if (lag == null || share.value == 1f) return@LaunchedEffect
        delay(lag)
        share.easeTo(1f, PocketStyle.enterMs, reduced = false, Curve.DECELERATE)
    }
    return share
}

/** The print under the finger sliding across a pocket's fan, and how far each one of `n` is lifted. */
@Stable
internal class Leafing {
    var held by mutableIntStateOf(-1)
}

/** How far each of `n` prints stands lifted, the one held up on CHROME and set down on it. */
@Composable
internal fun lifts(leafing: Leafing, n: Int): List<State<Float>> = List(n) { animateChrome(if (leafing.held == it) 1f else 0f) }

/**
 * A finger sliding across the prints takes them up one after the other, a tick at each, and lets go with nothing opened;
 * it starts on the prints, over the pocket's edge, so a swipe on the pocket still turns Home's page.
 */
@Composable
internal fun Modifier.leafed(leafing: Leafing, n: Int, shape: PocketShape, enabled: Boolean): Modifier {
    val haptics = LocalHaptics.current
    if (!enabled || n < 2) return this
    return pointerInput(leafing, n, shape) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val laid = PocketLayout(size.width.toFloat(), shape)
            if (down.position.y > laid.slit) return@awaitEachGesture
            fun at(x: Float) {
                val k = laid.under(x, n)
                if (k == leafing.held) return
                leafing.held = k
                haptics.tick()
            }
            try {
                val slid = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                at(slid.position.x)
                horizontalDrag(slid.id) {
                    at(it.position.x)
                    it.consume()
                }
            } finally {
                leafing.held = -1
            }
        }
    }
}
