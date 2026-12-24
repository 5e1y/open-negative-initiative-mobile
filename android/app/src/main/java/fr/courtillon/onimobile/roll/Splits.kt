package fr.courtillon.onimobile.roll

import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import fr.courtillon.onimobile.ds.SplitStyle
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Strip
import uniffi.oni_mobile_ffi.Window

/** The extension of a photo cut from a scan, as the engine writes it. */
private const val CUT = "oniframe"

/** Whether the file named `name` is a photo cut from a scan. */
fun isCut(name: String): Boolean = name.endsWith(".$CUT", ignoreCase = true)

/** A photo on a scan: its `place`, in shares of the scan, and whether it was taken out, still there to touch back. */
@Immutable
data class SplitView(val place: Rect, val out: Boolean = false)

/** A side of a photo the hand moves. */
enum class SplitSide(val across: Boolean, val first: Boolean) { LEFT(true, true), TOP(false, true), RIGHT(true, false), BOTTOM(false, false) }

private fun Rect.side(s: SplitSide): Float = when (s) {
    SplitSide.LEFT -> left
    SplitSide.TOP -> top
    SplitSide.RIGHT -> right
    SplitSide.BOTTOM -> bottom
}

private fun Rect.with(s: SplitSide, at: Float): Rect = when (s) {
    SplitSide.LEFT -> copy(left = at)
    SplitSide.TOP -> copy(top = at)
    SplitSide.RIGHT -> copy(right = at)
    SplitSide.BOTTOM -> copy(bottom = at)
}

/** `a` and `b` lying side by side along the way side `s` moves: one stops the other. */
private fun faces(a: Rect, b: Rect, s: SplitSide) = if (s.across) a.top < b.bottom && a.bottom > b.top else a.left < b.right && a.right > b.left

/** Side `s` of photo `i` drawn to `to`: no thinner than `least`, never off the scan nor over the photo beside it. */
internal fun drawn(views: List<SplitView>, i: Int, s: SplitSide, to: Float, least: Float): Float {
    val own = views[i].place
    val beside = views.filterIndexed { k, v -> k != i && !v.out && faces(v.place, own, s) }.map { it.place }
    return if (s.first) {
        val stop = beside.map { if (s.across) it.right else it.bottom }.filter { it <= own.side(s) + EPS }.maxOrNull() ?: 0f
        val far = (if (s.across) own.right else own.bottom) - least
        to.coerceAtMost(far).coerceAtLeast(min(stop, own.side(s)))
    } else {
        val stop = beside.map { if (s.across) it.left else it.top }.filter { it >= own.side(s) - EPS }.minOrNull() ?: 1f
        val far = (if (s.across) own.left else own.top) + least
        to.coerceAtLeast(far).coerceAtMost(max(stop, own.side(s)))
    }
}

/** A photo as large as the others laid at `at`, in line with its row and between its neighbours; none where none fits. */
internal fun placed(views: List<SplitView>, at: Offset): Rect? {
    val like = views.firstOrNull()?.place ?: return null
    val row = views.minBy { abs(it.place.center.y - at.y) }.place
    val top = (if (abs(row.center.y - at.y) < like.height) row.top else at.y - like.height / 2).coerceIn(0f, max(0f, 1f - like.height))
    var left = (at.x - like.width / 2).coerceIn(0f, max(0f, 1f - like.width))
    var right = min(1f, left + like.width)
    for (v in views) if (!v.out && v.place.top < top + like.height && v.place.bottom > top) {
        if (v.place.contains(at)) return null
        if (v.place.right <= at.x) left = max(left, v.place.right)
        if (v.place.left >= at.x) right = min(right, v.place.left)
    }
    return Rect(left, top, right, min(1f, top + like.height)).takeIf { it.width >= like.width * SplitStyle.fits }
}

private const val EPS = 1e-4f

/** A scan and the photos on it as the hand leaves them, `aspect` its width over its height. */
@Stable
class SplitScan internal constructor(val path: String, val aspect: Float, private val found: List<Rect>, whole: Boolean = false) {
    var views by mutableStateOf(found.map { SplitView(it) })
        private set
    /** Left as one photo, whatever lies on it. */
    var whole by mutableStateOf(whole)
        private set
    var picture by mutableStateOf<ImageBitmap?>(null)
        internal set
    /** Its picture asked for, come or not. */
    var read by mutableStateOf(false)
        internal set

