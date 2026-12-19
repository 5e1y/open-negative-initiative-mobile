package fr.courtillon.onimobile.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Constraints
import fr.courtillon.onimobile.ds.Corners
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Flight
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.fitted
import fr.courtillon.onimobile.ds.flightKey
import fr.courtillon.onimobile.ds.flightTarget
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import kotlin.math.roundToInt

/**
 * The app's one flight, held at its root: the cover tapped leaves as its roll opens on the photo it shows, and any
 * other end of that open, a refusal or another photo, leaves the screens to change as they always do.
 */
@Composable
fun ProvideFlight(m: RollModel, content: @Composable () -> Unit) {
    // Reduced motion read where the app reads it, at the moment a flight would leave.
    val motion = rememberUpdatedState(LocalMotion.current)
    val flight = remember { Flight { motion.value.reduced } }
    flight.scope = rememberCoroutineScope()
    LaunchedEffect(flight.armed != null, m.step, m.photo?.index, m.busy) {
        val out = flight.phase == Flight.Phase.OUT && m.step != Step.EDITOR
        when {
            // A flight whose screen has gone lands where it is.
            out || flight.phase == Flight.Phase.BACK && m.step != Step.HOME && !flight.peeking -> flight.cut()
            flight.armed == null -> Unit
            m.step == Step.EDITOR && flight.due(m.folder, m.photo?.index?.toInt()) -> if (flight.out { m.touchdown() }) m.takeOff()
            // The roll is still opening.
            m.step == Step.HOME && m.busy -> Unit
            else -> flight.disarm()
        }
    }
    // The photo's own preview, once read, is what the cover turns into as it flies to the photo's place.
    val awaited = m.waiting
    val preview = awaited?.let(m::preview)
    LaunchedEffect(preview) { if (awaited != null && preview != null) flight.develop(flightKey(m.folder), awaited, preview) }
    // A phone turned lays every screen anew: the picture is set down at once.
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(wide) { flight.cut() }
    CompositionLocalProvider(LocalFlight provides flight, content = content)
}

/** Whether a picture is in the air (or about to leave the editor): the screens under it then change at once. */
internal fun Flight.stills(m: RollModel): Boolean {
    val leaving = m.step == Step.EDITOR && due(m.folder, m.photo?.index?.toInt())
    return phase != Flight.Phase.IDLE || leaving
}

/** The corners a print's picture wears inside its border, where its roll's photo flies from and back. */
internal fun coverCorners(@Suppress("UNUSED_PARAMETER") tiles: Int) = Corners(DS.Corner.tile - DS.Stroke.emphasis)

/**
 * The open photo as it leaves the stage: its key, the rect it flies from, its index, its preview when zoomed, and what
 * of it the stage shows, which the ground covers while it is in the air.
 */
internal class Leaving(val key: String, val from: Rect, val open: Int, val zoomed: ImageBitmap?, val seen: Rect)

/**
 * The photo that may fly home now: prepared, motion on. At fit, or near enough for a swipe to take it, it leaves from
 * where it lies; zoomed, from its fitted rect as its preview.
 */
private fun Flight.leaving(m: RollModel): Leaving? {
    val key = flightKey(m.folder)
    val open = m.photo?.index?.toInt() ?: return null
    if (m.roll?.prepared?.getOrNull(open) != true || !able()) return null
    val shown = m.displayed?.let { d -> d.photo.rect().intersect(d.stage.rect()) }?.takeUnless { it.isEmpty }
    if (!atFit(m.zoom?.fitted, m.magnified())) {
        val preview = m.tiles[open] ?: return null
        val area = stage ?: return null
        val from = fitted(area, preview.width.toFloat() / preview.height)
        return Leaving(key, from, open, preview, shown ?: from)
    }
    val from = target(key) ?: return null
    return Leaving(key, from, open, null, shown ?: from)
}

/** The open photo as it leaves for the grid, and what of it flies: the same as for Home. */
internal fun Flight.leavingPhoto(m: RollModel): Leaving? = leaving(m)
internal fun Flight.pictureOf(m: RollModel, l: Leaving, done: (ImageBitmap?) -> Unit) = picture(m, l, done)

/** What flies for `l`: its preview when zoomed, else the stage's own picture or a copy of the screen. */
private fun Flight.picture(m: RollModel, l: Leaving, done: (ImageBitmap?) -> Unit) = when {
    l.zoomed != null -> done(l.zoomed)
    m.pictures -> done(m.picture)
    else -> copied(l.from, done)
}

/**
 * Leaves the editor for the home screen: the photo, copied as it shows, flies back onto its pile's top print scaled
 * 1.03 and sets down. Unprepared or uncopied, the photo is not flown and the screens just change.
 */
internal fun Flight.back(m: RollModel) {
    ask()
    val l = leaving(m) ?: return m.home()
    picture(m, l) { copy ->
        // A second Back pressed while the copy was read has already left.
        if (m.step == Step.EDITOR) {
            if (copy != null) back(l.key, copy, l.from)
            m.home()
        }
    }
}

/** A back swipe's first progress: the photo is copied, then held over the stage for the swipe to scrub. */
internal fun Flight.peek(m: RollModel) {
    val ticket = ask()
    val l = leaving(m) ?: return
    picture(m, l) { copy -> if (copy != null && m.step == Step.EDITOR) peek(l.key, copy, l.from, ticket) }
}

/** The back swipe let go: the photo held goes on to its pile at the swipe's speed; with none held, Back as a key. */
internal fun Flight.commit(m: RollModel) {
    if (!release()) return back(m)
    m.home()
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
    // A refused copy's picture is kept for the next flight of its size: a stage-sized one is megabytes made on main.
    val copy = spareCopy?.takeIf { it.width == src.width() && it.height == src.height() && !it.isRecycled }?.also { spareCopy = null }
        ?: Bitmap.createBitmap(src.width(), src.height(), Bitmap.Config.ARGB_8888)
    val read = PixelCopy.OnPixelCopyFinishedListener { result ->
        if (result != PixelCopy.SUCCESS) spareCopy = copy
        done(copy.takeIf { result == PixelCopy.SUCCESS }?.asImageBitmap())
    }
    // A surface let go between the press and the copy refuses it: no flight then.
    runCatching { PixelCopy.request(view, src, copy, read, Handler(Looper.getMainLooper())) }.onFailure { spareCopy = copy; done(null) }
}

/** The picture a refused copy left, filled again by the next flight of its size; touched on the main thread only. */
private var spareCopy: Bitmap? = null

/** The photo's rect in a box of these constraints: `at` once the engine has told it, else `aspect` fitted whole. */
private fun Modifier.laid(at: Rect?, aspect: Float) = layout { measurable, constraints ->
    val r = at ?: fitted(Rect(0f, 0f, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), aspect)
    val (left, top) = r.left.roundToInt() to r.top.roundToInt()
    val placed = measurable.measure(Constraints.fixed((r.right.roundToInt() - left).coerceAtLeast(0), (r.bottom.roundToInt() - top).coerceAtLeast(0)))
    layout(constraints.maxWidth, constraints.maxHeight) { placed.place(left, top) }
}

/** The photo's place in this box, told to the flight under `key` whether or not a picture lies on it; none unknown. */
@Composable
internal fun PhotoPlace(at: Rect?, aspect: Float?, key: String, modifier: Modifier = Modifier) {
    if (at == null && aspect == null) return
    Box(modifier.fillMaxSize()) { Box(Modifier.laid(at, aspect ?: 1f).flightTarget(key)) }
}
