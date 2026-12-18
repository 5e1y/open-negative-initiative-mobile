package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.DS
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.Application
import fr.courtillon.onimobile.R
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlin.math.max
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Change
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
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.PrepareFault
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
enum class Step { HOME, OPENING, FILM, WINDOW, PREPARING, EDITOR }

/** How a Prepare ended short of the editor: stopped by the person, or failed in the engine. */
enum class PrepEnd { STOPPED, FAILED }

private const val TILE = 256
/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

/** `ApplicationExitInfo.REASON_MEMORY_LIMITER`, which only API 35 names. */
private const val MEMORY_LIMITER = 17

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
internal object Engines {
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
    /** Tiles read back from the cover's cache: shown until the engine draws each again. */
    private val stale = mutableSetOf<Int>()
    /** Bumped as the tiles are cleared for another roll or a new Prepare: a tile drawn for the last one is dropped. */
    internal var generation = 0
        private set
    /** False while the screen shows a roll restored from its snapshot, before the engine has opened it. */
    var live by mutableStateOf(true)
    /** Bumped as an open is abandoned: what the engine answers it after is dropped. */
    private var ticket = 0
    private var restoring: Job? = null
    /** The screen's surface, laid before a photo was open: attached once the engine holds one. */
    private var parked: Triple<Surface, Int, Int>? = null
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
    fun notify(kind: NoticeKind, action: NoticeAction? = null, on: Step? = step, words: String? = null) {
        notice = Notice(kind, action, ++noticed, on, words)
    }

    /** Notice `n` gone, by its life or the hand; a newer one stays. */
    fun noticeGone(n: Notice) {
        if (notice?.id == n.id) notice = null
    }

    /** A notice of `kind` gone, as what it spoke of is put away. */
    fun forget(kind: NoticeKind) {
        if (notice?.kind == kind) notice = null
    }

    /** A line of the app's own in the engine's log, which the log share hands on, written off the main thread. */
    private fun log(text: String) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { appendLog(app, "app: $text") }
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
    var ended by mutableStateOf<Ended?>(null)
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
    /** The Prepare under way or last run: its count and its pace, read alike by the screen and the notification. */
    internal val runs = MutableStateFlow<FrameRun?>(null)
    val run: StateFlow<FrameRun?> = runs
    /** When it will be ready, steadied and read again by the model's own ticker, never by a screen's. */
    internal val readies = MutableStateFlow<Estimate>(Estimate.Idle)
    val readyBy: StateFlow<Estimate> = readies
    /** The stop's question wanted on screen (the notification's Stop…), never a stop itself: the screen asks, then clears it. */
    var askingStop by mutableStateOf(false)
    var window: Window
        get() = prep.window
        set(value) = prep.lay(w = value)
    /** Where the window step's window came from when it opened. */
    var windowSource by mutableStateOf(WindowSource.DEFAULT)
    private val windows = WindowMemory(prefs)
    /** How the last Prepare ended on the window step, every choice kept; none once the window is touched or left. */
    var prepEnd by mutableStateOf<PrepEnd?>(null)
    /** What failed in that end, the engine's measure or the roll's writing, which the notice names. */
    var prepFault by mutableStateOf<PrepareFault?>(null)
    /** The engine's words on that end, shown only under Details and carried by the log. */
    var prepWhy = ""

    var photo by mutableStateOf<Photo?>(null)
    var blocks by mutableStateOf(listOf<Block>())
    /** Whether Reset would change nothing on the open photo, as the engine tells it. */
    var rested by mutableStateOf(true)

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
    /** The open roll's exports: its choices, the one under way, how the last ended, each photo's mark. */
    var export by mutableStateOf(session())
        internal set
    val exporting: Boolean get() = export.running

    /** The language this model last set the engine's words in. */
    private var spoken: String? = null

    private val slides = Channel<Pair<String, Float>>(Channel.CONFLATED)
    /** The key a finger's detent lights under a held hand: the latest pressed, one in flight. */
    private val aims = Channel<String>(Channel.CONFLATED)

