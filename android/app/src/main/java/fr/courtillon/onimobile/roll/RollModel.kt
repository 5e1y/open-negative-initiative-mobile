package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ui.id
import fr.courtillon.onimobile.ds.DS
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
import kotlinx.coroutines.coroutineScope
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Edge
import uniffi.oni_mobile_ffi.Extent
import uniffi.oni_mobile_ffi.Mat
import fr.courtillon.onimobile.ds.Rest
import androidx.compose.runtime.mutableFloatStateOf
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
import fr.courtillon.onimobile.roll.Trouble.Kind.EXPORT
import fr.courtillon.onimobile.roll.Trouble.Kind.KEEP
import fr.courtillon.onimobile.roll.Trouble.Kind.OPEN_PHOTO
import fr.courtillon.onimobile.roll.Trouble.Kind.OPEN_ROLL
import fr.courtillon.onimobile.roll.Trouble.Kind.OTHER
import fr.courtillon.onimobile.roll.Trouble.Kind.READ_ONLY

/** A gesture told once over the photo, each under its own preference: Before by holding it, 100 % by a double tap. */
enum class Whisper(val key: String, val kind: NoticeKind) {
    BEFORE("whisper.before", NoticeKind.WHISPER_BEFORE),
    FULL("whisper.full", NoticeKind.WHISPER_FULL),
}

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, FILM, WINDOW, PREPARING, EDITOR }

private const val TILE = 256
/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

/** `ApplicationExitInfo.REASON_MEMORY_LIMITER`, which only API 35 names. */
private const val MEMORY_LIMITER = 17

/** The folder an export writes in, inside its roll's. */
private const val EXPORTS = "exports"

