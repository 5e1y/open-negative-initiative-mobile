package fr.courtillon.onimobile.roll

import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import android.view.Surface
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Change
import uniffi.oni_mobile_ffi.Edge
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Zoom
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Window

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, OPENING, FILM, WINDOW, PREPARING, EDITOR }

private const val TILE = 256
/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

/** The rolls the home screen offers again. */
private const val ROLLS_KEPT = 30

/** The tiles a roll's cover keeps, and their JPEG quality. */
const val COVER_TILES = 3
private const val COVER_QUALITY = 85
/** The side the open photo's cover is rendered at: the home screen's wide cover shows it at about this size. */
private const val COVER_SIDE = 1024
/** The strip's tiles a snapshot keeps round the open photo, from two before it: what the strip shows of it first. */
private const val STRIP_KEPT = 8
private const val STRIP_BEFORE = 2

/** The longest a new surface's stand-in waits for its first frame, should the engine never say it landed. */
private const val FIRST_FRAME_MS = 1500L

/** Where a roll's cover lies in the app's cache: its tiles, `0.jpg` the photo left open. */
fun coverOf(context: android.content.Context, path: String) = File(context.cacheDir, "covers/${Integer.toHexString(path.hashCode())}")

/** A roll's counts and open photo, as its cover kept them; none for a roll never left. */
fun metaOf(prefs: android.content.SharedPreferences, path: String): Meta? = Meta.of(prefs.getString("meta:$path", null))

/** One thread for the engine's calls, on a stack as deep as its own threads' (2 MB): a Java thread gets 1 MB. */
private fun engineThread(name: String) = Executors.newSingleThreadExecutor { Thread(null, it, name, 16L shl 20) }.asCoroutineDispatcher()

fun Picture.bitmap(): ImageBitmap {
    val b = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
    b.copyPixelsFromBuffer(ByteBuffer.wrap(rgba))
    // Its upload to the GPU starts now, off the frame that first draws it.
    b.prepareToDraw()
    return b.asImageBitmap()
}

/** A picture made a bitmap off the main thread: a large one is megabytes to copy, a frame's time and more. */
private suspend fun Picture.image(): ImageBitmap = withContext(Dispatchers.Default) { bitmap() }

/** A frame Prepare has measured: its photo, its negative as read, and whether it voted for the roll's reference. */
data class Shown(val photo: Int, val negative: ImageBitmap?, val voted: Boolean)

/** The process's one engine: a model made after its activity finished reuses it, never a second device and screen thread. */
private object Engines {
    @Volatile var core: Core? = null
}

/**
 * The roll open on the phone: the engine behind one thread for the photo's edits, another for the strip's tiles; the
 * photo itself the engine draws straight on the screen's surface, on its own thread. Every value the screens show is
 * read back from the engine.
 */
class RollModel(app: Application) : AndroidViewModel(app) {
    private val work = engineThread("oni-work")
    private val strip = engineThread("oni-strip")
    private val prefs = app.getSharedPreferences("roll", Context.MODE_PRIVATE)
    private val engine: Core? get() = Engines.core

    var step by mutableStateOf(Step.HOME)
    var roll by mutableStateOf<Roll?>(null)
    var folder by mutableStateOf(prefs.getString("folder", null))
    /** Every roll opened on this phone, the last first. */
    var rolls by mutableStateOf(
        (prefs.getString("rolls", null)?.split('\n') ?: listOfNotNull(folder)).filter { it.isNotEmpty() },
    )
    val tiles = mutableStateMapOf<Int, ImageBitmap>()
    /** Tiles read back from the cover's cache: shown until the engine draws each again. */
    private val stale = mutableSetOf<Int>()
    /** Bumped as the tiles are cleared for another roll or a new Prepare: a tile drawn for the last one is dropped. */
    internal var generation = 0
        private set
    /** False while the screen shows a roll restored from its snapshot, before the engine has opened it. */
    var live by mutableStateOf(true)
    /** Bumped as an open is abandoned: what the engine answers it after is dropped. */
    private var ticket = 0
    private var opening: Job? = null
    /** The screen's surface, laid before a photo was open: attached once the engine holds one. */
    private var parked: Triple<Surface, Int, Int>? = null
    private var saying by mutableStateOf<String?>(null)
    /** Whether what is said came from the engine, whose log then holds its cause; the app's own words share no log. */
    var fault by mutableStateOf(true)
        private set
    var said: String?
        get() = saying
        set(value) {
            saying = value
            fault = true
        }

    /** The app's own words said: what the person did or the phone refused, which no log explains. */
    fun tell(words: String) {
        said = words
        fault = false
    }
    var busy by mutableStateOf(false)
    var progress by mutableStateOf<Progress?>(null)
    /** Counts of the rolls made ready and the folders refused this run, each felt as it moves (`Moments`). */
    var readied by mutableIntStateOf(0)
        private set
    var refused by mutableIntStateOf(0)
        private set

