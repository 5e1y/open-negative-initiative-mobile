package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ui.id
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.MediaScannerConnection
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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import android.view.Surface
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Watcher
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
enum class Step { HOME, FILM, WINDOW, PREPARING, EDITOR }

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
/** How long after the last edit of a burst the edits are written. */
const val KEEP_AFTER_MS = 700L

/** Where an open was asked: the key's folder picker, the hero or a card on the home screen, or the launch itself. */
enum class From { KEY, HERO, CARD, LAUNCH }

/** An open that found no roll where the person pointed, told on Home under what started it until they act. */
sealed interface Slip {
    val path: String
    val from: From

    /** A folder of `count` rolls: the picker opens inside it. */
    data class Rolls(override val path: String, override val from: From, val count: Int) : Slip

    /** Nothing readable: what the look found instead, if it could read the folder. */
    data class Nothing(override val path: String, override val from: From, val look: Look) : Slip
}

/** A roll opening at the person's ask: its folder, where it was asked, and when, on the clock that never jumps. */
data class Opening(val path: String, val from: From, val since: Long)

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
class RollModel @JvmOverloads constructor(app: Application, private val saved: SavedStateHandle = SavedStateHandle()) : AndroidViewModel(app) {
    private val work = engineThread("oni-work")
    private val strip = engineThread("oni-strip")
    private val prefs = app.getSharedPreferences("roll", Context.MODE_PRIVATE)
    private val engine: Core? get() = Engines.core

    private var stepNow by mutableStateOf(Step.HOME)
    /** The screen shown; a slip told on Home goes as the screen leaves it. */
    var step: Step
        get() = stepNow
        set(value) {
            if (value != Step.HOME) slip = null
            stepNow = value
            keepRecord()
        }
    var roll by mutableStateOf<Roll?>(null)
    var folder by mutableStateOf(prefs.getString("folder", null))
    /** Every roll opened on this phone, the last first. */
    var rolls by mutableStateOf(
        (prefs.getString("rolls", null)?.split('\n') ?: listOfNotNull(folder)).filter { it.isNotEmpty() },
    )
    val tiles = mutableStateMapOf<Int, ImageBitmap>()
    /** Bumped as the tiles are cleared for another roll or a new Prepare: a tile drawn for the last one is dropped. */
    private var generation = 0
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
    /** The roll the person asked to open, until it opens, fails or is stopped; none for the launch's own. */
    var opening by mutableStateOf<Opening?>(null)
    private var openJob: Job? = null
    /** The engine's read of a roll's folder, on the engine's thread; a test lays its own. */
    internal var reader: (String) -> Roll = { core().openRoll(it) }
    var progress by mutableStateOf<Progress?>(null)
    private var accessNow by mutableStateOf(accessOf(saved))
    /**
     * All-files access as Home shows it, kept with the activity's state: a process the system took while the person
     * was in its page keeps what was asked.
     */
    var access: AccessState
        get() = accessNow
        set(value) {
            accessNow = value
            keepAccess(saved, value)
        }
    /** What the last run's end costs the person, until the screen that owns the moment tells it (`claim`). */
    var told by mutableStateOf<Told?>(null)
    /** The last open's slip, if it found no roll; it goes on a new open, a tap on its band, or as Home is left. */
    var slip by mutableStateOf<Slip?>(null)
    /** The fix the last open made on its own, for the notice capsule to say. */
    var fixed by mutableStateOf<Fix?>(null)
    /** The open roll's folder's refusal to be written, the system's words, while the roll cannot keep its edits. */
    var readOnly by mutableStateOf<String?>(null)
    /**
     * Counts of the rolls made ready and the folders refused this run: a ready roll felt as it moves (`Moments`), a
     * refused one shaking what started its open.
     */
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
        told = readEnded(app, prefs)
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

    /** `told`, handed to the screen that tells it if `mine`, and gone from here: no turn of the phone tells it twice. */
    fun claim(mine: (Told) -> Boolean): Told? {
        val t = told?.takeIf(mine) ?: return null
        told = null
        return t
    }

