package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ui.id
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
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
import uniffi.oni_mobile_ffi.PrepareFault
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Window

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, FILM, WINDOW, PREPARING, EDITOR }

/** How a Prepare ended short of the editor: stopped by the person, or failed in the engine. */
enum class Ended { STOPPED, FAILED }

private const val TILE = 256
/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

/** The rolls the home screen offers again. */
private const val ROLLS_KEPT = 30
/** The window step's frames, this long on their long side; before any is read, a 3:2 frame's shape. */
private const val PREVIEW_SIDE = 1600u
private const val DEFAULT_ASPECT = 1.5f

/** The tiles a roll's cover keeps, and their JPEG quality. */
const val COVER_TILES = 3
private const val COVER_QUALITY = 85
/** The side the open photo's cover is rendered at: the home screen's wide cover shows it at about this size. */
private const val COVER_SIDE = 1024

/** Where a roll's cover lies in the app's cache: its tiles, `0.jpg` the photo left open. */
fun coverOf(context: android.content.Context, path: String) = File(context.cacheDir, "covers/${Integer.toHexString(path.hashCode())}")

/** A roll's photo count and how many are prepared, as its cover kept them; none for a roll never left. */
fun metaOf(prefs: android.content.SharedPreferences, path: String): Pair<Int, Int>? =
    prefs.getString("meta:$path", null)?.split(';')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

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
internal object Engines {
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
    var progress by mutableStateOf<Progress?>(null)
    /** Counts of the rolls made ready and the folders refused this run, each felt as it moves (`Moments`). */
    var readied by mutableIntStateOf(0)
        private set
    var refused by mutableIntStateOf(0)
        private set

    /** Each film type's stock last set while the app runs: a type switched back to finds it. */
    private val lastStock = mutableMapOf<Film, String>()
    /** The open roll's Prepare choices; the properties below read them, set by hand only for a picture of a state. */
    var prep by mutableStateOf(Prepare(prefs, "", viewModelScope, lastStock))
        private set
    var film: Film
        get() = prep.choice.film
        set(value) = prep.lay(prep.choice.copy(film = value))
    var brands by mutableStateOf(listOf<Brand>())
    var stock: String?
        get() = prep.choice.stock
        set(value) = prep.lay(prep.choice.copy(stock = value))
    var flat: Int?
        get() = prep.choice.flat
        set(value) = prep.lay(prep.choice.copy(flat = value))
    /** The film type the tabs show while its stocks are asked. */
    var asked by mutableStateOf<Film?>(null)
    /** The flat-field the engine could not read: the step stays, says so, and Continue stays live. */
    var flatUnread by mutableStateOf(false)
    /** Whether the engine was given this visit's flat-field, which a Back to the photo then gives back. */
    private var flatSent = false
    var shown by mutableStateOf(0)
    var frame by mutableStateOf<ImageBitmap?>(null)
    /** The shown frame's width over its height, the last one read's until another lands. */
    var frameAspect by mutableStateOf(DEFAULT_ASPECT)
    /** Whether the frame shown was asked and could not be read: the last one read stays. */
    var frameFailed by mutableStateOf(false)
    /** Whether a frame is being read for the window step. */
    var frameLoading by mutableStateOf(false)
        internal set
    /** Prepare's frames as they are measured, in that order, each its negative as the measure read it. */
    val measured = mutableStateListOf<Shown>()
    /** When the running Prepare began, on the clock that never jumps. */
    var prepareBegan by mutableStateOf(0L)
    var window: Window
        get() = prep.window
        set(value) = prep.lay(w = value)
    /** Where the window step's window came from when it opened. */
    var windowSource by mutableStateOf(WindowSource.DEFAULT)
    private val windows = WindowMemory(prefs)
    /** How the last Prepare ended on the window step, every choice kept; none once the window is touched or left. */
    var ended by mutableStateOf<Ended?>(null)
    /** What failed in that end, the engine's measure or the roll's writing, which the notice names. */
    var endedKind by mutableStateOf<PrepareFault?>(null)
    /** The engine's words on that end, shown only under Details and carried by the log. */
    var endedWhy = ""
    /** Whether the notice telling that end still shows: a hand on the window, a frame stepped or its close key sends it. */
    var notice by mutableStateOf(false)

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

    /** Roll `path`'s photo count and prepared count, as it was left. */
    fun meta(path: String): Pair<Int, Int>? = metaOf(prefs, path)

    /** A count bumped as a roll's cover is written, which the home screen reads again. */
    var covered by mutableStateOf(0)

    /** One cover written at a time: the home screen's and the one kept as the app leaves the screen meet otherwise. */
    private val covering = Mutex()