    var film by mutableStateOf(Film.COLOUR)
    var brands by mutableStateOf(listOf<Brand>())
    var stock by mutableStateOf<String?>(null)
    var flat by mutableStateOf<Int?>(null)
    var shown by mutableStateOf(0)
    var frame by mutableStateOf<ImageBitmap?>(null)
    /** Prepare's frames as they are measured, in that order, each its negative as the measure read it. */
    val measured = mutableStateListOf<Shown>()
    /** When the running Prepare began, on the clock that never jumps. */
    var prepareBegan by mutableStateOf(0L)
    var window by mutableStateOf(Window(0.08, 0.08, 0.84, 0.84))

    var photo by mutableStateOf<Photo?>(null)
    var blocks by mutableStateOf(listOf<Block>())
    /** Whether Reset would change nothing on the open photo, as the engine tells it. */
    var rested by mutableStateOf(true)

    /** The passing fact said now, if any, and a count that tells each apart. */
    var notice by mutableStateOf<Notice?>(null)
    private var noticed = 0

    /** A notice said on the chrome's edge awhile, replacing the one said before it. */
    fun notify(kind: NoticeKind, action: NoticeAction? = null, on: Step? = step) {
        notice = Notice(kind, action, ++noticed, on)
    }

    /** Notice `n` gone, by its life or the hand; a newer one stays. */
    fun noticeGone(n: Notice) {
        if (notice?.id == n.id) notice = null
    }

    /** A notice of `kind` gone, as what it spoke of is put away. */
    fun forget(kind: NoticeKind) {
        if (notice?.kind == kind) notice = null
    }
    /** The photo whose first frame the screen still waits for, its tile standing in for it. */
    var waiting by mutableStateOf<Int?>(null)
    var comparing by mutableStateOf(false)
    /** The view's zoom as last told, and a count bumped each time the hand changes it, which the readout shows awhile. */
    var zoom by mutableStateOf<Zoom?>(null)
    var zoomTold by mutableStateOf(0)
    /** Where the screen last laid the photo, its stage and its scale, as the engine told it. */
    var displayed by mutableStateOf<Displayed?>(null)
    /** The panel's blocks folded by the hand, remembered by title as the desktop does. */
    var folded by mutableStateOf(prefs.getStringSet("folded", emptySet())!!.toSet())
    /** The surface refused: the photo is shown as pictures the engine renders, zoomed by the view itself. */
    var pictures by mutableStateOf(false)
    var picture by mutableStateOf<ImageBitmap?>(null)
    var before by mutableStateOf<ImageBitmap?>(null)
    var picking by mutableStateOf(false)
    var exporting by mutableStateOf(false)
    /** The photos the export under way writes, in order, and its last end: what it wrote and where. */
    var exportNames by mutableStateOf(listOf<String>())
    var exported by mutableStateOf<Exported?>(null)
    /** Seconds since the export began: a long frame shows the app alive between two stages. */
    var elapsed by mutableStateOf(0)

    private val slides = Channel<Pair<String, Float>>(Channel.CONFLATED)
    /** The key a finger's detent lights under a held hand: the latest pressed, one in flight. */
    private val aims = Channel<String>(Channel.CONFLATED)

    init {
        lastEnded(app)?.let { said = it }
        Engines.core?.let { listen(it) }
        viewModelScope.launch {
            for (id in aims) {
                call { it.press(id) }
                call { it.panel() }?.let { blocks = it }
                photo = call { it.photo() } ?: photo
            }
        }
        viewModelScope.launch {
            for ((id, at) in slides) {
                // The slider alone is read back under the finger; the whole panel once the hand lifts.
                call { it.setSlider(id, at) }?.let { moved -> blocks = blocks.map { b -> b.copy(controls = b.controls.map { c -> if (c.id() == moved.id()) moved else c }) } }
                if (pictures) call { it.render((SHARP / 2).toUInt(), false) }?.let { picture = it.image() }
            }
        }
    }

