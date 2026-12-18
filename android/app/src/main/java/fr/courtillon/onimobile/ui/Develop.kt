package fr.courtillon.onimobile.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import fr.courtillon.onimobile.ds.CoverDevelopStyle
import fr.courtillon.onimobile.roll.COVER_TILES
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The colour matrix `t` of the way from a negative to its print: at 0 each channel is `m · (255 − c)`, `m` the film's
 * orange mask (none for black and white), at 1 the photo itself.
 */
fun developMatrix(t: Float, mask: FloatArray?): FloatArray {
    val values = FloatArray(20)
    for (c in 0..2) {
        val m = mask?.let { 1f - CoverDevelopStyle.maskStrength * (1f - it[c]) } ?: 1f
        values[c * 5 + c] = -m + (1f + m) * t
        values[c * 5 + 4] = 255f * m * (1f - t)
    }
    values[18] = 1f
    return values
}

/** A cover's clock before it begins, in ms: its tiles still unseen over the bare film. */
private const val IDLE = -1f

/** A cover's clock as its last tile is a print. */
private val SPAN = (CoverDevelopStyle.ms + (COVER_TILES - 1) * CoverDevelopStyle.tileStagger).toFloat()

/** Until then the bare film still shows through a tile coming up. */
private val WET = ((COVER_TILES - 1) * CoverDevelopStyle.tileStagger + CoverDevelopStyle.fadeMs).toFloat()

/** How far tile `k` is from negative to print, `clock` ms after its cover began. */
internal fun shareAt(clock: Float, k: Int): Float =
    EaseOutCubic.transform(((clock - k * CoverDevelopStyle.tileStagger) / CoverDevelopStyle.ms).coerceIn(0f, 1f))

/** A cover's tiles on their way from negatives to prints, by its `clock` in ms; `held` stops every tile there for a shot. */
@Stable
internal class Developing(private val mask: FloatArray?, private val held: Float? = null, private val clock: () -> Float) {
    private fun share(k: Int): Float = held ?: shareAt(clock(), k)

    /** Tile `k` comes up from the bare film as its develop begins. */
    fun alpha(k: Int): Float = if (held != null) 1f else ((clock() - k * CoverDevelopStyle.tileStagger) / CoverDevelopStyle.fadeMs).coerceIn(0f, 1f)

    /** Tile `k`'s colours for now, none once it is a print. */
    fun filter(k: Int): ColorFilter? = share(k).let { if (it >= 1f) null else ColorFilter.colorMatrix(ColorMatrix(developMatrix(it, mask))) }

    /** Whether the bare film still shows under a tile. */
    val wet: Boolean get() = held == null && clock() < WET

    companion object {
        /** A cover that is its prints, with nothing to play. */
        val Printed = Developing(null, 1f) { SPAN }
    }
}

/** One session's developing tray: the covers in it now, and the step their starts keep. */
class Tray {
    private val running = mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>()
    private var next = 0L

    /** How long a cover beginning at `now` waits, in ms: a step after the one before it, never past the cap. */
    fun wait(now: Long): Int {
        val at = maxOf(now, next).coerceAtMost(now + CoverDevelopStyle.cardStaggerCap)
        next = at + CoverDevelopStyle.cardStagger
        return (at - now).toInt()
    }

    internal fun began(path: String, clock: Animatable<Float, AnimationVector1D>) {
        running[path] = clock
    }

    internal fun ended(path: String) {
        running -= path
    }

    /** How far `path`'s first tile is from negative to print: the light its halo may give, none round a negative. */
    internal fun lit(path: String, developed: Set<String>): Float =
        running[path]?.let { shareAt(it.value, 0) } ?: if (path in developed) 1f else 0f
}

/** A shot's hold on Home's covers: their tiles given whole, no file read, every tile `t` of the way to its print. */
internal class Still(val t: Float, val tiles: (String) -> List<ImageBitmap>)

internal val LocalStill = staticCompositionLocalOf<Still?> { null }

/**
 * Roll `path`'s cover laid by `mosaic`, developing in the first time the session shows its tiles and never again;
 * tiles written anew by an edit rise over the ones shown. A cover that does not `develops` is its prints at once.
 */
@Composable
internal fun Developed(
    m: RollModel,
    path: String,
    tiles: List<ImageBitmap>,
    modifier: Modifier,
    develops: Boolean = true,
    mosaic: @Composable (tiles: List<ImageBitmap>, modifier: Modifier, develop: Developing) -> Unit,
) {
    val light = halo(m, path)
    val mask = CoverDevelopStyle.mask.takeUnless { light?.monochrome == true }
    val still = LocalStill.current
    if (still != null) {
        mosaic(still.tiles(path), modifier, remember(still, mask) { Developing(mask, still.t) { SPAN } })
        return
    }
    var top by remember(path) { mutableStateOf(tiles) }
    var under by remember(path) { mutableStateOf(emptyList<ImageBitmap>()) }
    val rise = remember(path) { Animatable(1f) }
    LaunchedEffect(path, tiles) {
        if (tiles === top) return@LaunchedEffect
        // The first tiles are the develop's to bring up: only a print already shown gives way to another.
        if (top.isNotEmpty() && tiles.isNotEmpty()) {
            under = top
            rise.snapTo(0f)
        }
        top = tiles
        rise.animateTo(1f, tween(CoverDevelopStyle.swapMs))
        under = emptyList()
    }
    val clock = remember(path) { Animatable(if (path in m.developed) SPAN else IDLE) }
    // A black and white roll is known by its light: the develop waits for it, so no mask is laid then lifted.
    val ready by rememberUpdatedState(top.isNotEmpty() && (light != null || !develops))
    LaunchedEffect(path, develops) {
        if (path in m.developed) return@LaunchedEffect
        snapshotFlow { ready }.first { it }
        // Marked as it begins, so scrolling away and back never plays it again; a cover shown as it is has been seen too.
        m.developed += path
        if (!develops) return@LaunchedEffect
        val wait = m.tray.wait(SystemClock.uptimeMillis())
        m.tray.began(path, clock)
        try {
            clock.snapTo(-wait.toFloat())
            clock.animateTo(SPAN, tween((SPAN + wait).toInt(), easing = LinearEasing))
        } finally {
            m.tray.ended(path)
            withContext(NonCancellable) { clock.snapTo(SPAN) }
        }
    }
    val develop = if (develops) remember(path, mask) { Developing(mask) { clock.value } } else Developing.Printed
    Box(modifier) {
        if (under.isNotEmpty()) mosaic(under, Modifier.fillMaxSize(), Developing.Printed)
        mosaic(top, Modifier.fillMaxSize().graphicsLayer { alpha = rise.value }, develop)
    }
}