    init {
        ended = readEnded(app, prefs)
        Engines.core?.let { listen(it) }
        // The finish read again on each landing, then every 30 s, each second in the last minute.
        viewModelScope.launch { follow(runs, readies, SystemClock::elapsedRealtime) }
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

    /** `told`, handed to the screen that tells it if `mine`, and gone from here: no turn of the phone tells it twice. */
    fun claim(mine: (Ended) -> Boolean): Ended? {
        val t = ended?.takeIf(mine) ?: return null
        ended = null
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

    /**
     * An edit made: written `KEEP_AFTER_MS` after the last of a burst, so a kill costs at most that. Unwritten edits are
     * marked at once, kept on disk before the next line runs.
     */
    internal fun keepSoon(): Job {
        if (!prefs.getBoolean("dirty", false)) prefs.edit().putBoolean("dirty", true).commit()
        keeping?.cancel()
        return viewModelScope.launch {
            delay(KEEP_AFTER_MS)
            keep(false)
            keepMeta()
        }.also { keeping = it }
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

        override fun presented(width: UInt, height: UInt) {
            viewModelScope.launch(Dispatchers.Main) { surfaced() }
        }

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
        if (engine != null) keep(false)
    }

    /** The open photo's edits written; a refusal is said with the way to try again, `again` when the person asked. */
    private suspend fun keep(again: Boolean) {
        val tried = withContext(work) { runCatching { flusher() } }
        kept(tried.getOrElse { reasonOf(it) }, again)
    }

    /** Whether the last flush was refused: the next one that holds says the writing is back. */
    private var unsaved = false
    /** The last write's refusal, said once until a write goes through. */
    private var refusedWrite: String? = null

    /** A flush's `refusal`, none if it held, said once on its card with the way to try again; one that holds after a refusal is told. */
    private fun kept(refusal: String?, again: Boolean) {
        if (refusal == null) {
            refusedWrite = null
            prefs.edit().putBoolean("dirty", false).commit()
            if (unsaved) notify(NoticeKind.RESTORED)
            unsaved = false
            return
        }
        unsaved = true
        if (refusal == refusedWrite && !again) return
        refusedWrite = refusal
        raise(Trouble(KEEP, refusal, fault = true, recover = { viewModelScope.launch { keep(true) } }), again)
    }

    /** The surface let go before it is destroyed. */
    fun detach() {
        parked = null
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

    /** Bumped as a roll is asked to open: work begun on the last one knows the engine has moved on. */
    private var opened = 0

    /**
     * Roll `path` opened, on its photo left or into Prepare, its wait shown `from` where it was asked (none at launch); a
     * later open or a stop drops its result, the engine's thread running on uninterrupted and the next open behind it.
     * With `keep`, it opens over the snapshot restored on the screen: its tiles stay when the folder holds the same photos.
     */
    fun openRoll(path: String, from: From = From.LAUNCH, keep: Boolean = false): Job {
        openJob?.cancel()
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val left = folder to rolls
            try {
                opened(path, from, keep)
            } catch (e: CancellationException) {
                // The engine has read this roll all the same: what was shown of the last one is no longer its.
                if (!keep) {
                    roll = null
                    photo = null
                    readOnly = null
                }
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
    private suspend fun opened(path: String, from: From, keep: Boolean) {
        opened++
        val t = ticket
        val shown = roll.takeIf { keep }
        val at = waiting.takeIf { keep && step == Step.EDITOR }
        slip = null
        fixed = null
        fallbackSaid = false
        // An open the person asked: what the last run cost is no longer news. The launch's own leaves it to tell.
        if (from != From.LAUNCH) ended = null
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        if (!keep) waiting = null
        // Another folder chosen from inside this one, if the picker can be opened.
        val again = chooseAgain?.let { choose -> { choose(path) } }
        val way = route(path, ::look, { p ->
            withContext(work) { runCatching { reader(p) } }.getOrElse { e ->
                raise(Trouble(OPEN_ROLL, reasonOf(e), fault = true, recover = again))
                null
            }
        }) { it.photos.size }
        if (openJob !== coroutineContext[Job] || t != ticket) throw CancellationException()
        when (way) {
            is Route.Open -> {
                fixed = way.fix
                when (val fix = way.fix) {
                    Fix.Exports -> notify(NoticeKind.EXPORTS_SKIPPED, on = null)
                    is Fix.Inner -> notify(NoticeKind.FIXED_INNER, on = null, words = getApplication<Application>().getString(fr.courtillon.onimobile.R.string.fixed_inner, fix.name))
                    null -> {}
                }
                val met = meet(shown, at, way.roll)
                if (met == Meeting.Gone) {
                    if (keep) drop(path)
                    return
                }
                laid(way.path, way.roll, met == Meeting.Same, (met as? Meeting.Moved)?.index)
            }
            is Route.Rolls -> {
                if (keep) drop(path)
                slipped(Slip.Rolls(path, from, way.count))
            }
            is Route.Empty -> {
                if (keep) drop(path)
                slipped(Slip.Nothing(path, from, way.look))
            }
            Route.Refused -> if (keep) drop(path)
        }
    }

    /** A slip told on Home; it shakes what started the open, unless the app's own launch did. */
    private fun slipped(s: Slip) {
        slip = s
        if (s.from != From.LAUNCH) refused++
    }

    /** Roll `r`, read from `path`, made the open one, on its photo left or into Prepare. */
    private suspend fun laid(path: String, r: Roll, same: Boolean, moved: Int?) {
        // A folder that refuses writes opens all the same, its chip the state; the system's words go to the log, and
        // the person is told once, on the roll's first open, what it means.
        readOnly = r.refusal
        val refusal = r.refusal
        if (refusal == null) prefs.edit().remove("readOnly:$path").apply() else {
            appendLog(getApplication(), "roll unwritable: $refusal")
            if (!prefs.getBoolean("readOnly:$path", false)) {
                prefs.edit().putBoolean("readOnly:$path", true).apply()
                raise(Trouble(READ_ONLY, refusal, fault = false))
            }
        }
        folder = path
        val all = listOf(path) + rolls.filter { it != path }
        // A roll pushed off the home screen leaves its choices behind with it.
        all.drop(ROLLS_KEPT).forEach { Prepare.forget(prefs, it) }
        rolls = all.take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        if (!same) {
            tiles.clear()
            stale.clear()
            generation++
        }
        picture = null
        before = null
        frame = null
        frameBy = null
        flatGiven = false
        frameFailed = false
        measured.clear()
        roll = r
        prep = Prepare(prefs, path, viewModelScope, lastStock).apply { open(r, ::exists) }
        export.close()
        export = session()
        val last = (moved ?: prefs.getInt("photo:$path", -1)).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        // The wait lasts until the next screen is there: the photo open, or Prepare's first step. The last roll's photo
        // stays laid under Home until this one's replaces it: its editor is never torn down.
        if (ready == null) toFilm(anew = true) else shown(ready, anew = true)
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
     * Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. It
     * opens on the record's choices; a record left on the window's step opens that step again over this one. A roll
     * opened `anew` lets the last roll's photo go only as the step changes, so Home never shows on its own between.
     */
    fun startPrepare(anew: Boolean = false) = launchBusy { toFilm(anew) }

    /** Roll `path`, whose Prepare was cut short, opened and prepared again from its first step. */
    fun prepareAgain(path: String) = viewModelScope.launch {
        openRoll(path, From.HERO).join()
        if (folder == path && step == Step.EDITOR) startPrepare()
    }

    private suspend fun toFilm(anew: Boolean = false) {
        val t = ticket
        framing?.cancel()
        latest?.cancel()
        settled()
        val r = roll ?: return
        val path = folder ?: return
        val p = Prepare(prefs, path, viewModelScope, lastStock)
        val f = p.film(r)
        val listed = call { it.stocks(f) } ?: listOf()
        val default = call { it.defaultStock(f) }
        if (t != ticket) return
        brands = listed
        p.start(r, listed, default, again = photo != null && !anew, exists = ::exists)
        prep = p
        asked = null
        flatUnread = false
        flatSent = false
        if (anew) photo = null
        // The film beside the first step is the roll's first photo, read now so the window step finds it in place.
        shown = firstPhoto()
        framing = viewModelScope.launch { loadFrame() }
        step = Step.FILM
        live = true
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
        prepEnd = null
        prepFault = null
        prepWhy = ""
        forget(NoticeKind.PREP_FAILED)
        forget(NoticeKind.PREP_STOPPED)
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
        forget(NoticeKind.PREP_FAILED)
        forget(NoticeKind.PREP_STOPPED)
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
            val read = attempt { it.preparePicture(index.toUInt(), f, PREVIEW_SIDE) }.getOrNull()?.image()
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

    /** A stop the person confirmed for the Prepare or export under way, and whether the engine has begun it, which then hears it. */
    private var stopWanted = false
    /** Whether a stop was confirmed, for tests: the question on screen never sets it. */
    internal val stopping: Boolean get() = stopWanted
    private var begun = false

    /** The engine's step seen begun: until then its counts are the last step's, and a stop would be cleared by it. */
    private fun seen(p: Progress?): Boolean {
        if (!begun && p?.running == true) {
            begun = true
            if (stopWanted) engine?.stop()
        }
        return begun
    }

    fun prepare() = viewModelScope.launch {
        val chosen = stock ?: return@launch
        stopWanted = false
        askingStop = false
        folder?.let { windows.write(it, window) }
        begun = false
        settled()
        measured.clear()
        runs.value = FrameRun(total = (roll?.photos?.size ?: 0) - if (flat != null) 1 else 0)
        step = Step.PREPARING
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                val p = withContext(Dispatchers.Default) { engine?.progress() }
                if (seen(p) && p != null) {
                    progress = p
                    val since = measured.size.toUInt()
                    val fresh = withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }.orEmpty()
                    measured.addAll(fresh)
                    val now = SystemClock.elapsedRealtime()
                    runs.update { r ->
                        r?.copy(
                            total = p.total.toInt().takeIf { it > 0 } ?: r.total,
                            done = maxOf(measured.size, p.done.toInt()),
                            landedAt = if (fresh.isEmpty()) r.landedAt else r.landedAt + List(fresh.size) { now },
                            begunAt = r.begunAt ?: now,
                        )
                    }
                }
                delay(150)
            }
        }
        // Prepare's end is its own to tell on the window step: a stop or a failure is a notice there, never a card.
        val tried = attempt { it.prepare(film, chosen, window) }
        watch.cancel()
        progress = null
        val path = folder
        // The run's end is told before the screen changes, so the notification reads it while the work is still held.
        val done = tried.isSuccess && path != null
        runs.update { it?.copy(finished = done, stopped = !done && stopWanted, failed = !done && !stopWanted) }
        if (!done || path == null) {
            val failure = if (stopWanted) null else attempt { it.prepareFailure() }.getOrNull()
            val e = tried.exceptionOrNull()
            prepEnded(if (stopWanted) PrepEnd.STOPPED else PrepEnd.FAILED, failure?.kind, failure?.reason ?: e?.let(::reasonOf) ?: "")
            return@launch
        }
        call(OTHER) { it.openRoll(path) }?.let { roll = it }
        tiles.clear()
        stale.clear()
        generation++
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        open(roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto())
    }

    /**
     * Back on the window step with the film, stock, flat-field, window and shown photo kept, the end said in a notice
     * under the step's title, the engine's words under its Details: the engine names no photo, so the end names none.
     */
    internal fun prepEnded(how: PrepEnd, kind: PrepareFault?, why: String) {
        prepEnd = how
        prepFault = if (how == PrepEnd.FAILED) kind ?: PrepareFault.UNMEASURED else null
        prepWhy = why
        step = Step.WINDOW
        val res = getApplication<Application>().resources
        val failed = how == PrepEnd.FAILED
        val unwritten = prepFault == PrepareFault.UNWRITTEN
        val said = res.getString(if (!failed) R.string.prep_stopped else if (unwritten) R.string.prep_unwritten else R.string.prep_failed)
        val hint = if (!failed) null else res.getString(if (unwritten) R.string.prep_unwritten_hint else R.string.prep_failed_hint)
        notify(
            if (failed) NoticeKind.PREP_FAILED else NoticeKind.PREP_STOPPED,
            if (failed) NoticeAction.Details(why) else null,
            Step.WINDOW,
            listOfNotNull(said, hint).joinToString(" "),
        )
    }

    /** The window step's key: a retry after a failure, else the Prepare it starts. */
    val retrying: Boolean get() = prepEnd == PrepEnd.FAILED

    fun stop() {
        stopWanted = true
        if (begun) engine?.stop()
    }

    /** Photo `index` opened; `anew`, the first of a roll just opened, the photo still shown being the last roll's. */
    fun open(index: Int, anew: Boolean = false) = open(index, anew, false)

    /** The same; `again` when the person asked for it after it refused. */
    private fun open(index: Int, anew: Boolean, again: Boolean) = viewModelScope.launch { shown(index, anew, again) }

    private suspend fun shown(index: Int, anew: Boolean = false, again: Boolean = false) {
        val t = ticket
        val left = if (anew) null else photo?.index?.toInt()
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
        if (t != ticket) return
        if (p == null) {
            waiting = null
            // The last roll's photo is not this roll's to edit.
            if (anew) photo = null
            // A restored roll whose photo cannot open is no editor to stay in.
            if (!live) folder?.let { drop(it) }
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return
        }
        refusals.remove(index)
        photo = p
        // Read from the file's header, never decoded; a file unread leaves the pictures' own size to stand for it.
        live = true
        parked?.let { (surface, width, height) -> attach(surface, width, height) }
        fullSize = call { core -> runCatching { core.frameSizes().getOrNull(index) }.getOrNull() }
        prefs.edit().putInt("photo:$folder", index).apply()
        if (step == Step.PREPARING) readied++
        step = Step.EDITOR
        blocks = call(OTHER) { it.panel() } ?: listOf()
        rested = call(OTHER) { it.rested() } ?: rested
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
        raise(Trouble(OPEN_PHOTO, reason, fault = true, recover = { open(to, false, true) }, onward = onward), again)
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
        val tile = call(OTHER, strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) {
            tiles[i] = tile
            stale.remove(i)
        }
    }

    private fun edited(f: (Core) -> Unit) = viewModelScope.launch {
        before = null
        // A reset's offer to take it back lasts only until the next edit.
        if (notice?.kind == NoticeKind.RESET) notice = null
        blocks = call(OTHER) { f(it); it.panel() } ?: return@launch
        // A file written for this photo no longer says it.
        photo?.index?.toInt()?.let { export.edited(it) }
        rested = call(OTHER) { it.rested() } ?: rested
        photo = call(OTHER) { it.photo() } ?: photo
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        redraw()
        keepSoon()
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

    /** The session of the roll open, its choices remembered in `prefs` under the roll's folder. */
    private fun session(): ExportSession = ExportSession(
        path = folder.orEmpty(),
        photos = roll?.photos?.size ?: 0,
        flat = flat,
        engine = { engine?.let(::CoreExporter) },
        memory = object : ExportMemory {
            override fun read(key: String) = prefs.getString(key, null)
            override fun write(key: String, value: String) = prefs.edit().putString(key, value).apply()
        },
        scope = viewModelScope,
        work = work,
        log = { appendLog(getApplication(), it) },
        wrote = ::scan,
        failed = { e, which, before, total ->
            // The files written ahead of the failure stay; the export resumes at the first not written, its count the export's.
            val (rest, n) = resumed(which.map { it.toUInt() }, e.photos, before)
            val resume = { export.resume(rest.map { it.toInt() }, n, total); Unit }
            raise(Trouble(EXPORT, e.failure?.reason.orEmpty(), fault = true, n = n, total = total, recover = resume), before > 0)
        },
    )

    /** Photo `i` opened for its film base to be picked, as the export's note sends the hand there. */
    fun pickBase(i: Int) = viewModelScope.launch {
        open(i).join()
        if (photo?.index?.toInt() == i && photo?.awaitingBase == true) picking = true
    }

    /**
     * Back to the home screen at once; the photo's edits are written behind it, then its cover kept, the open photo
     * rendered after them at the size the home screen shows it.
     */
    fun home() {
        // A restored roll the engine has not opened yet has nothing to write: its snapshot stays as it was.
        if (!live) return abandon()
        keepMeta()
        settled()
        step = Step.HOME
        // A photo open stays on its surface under Home, its first frame still awaited; with none, tiles wait for no frame.
        if (photo == null) waiting = null
        val path = folder ?: return
        val open = photo?.index?.toInt()
        val small = open?.let { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }
        val others = others()
        val left = opened
        val snap = snapshot()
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
        restoring = openRoll(path, keep = true)
        return true
    }

    /** Whether the first frame can be drawn whole: a restored editor waits for its photo's stand-in. */
    val drawable: Boolean get() = live || step != Step.EDITOR || waiting?.let { tiles.containsKey(it) } != false

    /** Back from a restored roll before the engine stands behind it: the open stopped, the home screen at once. */
    fun abandon() {
        ticket++
        restoring?.cancel()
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
        // A launch goes back to the roll left, on the photo left: drawn from its snapshot before the engine opens it,
        // or opened plainly when no whole snapshot was kept.
        val last = folder
        if (last != null && File(last).isDirectory && android.os.Environment.isExternalStorageManager() && !restore(last)) openRoll(last)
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