    /** What the app does now, on which roll, written at once: a kill a moment later is read against it at the next launch. */
    private fun keepRecord() {
        val doing = when {
            exporting -> Doing.EXPORTING
            step == Step.PREPARING -> Doing.PREPARING
            step == Step.HOME -> Doing.HOME
            else -> Doing.EDITOR
        }
        prefs.edit().putString("session", record(doing, folder)).commit()
    }

    /** The engine's write of the open photo's edits; a test lays its own. */
    internal var flusher: () -> String? = { core().flush() }
    private var keeping: Job? = null
    /** The last write's refusal, said once until a write goes through. */
    private var refusedWrite: String? = null

    /**
     * An edit made: written `KEEP_AFTER_MS` after the last of a burst, so a kill costs at most that. Unwritten edits are
     * marked at once, kept on disk before the next line runs.
     */
    internal fun keepSoon(): Job {
        if (!prefs.getBoolean("dirty", false)) prefs.edit().putBoolean("dirty", true).commit()
        keeping?.cancel()
        return viewModelScope.launch {
            delay(KEEP_AFTER_MS)
            kept(withContext(work) { runCatching { flusher() } })
            keepMeta()
        }.also { keeping = it }
    }

    /** A write's outcome: clean once it went through; its refusal said once, not at every edit. */
    private fun kept(written: Result<String?>) {
        val refusal = written.getOrElse { written.orSaid(); return }
        if (refusal == null) {
            refusedWrite = null
            prefs.edit().putBoolean("dirty", false).commit()
        } else if (refusal != refusedWrite) {
            refusedWrite = refusal
            said = refusal
        }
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

        override fun presented(width: UInt, height: UInt) = Unit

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

    /** The screen's surface drawn on from now, `width` by `height` pixels. */
    fun attach(surface: Surface, width: Int, height: Int) {
        val e = engine ?: return
        // A surface laid over a photo already open draws it anew: its tile stands in until that first frame lands.
        if (!pictures) photo?.let { waiting = it.index.toInt() }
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

    /** The open photo, or the roll's first when none is. */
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

    /** The strip's tiles a cover keeps beside the open photo's, in the strip's order. */
    private fun others(): List<Bitmap> {
        val open = photo?.index?.toInt()
        return tiles.keys.sorted().filter { it != open && it != flat }.mapNotNull { tiles[it]?.asAndroidBitmap() }.take(COVER_TILES - 1)
    }

    /**
     * Roll `path`'s cover for the home screen, the open photo's tile first: a roll is shown there as it was left, with
     * no engine opened on it. Each tile is written whole then renamed, so the home screen never reads one half written.
     */
    private suspend fun keepTiles(path: String, kept: List<Bitmap>) {
        if (kept.isEmpty()) return
        val dir = coverOf(getApplication(), path)
        covering.withLock {
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                kept.take(COVER_TILES).forEachIndexed { k, b ->
                    runCatching {
                        val part = File(dir, "$k.tmp")
                        part.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, COVER_QUALITY, it) }
                        part.renameTo(File(dir, "$k.jpg"))
                    }
                }
                for (k in kept.size until COVER_TILES) File(dir, "$k.jpg").delete()
            }
        }
        covered++
    }

    /** The open photo's edits written now, on the engine's thread, so a long Prepare never holds the screen. */
    fun flush() = viewModelScope.launch {
        // A roll left for the home screen has had its cover kept as it was left, from its photo drawn anew.
        if (step != Step.HOME) {
            keepMeta()
            val path = folder
            val kept = listOfNotNull(photo?.index?.toInt()?.let { tiles[it]?.asAndroidBitmap() }) + others()
            if (path != null) launch { keepTiles(path, kept) }
        }
        // No engine, nothing to write: a launch left at once builds none.
        if (engine != null) kept(withContext(work) { runCatching { flusher() } })
    }

    /** The surface let go before it is destroyed. */
    fun detach() {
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

    /** The parameter a sideways drag on the photo turns, kept from one run to the next. */
    var dial by mutableStateOf(prefs.getString("dial", null))

    fun pick(id: String) {
        dial = id
        prefs.edit().putString("dial", id).apply()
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
    private suspend fun <T> call(on: kotlinx.coroutines.CoroutineDispatcher = work, f: (Core) -> T): T? =
        withContext(on) { runCatching { f(core()) } }.orSaid()

    /** The value, or null with what the engine refused said on the screen. */
    private fun <T> Result<T>.orSaid(): T? = getOrElse { e ->
        said = (e as? OniException.Failed)?.reason ?: e.message ?: e.toString()
        null
    }

    private fun launchBusy(f: suspend () -> Unit) = viewModelScope.launch {
        busy = true
        try { f() } finally { busy = false }
    }

    /**
     * Roll `path` opened, on its photo left or into Prepare, its wait shown `from` where it was asked (none at launch); a
     * later open or a stop drops its result, the engine's thread running on uninterrupted and the next open behind it.
     */
    fun openRoll(path: String, from: From = From.LAUNCH): Job {
        openJob?.cancel()
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val left = folder to rolls
            try {
                opened(path, from)
            } catch (e: CancellationException) {
                // The engine has read this roll all the same: what was shown of the last one is no longer its.
                roll = null
                photo = null
                readOnly = null
                if (folder != left.first) {
                    folder = left.first
                    rolls = left.second
                    prefs.edit().putString("folder", folder).putString("rolls", rolls.joinToString("\n")).apply()
                }
                throw e
            } finally {
                if (openJob === coroutineContext[Job]) {
                    openJob = null
                    opening = null
                    busy = false
                }
            }
        }
        openJob = job
        opening = Opening(path, from, SystemClock.uptimeMillis()).takeIf { from != From.LAUNCH }
        busy = true
        job.start()
        return job
    }

    /** The open under way stopped at once; its result, still to come from the engine, is dropped. */
    fun cancelOpen() {
        val job = openJob ?: return
        openJob = null
        opening = null
        busy = false
        job.cancel()
    }

    /** The open roll's folder written to again, by the sidecars' own writer, as the app comes back to it. */
    fun probe() {
        if (roll == null || folder == null) return
        viewModelScope.launch {
            val words = withContext(work) { runCatching { core().refusal() } }.getOrNull()
            if (roll != null) readOnly = words
        }
    }

    /** Where `path` leads, a roll opened or a slip told; `from` is what started it, shaken by a slip but at launch. */
    private suspend fun opened(path: String, from: From) {
        slip = null
        fixed = null
        // An open the person asked: what the last run cost is no longer news. The launch's own leaves it to tell.
        if (from != From.LAUNCH) told = null
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        waiting = null
        val way = route(path, ::look, { p -> withContext(work) { runCatching { reader(p) } }.orSaid() }) { it.photos.size }
        if (openJob !== coroutineContext[Job]) throw CancellationException()
        when (way) {
            is Route.Open -> {
                fixed = way.fix
                laid(way.path, way.roll)
            }
            is Route.Rolls -> slipped(Slip.Rolls(path, from, way.count))
            is Route.Empty -> slipped(Slip.Nothing(path, from, way.look))
            Route.Refused -> {}
        }
    }

    /** A slip told on Home; it shakes what started the open, unless the app's own launch did. */
    private fun slipped(s: Slip) {
        slip = s
        if (s.from != From.LAUNCH) refused++
    }

    /** Roll `r`, read from `path`, made the open one, on its photo left or into Prepare. */
    private suspend fun laid(path: String, r: Roll) {
        // A folder that refuses writes opens all the same, its chip the state; the system's words go to the log.
        readOnly = r.refusal
        r.refusal?.let { appendLog(getApplication(), "roll unwritable: $it") }
        folder = path
        rolls = (listOf(path) + rolls.filter { it != path }).take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        tiles.clear()
        generation++
        exported = null
        exportNames = emptyList()
        picture = null
        before = null
        frame = null
        measured.clear()
        roll = r
        photo = null
        flat = r.photos.indexOfFirst { it.lowercase().contains("flat") }.takeIf { it >= 0 }
        val last = prefs.getInt("photo:$path", -1).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        // The wait lasts until the next screen is there: the photo open, or Prepare's first step.
        if (ready == null) toFilm() else shown(ready)
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /** Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. */
    fun startPrepare() = launchBusy { toFilm() }

    /** Roll `path`, whose Prepare was cut short, opened and prepared again from its first step. */
    fun prepareAgain(path: String) = viewModelScope.launch {
        openRoll(path, From.HERO).join()
        if (folder == path && step == Step.EDITOR) startPrepare()
    }

    private suspend fun toFilm() {
        framing?.cancel()
        // A roll prepared before starts again from its own film and stock.
        roll?.film?.let { film = it }
        brands = call { it.stocks(film) } ?: listOf()
        stock = roll?.stock?.takeIf { key -> brands.any { b -> b.stocks.any { it.key == key } } } ?: call { it.defaultStock(film) }
        step = Step.FILM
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
        generation++
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    fun stop() {
        stopAsked = true
        if (begun) engine?.stop()
    }

    fun open(index: Int) = viewModelScope.launch { shown(index) }

    private suspend fun shown(index: Int) {
        val left = photo?.index?.toInt()
        picking = false
        comparing = false
        zoom = null
        // The pictures stand in for the surface, which lands no first frame to lift the wait.
        waiting = if (pictures) null else index
        val p = call { it.openPhoto(index.toUInt()) }
        if (p == null) {
            waiting = null
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return
        }
        photo = p
        prefs.edit().putInt("photo:$folder", index).apply()
        if (step == Step.PREPARING) readied++
        step = Step.EDITOR
        blocks = call { it.panel() } ?: listOf()
        picture = null
        before = null
        redraw()
        if (left != null && left != index) tile(left, true)
    }

    /** Tile `i` of the strip, drawn once the open photo has landed, again when `fresh` says its photo changed. */
    fun tile(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i)) return
        viewModelScope.launch { load(i, fresh) }
    }

    /** Tile `i` drawn on the caller's own scope, so a cell scrolled away before its turn drops its tile; the old one shown until then. */
    suspend fun load(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i)) return
        snapshotFlow { waiting }.first { it == null }
        val g = generation
        val tile = call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) tiles[i] = tile
    }

    private fun edited(f: (Core) -> Unit) = viewModelScope.launch {
        before = null
        blocks = call { f(it); it.panel() } ?: return@launch
        photo = call { it.photo() } ?: photo
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        redraw()
        keepSoon()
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

    fun undo() = edited { it.undo() }

    fun redo() = edited { it.redo() }

    fun reset() = edited { it.reset() }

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
        keepRecord()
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
        keepRecord()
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
        keepMeta()
        step = Step.HOME
        // No first frame is coming once the editor is left: a tile asked from now waits for none.
        waiting = null
        val path = folder ?: return
        val open = photo?.index?.toInt()
        val stale = open?.let { tiles[it]?.asAndroidBitmap() }
        val others = others()
        viewModelScope.launch {
            // The open photo drawn on the engine's thread behind its edits, before any other roll it is asked to open;
            // a photo that cannot be drawn keeps its strip tile, its own failure said where it is edited.
            val main = call { core ->
                core.flush()
                open?.let { runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }
            }?.image()?.asAndroidBitmap()
            keepTiles(path, listOfNotNull(main ?: stale) + others)
        }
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

/** The access kept in `saved`, or none asked yet. */
private fun accessOf(saved: SavedStateHandle): AccessState {
    val phase = saved.get<String>("access.phase")?.let { runCatching { Phase.valueOf(it) }.getOrNull() } ?: return AccessState()
    return AccessState(phase, saved["access.pending"], saved["access.listed"] ?: false, saved["access.lost"], saved["access.just"] ?: false)
}

private fun keepAccess(saved: SavedStateHandle, s: AccessState) {
    saved["access.phase"] = s.phase.name
    saved["access.pending"] = s.pending
    saved["access.listed"] = s.listed
    saved["access.lost"] = s.lost
    saved["access.just"] = s.justGranted
}
