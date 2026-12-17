package fr.courtillon.onimobile.roll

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
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Watcher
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
    return b.asImageBitmap()
}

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
    var said by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var progress by mutableStateOf<Progress?>(null)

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
                call { it.setSlider(id, at); it.panel() }?.let { blocks = it }
                if (pictures) call { it.render((SHARP / 2).toUInt(), false) }?.let { picture = it.bitmap() }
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
        return app.getString(fr.courtillon.onimobile.R.string.last_run_ended, what, last.description ?: "", last.status, last.rss / 1024)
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
            Core(File(app.filesDir, "support").path, File(app.cacheDir, "caches").path, Locale.getDefault().language).also {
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
            call { it.render(SHARP.toUInt(), false) }?.let { picture = it.bitmap() }
        }
    }

    /** The open photo's edits written now, on the engine's thread, so a long Prepare never holds the screen. */
    /** Roll `path`'s photo count and prepared count, as it was left. */
    fun meta(path: String): Pair<Int, Int>? = metaOf(prefs, path)

    /** A count bumped as a roll's cover is written, which the home screen reads again. */
    var covered by mutableStateOf(0)

    /**
     * The open roll's cover kept for the home screen: the tiles shown last, the open photo's first, and its counts. A
     * roll is shown there as it was left, with no engine opened on it.
     */
    private fun keepCover() {
        val path = folder ?: return
        val r = roll ?: return
        val open = photo?.index?.toInt()
        val order = listOfNotNull(open) + tiles.keys.sorted().filter { it != open && it != flat }
        val kept = order.mapNotNull { tiles[it]?.asAndroidBitmap() }.take(COVER_TILES)
        val count = r.photos.indices.count { it != flat }
        val ready = r.prepared.withIndex().count { (i, p) -> p && i != flat }
        prefs.edit().putString("meta:$path", "$count;$ready").apply()
        if (kept.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val dir = coverOf(app, path)
            dir.mkdirs()
            kept.forEachIndexed { k, b -> runCatching { File(dir, "$k.jpg").outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, COVER_QUALITY, it) } } }
            for (k in kept.size until COVER_TILES) File(dir, "$k.jpg").delete()
            withContext(Dispatchers.Main) { covered++ }
        }
    }

    fun flush() = viewModelScope.launch {
        keepCover()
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

    fun openRoll(path: String) = launchBusy {
        val r = call { it.openRoll(path) } ?: return@launchBusy
        if (r.photos.isEmpty()) {
            said = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.no_photo)
            return@launchBusy
        }
        r.refusal?.let { said = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.unwritable, it) }
        folder = path
        rolls = (listOf(path) + rolls.filter { it != path }).take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        tiles.clear()
        roll = r
        photo = null
        flat = r.photos.indexOfFirst { it.lowercase().contains("flat") }.takeIf { it >= 0 }
        val last = prefs.getInt("photo:$path", -1).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        if (ready == null) startPrepare() else open(ready)
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    fun startPrepare() = launchBusy {
        brands = call { it.stocks(film) } ?: listOf()
        stock = call { it.defaultStock(film) }
        step = Step.FILM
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
        viewModelScope.launch { loadFrame() }
    }

    private suspend fun loadFrame() {
        frame = null
        frame = call { it.preparePicture(shown.toUInt(), film, 1600u) }?.bitmap()
    }

    fun prepare() = viewModelScope.launch {
        val chosen = stock ?: return@launch
        measured.clear()
        prepareBegan = SystemClock.elapsedRealtime()
        step = Step.PREPARING
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                progress = withContext(Dispatchers.Default) { engine?.progress() }
                val since = measured.size.toUInt()
                val fresh = withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }
                if (!fresh.isNullOrEmpty()) measured.addAll(fresh)
                delay(150)
            }
        }
        val written = call { it.prepare(film, chosen, window) }
        watch.cancel()
        progress = null
        val path = folder
        if (written == null || path == null) {
            step = Step.FILM
            return@launch
        }
        call { it.openRoll(path) }?.let { roll = it }
        tiles.clear()
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    fun stop() {
        engine?.stop()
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
        viewModelScope.launch { load(i) }
    }

    /** Tile `i` drawn on the caller's own scope, so a cell scrolled away before its turn drops its tile. */
    suspend fun load(i: Int) {
        if (tiles.containsKey(i)) return
        snapshotFlow { waiting }.first { it == null }
        call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.let { tiles[i] = it.bitmap() }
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

    /** The value or key still waiting lands before the step ends, never after it as a step of its own. */
    fun release() {
        val last = slides.tryReceive().getOrNull()
        val key = aims.tryReceive().getOrNull()
        edited {
            if (last != null) it.setSlider(last.first, last.second)
            // A key that finds nothing to read still lets the hand go.
            if (key != null) runCatching { it.press(key) }.onFailure { e -> said = (e as? OniException.Failed)?.reason ?: e.message }
            it.endGesture()
        }
    }

    /** The interface covers the photo's foot by `bottom` pixels: the photo is laid above it, sharp once `settled`. */
    fun inset(bottom: Float, settled: Boolean) {
        engine?.inset(bottom.toDouble(), settled)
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
        if (!pictures) engine?.compare(on)
        else if (on && before == null) viewModelScope.launch { before = call { it.render(SHARP.toUInt(), true) }?.bitmap() }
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
        val began = SystemClock.elapsedRealtime()
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                progress = withContext(Dispatchers.Default) { engine?.progress() }
                elapsed = ((SystemClock.elapsedRealtime() - began) / 1000).toInt()
                delay(250)
            }
        }
        val written = call { it.export(which, jpeg) }
        watch.cancel()
        progress = null
        exporting = false
        written?.let {
            exported = it
            scan(it.files)
        }
    }

    /** Back to the home screen at once; the photo's edits are written behind it, its tile drawn again after them. */
    fun home() {
        keepCover()
        step = Step.HOME
        viewModelScope.launch {
            call { it.flush() }
            photo?.index?.toInt()?.let { tile(it, true) }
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