    /** The open roll's photo count and prepared count, kept for its cover. */
    private fun keepMeta() {
        val path = folder ?: return
        val r = roll ?: return
        val count = r.photos.indices.count { it != flat }
        val ready = r.prepared.withIndex().count { (i, p) -> p && i != flat }
        prefs.edit().putString("meta:$path", "$count;$ready").apply()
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
        if (engine != null) call { it.flush() }?.let { said = it }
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

    /** `f` on the engine's thread; what it refused is said on the screen, unless `said` is false, and answers null. */
    private suspend fun <T> call(on: kotlinx.coroutines.CoroutineDispatcher = work, said: Boolean = true, f: (Core) -> T): T? {
        val result = withContext(on) { runCatching { f(core()) } }
        return result.getOrElse { e ->
            if (said) this.said = (e as? OniException.Failed)?.reason ?: e.message ?: e.toString()
            null
        }
    }

    /** Work under way: busy while any runs, so a job cancelled for a later one never clears the later's wait. */
    private var running = 0

    private fun launchBusy(f: suspend () -> Unit) = viewModelScope.launch {
        running++
        busy = true
        try { f() } finally {
            running--
            busy = running > 0
        }
    }

    /** The last job of one kind: a later one cancels it, so only the latest ask lands. */
    private var latest: Job? = null

    private fun launchLatest(f: suspend () -> Unit): Job {
        latest?.cancel()
        return launchBusy(f).also { latest = it }
    }

    /** Whether photo `i` of the open roll is still on the disk. */
    private fun exists(i: Int): Boolean {
        val path = folder ?: return false
        return roll?.photos?.getOrNull(i)?.let { File(path, it).isFile } == true
    }

    fun openRoll(path: String) = launchBusy {
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        waiting = null
        val r = call { it.openRoll(path) } ?: return@launchBusy
        if (r.photos.isEmpty()) {
            refused++
            tell(getApplication<Application>().getString(fr.courtillon.onimobile.R.string.no_photo))
            return@launchBusy
        }
        // The system's own words go to the log, which the dialog then offers; the person is told what it means.
        r.refusal?.let {
            appendLog(getApplication(), "roll unwritable: $it")
            said = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.unwritable)
        }
        folder = path
        val all = listOf(path) + rolls.filter { it != path }
        // A roll pushed off the home screen leaves its choices behind with it.
        all.drop(ROLLS_KEPT).forEach { Prepare.forget(prefs, it) }
        rolls = all.take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        tiles.clear()
        generation++
        exported = null
        exportNames = emptyList()
        picture = null
        before = null
        frame = null
        frameBy = null
        flatGiven = false
        frameFailed = false
        measured.clear()
        roll = r
        photo = null
        prep = Prepare(prefs, path, viewModelScope, lastStock).apply { open(r, ::exists) }
        val last = prefs.getInt("photo:$path", -1).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        if (ready == null) startPrepare() else open(ready)
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /**
     * Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. It
     * opens on the record's choices; a record left on the window's step opens that step again over this one.
     */
    fun startPrepare() = launchBusy {
        framing?.cancel()
        latest?.cancel()
        settled()
        val r = roll ?: return@launchBusy
        val path = folder ?: return@launchBusy
        val p = Prepare(prefs, path, viewModelScope, lastStock)
        val f = p.film(r)
        val listed = call { it.stocks(f) } ?: listOf()
        val default = call { it.defaultStock(f) }
        brands = listed
        p.start(r, listed, default, again = photo != null, exists = ::exists)
        prep = p
        asked = null
        flatUnread = false
        flatSent = false
        // The film beside the first step is the roll's first photo, read now so the window step finds it in place.
        shown = firstPhoto()
        framing = viewModelScope.launch { loadFrame() }
        step = Step.FILM
        if (p.resume) toWindow()
    }

    /** Back from the window to the film's step, the stock chosen there kept. */
    fun backToFilm() {
        framing?.cancel()
        settled()
        prep.backToFilm()
        step = Step.FILM
    }

    /** The window laid anew by the hand: a choice of its own, so the last Prepare's end is no longer told. */
    fun adjust(to: Window) {
        moveWindow(to)
        settled()
    }

    /** The last Prepare's end forgotten, its notice gone. */
    private fun settled() {
        ended = null
        endedKind = null
        endedWhy = ""
        notice = false
    }

    /**
     * Back from the film's step: a roll never prepared goes home, its choices kept; one prepared before returns to its
     * photo with the choices it came with, the engine's flat-field given back if this visit changed it.
     */
    fun leaveFilm() {
        latest?.cancel()
        asked = null
        if (prep.leave() == Step.HOME) return home()
        if (flatSent) launchBusy { call { it.setFlat(flat?.toUInt()) } }
        flatGiven = false
        step = Step.EDITOR
    }

    /** Another film type, its stocks asked of the engine; a later switch cancels this one. */
    fun chooseFilm(f: Film) {
        asked = f
        launchLatest {
            val listed = call { it.stocks(f) } ?: listOf()
            val default = call { it.defaultStock(f) }
            brands = listed
            prep.film(f, listed, default)
            asked = null
            if (step == Step.FILM) reframe()
        }
    }

    /** The shown frame read again for the film and flat-field now chosen, the last one held until it lands. */
    private fun reframe() {
        framing?.cancel()
        framing = viewModelScope.launch { loadFrame() }
    }

    fun chooseStock(key: String) = prep.stock(key)

    fun chooseFlat(i: Int?) {
        flatUnread = false
        prep.flat(i)
        // The film beside the step is never the flat-field.
        if (shown == flat) {
            shown = firstPhoto()
            reframe()
        }
    }

    /** The window laid by the hand, written once it rests. */
    fun moveWindow(w: Window) = prep.moved(w)

    fun toWindow() = launchBusy {
        // A flat-field the engine refuses keeps the step, said on it, never in a dialog.
        val read = withContext(work) { runCatching { core().setFlat(flat?.toUInt()) } }.isSuccess
        flatUnread = !read
        if (!read) return@launchBusy
        flatSent = true
        given = flat
        flatGiven = true
        // The window in hand on this roll wins; else the one it was last prepared with, the last roll's, the default.
        if (!prep.windowLaid) windows.read(folder).let { (w, from) -> prep.opened(w); windowSource = from }
        prep.toWindow()
        if (shown == flat || roll?.photos?.indices?.contains(shown) != true) shown = firstPhoto()
        step = Step.WINDOW
        // The frame already in place stays unless it was read through another film or flat-field.
        if (frame == null || frameBy != Read(film, flat)) reframe()
    }

    /** The film and the flat-field the engine read a frame through. */
    private data class Read(val film: Film, val flat: Int?)
    /** The flat-field last given to the engine, unknown until one is. */
    private var given: Int? = null
    private var flatGiven = false
    /** What the shown frame was read through; none when the engine's flat-field was not known then. */
    private var frameBy: Read? = null

    /** The stock roll `path` waits to be prepared on, as its last visit left it. */
    fun waitingOn(path: String): String? = Prepare.waitingOn(prefs, path)

    fun showFrame(by: Int) {
        val count = roll?.photos?.size ?: return
        var next = shown
        do { next = (next + by + count) % count } while (next == flat && count > 1)
        shown = next
        notice = false
        // Only the frame shown last is read: one left queued would hold the engine's thread for nothing.
        framing?.cancel()
        framing = viewModelScope.launch { loadFrame() }
    }

    /** The frame the window step is reading, if one is in flight. */
    private var framing: Job? = null

    /** The frame shown read, the last one kept on screen meanwhile; one read for a frame no longer shown is dropped. */
    private suspend fun loadFrame() {
        val index = shown
        val f = film
        val by = if (flatGiven) Read(f, given) else null
        frameLoading = true
        try {
            // A frame that cannot be read is said under it, not in a dialog: the last one read stays.
            val read = call(said = false) { it.preparePicture(index.toUInt(), f, PREVIEW_SIDE) }?.image()
            if (index != shown) return
            frameFailed = read == null
            if (read != null) {
                frame = read
                frameAspect = read.width.toFloat() / read.height
                frameBy = by
            }
        } finally {
            if (index == shown) frameLoading = false
        }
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
        folder?.let { windows.write(it, window) }
        stopAsked = false
        begun = false
        settled()
        measured.clear()
        prepareBegan = SystemClock.elapsedRealtime()
        step = Step.PREPARING
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                val p = withContext(Dispatchers.Default) { engine?.progress() }
                if (seen(p)) {
                    progress = p
                    catchUp()
                }
                delay(150)
            }
        }
        // Prepare's end is its own to tell on the window step: a stop or a failure never reaches the app's dialog.
        val written = withContext(work) { runCatching { core().prepare(film, chosen, window) } }
        watch.cancel()
        progress = null
        val path = folder
        if (written.isFailure || path == null) {
            val failure = if (stopAsked) null else withContext(work) { runCatching { core().prepareFailure() }.getOrNull() }
            val e = written.exceptionOrNull()
            ended(if (stopAsked) Ended.STOPPED else Ended.FAILED, failure?.kind, failure?.reason ?: (e as? OniException.Failed)?.reason ?: e?.message ?: "")
            return@launch
        }
        call { it.openRoll(path) }?.let { roll = it }
        tiles.clear()
        generation++
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    /** The frames measured since the last read added to `measured`, in the order the engine measured them. */
    private suspend fun catchUp() {
        val since = measured.size.toUInt()
        val fresh = withContext(Dispatchers.Default) {
            runCatching { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }.getOrNull()
        }
        if (!fresh.isNullOrEmpty()) measured.addAll(fresh)
    }

    /**
     * Back on the window step with the film, stock, flat-field, window and shown photo kept: the engine names no photo,
     * so the end names none either.
     */
    private fun ended(how: Ended, kind: PrepareFault?, why: String) {
        ended = how
        endedKind = if (how == Ended.FAILED) kind ?: PrepareFault.UNMEASURED else null
        endedWhy = why
        notice = true
        step = Step.WINDOW
    }

    /** The window step's key: a retry after a failure, else the Prepare it starts. */
    val retrying: Boolean get() = ended == Ended.FAILED

    fun stop() {
        stopAsked = true
        if (begun) engine?.stop()
    }

    fun open(index: Int) = viewModelScope.launch {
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
            return@launch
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
        keepMeta()
        settled()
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