    /** What the system says ended the last run when neither the person nor an update did: a kill for memory, a crash. */
    private fun lastEnded(app: Application): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = app.getSystemService(ActivityManager::class.java) ?: return null
        val last = manager.getHistoricalProcessExitReasons(app.packageName, 0, 1).firstOrNull() ?: return null
        if (last.timestamp <= prefs.getLong("ended", 0L)) return null
        prefs.edit().putLong("ended", last.timestamp).apply()
        // A run the person was using, or one the system killed for memory: a cached app let go of otherwise is no news.
        if (last.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE && last.reason != ApplicationExitInfo.REASON_LOW_MEMORY) return null
        val what = when (last.reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> "low memory"
            ApplicationExitInfo.REASON_CRASH -> "crash"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "native crash"
            ApplicationExitInfo.REASON_SIGNALED -> "signal"
            ApplicationExitInfo.REASON_ANR -> "not responding"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "too many resources"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "start failed"
            // REASON_MEMORY_LIMITER, which API 35 names.
            17 -> "memory limit"
            else -> return null
        }
        // The system's own words go to the shared log, where a fault is read; the person is told only what is kept.
        appendLog(app, "last run ended: $what, ${last.description ?: ""}, status ${last.status}, ${last.rss / 1024} MB")
        return app.getString(fr.courtillon.onimobile.R.string.last_run_ended)
    }

    /** The files written, made known to the Gallery and the Files app, which list a file only once it is scanned. */
    private fun scan(files: List<String>) {
        if (files.isEmpty()) return
        val types = files.map { if (it.endsWith(".jpg", ignoreCase = true)) "image/jpeg" else "image/tiff" }
        MediaScannerConnection.scanFile(getApplication<Application>(), files.toTypedArray(), types.toTypedArray(), null)
    }


    /** Built once a process, on whichever thread asks first: the strip's and the photo's calls may meet here. */
    private fun core(): Core = Engines.core ?: synchronized(Engines) {
        Engines.core ?: run {
            val app = getApplication<Application>()
            Core(supportDir(app).path, File(app.cacheDir, "caches").path, Locale.getDefault().language).also {
                Engines.core = it
                listen(it)
                trimWith(app, it)
            }
        }
    }

    /** This model told when a photo's first frame lands or the screen refuses; the engine tells one model at a time. */
    private fun listen(core: Core) = core.watch(object : Watcher {
        override fun landed(photo: UInt) {
            viewModelScope.launch(Dispatchers.Main) { if (waiting == photo.toInt()) waiting = null }
        }

        override fun presented(width: UInt, height: UInt) {
            viewModelScope.launch(Dispatchers.Main) { surfaced() }
        }

        override fun displayed(at: Displayed) {
            viewModelScope.launch(Dispatchers.Main) { this@RollModel.displayed = at }
        }

        override fun refused(reason: String) {
            viewModelScope.launch(Dispatchers.Main) {
                if (reason.contains("surface") && !pictures) {
                    pictures = true
                    waiting = null
                    redraw()
                }
                said = reason
            }
        }
    })

    /**
     * What the engine holds is handed back as the screen is hidden (idle textures) and as the process is cached (every
     * photo and cache, decoded again from the disk cache): the system freezes a cached process ten seconds on.
     */
    private fun trimWith(app: Application, core: Core) = app.registerComponentCallbacks(object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            if (level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
            val deep = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
            Thread { runCatching { core.trim(deep) } }.start()
        }

        override fun onConfigurationChanged(newConfig: Configuration) {}

        override fun onLowMemory() {}
    })

    /** The wait for a new surface's first frame, let go after [FIRST_FRAME_MS] should the engine never tell it. */
    private var standing: Job? = null

    /** A new surface's first frame laid: the open photo's stand-in goes, unless another photo is opening meanwhile. */
    private fun surfaced() {
        val open = photo?.index?.toInt() ?: return
        if (waiting != open) return
        standing?.cancel()
        waiting = null
    }

    /** The screen's surface drawn on from now, `width` by `height` pixels. */
    fun attach(surface: Surface, width: Int, height: Int) {
        // A restored editor lays its surface before the engine is built: it waits for the photo.
        if (photo == null) {
            parked = Triple(surface, width, height)
            return
        }
        parked = null
        val e = engine ?: return
        // A surface laid over a photo already open draws it anew: its tile stands in until that first frame lands.
        if (!pictures) photo?.let { p ->
            val index = p.index.toInt()
            waiting = index
            standing?.cancel()
            standing = viewModelScope.launch {
                delay(FIRST_FRAME_MS)
                if (waiting == index) waiting = null
            }
        }
        runCatching { e.attach(Native.window(surface).toULong(), width.toUInt(), height.toUInt()) }.onFailure {
            said = (it as? OniException.Failed)?.reason ?: it.message
            pictures = true
            waiting = null
            redraw()
        }
    }

    /** The photo drawn on the surface, or as pictures where a phone's surface misbehaves. */
    fun togglePictures() {
        pictures = !pictures
        // Pictures never land on the surface, so no first frame is left to wait for.
        if (pictures) waiting = null
        picture = null
        before = null
        redraw()
    }

    /** The open photo rendered again as a picture, when pictures stand in for the surface. */
    private fun redraw() {
        if (!pictures) return
        viewModelScope.launch {
            call { it.render(SHARP.toUInt(), false) }?.let { picture = it.image() }
        }
    }

    /** Roll `path`'s counts and open photo, as it was left. */
    fun meta(path: String): Meta? = metaOf(prefs, path)

    /** A count bumped as a roll's cover is written, which the home screen reads again. */
    var covered by mutableStateOf(0)

    /** One cover written at a time: the home screen's and the one kept as the app leaves the screen meet otherwise. */
    private val covering = Mutex()

    /** The open photo, or the roll's first when none is: the one a snapshot reopens. */
    private fun shownIndex(): Int = photo?.index?.toInt() ?: firstPhoto()

    /** The open roll's counts and open photo, kept for its cover. */
    private fun keepMeta() {
        val path = folder ?: return
        val r = roll ?: return
        val count = r.photos.indices.count { it != flat }
        val ready = r.prepared.withIndex().count { (i, p) -> p && i != flat }
        val index = shownIndex()
        val pos = r.photos.indices.filter { it != flat }.indexOf(index) + 1
        prefs.edit().putString("meta:$path", Meta(count, ready, r.photos.size, index, pos).text()).apply()
    }

    /** The open roll as the screen shows it now and the strip's tiles round its photo, written once its cover is drawn. */
    private class Kept(val strip: List<Pair<Int, Bitmap>>, val at: (cover: List<Int>, strip: List<Int>) -> Snapshot)

    private fun snapshot(): Kept? {
        val r = roll ?: return null
        val (f, index) = flat to shownIndex()
        val pos = r.photos.indices.filter { it != f }.indexOf(index) + 1
        return Kept(neighbours()) { cover, strip -> Snapshot(r, f, index, pos, cover, strip) }
    }

    /** The strip's tiles a cover keeps beside the open photo's, in the strip's order, each with its photo. */
    private fun others(): List<Pair<Int, Bitmap>> {
        val open = photo?.index?.toInt()
        return tiles.keys.sorted().filter { it != open && it != flat }.mapNotNull { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }.take(COVER_TILES - 1)
    }

    /** The strip's tiles round the open photo, which a snapshot keeps so a cold launch lays the strip as it stood. */
    private fun neighbours(): List<Pair<Int, Bitmap>> {
        val open = shownIndex()
        return (max(0, open - STRIP_BEFORE) until open - STRIP_BEFORE + STRIP_KEPT)
            .filter { it != open }.mapNotNull { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }
    }

    /**
     * Roll `path`'s cover for the home screen, the open photo's tile first, and its snapshot: a roll is shown there, and
     * reopened cold, as it was left. Each file is written whole then renamed, so nothing ever reads one half written.
     */
    private suspend fun keepTiles(path: String, kept: List<Pair<Int, Bitmap>>, snapshot: Kept?) {
        val cover = kept.take(COVER_TILES)
        val strip = snapshot?.strip.orEmpty()
        val json = snapshot?.at?.invoke(cover.map { it.first }, strip.map { it.first })?.json()
        if (kept.isEmpty() && json == null) return
        val dir = coverOf(getApplication(), path)
        fun write(b: Bitmap, name: String) = runCatching {
            val part = File(dir, "$name.tmp")
            part.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, COVER_QUALITY, it) }
            part.renameTo(File(dir, name))
        }
        covering.withLock {
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                cover.forEachIndexed { k, (_, b) -> write(b, "$k.jpg") }
                for (k in cover.size until COVER_TILES) File(dir, "$k.jpg").delete()
                if (snapshot != null) {
                    strip.forEach { (i, b) -> write(b, stripTile(i)) }
                    val names = strip.map { stripTile(it.first) }.toSet()
                    dir.listFiles { f -> f.name.startsWith(STRIP_PREFIX) && f.name !in names }?.forEach { it.delete() }
                }
                if (json != null) runCatching {
                    val part = File(dir, "$SNAPSHOT.tmp")
                    part.writeText(json)
                    part.renameTo(File(dir, SNAPSHOT))
                }
            }
        }
        covered++
    }

    /** The open photo's edits written now, on the engine's thread, so a long Prepare never holds the screen. */
    fun flush() = viewModelScope.launch {
        // A roll left for the home screen has had its cover kept as it was left, from its photo drawn anew; a restored
        // one is the snapshot itself, never written over itself.
        val path = folder
        if (step != Step.HOME && live && path != null) {
            keepMeta()
            val open = photo?.index?.toInt()
            val kept = listOfNotNull(open?.let { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }) + others()
            val snap = snapshot()
            launch { keepTiles(path, kept, snap) }
            // The strip's tile kept at once, then the photo drawn at the cover's size, which a cold launch shows whole.
            if (step == Step.EDITOR && open != null && engine != null) launch {
                val main = call { core -> runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }?.image()?.asAndroidBitmap() ?: return@launch
                if (folder == path && photo?.index?.toInt() == open) keepTiles(path, listOf(open to main) + kept.filter { it.first != open }, snap)
            }
        }
        // No engine, nothing to write: a launch left at once builds none.
        if (engine != null) call { it.flush() }?.let { said = it }
    }

    /** The surface let go before it is destroyed. */
    fun detach() {
        parked = null
        engine?.detach()
    }

    /** A pinch and a drag on the photo, in screen pixels. */
    fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float) {
        val e = engine ?: return
        e.gesture(zoom.toDouble(), x.toDouble(), y.toDouble(), dx.toDouble(), dy.toDouble())
        if (zoom != 1f) told(e)
    }

    private fun told(e: Core) {
        zoom = e.zoom()
        zoomTold++
    }

    /** The parameter a sideways drag on the photo turns, kept from one run to the next, and the block it lay in. */
    var dial by mutableStateOf(prefs.getString("dial", null))
    var dialBlock by mutableStateOf(prefs.getString("dialBlock", null))
        private set

    fun pick(id: String) {
        // The block is kept as last seen, so a panel without the control still opens at its block.
        dialBlock = blockOf(blocks, id)?.name ?: dialBlock.takeIf { id == dial }
        dial = id
        prefs.edit().putString("dial", id).putString("dialBlock", dialBlock).apply()
    }

    /** The block of the row the hand left lit unfolded, so the panel opens on it; it stays unfolded. */
    fun unfoldLit() {
        val lit = dial ?: return
        val block = blockOf(blocks, lit)?.name ?: dialBlock ?: return
        if (block in folded) fold(block)
    }

    /** Whether the hand has used the photo's gestures once, which lifts their hint for good. */
    var taught by mutableStateOf(prefs.getBoolean("taught", false))

    fun learnt() {
        if (taught) return
        taught = true
        prefs.edit().putBoolean("taught", true).apply()
    }

    fun fold(block: String) {
        folded = if (block in folded) folded - block else folded + block
        prefs.edit().putStringSet("folded", folded).apply()
    }

    fun settle() {
        engine?.settle()
    }

    fun toggleZoom(x: Float, y: Float) {
        val e = engine ?: return
        e.toggleZoom(x.toDouble(), y.toDouble())
        told(e)
    }

    /** A tap at `x`, `y` on the screen while the base is picked: the bare film under it, if it lies on the photo. */
    fun tapped(x: Float, y: Float) {
        if (!picking) return
        val at = engine?.onPhoto(x.toDouble(), y.toDouble()) ?: return
        pickAt(at[0], at[1])
    }

    /** `f` on the engine's thread; what it refused is said on the screen and answers null. */
    private suspend fun <T> call(on: kotlinx.coroutines.CoroutineDispatcher = work, f: (Core) -> T): T? {
        val result = withContext(on) { runCatching { f(core()) } }
        return result.getOrElse { e ->
            said = (e as? OniException.Failed)?.reason ?: e.message ?: e.toString()
            null
        }
    }

    private fun launchBusy(f: suspend () -> Unit) = viewModelScope.launch {
        busy = true
        try { f() } finally { busy = false }
    }

    /**
     * Roll `path` opened; with `keep`, over the snapshot restored on the screen: its tiles stay when the folder holds
     * the same photos, and a roll whose open photo is gone is dropped for the home screen.
     */
    fun openRoll(path: String, keep: Boolean = false) = launchBusy {
        val t = ticket
        val shown = roll.takeIf { keep }
        val at = waiting.takeIf { keep && step == Step.EDITOR }
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        if (!keep) waiting = null
        val r = call { it.openRoll(path) }
        if (t != ticket) return@launchBusy
        if (r == null) {
            if (keep) drop(path)
            return@launchBusy
        }
        val met = meet(shown, at, r)
        if (met == Meeting.Gone) {
            if (r.photos.isEmpty()) {
                refused++
                tell(getApplication<Application>().getString(fr.courtillon.onimobile.R.string.no_photo))
            }
            if (keep) drop(path)
            return@launchBusy
        }
        val same = met == Meeting.Same
        val moved = (met as? Meeting.Moved)?.index
        // The system's own words go to the log, which the dialog then offers; the person is told what it means.
        r.refusal?.let {
            appendLog(getApplication(), "roll unwritable: $it")
            said = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.unwritable)
        }
        folder = path
        rolls = (listOf(path) + rolls.filter { it != path }).take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        if (!same) {
            tiles.clear()
            stale.clear()
            generation++
        }
        exported = null
        exportNames = emptyList()
        picture = null
        before = null
        frame = null
        measured.clear()
        roll = r
        flat = r.photos.indexOfFirst { it.lowercase().contains("flat") }.takeIf { it >= 0 }
        val last = (moved ?: prefs.getInt("photo:$path", -1)).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        // The last roll's photo stays laid under Home until this one's replaces it: its editor is never torn down.
        if (ready == null) startPrepare(anew = true) else open(ready, anew = true)
    }

    /**
     * Whether roll `path` is the one open, its folder still there: going back into it reads nothing again. A roll
     * restored and not yet opened by the engine is never held.
     */
    fun holds(path: String): Boolean = live && path == folder && roll != null && File(path).isDirectory

    /** Back into the open roll: its editor never left the screen, so only Home goes; one never prepared starts Prepare. */
    fun reenter() {
        if (!live) return
        if (photo != null) step = Step.EDITOR else startPrepare()
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /**
     * Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. A
     * roll opened `anew` lets the last roll's photo go only as the step changes, so Home never shows on its own between.
     */
    fun startPrepare(anew: Boolean = false) = launchBusy {
        val t = ticket
        framing?.cancel()
        // A roll prepared before starts again from its own film and stock.
        roll?.film?.let { film = it }
        brands = call { it.stocks(film) } ?: listOf()
        stock = roll?.stock?.takeIf { key -> brands.any { b -> b.stocks.any { it.key == key } } } ?: call { it.defaultStock(film) }
        if (t != ticket) return@launchBusy
        if (anew) photo = null
        step = Step.FILM
        live = true
    }

    /** Back from the window to the film's step, the stock chosen there kept. */
    fun backToFilm() {
        framing?.cancel()
        step = Step.FILM
    }

    /** Back from the film's step: to the photo still open, else home. */
    fun leaveFilm() {
        if (photo != null) step = Step.EDITOR else home()
    }

    fun chooseFilm(f: Film) = launchBusy {
        film = f
        brands = call { it.stocks(f) } ?: listOf()
        stock = call { it.defaultStock(f) }
    }

    fun toWindow() = launchBusy {
        call { it.setFlat(flat?.toUInt()) } ?: return@launchBusy
        shown = firstPhoto()
        step = Step.WINDOW
        loadFrame()
    }

    fun showFrame(by: Int) {
        val count = roll?.photos?.size ?: return
        var next = shown
        do { next = (next + by + count) % count } while (next == flat && count > 1)
        shown = next
        // Only the frame shown last is read: one left queued would hold the engine's thread for nothing.
        framing?.cancel()
        framing = viewModelScope.launch { loadFrame() }
    }

    /** The frame the window step is reading, if one is in flight. */
    private var framing: Job? = null

    private suspend fun loadFrame() {
        frame = null
        frame = call { it.preparePicture(shown.toUInt(), film, 1600u) }?.image()
    }

    /** A stop asked of the Prepare or export under way, and whether the engine has begun it, which then hears it. */
    private var stopAsked = false
    private var begun = false

    /** The engine's step seen begun: until then its counts are the last step's, and a stop would be cleared by it. */
    private fun seen(p: Progress?): Boolean {
        if (!begun && p?.running == true) {
            begun = true
            if (stopAsked) engine?.stop()
        }
        return begun
    }

    fun prepare() = viewModelScope.launch {
        val chosen = stock ?: return@launch
        stopAsked = false
        begun = false
        measured.clear()
        prepareBegan = SystemClock.elapsedRealtime()
        step = Step.PREPARING
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                val p = withContext(Dispatchers.Default) { engine?.progress() }
                if (seen(p)) {
                    progress = p
                    val since = measured.size.toUInt()
                    val fresh = withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }
                    if (!fresh.isNullOrEmpty()) measured.addAll(fresh)
                }
                delay(150)
            }
        }
        val written = call { it.prepare(film, chosen, window) }
        watch.cancel()
        progress = null
        val path = folder
        if (written == null || path == null) {
            // A stop the person asked is no fault: back to the window they laid.
            if (stopAsked) {
                said = null
                step = Step.WINDOW
            } else step = Step.FILM
            return@launch
        }
        call { it.openRoll(path) }?.let { roll = it }
        tiles.clear()
        stale.clear()
        generation++
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    fun stop() {
        stopAsked = true
        if (begun) engine?.stop()
    }

    /** Photo `index` opened; `anew`, the first of a roll just opened, the photo still shown being the last roll's. */
    fun open(index: Int, anew: Boolean = false) = viewModelScope.launch {
        val t = ticket
        val left = if (anew) null else photo?.index?.toInt()
        picking = false
        comparing = false
        zoom = null
        // The pictures stand in for the surface, which lands no first frame to lift the wait.
        waiting = if (pictures) null else index
        val p = call { it.openPhoto(index.toUInt()) }
        if (t != ticket) return@launch
        if (p == null) {
            waiting = null
            // The last roll's photo is not this roll's to edit.
            if (anew) photo = null
            // A restored roll whose photo cannot open is no editor to stay in.
            if (!live) folder?.let { drop(it) }
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return@launch
        }
        photo = p
        live = true
        parked?.let { (surface, width, height) -> attach(surface, width, height) }
        prefs.edit().putInt("photo:$folder", index).apply()
        if (step == Step.PREPARING) readied++
        step = Step.EDITOR
        blocks = call { it.panel() } ?: listOf()
        rested = call { it.rested() } ?: rested
        picture = null
        before = null
        redraw()
        if (left != null && left != index) tile(left, true)
    }

    /** Tile `i` of the strip, drawn once the open photo has landed, again when `fresh` says its photo changed. */
    fun tile(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i) && i !in stale) return
        viewModelScope.launch { load(i, fresh) }
    }

    /** Tile `i` drawn on the caller's own scope, so a cell scrolled away before its turn drops its tile; the old one shown until then. */
    suspend fun load(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i) && i !in stale) return
        snapshotFlow { waiting }.first { it == null }
        val g = generation
        val tile = call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) {
            tiles[i] = tile
            stale.remove(i)
        }
    }

    private fun edited(f: (Core) -> Unit) = viewModelScope.launch {
        before = null
        // A reset's offer to take it back lasts only until the next edit.
        if (notice?.kind == NoticeKind.RESET) notice = null
        blocks = call { f(it); it.panel() } ?: return@launch
        rested = call { it.rested() } ?: rested
        photo = call { it.photo() } ?: photo
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        redraw()
    }

    fun slide(id: String, at: Float) {
        slides.trySend(id to at)
    }

    fun grab() = viewModelScope.launch { call { it.beginGesture() } }

    /** Key `id` pressed under the held hand, its photo shown at once; a detent crossed while one reads replaces it. */
    fun aim(id: String) {
        aims.trySend(id)
    }

    /** The value or key still waiting lands before the step ends, never after it as a step of its own; done once it lands. */
    fun release(): Job {
        val last = slides.tryReceive().getOrNull()
        val key = aims.tryReceive().getOrNull()
        return edited {
            if (last != null) it.setSlider(last.first, last.second)
            // A key that finds nothing to read still lets the hand go.
            if (key != null) runCatching { it.press(key) }.onFailure { e -> said = (e as? OniException.Failed)?.reason ?: e.message }
            it.endGesture()
        }
    }

    /** The interface covers the photo's foot by `bottom` pixels: the photo is laid above it, sharp once `settled`. */
    fun inset(bottom: Float, settled: Boolean) {
        engine?.inset(Edge.BOTTOM, bottom.toDouble(), settled)
    }

    fun rest(id: String) = edited { it.restSlider(id) }

    fun choose(id: String, key: String?) = edited { it.choose(id, key) }

    fun switch(id: String, on: Boolean) = edited { it.switch(id, on) }

    fun press(id: String) = launchBusy { edited { it.press(id) }.join() }

    fun undo() = stepped(redo = false) { it.undo() }

    fun redo() = stepped(redo = true) { it.redo() }

    /** What the last undo or redo took back, and a count bumped with each, which the readout says. */
    var told by mutableStateOf<Told?>(null)
        internal set
    var toldSerial by mutableIntStateOf(0)
        internal set

    /** A step of the history taken, then told against the panel as it stood before it. */
    private fun stepped(redo: Boolean, f: (Core) -> List<Change>) = viewModelScope.launch {
        val was = blocks
        var changes = emptyList<Change>()
        edited { changes = f(it) }.join()
        told = told(changes, ordered(was), ordered(blocks), redo) ?: return@launch
        toldSerial++
    }

    /**
     * Every parameter back on its rest, Prepare's choices kept, at once: once it lands, a notice offers to take it back
     * with the bar's own Undo.
     */
    fun reset() = viewModelScope.launch {
        edited { it.reset() }.join()
        notify(NoticeKind.RESET, NoticeAction.Undo { undo() })
    }

    fun rotate(quarters: Int) = edited { it.rotate(quarters) }

    fun mirror() = edited { it.mirror() }

    fun skipBase() = edited { it.skipBase() }

    fun pickAt(x: Double, y: Double) {
        picking = false
        launchBusy { edited { it.pickBase(x, y) }.join() }
    }

    fun compare(on: Boolean) {
        comparing = on
        if (!pictures) engine?.compare(if (on) 1.0 else 0.0)
        else if (on && before == null) viewModelScope.launch { before = call { it.render(SHARP.toUInt(), true) }?.image() }
    }

    /** The open photo, or the whole roll but its flat-field, written to the roll's `exports` folder. */
    fun readyExport() = viewModelScope.launch(Dispatchers.IO) { engine?.readyExport() }

    fun export(all: Boolean, jpeg: Boolean) = viewModelScope.launch {
        val r = roll ?: return@launch
        val open = photo?.index ?: return@launch
        val which = if (all) r.photos.indices.filter { it != flat }.map { it.toUInt() } else listOf(open)
        exportNames = which.map { r.photos.getOrElse(it.toInt()) { "" } }
        exported = null
        exporting = true
        stopAsked = false
        begun = false
        val began = SystemClock.elapsedRealtime()
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                val p = withContext(Dispatchers.Default) { engine?.progress() }
                if (seen(p)) progress = p
                elapsed = ((SystemClock.elapsedRealtime() - began) / 1000).toInt()
                delay(250)
            }
        }
        val written = call { it.export(which, jpeg) }
        watch.cancel()
        progress = null
        exporting = false
        written?.let {
            // A failure is said as before; the files written ahead of it are kept and scanned.
            it.failure?.let { f -> said = f.reason } ?: run { exported = it }
            scan(it.files)
        }
    }

    /**
     * Back to the home screen at once; the photo's edits are written behind it, then its cover kept, the open photo
     * rendered after them at the size the home screen shows it.
     */
    fun home() {
        // A restored roll the engine has not opened yet has nothing to write: its snapshot stays as it was.
        if (!live) return abandon()
        keepMeta()
        step = Step.HOME
        // A photo open stays on its surface under Home, its first frame still awaited; with none, tiles wait for no frame.
        if (photo == null) waiting = null
        val path = folder ?: return
        val open = photo?.index?.toInt()
        val small = open?.let { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }
        val others = others()
        val snap = snapshot()
        viewModelScope.launch {
            // The open photo drawn on the engine's thread behind its edits, before any other roll it is asked to open;
            // a photo that cannot be drawn keeps its strip tile, its own failure said where it is edited.
            val main = call { core ->
                core.flush()
                open?.let { runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }
            }?.image()?.asAndroidBitmap()
            keepTiles(path, listOfNotNull(main?.let { open!! to it } ?: small) + others, snap)
        }
    }

    /**
     * The last roll laid again from its snapshot, before the first frame, the engine opening it behind: the editor on
     * its photo, or the opening's wait for a roll still to prepare. False when there is no whole snapshot.
     */
    fun restore(path: String): Boolean {
        val dir = coverOf(getApplication(), path)
        val kept = runCatching { Snapshot.of(File(dir, SNAPSHOT).readText()) }.getOrNull() ?: return false
        folder = path
        roll = kept.roll
        flat = kept.flat
        live = false
        step = if (kept.ready) Step.EDITOR else Step.OPENING
        waiting = if (kept.ready) kept.index else null
        val g = generation
        val width = getApplication<Application>().resources.displayMetrics.let { max(it.widthPixels, it.heightPixels) }
        viewModelScope.launch {
            val read = withContext(Dispatchers.IO) {
                val cover = kept.tiles.withIndex().map { (k, i) -> i to File(dir, "$k.jpg") }
                (cover + kept.strip.map { it to File(dir, stripTile(it)) }).distinctBy { it.first }
                    .mapNotNull { (i, file) -> runCatching { decoded(file, width) }.getOrNull()?.let { i to it } }
            }
            if (g != generation) return@launch
            for ((i, b) in read) if (!tiles.containsKey(i)) {
                tiles[i] = b
                stale += i
            }
        }
        opening = openRoll(path, keep = true)
        return true
    }

    /** Whether the first frame can be drawn whole: a restored editor waits for its photo's stand-in. */
    val drawable: Boolean get() = live || step != Step.EDITOR || waiting?.let { tiles.containsKey(it) } != false

    /** Back from a restored roll before the engine stands behind it: the open stopped, the home screen at once. */
    fun abandon() {
        ticket++
        opening?.cancel()
        dropped()
    }

    /** A snapshot the roll no longer matches, or whose open failed: forgotten, the home screen shown instead. */
    private fun drop(path: String) {
        runCatching { File(coverOf(getApplication(), path), SNAPSHOT).delete() }
        dropped()
    }

    private fun dropped() {
        roll = null
        photo = null
        waiting = null
        tiles.clear()
        stale.clear()
        generation++
        live = true
        step = Step.HOME
    }

    init {
        // A launch goes back to the roll left, on the photo left: drawn from its snapshot before the engine opens it.
        val last = folder
        if (last != null && File(last).isDirectory && android.os.Environment.isExternalStorageManager()) restore(last)
    }

    /** Off the main thread: a Prepare in flight holds the engine's lock for minutes. */
    override fun onCleared() {
        engine?.let { e -> Thread { runCatching { e.flush() } }.start() }
        // The model's threads end with it; the engine, the process's own, stays for the next one.
        work.close()
        strip.close()
        super.onCleared()
    }
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side: a card holds no hero's cover whole. */
fun decoded(file: File, least: Int): ImageBitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}