/** The rolls the home screen offers again. */
private const val ROLLS_KEPT = 30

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
    /** Bumped as the tiles are cleared for another roll or a new Prepare: a tile drawn for the last one is dropped. */
    private var generation = 0
    /** The fault said whole, one card at a time, and the passing fact said a moment; the screens pick their words. */
    var trouble by mutableStateOf<Trouble?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    private val troubles = TroubleQueue(DS.TroubleStyle.repeatMs) { SystemClock.elapsedRealtime() }
    private var noticed = 0
    /** The fall back to pictures said once a roll's session. */
    private var fallbackSaid = false
    /** How many times in a row each photo refused to open: a second refusal moves on rather than tries again. */
    private val refusals = mutableMapOf<Int, Int>()
    /** The folder picker opened again at a folder: the activity hands it over while it is on screen. */
    var chooseAgain: ((String) -> Unit)? = null

    /** `t` said, or queued behind the card shown; `again` when the person asked for what failed once more. */
    fun raise(t: Trouble, again: Boolean = false) {
        if (troubles.offer(t, again)) trouble = troubles.shown
    }

    /** The card shown closed, the next one waiting said in its place. */
    fun closeTrouble() {
        trouble = troubles.close()
    }

    /** A passing fact said on the screen shown, `on`, or on any if none. */
    fun notify(kind: NoticeKind, action: NoticeAction? = null, on: Step? = step) {
        notice = Notice(kind, action, ++noticed, on)
    }

    /** Notice `n` gone, by its life or the hand; a newer one stays. */
    fun noticeGone(n: Notice) {
        if (notice?.id == n.id) notice = null
    }

    /** A line of the app's own in the engine's log, which the log share hands on, written off the main thread. */
    private fun log(text: String) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { appendLog(app, "app: $text") }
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
    /** The photo whose first frame the screen still waits for, its tile standing in for it. */
    var waiting by mutableStateOf<Int?>(null)
    /** Before asked, and how far the photo before any edit is laid over it now, 0 to 1. */
    var comparing by mutableStateOf(false)
    /** The work signal on the chrome's edge: real work held past a grace, hidden while Before is held. */
    var signalling by mutableStateOf(false)
    var share by mutableFloatStateOf(0f)
    /** The open photo's full resolution as its header says it, which 100 % is measured against. */
    var fullSize by mutableStateOf<Extent?>(null)
    /** The rest the panel's sheet opens on: the last a hand left it on, kept from one run to the next. */
    var sheetRest by mutableStateOf(prefs.getString("sheet_rest", null)?.let { runCatching { Rest.valueOf(it) }.getOrNull() } ?: Rest.HALF)
        private set

    fun keepRest(rest: Rest) {
        if (rest != Rest.PEEK && rest != Rest.HALF) return
        sheetRest = rest
        prefs.edit().putString("sheet_rest", rest.name).apply()
    }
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

    /** The language this model last set the engine's words in. */
    private var spoken: String? = null

    private val slides = Channel<Pair<String, Float>>(Channel.CONFLATED)
    /** The key a finger's detent lights under a held hand: the latest pressed, one in flight. */
    private val aims = Channel<String>(Channel.CONFLATED)

    init {
        lastEnded(app)?.let { (kind, what) -> notify(kind, if (kind == NoticeKind.CLOSED_CRASH) NoticeAction.Details(what) else null, on = null) }
        Engines.core?.let { listen(it) }
        viewModelScope.launch {
            val asked = snapshotFlow {
                when {
                    comparing -> Work.HIDDEN
                    waiting != null || busy -> Work.UNDER_WAY
                    else -> Work.NONE
                }
            }
            signal(asked, SystemClock::uptimeMillis) { signalling = it }
        }
        viewModelScope.launch {
            for (id in aims) {
                call(OTHER) { it.press(id) }
                call(OTHER) { it.panel() }?.let { blocks = it }
                photo = call(OTHER) { it.photo() } ?: photo
            }
        }
        viewModelScope.launch {
            for ((id, at) in slides) {
                // The slider alone is read back under the finger; the whole panel once the hand lifts.
                call(OTHER) { it.setSlider(id, at) }?.let { moved -> blocks = blocks.map { b -> b.copy(controls = b.controls.map { c -> if (c.id() == moved.id()) moved else c }) } }
                if (pictures) call(OTHER) { it.render((SHARP / 2).toUInt(), false) }?.let { picture = it.image() }
            }
        }
    }

    /**
     * What ended the last run when neither the person nor an update did: the system taking its memory back, or a
     * crash, with the system's word for it; its signal, memory and status go to the log alone.
     */
    private fun lastEnded(app: Application): Pair<NoticeKind, String>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = app.getSystemService(ActivityManager::class.java) ?: return null
        val last = manager.getHistoricalProcessExitReasons(app.packageName, 0, 1).firstOrNull() ?: return null
        if (last.timestamp <= prefs.getLong("ended", 0L)) return null
        prefs.edit().putLong("ended", last.timestamp).apply()
        // A run the person was using, or one the system killed for memory: a cached app let go of otherwise is no news.
        if (last.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE && last.reason != ApplicationExitInfo.REASON_LOW_MEMORY) return null
        val (kind, what) = when (last.reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> NoticeKind.CLOSED_MEMORY to "low memory"
            // REASON_MEMORY_LIMITER, which API 35 names.
            MEMORY_LIMITER -> NoticeKind.CLOSED_MEMORY to "memory limit"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> NoticeKind.CLOSED_MEMORY to "too many resources"
            ApplicationExitInfo.REASON_CRASH -> NoticeKind.CLOSED_CRASH to "crash"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> NoticeKind.CLOSED_CRASH to "native crash"
            ApplicationExitInfo.REASON_SIGNALED -> NoticeKind.CLOSED_CRASH to "signal"
            ApplicationExitInfo.REASON_ANR -> NoticeKind.CLOSED_CRASH to "not responding"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> NoticeKind.CLOSED_CRASH to "start failed"
            else -> return null
        }
        appendLog(app, "last run ended: $what, ${last.description ?: ""}, status ${last.status}, ${last.rss / 1024} MB")
        return kind to listOfNotNull(what, last.description?.takeIf { it.isNotBlank() }).joinToString(": ")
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
            // The language the app's own words resolved to, so the engine's readouts set its decimal mark alike.
            val language = app.resources.configuration.locales[0].language
            spoken = language
            Core(supportDir(app).path, File(app.cacheDir, "caches").path, language).also {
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
            viewModelScope.launch(Dispatchers.Main) { refusedOn(reason, reason.contains("surface")) }
        }
    })

    /**
     * The screen refused `reason`: a `surface` refused shows the photo as pictures from now, said once a roll's session
     * and its words kept in the log; any other refusal, or one while pictures already stand in, is a fault said whole.
     */
    private fun refusedOn(reason: String, surface: Boolean) {
        if (!surface || pictures) return raise(Trouble(OTHER, reason, fault = true, recover = null))
        log("pictures stand in for the screen: $reason")
        pictures = true
        waiting = null
        redraw()
        if (!fallbackSaid) {
            fallbackSaid = true
            notify(NoticeKind.FALLBACK)
        }
    }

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
        runCatching { e.attach(Native.window(surface).toULong(), width.toUInt(), height.toUInt()) }.onFailure { refusedOn(reasonOf(it), true) }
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
            call(OTHER) { it.render(SHARP.toUInt(), false) }?.let { picture = it.image() }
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
        if (engine != null) keep(false)
    }

    /** The open photo's edits written; a refusal is said with the way to try again, `again` when the person asked. */
    private suspend fun keep(again: Boolean) {
        val tried = attempt { it.flush() }
        kept(tried.getOrElse { reasonOf(it) }, again)
    }

    /** Whether the last flush was refused: the next one that holds says the writing is back. */
    private var unsaved = false

    /** A flush's `refusal`, none if it held, said on its card with the way to try again; one that holds after a refusal is told. */
    private fun kept(refusal: String?, again: Boolean) {
        if (refusal == null) {
            if (unsaved) notify(NoticeKind.RESTORED)
            unsaved = false
            return
        }
        unsaved = true
        raise(Trouble(KEEP, refusal, fault = true, recover = { viewModelScope.launch { keep(true) } }), again)
    }

    /** The surface let go before it is destroyed. */
    fun detach() {
        engine?.detach()
    }

    /** A pinch and a drag on the photo, in screen pixels. */
    fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float) {
        val e = engine ?: return
        // Untold, the view stands fitted: its scale then is what a pinch is measured against.
        if (this.zoom == null) e.zoom().let { if (it.fitted) fit = it.scale }
        e.gesture(zoom.toDouble(), x.toDouble(), y.toDouble(), dx.toDouble(), dy.toDouble())
        if (zoom != 1f) told(e)
    }

    private fun told(e: Core) {
        val z = e.zoom()
        if (z.fitted) fit = z.scale
        zoom = z
        zoomTold++
    }

    /** The view set whole: `scale` against the full resolution (null fits it), the photo's point `cx`, `cy` centred. */
    fun view(scale: Double?, cx: Double, cy: Double) {
        val e = engine ?: return
        e.setView(scale, cx, cy)
        told(e)
    }

    /** The pictures' own zoom told, as the engine's is: fitted, or its scale against the full resolution. */
    fun framed(fitted: Boolean, scale: Double) {
        zoom = Zoom(fitted, scale)
        zoomTold++
    }

    /** The mat the photo is fitted in from now on, in the surface's pixels. */
    fun mat(mat: Mat) {
        engine?.mat(mat)
    }
    /** The scale of the view fitted, as last told. */
    private var fit = 0.0

    /** The parameter a sideways drag on the photo turns, kept from one run to the next. */
    var dial by mutableStateOf(prefs.getString("dial", null))

    fun pick(id: String) {
        dial = id
        prefs.edit().putString("dial", id).apply()
    }

    init {
        // A hand taught by the one hint of earlier runs has walked; its turn is taught once more.
        if (prefs.getBoolean("taught", false) && !prefs.contains("walked")) {
            prefs.edit().putBoolean("walked", true).remove("taught").apply()
        }
    }

    /** Whether the hand has walked the carousel onto another row, and turned a value by its own travel: each lesson's end. */
    var walked by mutableStateOf(prefs.getBoolean("walked", false))
        private set
    var turned by mutableStateOf(prefs.getBoolean("turned", false))
        private set

    fun walked() {
        if (walked) return
        walked = true
        prefs.edit().putBoolean("walked", true).apply()
    }

    fun turned() {
        if (turned) return
        turned = true
        prefs.edit().putBoolean("turned", true).apply()
    }

    /** Whether the photo was ever held to show it before its edits. */
    var held by mutableStateOf(prefs.getBoolean("held", false))
        private set

    /** The edits made on the open frame, counted afresh as another opens. */
    var editsOn by mutableIntStateOf(0)
        private set

    /** An edit lifted on the open frame: past a few, a hand that never held the photo is told it can. */
    fun edited() {
        editsOn++
        if (editsOn == DS.LessonStyle.beforeEdits && !held) whisper(Whisper.BEFORE)
    }

    private var whisperedNow = false

    /**
     * A gesture whispered once ever, one a run, as a notice under the bar; never over a notice already shown, which
     * leaves it for a later turn.
     */
    fun whisper(w: Whisper) {
        if (whisperedNow || prefs.getBoolean(w.key, false) || notice.let { it != null && (it.on == null || it.on == step) }) return
        whisperedNow = true
        prefs.edit().putBoolean(w.key, true).apply()
        notify(w.kind, on = Step.EDITOR)
    }

    /** The view's scale against the photo fitted, once a pinch has told it; none while it stands fitted. */
    fun magnified(): Double? {
        val z = zoom ?: return null
        return if (z.fitted || fit <= 0.0) null else z.scale / fit
    }

    fun fold(block: String) {
        folded = if (block in folded) folded - block else folded + block
        prefs.edit().putStringSet("folded", folded).apply()
    }

    fun settle() {
        engine?.settle()
    }

    /** A tap at `x`, `y` on the screen while the base is picked: the bare film under it, if it lies on the photo. */
    fun tapped(x: Float, y: Float) {
        if (!picking) return
        val at = engine?.onPhoto(x.toDouble(), y.toDouble()) ?: return
        pickAt(at[0], at[1])
    }

    /** `f` on the engine's thread; what it refused is said as a trouble of `kind`, `recover` its way on, and answers null. */
    private suspend fun <T> call(
        kind: Trouble.Kind = OTHER,
        on: kotlinx.coroutines.CoroutineDispatcher = work,
        recover: (() -> Unit)? = null,
        f: (Core) -> T,
    ): T? = attempt(on, f).getOrElse { e ->
        raise(Trouble(kind, reasonOf(e), fault = true, recover = recover))
        null
    }

    /**
     * The engine's words and readouts set in `language` and the panel read again in them, as the phone's language
     * changes under a running app; an engine not built yet starts in the resources' own.
     */
    fun speak(language: String) {
        if (Engines.core == null || language == spoken) return
        spoken = language
        viewModelScope.launch {
            call { it.setLanguage(language) }
            if (photo != null) call { it.panel() }?.let { blocks = it }
        }
    }

    /** `f` on the engine's thread, what it refused left to the caller. */
    private suspend fun <T> attempt(on: kotlinx.coroutines.CoroutineDispatcher = work, f: (Core) -> T): Result<T> =
        withContext(on) { runCatching { f(core()) } }

    /** The engine's own words for what it refused. */
    private fun reasonOf(e: Throwable): String = (e as? OniException.Failed)?.reason ?: e.message ?: e.toString()

    private fun launchBusy(f: suspend () -> Unit) = viewModelScope.launch {
        busy = true
        try { f() } finally { busy = false }
    }

    /** Bumped as a roll is asked to open: work begun on the last one knows the engine has moved on. */
    private var opened = 0

    fun openRoll(asked: String) = launchBusy {
        opened++
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        waiting = null
        fallbackSaid = false
        // A roll's own exports folder, chosen, opens the roll it belongs to: its photos are the roll's, already edited.
        val exports = File(asked).takeIf { it.name == EXPORTS }?.parentFile?.takeIf { it.isDirectory }
        val path = exports?.path ?: asked
        // Another folder chosen from inside this one, if the picker can be opened.
        val again = chooseAgain?.let { choose -> { choose(path) } }
        val r = call(OPEN_ROLL, recover = again) { it.openRoll(path) } ?: return@launchBusy
        if (r.photos.isEmpty()) {
            refused++
            // No photo here: the picker again, inside this folder, so a roll lying deeper is a tap away.
            val none = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.no_photo)
            raise(Trouble(OPEN_ROLL, none, fault = false, recover = again))
            return@launchBusy
        }
        if (exports != null) notify(NoticeKind.EXPORTS_SKIPPED, on = null)
        // The system's own words go to the log; the person is told once, on the roll's first open, what it means.
        val refusal = r.refusal
        if (refusal == null) prefs.edit().remove("readOnly:$path").apply() else {
            appendLog(getApplication(), "roll unwritable: $refusal")
            if (!prefs.getBoolean("readOnly:$path", false)) {
                prefs.edit().putBoolean("readOnly:$path", true).apply()
                raise(Trouble(READ_ONLY, refusal, fault = false))
            }
        }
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
        if (ready == null) startPrepare() else open(ready)
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /** Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. */
    fun startPrepare() = launchBusy {
        framing?.cancel()
        // A roll prepared before starts again from its own film and stock.
        roll?.film?.let { film = it }
        brands = call(OTHER) { it.stocks(film) } ?: listOf()
        stock = roll?.stock?.takeIf { key -> brands.any { b -> b.stocks.any { it.key == key } } } ?: call(OTHER) { it.defaultStock(film) }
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
        brands = call(OTHER) { it.stocks(f) } ?: listOf()
        stock = call(OTHER) { it.defaultStock(f) }
    }

    fun toWindow() = launchBusy {
        call(OTHER) { it.setFlat(flat?.toUInt()) } ?: return@launchBusy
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
        frame = call(OTHER) { it.preparePicture(shown.toUInt(), film, 1600u) }?.image()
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
        val tried = attempt { it.prepare(film, chosen, window) }
        watch.cancel()
        progress = null
        val path = folder
        val written = tried.getOrNull()
        if (written == null || path == null) {
            // A stop the person asked is no fault: back to the window they laid.
            if (stopAsked) step = Step.WINDOW else {
                tried.exceptionOrNull()?.let { raise(Trouble(OTHER, reasonOf(it), fault = true, recover = null)) }
                step = Step.FILM
            }
            return@launch
        }
        call(OTHER) { it.openRoll(path) }?.let { roll = it }
        tiles.clear()
        generation++
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    fun stop() {
        stopAsked = true
        if (begun) engine?.stop()
    }

    fun open(index: Int) = open(index, false)

    /** Photo `index` opened; `again` when the person asked for it after it refused. */
    private fun open(index: Int, again: Boolean) = viewModelScope.launch {
        val left = photo?.index?.toInt()
        if (left != index) editsOn = 0
        picking = false
        comparing = false
        share = 0f
        engine?.compare(0.0)
        zoom = null
        // The pictures stand in for the surface, which lands no first frame to lift the wait.
        waiting = if (pictures) null else index
        val p = attempt { it.openPhoto(index.toUInt()) }.getOrElse { e ->
            refusedPhoto(index, reasonOf(e), again)
            null
        }
        if (p == null) {
            waiting = null
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return@launch
        }
        refusals.remove(index)
        photo = p
        // Read from the file's header, never decoded; a file unread leaves the pictures' own size to stand for it.
        fullSize = call { core -> runCatching { core.frameSizes().getOrNull(index) }.getOrNull() }
        prefs.edit().putInt("photo:$folder", index).apply()
        if (step == Step.PREPARING) readied++
        step = Step.EDITOR
        blocks = call(OTHER) { it.panel() } ?: listOf()
        picture = null
        before = null
        redraw()
        if (left != null && left != index) tile(left, true)
    }

    /** Photo `index` refused to open: tried again the first time, the next measured photo opened after a second refusal. */
    private fun refusedPhoto(index: Int, reason: String, again: Boolean) {
        val times = (refusals[index] ?: 0) + 1
        refusals[index] = times
        val next = roll?.let { r -> (1 until r.photos.size).map { (index + it) % r.photos.size }.firstOrNull { r.prepared[it] && it != flat } }
        val onward = onwardAfter(times, next)
        val to = if (onward && next != null) next else index
        raise(Trouble(OPEN_PHOTO, reason, fault = true, recover = { open(to, true) }, onward = onward), again)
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
        val tile = call(OTHER, strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) tiles[i] = tile
    }

    private fun edited(f: (Core) -> Unit) = viewModelScope.launch {
        before = null
        blocks = call(OTHER) { f(it); it.panel() } ?: return@launch
        photo = call(OTHER) { it.photo() } ?: photo
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        redraw()
    }

    fun slide(id: String, at: Float) {
        slides.trySend(id to at)
    }

    fun grab() = viewModelScope.launch { call(OTHER) { it.beginGesture() } }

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
            // A key that finds nothing to read still lets the hand go, what it refused said on the screen.
            if (key != null) runCatching { it.press(key) }.onFailure { e ->
                viewModelScope.launch(Dispatchers.Main) { raise(Trouble(OTHER, reasonOf(e), fault = true, recover = null)) }
            }
            it.endGesture()
        }
    }

    /** The interface covers `amount` pixels along the photo's `edge`: the photo is fitted whole beside it, sharp once `settled`. */
    fun inset(edge: Edge, amount: Float, settled: Boolean) {
        engine?.inset(edge, amount.toDouble(), settled)
    }

    fun rest(id: String) = edited { it.restSlider(id) }

    fun choose(id: String, key: String?) = edited { it.choose(id, key) }

    fun switch(id: String, on: Boolean) = edited { it.switch(id, on) }

    fun press(id: String) = launchBusy { edited { it.press(id) }.join() }

    fun undo() = edited { it.undo() }

    fun redo() = edited { it.redo() }

    fun reset() = edited { it.reset() }

    fun rotate(quarters: Int): Job {
        compareAt(0f)
        comparing = false
        return edited { it.rotate(quarters) }
    }

    fun mirror() = edited { it.mirror() }

    fun skipBase() = edited { it.skipBase() }

    fun pickAt(x: Double, y: Double) {
        picking = false
        launchBusy {
            edited { it.pickBase(x, y) }.join()
            if (photo?.awaitingBase == false) notify(NoticeKind.BASE_SET)
        }
    }

    /** Before asked or let go; as pictures, the photo before any edit is rendered once asked, then laid by `compareAt`. */
    fun compare(on: Boolean) {
        comparing = on
        if (on && !held) {
            held = true
            prefs.edit().putBoolean("held", true).apply()
        }
        if (on && pictures && before == null) viewModelScope.launch { before = call(OTHER) { it.render(SHARP.toUInt(), true) }?.image() }
    }

    /** The photo before any edit laid over it by `t`, 0 the photo alone, 1 the one before whole. */
    fun compareAt(t: Float) {
        share = t
        if (!pictures) engine?.compare(t.toDouble())
    }

    /** The open photo, or the whole roll but its flat-field, written to the roll's `exports` folder. */
    fun readyExport() = viewModelScope.launch(Dispatchers.IO) { engine?.readyExport() }

    fun export(all: Boolean, jpeg: Boolean) = viewModelScope.launch {
        val r = roll ?: return@launch
        val open = photo?.index ?: return@launch
        val which = if (all) r.photos.indices.filter { it != flat }.map { it.toUInt() } else listOf(open)
        write(which, jpeg, 0, which.size, false)
    }

    /**
     * Photos `which` written, the first `before` of the export's `total` already written: a failure says the photo it
     * stopped at and resumes from it, `again` when the person asked to resume.
     */
    private suspend fun write(which: List<UInt>, jpeg: Boolean, before: Int, total: Int, again: Boolean): Unit = coroutineScope {
        val r = roll ?: return@coroutineScope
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
        val tried = attempt { it.export(which, jpeg) }
        watch.cancel()
        progress = null
        exporting = false
        tried.onSuccess {
            // The files written ahead of a failure are kept and scanned; the export resumes at the first not written.
            scan(it.files)
            val failure = it.failure
            if (failure == null) {
                exported = it
                return@onSuccess
            }
            val (rest, n) = resumed(which, it.photos, before)
            val resume = { viewModelScope.launch { write(rest, jpeg, n, total, true) }; Unit }
            raise(Trouble(EXPORT, failure.reason, fault = true, n = n, total = total, recover = resume), again)
        }.onFailure { e ->
            // The photos counted done are in the exports folder; the rest is written again from the first not counted.
            val done = withContext(Dispatchers.Default) { engine?.progress()?.done?.toInt() ?: 0 }.coerceIn(0, which.size)
            val rest = which.drop(done)
            val resume = { viewModelScope.launch { write(rest, jpeg, before + done, total, true) }; Unit }
            raise(Trouble(EXPORT, reasonOf(e), fault = true, n = before + done, total = total, recover = resume), again)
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
        val left = opened
        viewModelScope.launch {
            // The open photo drawn on the engine's thread behind its edits, before any other roll it is asked to open;
            // a photo that cannot be drawn keeps its strip tile, its own failure said where it is edited.
            var refusal: String? = null
            val main = call { core ->
                refusal = core.flush()
                open?.let { runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }
            }?.image()?.asAndroidBitmap()
            // A refusal is said while the engine still holds this roll; once another is opening, a retry would write
            // that one, so the refusal goes to the log alone.
            if (opened == left) kept(refusal, false) else refusal?.let { log("edits of a roll left not saved: $it") }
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
