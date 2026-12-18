package fr.courtillon.onimobile.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.viewModelScope
import fr.courtillon.onimobile.ds.Corners
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.FlightMotion
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightSource
import fr.courtillon.onimobile.ds.flightTarget
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.coverOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * The app's one flight, held at its root: the cover tapped leaves as its roll opens on the photo it shows, and any
 * other end of that open, a refusal or another photo, leaves the screens to change as they always do.
 */
@Composable
fun ProvideFlight(m: RollModel, content: @Composable () -> Unit) {
    val flight = remember { Flight() }
    flight.scope = rememberCoroutineScope()
    LaunchedEffect(flight.armed != null, m.step, m.photo?.index, m.busy) {
        val out = flight.phase == Flight.Phase.OUT && m.step != Step.EDITOR
        when {
            // A flight whose screen has gone lands where it is.
            out || flight.phase == Flight.Phase.BACK && m.step != Step.HOME -> flight.cut()
            flight.armed == null -> Unit
            m.step == Step.EDITOR && flight.due(m.folder, m.photo?.index?.toInt()) -> if (flight.out { m.touchdown() }) m.takeOff()
            // The roll is still opening.
            m.step == Step.HOME && m.busy -> Unit
            else -> {
                flight.disarm()
                // A roll that did not open leaves no photo for its cover to stand in for.
                if (m.step != Step.EDITOR) m.coverStandIn = null
            }
        }
    }
    // A phone turned lays every screen anew: the picture is set down at once.
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(wide) { flight.cut() }
    CompositionLocalProvider(LocalFlight provides flight, content = content)
}

/** The screens' change under a picture in the air: opacity alone, as a screen that grew would move the photo's place. */
internal fun Flight.exchange(m: RollModel): ContentTransform? {
    val leaving = m.step == Step.EDITOR && due(m.folder, m.photo?.index?.toInt())
    if (phase == Flight.Phase.IDLE && !leaving) return null
    return fadeIn(tween(FlightMotion.dissolveMs, easing = FastOutSlowInEasing)) togetherWith
        fadeOut(tween(DS.Motion.fadeOutMs, easing = FastOutLinearInEasing))
}

/** The corners a cover's first tile wears: the card's on its left with two more tiles beside it, the card's all round alone. */
internal fun coverCorners(tiles: Int) = if (tiles < 3) Corners(DS.HomeStyle.cardRadius) else Corners.left(DS.HomeStyle.cardRadius)

/** A cover's first tile, where roll `path`'s photo flies from and back; plain for a cover that names no roll. */
@Composable
internal fun Modifier.coverSource(path: String?, tiles: Int, shade: Brush?): Modifier =
    if (path == null) this else flightSource(flightKey(path), coverCorners(tiles), shade)

/**
 * Arms the flight of roll `path`'s cover, `tiles` as shown under `shade`, to the photo it was left on, and hands the
 * editor that picture to stand in; a cover not shown `whole` is read whole while the roll opens.
 */
internal fun Flight.arm(m: RollModel, context: Context, path: String, tiles: List<ImageBitmap>, whole: Boolean, shade: Brush?) {
    val index = m.leftOn(path)
    val shown = tiles.firstOrNull()
    val prepared = (m.meta(path)?.second ?: 0) > 0
    if (!arm(path, prepared, index, shown, coverCorners(tiles.size), shade) || index == null || shown == null) return
    m.coverStandIn = index to shown
    if (whole) return
    m.viewModelScope.launch {
        val full = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(File(coverOf(context, path), "0.jpg").path)?.asImageBitmap() } ?: return@launch
        if (m.coverStandIn?.second === shown) m.coverStandIn = index to full
        sharpen(path, shown, full)
    }
}

/**
 * Leaves the editor for the home screen: the photo fitted on the screen, copied as it shows, shrinks into its roll's
 * cover, which keeps that copy until the roll's own is written. Zoomed, unprepared or uncopied, the screens just change.
 */
internal fun Flight.back(m: RollModel) {
    val key = flightKey(m.folder)
    val from = target(key)
    val open = m.photo?.index?.toInt()
    val prepared = open != null && m.roll?.prepared?.getOrNull(open) == true
    if (from == null || open == null || !prepared || m.zoom?.fitted == false || !able()) return m.home()
    val leave = { copy: ImageBitmap? ->
        // A second Back pressed while the copy was read has already left.
        if (m.step == Step.EDITOR) {
            if (copy != null && back(key, copy, from)) {
                m.lastCover = open to copy
                m.coveredAt = m.covered
            }
            m.home()
        }
    }
    if (m.pictures) leave(m.picture) else copied(from, leave)
}

/** What the surface shows inside `at`, in the root's pixels, copied off the screen; none where it cannot be read. */
private fun Flight.copied(at: Rect, done: (ImageBitmap?) -> Unit) {
    val view = surface?.get()?.takeIf { it.holder.surface.isValid }
    val box = stage
    if (view == null || box == null) return done(null)
    val src = android.graphics.Rect(
        (at.left - box.left).roundToInt(), (at.top - box.top).roundToInt(), (at.right - box.left).roundToInt(), (at.bottom - box.top).roundToInt(),
    )
    if (!src.intersect(0, 0, view.width, view.height)) return done(null)
    val copy = Bitmap.createBitmap(src.width(), src.height(), Bitmap.Config.ARGB_8888)
    val read = PixelCopy.OnPixelCopyFinishedListener { result -> done(copy.takeIf { result == PixelCopy.SUCCESS }?.asImageBitmap()) }
    // A surface let go between the press and the copy refuses it: no flight then.
    runCatching { PixelCopy.request(view, src, copy, read, Handler(Looper.getMainLooper())) }.onFailure { done(null) }
}

/** The photo's rect in a box of these constraints: `at` once the engine has told it, else `aspect` fitted whole. */
private fun Modifier.laid(at: Rect?, aspect: Float) = layout { measurable, constraints ->
    val r = at ?: fitted(Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), aspect)
    val (left, top) = r.left.roundToInt() to r.top.roundToInt()
    val placed = measurable.measure(Constraints.fixed((r.right.roundToInt() - left).coerceAtLeast(0), (r.bottom.roundToInt() - top).coerceAtLeast(0)))
    layout(constraints.maxWidth, constraints.maxHeight) { placed.place(left, top) }
}

/**
 * `bitmap` on the rect the engine lays the photo on, `at` in this box's pixels once told, over the ground it clears
 * the rest to: its first frame lands on it pixel for pixel, and a surface with none yet is never seen black.
 */
@Composable
internal fun PhotoStandIn(bitmap: ImageBitmap, at: Rect?, modifier: Modifier = Modifier) {
    Box(Modifier.fillMaxSize().background(DS.Colour.ground).clipToBounds()) {
        Image(bitmap, null, Modifier.laid(at, bitmap.width.toFloat() / bitmap.height).then(modifier), contentScale = ContentScale.Crop)
    }
}

/** The photo's place in this box, told to the flight under `key` whether or not a picture lies on it; none unknown. */
@Composable
internal fun PhotoPlace(at: Rect?, aspect: Float?, key: String, modifier: Modifier = Modifier) {
    if (at == null && aspect == null) return
    Box(modifier.fillMaxSize()) { Box(Modifier.laid(at, aspect ?: 1f).flightTarget(key)) }
}