    /** The photos to cut out of it, none where it is left whole. */
    val kept: List<Rect> get() = if (whole) emptyList() else views.filter { !it.out }.map { it.place }
    /** How many photos it stands as. */
    val count: Int get() = max(1, kept.size)

    /** The photo whose middle lies nearest `p`, a share of the scan. */
    fun nearest(p: Offset): Int? = views.indices.minByOrNull { i -> views[i].place.center.let { ((it.x - p.x) * aspect).pow(2) + (it.y - p.y).pow(2) } }

    fun leaveWhole(on: Boolean) {
        whole = on
    }

    /** Photo `i` taken out, or put back. */
    fun takeOut(i: Int, out: Boolean) {
        views = views.mapIndexed { k, v -> if (k == i) v.copy(out = out) else v }
    }

    /** Side `s` of photo `i` moved to `to`, or as near as it goes; whether it went all the way. */
    fun move(i: Int, s: SplitSide, to: Float, least: Float): Boolean {
        val at = drawn(views, i, s, to, least)
        views = views.mapIndexed { k, v -> if (k == i) v.copy(place = v.place.with(s, at)) else v }
        return abs(at - to) < EPS
    }

    /** A photo laid at `at` where none lies: its place among the others, none where it does not fit. */
    fun add(at: Offset): Int? {
        val new = SplitView(placed(views, at) ?: return null)
        val after = views.count { it.place.center.y < new.place.top || it.place.center.y < new.place.bottom && it.place.center.x < at.x }
        views = views.toMutableList().apply { add(after, new) }
        return after
    }

    /** Put down: what was taken out is let go; with nothing left it is whole, its photos there to be cut again. */
    fun settle() {
        if (views.all { it.out }) {
            whole = true
            views = found.map { SplitView(it) }
        } else views = views.filter { !it.out }
    }
}

/**
 * The scans of `folder` being parted; `asked`, by the hand's own word. `kept` goes on with what waited once they are left
 * as they are.
 */
@Stable
class Split internal constructor(val folder: String, val scans: List<SplitScan>, val asked: Boolean, internal val kept: (() -> Unit)? = null) {
    val count: Int get() = scans.sumOf { it.count }
    /** Whether the photos have flown to their places. */
    var flown by mutableStateOf(false)
        internal set
}

/**
 * Scans that hold several photos, a strip of film or two half frames: looked for as a roll or photos come in, shown parted,
 * and cut by the engine at the hand's word. A scan answered once is never looked at again; no scan is ever written.
 */
@Stable
class Splits internal constructor(private val prefs: SharedPreferences, private val scope: CoroutineScope, private val io: CoroutineDispatcher, private val engine: Engine) {
    /** What the engine is asked: the strips among some photos, one photo's own, a scan's picture, the cuts laid. */
    internal class Engine(
        val among: (List<String>) -> List<Strip>,
        val of: (folder: String, photo: String) -> Strip?,
        val picture: (String, Int) -> ImageBitmap?,
        val cut: (folder: String, List<Strip>) -> Unit,
    )

    /** The scans shown to be parted, none most of the time. */
    var open by mutableStateOf<Split?>(null)
        private set
    private var seeking: Job? = null
    private var reading: Job? = null

    /** Whether a look for strips is under way: what would lay the photos on their film waits for it. */
    val busy: Boolean get() = seeking?.isActive == true

    suspend fun sought() = seeking?.join() ?: Unit

    /** `photos` of the roll at `folder` looked at, those never answered for; strips among them are shown while `wanted`. */
    fun seek(folder: String, photos: List<String>, wanted: () -> Boolean) {
        seeking?.cancel()
        val known = answered(folder)
        val left = photos.filter { !isCut(it) && File(it).name !in known }
        if (left.isEmpty()) return
        seeking = scope.launch {
            val found = withContext(io) { runCatching { engine.among(left) } }.getOrNull() ?: return@launch
            if (found.isEmpty()) answer(folder, left) else if (wanted()) show(Split(folder, found.map(::scan), asked = false))
        }
    }

    /** The strips among photos picked one by one, each read by itself: they are no roll. */
    internal suspend fun among(photos: List<String>): List<Strip> = coroutineScope {
        photos.map { async(io) { runCatching { engine.among(listOf(it)) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
    }

    internal fun show(folder: String, strips: List<Strip>, kept: () -> Unit) = show(Split(folder, strips.map(::scan), asked = false, kept))

    /** The scans of `photos` opened to be parted by hand, those already cut as they stand; a scan is asked for once. */
    fun ask(folder: String, photos: List<String>) {
        seeking?.cancel()
        seeking = scope.launch {
            val strips = withContext(io) {
                val out = LinkedHashMap<String, Pair<Strip, Boolean>>()
                var skip = 0
                for (p in photos) {
                    if (skip-- > 0) continue
                    val s = engine.of(folder, p) ?: continue
                    out.getOrPut(s.scan) { s to (!isCut(p) && photos.size > 1) }
                    // A scan's photos follow one another.
                    skip = if (isCut(p)) s.frames.size - 1 else 0
                }
                out.values.toList()
            }
            if (strips.isNotEmpty()) show(Split(folder, strips.map { (s, whole) -> scan(s, whole) }, asked = true))
        }
    }

    /** The roll at `folder`'s scans left whole though they hold several photos, by their paths. */
    fun leftWhole(folder: String): List<String> = names(held(folder)).map { "$folder/$it" }

    private fun scan(s: Strip, whole: Boolean = false) =
        SplitScan(s.scan, s.width.toFloat() / s.height.toFloat(), s.frames.map { Rect(it.x.toFloat(), it.y.toFloat(), (it.x + it.width).toFloat(), (it.y + it.height).toFloat()) }, whole)

    private fun show(s: Split) {
        open = s
        reading?.cancel()
        val side = if (s.scans.size > SplitStyle.few) SplitStyle.sideMany else SplitStyle.sideFew
        reading = scope.launch {
            for (scan in s.scans) {
                scan.picture = withContext(io) { runCatching { engine.picture(scan.path, side) }.getOrNull() }
                scan.read = true
            }
        }
    }

    /** `scan`'s picture as fine as its photos up close need, none where it cannot be read. */
    suspend fun close(scan: SplitScan): ImageBitmap? {
        val long = max(scan.aspect, 1 / scan.aspect)
        val side = min(SplitStyle.closeSide.toFloat(), sqrt(SplitStyle.closeArea * long)).toInt()
        return withContext(io) { runCatching { engine.picture(scan.path, side) }.getOrNull() }
    }

    /** `s`'s scans cut as they stand; the engine's own words where it could not. */
    internal suspend fun cut(s: Split): Result<Unit> = withContext(io) {
        runCatching {
            engine.cut(s.folder, s.scans.map { scan ->
                Strip(scan.path, 0u, 0u, scan.kept.map { Window(it.left.toDouble(), it.top.toDouble(), it.width.toDouble(), it.height.toDouble()) })
            })
        }
    }

    /** The scans shown put away, nothing changed. */
    internal fun close(s: Split) {
        if (open !== s) return
        reading?.cancel()
        open = null
    }

    /** The scans shown put away, answered for: those left whole are kept in mind to be parted another day. */
    internal fun done(s: Split, whole: Boolean) {
        if (open !== s) return
        reading?.cancel()
        val (left, cut) = s.scans.partition { whole || it.whole }
        val were = names(held(s.folder)).toSet()
        val now = (were - cut.map { File(it.path).name }.toSet()) + left.map { File(it.path).name }
        prefs.edit().putString(held(s.folder), now.joinToString("\n")).apply()
        answer(s.folder, s.scans.map { it.path })
        open = null
    }

    private fun answer(folder: String, photos: List<String>) =
        prefs.edit().putString("seen:strips:$folder", (answered(folder) + photos.map { File(it).name }).joinToString("\n")).apply()

    private fun answered(folder: String): Set<String> = names("seen:strips:$folder").toSet()
    private fun held(folder: String) = "whole:strips:$folder"
    private fun names(key: String): List<String> = prefs.getString(key, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
}
