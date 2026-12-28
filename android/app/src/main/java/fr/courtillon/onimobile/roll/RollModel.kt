package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.ds.ConversionsStyle
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Motion
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.Application
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.cameraFolder
import fr.courtillon.onimobile.drivesOf
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.StatFs
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.Act as EngineAct
import uniffi.oni_mobile_ffi.BaseProbe
import uniffi.oni_mobile_ffi.Doing as EngineDoing
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import android.os.Trace
import android.view.Surface
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import androidx.compose.animation.core.animate
import androidx.compose.ui.platform.AndroidUiDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Glyph
import uniffi.oni_mobile_ffi.glyph
import uniffi.oni_mobile_ffi.forgetPhotos
import uniffi.oni_mobile_ffi.loosePhotos
import uniffi.oni_mobile_ffi.stripOf
import uniffi.oni_mobile_ffi.stripPicture
import uniffi.oni_mobile_ffi.stripsAmong
import uniffi.oni_mobile_ffi.blockGlyph
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Change
import uniffi.oni_mobile_ffi.Orientation
import fr.courtillon.onimobile.ds.OrientStyle
import fr.courtillon.onimobile.ds.PreparingStyle
import uniffi.oni_mobile_ffi.Extent
import uniffi.oni_mobile_ffi.Mat
import fr.courtillon.onimobile.ds.Rest
import fr.courtillon.onimobile.ds.letPocketsGo
import fr.courtillon.onimobile.ds.nearestStep
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Felt
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Waited
import uniffi.oni_mobile_ffi.Zoom
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.ExportRecord
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.ExportFailure
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Framed
import uniffi.oni_mobile_ffi.FilmFormat
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Place
import uniffi.oni_mobile_ffi.PrepareStep
import uniffi.oni_mobile_ffi.PrepareFault
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Weights
import uniffi.oni_mobile_ffi.Whites
import uniffi.oni_mobile_ffi.Window
import fr.courtillon.onimobile.roll.Trouble.Kind.EXPORT
import fr.courtillon.onimobile.roll.Trouble.Kind.KEEP
import fr.courtillon.onimobile.roll.Trouble.Kind.OPEN_PHOTO
import fr.courtillon.onimobile.roll.Trouble.Kind.OPEN_ROLL
import fr.courtillon.onimobile.roll.Trouble.Kind.OTHER
import fr.courtillon.onimobile.roll.Trouble.Kind.READ_ONLY
import fr.courtillon.onimobile.ui.TurnPose
import fr.courtillon.onimobile.ui.letCoversGo
import fr.courtillon.onimobile.ui.pose
import fr.courtillon.onimobile.ui.rect

/** A gesture told once over the photo, each under its own preference: Before by holding it, 100 % by a double tap; the strip's marks. */
enum class Whisper(val key: String, val kind: NoticeKind) {
    BEFORE("whisper.before", NoticeKind.WHISPER_BEFORE),
    FULL("whisper.full", NoticeKind.WHISPER_FULL),
    MARKS("whisper.marks", NoticeKind.WHISPER_MARKS),
}

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, OPENING, FILM, WINDOW, PREPARING, EDITOR }

/** How a Prepare ended short of the editor: stopped by the person, or failed in the engine. */
enum class PrepEnd { STOPPED, FAILED }

/** A strip tile's long side in pixels. */
internal const val TILE = 256
/** How many photos' previews are read ahead of Prepare: the most a phone's grid shows at once. */
private const val PREVIEWS = 30

/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

private const val ROLLS_KEPT = 30
/** The window step's frames, this long on their long side; before any is read, a 3:2 frame's shape. */
private const val PREVIEW_SIDE = 1600u
private const val DEFAULT_ASPECT = 1.5f

/** How long the zoom's tag stays after the view's last change of scale. */
private const val ZOOM_SAID_MS = 1200L

/** The tiles a roll's cover keeps, a pocket's fan of them, and their JPEG quality. */
const val COVER_TILES = 5
/** The long side the under prints of a pile are read at, in px: a 128 dp print at 3.5 px/dp. */
const val PILE_SIDE = 480

private const val COVER_QUALITY = 85

/** How long the hand rests before often changed settings are written; nothing stands for a setting removed. */
private const val REST_MS = 800L
private val NONE = Any()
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

/** When roll `path` was last exported, in ms since 1970, and how many photos changed since, as its last visit left it. */
fun exportedOf(prefs: android.content.SharedPreferences, path: String): Pair<Long, Int>? =
    prefs.getString("exported:$path", null)?.split(';')?.takeIf { it.size == 2 }?.let { (at, changed) ->
        at.toLongOrNull()?.let { a -> changed.toIntOrNull()?.let { a to it } }
    }

/**
 * Photo `i`'s number among the roll's `count` photos but its flat-field, from 1, and that total; none for the
 * flat-field itself or a roll of one photo. The strip's edge print reads the same numbers.
 */
fun numbered(i: Int, count: Int, flat: Int?): Pair<Int, Int>? {
    if (i !in 0 until count || i == flat) return null
    val flatIn = flat != null && flat in 0 until count
    val total = count - if (flatIn) 1 else 0
    if (total <= 1) return null
    return (i + 1 - if (flatIn && flat!! < i) 1 else 0) to total
}

/**
 * The film base's loupe under the pressing finger at `finger`, over the photo's point `fx`, `fy`, the photo `shown` that
 * large in pixels; its `picture` centred on `seen`, what a pick would read; `leaving` once lifted, `committed` if it picked.
 */
data class Loupe(
    val press: Int,
    val finger: Offset,
    val fx: Double,
    val fy: Double,
    val shown: Size,
    val picture: ImageBitmap?,
    val seen: Offset,
    val probe: BaseProbe?,
    val leaving: Boolean,
    val committed: Boolean = false,
)

/**
 * Where the loupe is asked for: the photo's point, its shown size, the picture to crop when pictures stand in, and the
 * frame on show, so a render landing under a still loupe is read again.
 */
private data class Aim(val press: Int, val fx: Double, val fy: Double, val shown: Size, val source: ImageBitmap?, val frame: Displayed?)

/** An export just ended: the photos it wrote, whose marks pop in the strip, told apart by `serial`. */
data class Reward(val photos: List<Int>, val serial: Int)

/**
 * One thread for the engine's calls, on a stack as deep as its own threads' (2 MB): a Java thread gets 1 MB. A
 * `batch` thread, and the threads the engine spawns from it, yield the cores to the screen while the hand works.
 */
internal fun engineThread(name: String, batch: Boolean = false, many: Int = 1) = Executors.newFixedThreadPool(many) { job ->
    Thread(null, { if (batch) yielding(); job.run() }, name, 16L shl 20)
}.asCoroutineDispatcher()

/** Just short of Android's background priority, which would also shut the thread on the little cores. */
private const val BATCH_PRIORITY = android.os.Process.THREAD_PRIORITY_BACKGROUND + android.os.Process.THREAD_PRIORITY_MORE_FAVORABLE

// A JVM test has no scheduler to ask: there the thread keeps its priority.
private fun yielding() {
    runCatching { android.os.Process.setThreadPriority(BATCH_PRIORITY) }
}

/** `f` run at the default priority: the threads the engine spawns meanwhile (its screen's among them) keep it for good. */
private fun <T> atDefaultPriority(f: () -> T): T {
    val was = runCatching { android.os.Process.getThreadPriority(android.os.Process.myTid()) }.getOrNull()
    if (was != null) runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT) }
    try { return f() } finally { if (was != null) runCatching { android.os.Process.setThreadPriority(was) } }
}

fun Picture.bitmap(): ImageBitmap {
    val b = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
    b.copyPixelsFromBuffer(ByteBuffer.wrap(rgba))
    // Its upload to the GPU starts now, off the frame that first draws it.
    b.prepareToDraw()
    return b.asImageBitmap()
}

/**
 * The loupe's square of `side` pixels cut from `source`, the pictures standing in for the surface: centred on `a`'s
 * point at `DS.LoupeStyle.magnify` times its shown scale, the ground off the photo as the engine lays it.
 */
private fun cropped(source: ImageBitmap, a: Aim, side: Int): ImageBitmap {
    val src = source.asAndroidBitmap()
    val scale = DS.LoupeStyle.magnify * a.shown.width / src.width
    val (cx, cy) = (a.fx * src.width).toFloat() to (a.fy * src.height).toFloat()
    val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawColor(DS.Colour.ground.toArgb())
    canvas.translate(side / 2f - cx * scale, side / 2f - cy * scale)
    canvas.scale(scale, scale)
    canvas.drawBitmap(src, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    return out.asImageBitmap()
}

/** A surface built without a refusal, told apart from no build at all. */
private val DONE = Throwable()

/** Three bitmaps per size a slide's pictures take in turn: the one filled is never on screen nor the one just left. */
internal class Buffers {
    private val rings = HashMap<Long, Ring>()

    private class Ring(w: Int, h: Int) {
        val all = List(3) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).asImageBitmap() }
        var next = 0
    }

    /** `p` copied, off the main thread, into the ring's oldest bitmap: a frame still queued may draw the other two. */
    suspend fun fill(p: Picture, shown: ImageBitmap?): ImageBitmap = withContext(Dispatchers.Default) {
        val w = p.width.toInt()
        val h = p.height.toInt()
        val target = synchronized(rings) {
            val ring = rings.getOrPut(w.toLong() shl 32 or h.toLong()) { Ring(w, h) }
            if (ring.all[ring.next] === shown) ring.next = (ring.next + 1) % 3
            ring.all[ring.next].also { ring.next = (ring.next + 1) % 3 }
        }
        target.asAndroidBitmap().apply { copyPixelsFromBuffer(ByteBuffer.wrap(p.rgba)); prepareToDraw() }
        target
    }

    fun clear() = synchronized(rings) { rings.clear() }
}

/** A picture made a bitmap off the main thread: a large one is megabytes to copy, a frame's time and more. */
internal suspend fun Picture.image(): ImageBitmap = withContext(Dispatchers.Default) { bitmap() }

/** How long after the last edit of a burst the edits are written. */
const val KEEP_AFTER_MS = 700L

/** The film types a roll can be. */
private val FILMS = listOf(Film.COLOUR, Film.MONOCHROME)

/** A film type's stocks by maker, and the one the engine takes when none is chosen. */
private class Stocked(val brands: List<Brand>, val default: String?)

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

/** A roll opening: its folder, the pile or key it waits on, and when, on the clock that never jumps. */
data class Opening(val path: String, val from: From, val since: Long)

data class Shown(val photo: Int, val negative: ImageBitmap?, val voted: Boolean)

/** A photo the engine opened, with its panel and rest read in the same call. */
private class OpenedPhoto(val photo: Photo, val panel: Result<List<Block>>, val rested: Result<Boolean>)

/**
 * A roll just prepared, its negatives turned to positives before its grid is left to the hand: `first` the photo it opens
 * on, `partial` a run ended early, which had measured `measured` of its `total`.
 */
data class Finale(
    val first: Int,
    val measured: Int,
    val total: Int,
    val seconds: Int,
    val partial: Boolean,
)

/** The process's one engine: a model made after its activity finished reuses it, never a second device and screen thread. */
internal object Engines {
    @Volatile var core: Core? = null
}

/** Whether this process has read the piles of rolls left before their facts were kept. */
@Volatile private var migrated = false

/**
 * The roll open on the phone: the engine behind one thread for the photo's edits, another for the strip's tiles; the
 * photo itself the engine draws straight on the screen's surface, on its own thread. Every value the screens show is
 * read back from the engine.
 */
class RollModel @JvmOverloads constructor(app: Application, private val saved: SavedStateHandle = SavedStateHandle()) : AndroidViewModel(app) {
    private val work = engineThread("oni-work")
    private val strip = engineThread("oni-strip", batch = true)
    /** A photo's place is read here while its open runs on `work`. */
    private val reading = engineThread("oni-preview")
    /** The frames' shown sizes and marks are read here: their scan waits on the engine's lock, which no preview, open or tile waits behind. */
    private val sizing = engineThread("oni-size")
    /** The estimates' own thread: weighing an export renders a sample, which no edit waits behind. */
    private val scales = engineThread("oni-weigh", batch = true)
    /** Prepare's own thread, which its minutes of reading take under the screen's animations. */
    private val preparing = engineThread("oni-prepare", batch = true)
    /** Surfaces are built here, off the main thread: a frame being shown holds the engine's canvas meanwhile. */
    private val surfacing = engineThread("oni-surface")
    /** Held only to read `surfaceAsk` with a window taken or a build dropped, never across a build. */
    private val surfaceLock = Any()
    /** Held from a build's window taken to its engine build ended: a detach waits it out, so none builds on a dead window. */
    private val buildLock = Any()
    /** Bumped on the main thread by each attach and detach: a build asked before the latest one is dropped. */
    @Volatile private var surfaceAsk = 0
    /** The folders' pictures, several at once: each decode waits on its file more than on the processor. */
    private val prints = engineThread("oni-print", batch = true, many = READERS)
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
    /** The folder of the app's own listing single photos, their sidecars kept there and never beside the photo. */
    val apart: String = File(app.filesDir, "Photos").path
    /** The roll's grid over the editor: a roll opened from Home lands on it, and the editor's Back returns to it. */
    var grid by mutableStateOf(false)
    var roll by mutableStateOf<Roll?>(null)
    var folder by mutableStateOf(prefs.getString("folder", null))
    /** Every roll opened on this phone, the last first; the single photos are none of them. */
    var rolls by mutableStateOf(
        (prefs.getString("rolls", null)?.split('\n') ?: listOfNotNull(folder)).filter { it.isNotEmpty() && it != apart },
    )
    /** The pocket each roll wears. */
    val looks = PocketLooks(prefs)
    /** The single photos, Home's other space. */
    val singles = Singles(
        prefs, File(app.cacheDir, "singles"), Dispatchers.IO,
        // Under Home alone, on their grid, with no roll read, prepared or added to: a tile takes nothing from any. After a
        // crash none is read before the hand opens a photo: one of them may be what crashed.
        free = { step == Step.HOME && space == Space.PHOTOS && !prepRunning && opening == null && !adding && ended != Ended.Crash },
        draw = { path -> quiet { it.looseTile(apart, path, SINGLE_SIDE.toUInt()) }?.image() },
        landed = ::singleLanded,
    )
    /** ONI's own chooser of a folder or a photo, its pictures read by the engine whatever roll it holds. */
    val folders = Folders(viewModelScope, Dispatchers.IO, { drivesOf(app) }) { path ->
        withContext(prints) { runCatching { core().filePicture(path, PRINT_SIDE.toUInt())?.bitmap() }.getOrNull() }
    }
    /** The scans that hold several photos, parted as a roll or photos come in. */
    val splits = Splits(
        prefs, viewModelScope, Dispatchers.IO,
        Splits.Engine(::stripsAmong, ::stripOf, { path, side -> stripPicture(path, side.toUInt())?.bitmap() }, { folder, cuts -> core().cutStrips(folder, cuts) }),
    )
    private var spaceNow by mutableStateOf(
        spaceAt(
            prefs.getString("space", null)?.let { runCatching { Space.valueOf(it) }.getOrNull() } ?: if (folder == apart) Space.PHOTOS else null,
            rolls.size, if (folder == apart) 1 else singles.paths.size,
        ),
    )
    /** The space Home stands on, the one it opens on next. */
    var space: Space
        get() = spaceNow
        set(value) {
            if (value == spaceNow) return
            spaceNow = value
            prefs.edit().putString("space", value.name).apply()
        }
    /** The single photos the open roll lists, by their place in it; none for a roll. */
    private var openList: List<String> = emptyList()
    /** Whether photos just picked are being laid on their films. */
    var adding by mutableStateOf(false)
        private set
    val tiles = mutableStateMapOf<Int, ImageBitmap>()
    /** Each photo's shape as its tile shows it, its width over its height. */
    val aspects = mutableStateListOf<Float>()
    /** The tiles that could not be drawn, and the quarter turns a tile's picture lags its photo by until it is drawn again. */
    val failed = mutableStateMapOf<Int, Unit>()
    val lagging = mutableStateMapOf<Int, Int>()
    /** The tiles the strip has shown once, which come at once from then on, and when each landed may first show. */
    val revealed = mutableSetOf<Int>()
    val shownAt = mutableMapOf<Int, Long>()
    /** Tiles read back from the cover's cache: shown until the engine draws each again. */
    private val stale = mutableSetOf<Int>()
    /** Bumped as the tiles are cleared for another roll or a new Prepare: a tile drawn for the last one is dropped. */
    internal var generation = 0
        private set
    /** False while the screen shows a roll restored from its snapshot, before the engine has opened it. */
    var live by mutableStateOf(true)
    /** Bumped as a roll is asked or an open abandoned: what the engine answers the last one after is dropped. */
    private var ticket = 0
    /** Bumped as another roll is laid: the editor's whole state (the row, its scroll, its taps) is keyed on it. */
    var rollKey by mutableIntStateOf(0)
        private set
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

    /** The chooser raised: a roll to open, beside the last one; or `whole` false, photos to add, where the last one was. */
    fun choose(whole: Boolean, at: String? = null) = folders.ask(
        at ?: (if (whole) rolls else singles.paths).firstOrNull()?.let { File(it).parent } ?: if (whole) null else cameraFolder(), whole,
    )

    /** What was chosen opened: `photos`, one alone going on to the editor, else the folder in sight as a roll. */
    fun openChosen(photos: List<String>) {
        val at = folders.shelf?.path
        if (!folders.open || at == null) return
        folders.close()
        if (photos.isEmpty()) openRoll(at, From.KEY) else {
            if (step != Step.HOME) home()
            addPhotos(photos)
        }
    }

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

    /** A passing fact in words of its own, with what it offers. */
    fun tell(words: String, action: NoticeAction? = null) = notify(NoticeKind.SAID, action, words = words)

    /** What a touch just did, said a moment under the editor's bar and never in a swipe's way; the bar's Undo takes it back. */
    var aside by mutableStateOf<Aside?>(null)
        private set

    /** What a touch just did, in `words`: an aside over the open photo, elsewhere a notice offering its way `back`. */
    fun did(words: String, back: NoticeAction? = null, kind: NoticeKind = NoticeKind.SAID) {
        if (step == Step.EDITOR && !grid) aside = Aside(words, ++noticed) else notify(kind, back, words = words)
    }

    fun asideGone(a: Aside) {
        if (aside?.id == a.id) aside = null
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
        appendLog(app, "app: $text")
    }
    /** The app come on the screen or left it. */
    fun inView(on: Boolean) {
        foreground = on
        engine?.inView(on)
    }

    var busy by mutableStateOf(false)
    /** The roll the person asked to open, until it opens, fails or is stopped; none for the launch's own. */
    var opening by mutableStateOf<Opening?>(null)
    private var openJob: Job? = null
    /** The engine's read of a roll's folder, on the engine's thread; a test lays its own. */
    internal var reader: (String) -> Roll = { core().openRoll(it) }
    /** The single photos as the engine lists them, some added to them and some taken out; a test lays its own. */
    internal var singlesRead: () -> List<String> = { loosePhotos(apart) }
    internal var singlesAdd: (List<String>) -> Unit = { core().openPhotos(apart, it) }
    internal var singlesForget: (List<String>) -> Unit = { forgetPhotos(apart, it) }
    /** Whether the app may look for the photos' files; a test answers for the system. */
    internal var allowed: () -> Boolean = { android.os.Environment.isExternalStorageManager() }
    var progress by mutableStateOf<Progress?>(null)
    /** What the engine last said it does under the wait that runs; none once it ends. */
    var doing by mutableStateOf<EngineDoing?>(null)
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
    /** Counts the film bases the hand laid, felt as it lets go (`Moments`), before the engine has read them. */
    var basePicked by mutableIntStateOf(0)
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
    /** The flat-field's file, in the roll or anywhere on the phone. */
    val flatFile: String? get() = prep.choice.flat
    /** The roll's photo the flat-field is, left out of its frames; none for a file taken elsewhere. */
    var flat: Int?
        get() = prep.choice.flat?.let { f -> File(f).takeIf { it.parent == folder }?.name?.let { roll?.photos?.indexOf(it) } }?.takeIf { it >= 0 }
        set(value) = prep.lay(prep.choice.copy(flat = value?.let { i -> roll?.photos?.getOrNull(i)?.let { "$folder/$it" } }))
    /** Each film type's stocks, read as Prepare opens so their list turns from one type to the other at once. */
    private var shelves by mutableStateOf(mapOf<Film, Stocked>())
    /** What asked for the roll whose Prepare is open, null once it was opened from its photo. */
    var filmFrom by mutableStateOf<From?>(null)
        private set
    private var openedFrom: From? = null
    /** The flat-field the engine could not read: the step stays, says so, and Continue stays live. */
    var flatUnread by mutableStateOf(false)
    /** Whether the engine was given this visit's flat-field, which a Back to the photo then gives back. */
    private var flatSent = false
    /** Whether a Prepare ran in this visit: the engine closed the photo for it, which a Back to the photo then opens again. */
    private var photoClosed = false
    var shown by mutableStateOf(0)
    var frame by mutableStateOf<ImageBitmap?>(null)
    /** A photo's index and its glimpse: what Prepare kept of it small, in the frame's own geometry, shown until it is read. */
    var glimpse by mutableStateOf<Pair<Int, ImageBitmap>?>(null)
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
    /** Whether a Prepare runs, on this screen or behind Home: the model's scope holds it until it ends or is stopped. */
    var prepRunning: Boolean
        get() = prepNow
        internal set(value) {
            prepNow = value
            keepRecord()
        }
    private var prepNow by mutableStateOf(false)
    /** Each photo's negative as Preparing's grid shows it: read by the measure, or ahead from its file's own preview. */
    val negatives = mutableStateMapOf<Int, ImageBitmap>()
    /** The first photos' previews, read as Prepare opens so a colour roll's negatives are there at once. */
    private val previews = mutableStateMapOf<Int, ImageBitmap>()
    private var previewing: Job? = null
    /** The roll just prepared, its photos turning positive on its grid; null otherwise. */
    var finale: Finale?
        get() = finaleNow
        set(value) {
            finaleNow = value
            keepRecord()
        }
    private var finaleNow by mutableStateOf<Finale?>(null)
    /** Whether the app is on the screen (started). */
    var foreground by mutableStateOf(true)
        private set
    /** The hand-over under way, and whether the finale's ready moment was felt. */
    private var handing: Job? = null
    /** The photo tapped while the roll was still turning positive: its grid sends it on to the editor as it comes. */
    var tapped by mutableStateOf<Int?>(null)
        private set

    /** That tap answered. */
    fun takeTap() { tapped = null }
    private var signed = false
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
    /** The window the roll's photos hold, found on their scans; none where no film's edge shows. */
    var windowFound by mutableStateOf<Window?>(null)
    private val windows = WindowMemory(prefs)
    /** How the last Prepare ended on the window step, every choice kept; none once the window is touched or left. */
    var prepEnd by mutableStateOf<PrepEnd?>(null)
    /** What failed in that end, the engine's measure or the roll's writing, which the notice names. */
    var prepFault by mutableStateOf<PrepareFault?>(null)
    /** The engine's words on that end, shown only under Details and carried by the log. */
    var prepWhy = ""

    var photo by mutableStateOf<Photo?>(null)
    /** The open photo's number in the roll and the roll's count, its flat-field left out (`numbered`). */
    val where: Pair<Int, Int>? get() = photo?.index?.toInt()?.let { i -> roll?.photos?.size?.let { numbered(i, it, flat) } }
    private var shownBlocks by mutableStateOf(listOf<Block>())
    var blocks: List<Block>
        get() = shownBlocks
        set(v) {
            shownBlocks = v
            nameGlyphs(v)
        }

    /** Each effect's glyph name as the engine gives it (`Glyph`), by control id; empty without the engine (shots). */
    val glyphs = mutableStateMapOf<String, String>()

    /** Whether setting `id` lays what surrounds the photo, seen at its corner alone. */
    fun edges(id: String): Boolean = glyphs[id] == Glyph.FILM_EDGE.name

    /** Each category's glyph name as the engine gives it (`BlockGlyph`), by category key; empty without the engine (shots). */
    val blockGlyphs = mutableStateMapOf<String, String>()

    private fun nameGlyphs(blocks: List<Block>) {
        if (engine == null) return
        val unknown = blocks.flatMap { b -> b.controls.map { it.id() } }.filter { it !in glyphs }.distinct()
        val unknownBlocks = blocks.filter { categoryKey(it) !in blockGlyphs && it.controls.isNotEmpty() }
        if (unknown.isEmpty() && unknownBlocks.isEmpty()) return
        viewModelScope.launch(Dispatchers.Default) {
            val named = unknown.mapNotNull { id -> runCatching { glyph(id).name }.getOrNull()?.let { id to it } }
            val blockNamed = unknownBlocks.mapNotNull { b ->
                runCatching { blockGlyph(b.controls.first().id()).name }.getOrNull()?.let { categoryKey(b) to it }
            }
            withContext(Dispatchers.Main) { glyphs.putAll(named); blockGlyphs.putAll(blockNamed) }
        }
    }
    /** Whether Reset would change nothing on the open photo, as the engine tells it. */
    var rested by mutableStateOf(true)

    /** The photo whose first frame the screen still waits for, its preview standing in for it. */
    var waiting by mutableStateOf<Int?>(null)
    /** The photo's still held over a surface made again, and the size of the surface on show once its first frame is. */
    var handoff by mutableStateOf<Handoff?>(null)
    var presented by mutableStateOf<IntSize?>(null)
        private set
    /** What stands over the stage while that frame is awaited, and where the engine says the photo will lie. */
    var develop by mutableStateOf(Develop())
    var laid by mutableStateOf<Laid?>(null)
    /** The surface as it stands has shown no frame yet: nothing lies there to hold while one is awaited. */
    private var bare by mutableStateOf(true)
    /** The photo last asked to open while its open runs, none once it has landed or been refused; the strip follows it. */
    var askedPhoto by mutableStateOf<Int?>(null)
        private set
    private val asks = Asks()
    /** The last ask whose photo the engine opened, written on its thread. */
    @Volatile private var openedAs = 0

    /** The photo a hand is on: the one asked while it opens, the unmeasured one shown, else the one open. */
    private val handOn: Int? get() = askedPhoto ?: unmeasured ?: photo?.index?.toInt()

    /**
     * Whether the engine holds the photo a command sent now is meant for, asked as it runs: one left before it opened, one
     * refused or one never measured takes none, and the photo still open under it is not touched.
     */
    private fun meant(): () -> Boolean {
        val ask = asks.latest().takeIf { askedPhoto != null }
        val measured = unmeasured == null
        return { measured && (ask == null || openedAs == ask) }
    }
    /** The frame a finger holds under the strip's gate while the roll moves, and its preview once read. */
    var scrubbing by mutableStateOf<Int?>(null)
        private set
    /** The photo whose first frame has landed since it opened: a surface made again under it is no photo loading. */
    private var landedOn by mutableStateOf<Int?>(null)
    private val landing = Landing()

    /** What stands for photo `i` until its first frame: its tile, converted as the grid shows it (r29), none until drawn. */
    fun preview(i: Int): ImageBitmap? = tiles[i]

    /** The open photo's and its neighbours' pictures the engine drew ahead, sharp on the whole stage where a tile is not. */
    private val stands = mutableStateMapOf<Int, ImageBitmap>()

    /** What the stage lays for photo `i` while it waits: the picture drawn ahead for it, else its tile. */
    fun standIn(i: Int): ImageBitmap? = stands[i] ?: tiles[i]

    /** Photo `i`'s picture drawn ahead read from the disk while `ask` is the latest; one an edit left behind goes. */
    private suspend fun stand(i: Int, ask: Int) {
        val g = generation
        val read = attempt(reading) { core -> asks.whileCurrent(ask) { core.standIn(i.toUInt()) } }.getOrNull()?.image()
        if (g != generation || !asks.current(ask)) return
        if (read == null) stands.remove(i) else stands[i] = read
    }

    /** How long the person waited lately, wait by wait, as the engine timed it; none before it runs. */
    suspend fun waited(): List<Waited> = if (Engines.core == null) emptyList() else attempt(reading) { it.waited() }.getOrDefault(emptyList())

    private fun storedPhoto(path: String): Int = (unwritten["photo:$path"] as? Int) ?: prefs.getInt("photo:$path", -1)

    /** Settings a hand changes often (the photo, the dial, the folds), written together once the hand rests. */
    private val unwritten = mutableMapOf<String, Any>()
    private var writing: Job? = null

    private fun keepSetting(key: String, value: Any?) {
        unwritten[key] = value ?: NONE
        writing?.cancel()
        writing = viewModelScope.launch { delay(REST_MS); writing = null; writeKept() }
    }

    /** The kept settings written now: on rest, on leaving the roll and as the model ends. */
    fun writeKept() {
        if (unwritten.isEmpty()) return
        val e = prefs.edit()
        unwritten.forEach { (k, v) ->
            when (v) {
                is Int -> e.putInt(k, v)
                is String -> e.putString(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
                else -> e.remove(k)
            }
        }
        e.apply()
        unwritten.clear()
    }

    /** A picture flies to the photo's place: the photo's first frame waits under it until `touchdown`. */
    fun takeOff() {
        landing.flying = true
    }

    fun touchdown() {
        landing.touchdown()?.let { if (waiting == it) arrived(it) }
    }

    /** Photo `i`'s first frame is on the screen: its preview gives way to it. */
    private fun arrived(i: Int) {
        waiting = null
        landedOn = i
        // The engine tells the photo's place only when it moves: one laid where the last lay is read here.
        if (displayed == null) displayed = engine?.displayed()
    }
    /** The photo on show that its roll never measured, its tile on the stage; the engine keeps the photo left, its donor. */
    var unmeasured by mutableStateOf<Int?>(null)
    /** Whether that photo is being given the roll's preparation, and a count bumped each time one has joined its roll. */
    var measuring by mutableStateOf(false)
        private set
    var joined by mutableIntStateOf(0)
        private set
    /** Before asked, and how far the photo before any edit is laid over it now, 0 to 1. */
    var comparing by mutableStateOf(false)
    /** How much of Before a held Compare lays over the photo, 1 held, falling to 0 as a split is let go. */
    var blend by mutableFloatStateOf(0f)
    /** A split Compare's seam, its x in the surface's pixels, and how far right of it the photo has come back, 0 to 1. */
    var splitAt by mutableStateOf<Float?>(null)
    var splitAfter by mutableFloatStateOf(0f)
    /** The control whose Before a held finger shows (the photo without it), and the one a hold found already at rest. */
    var peeking by mutableStateOf<String?>(null)
    var atRest by mutableStateOf<String?>(null)
    private var peeked: Job? = null
    private var peeks = 0
    /** The work signal on the chrome's edge: real work held past a grace, hidden while Before is held. */
    var signalling by mutableStateOf(false)
    /** The open photo's full resolution as its header says it, which 100 % is measured against. */
    var fullSize by mutableStateOf<Extent?>(null)
    /** The rest the panel's sheet opens on: the last a hand left it on, kept from one run to the next. */
    var sheetRest by mutableStateOf(prefs.getString("sheet_rest", null)?.let { runCatching { Rest.valueOf(it) }.getOrNull() } ?: Rest.HALF)
        private set

    /** The view's zoom as last told, and a count bumped each time the hand changes it, which the readout shows awhile. */
    var zoom by mutableStateOf<Zoom?>(null)
    /** A count bumped each time the hand changes the zoom, which the readout shows awhile. */
    var zoomSaid by mutableStateOf(false)
    private var zoomSaying: Job? = null
    private var zoomQuiet = 0L
    /** Where the screen last laid the photo, its stage and its scale, as the engine told it. */
    var displayed by mutableStateOf<Displayed?>(null)
    /** A turn's snapshot or the crop's whole photo covers the photo: the stage takes no gesture, so nothing edits a photo that cannot be seen. */
    var veiled by mutableStateOf(false)
    /** The effect a Prepare opened from its idle reason comes back on, and the Prepare step it opened at. */
    var returnTo by mutableStateOf<String?>(null)
    var prepareAt by mutableStateOf<PrepareStep?>(null)
    /** The rolls whose film base request has opened by itself once: later it opens only on a tap. */
    var baseShown by mutableStateOf(prefs.getStringSet("baseShown", emptySet())!!.toSet())
        private set

    fun baseShown(path: String) {
        if (path in baseShown) return
        baseShown = baseShown + path
        keepSetting("baseShown", baseShown)
    }
    /** The surface refused: the photo is shown as pictures the engine renders, zoomed by the view itself. */
    var pictures by mutableStateOf(false)
    var picture by mutableStateOf<ImageBitmap?>(null)
    /** The slide's two pictures, filled in turn while pictures stand in for the surface. */
    private val buffers = Buffers()
    var before by mutableStateOf<ImageBitmap?>(null)
    /** The photo before any edit, rendered ahead once it opens or settles, so a held Before never waits; its round. */
    var original by mutableStateOf<ImageBitmap?>(null)
    private var originals = 0
    var picking by mutableStateOf(false)
    /** The film base's loupe while a finger presses the photo to pick it; null otherwise. */
    var loupe by mutableStateOf<Loupe?>(null)
    /** The film base's point on the photo, its place from 0 to 1 across, while it is placed; null when none stands. */
    var basePoint by mutableStateOf<Offset?>(null)
    /** Whether the open photo's measuring window is shown over it: a way of looking, kept from one photo to the next. */
    var windowShown by mutableStateOf(false)
    /** Whether a finger has a side or a corner of that window: the stage takes nothing from it. */
    var windowHeld = false
    /** The laboratory laid on the open photo. */
    val laboratory: Laboratory? get() = laboratory(blocks)
    /** The open photo drawn on each variant of the setting open: its type, its paper, a recipe, its mirror. */
    val tried: Tried = Tried({ photo?.index?.toInt() }) { i, id, key ->
        quiet {
            val (at, side) = i.toUInt() to ConversionsStyle.side
            when (id) {
                Effect.Kind.key -> it.filmPicture(at, Film.valueOf(key.orEmpty()), side)
                Effect.Mirror.key -> it.mirrorPicture(at, key.toBoolean(), side)
                else -> it.choicePicture(at, id, key, if (edges(id)) ConversionsStyle.cornerSide else side)
            }
        }?.image()
    }
    /** The open photo's dust, while its tool is up. */
    val dusting: Dusting = Dusting(viewModelScope, object : DustWork {
        override fun open() = photo?.index?.toInt()
        override suspend fun <T> ask(on: CoroutineDispatcher?, f: (Core) -> T): T? = attempt(on ?: work, f).getOrNull()
        override fun edit(f: (Core) -> Unit) = edited(f = f)
    })
    /** The open photo's crop, while its tool is up. */
    val cropping: Cropping = Cropping(viewModelScope, object : CropWork {
        override fun open() = photo?.index?.toInt()
        override suspend fun opened() = quiet { it.cropping() }
        override suspend fun picture(index: Int, side: Int) = quiet { it.wholePicture(index.toUInt(), side.toUInt()) }?.image()
        override fun lay(to: Framed): Job {
            val lay = { core: Core ->
                core.crop(to)
                turned(core, to.quarters * TurnPose(0, core.photo().mirrored).clockwise)
            }
            // Turned, it may offer the roll the same way up, as any turn does.
            return if (to.quarters == 0) edited(f = lay) else turn(lay)
        }
    })
    /** Where the black's point was laid by itself on the open photo: let go there, it reads nothing new. */
    private var placedAt: Offset? = null
    /** The single photos whose black was said laid, or laid by the hand: a photo opened again says it no more. */
    private val blackTold = HashSet<String>()
    private val aimed = MutableStateFlow<Aim?>(null)
    private var presses = 0
    /** How many photos earlier runs of a resumed export wrote. */
    var exportedBefore by mutableIntStateOf(0)
    /** The export's end as the sheet tells it, over every run that resumed it; none once another begins. */
    var ending by mutableStateOf<Ending?>(null)
    /** Each photo's work mark as the engine reads it: retouched, exported as it stands, or changed since. */
    var marks by mutableStateOf<List<FrameMark>>(emptyList())
    /** The format the roll was last exported in, JPEG unless TIFF. */
    var jpeg by mutableStateOf(true)
    /** The last export's written photos, which the strip pops in turn. */
    var reward by mutableStateOf<Reward?>(null)
    private var rewards = 0
    /** The run this model handed the process, the photos it first asked, and the ending a resume merges into. */
    private var ran: Long? = null
    private var exportAsked: List<Int> = emptyList()
    private var into: Ending? = null
    /** The process's export while it is this roll's, running or ended: another roll's shows nothing here. */
    val exportJob: ExportJob? get() = Exports.job?.takeIf { it.folder == folder }
    val exporting: Boolean get() = exportJob?.running == true
    val exported: Exported? get() = exportJob?.ended
    /** Whether the export sheet lies open on the editor. */
    var exportShown by mutableStateOf(false)
    /** What an export would weigh in each format, the whole roll's under true, the open photo's under false. */
    var weights by mutableStateOf<Map<Boolean, Weights>>(emptyMap())
    /** The room left where the export goes, in bytes, as the export sheet last opened; none if the system would not say. */
    var free by mutableStateOf<Long?>(null)
    private var weighing: Job? = null
    /** The JPEG copies made of the TIFFs being shared, and of how many; none while no share is readied. */
    var copying by mutableStateOf<Pair<Int, Int>?>(null)
    /** The read-only roll's card: laid the first time such a roll opens, again from its pill. */
    var readOnlyCard by mutableStateOf(false)
    /** Whether a read-only roll was changed since it opened, which its pill marks once. */
    var changedReadOnly by mutableStateOf(false)
        private set
    /** The open roll's exports: its choices, the one under way, how the last ended, each photo's mark. */
    var export by mutableStateOf(session())
        internal set

    /** The language this model last set the engine's words in. */
    private var spoken: String? = null

    private val slides = Channel<Slid>(Channel.CONFLATED)
    /** Where the value under the hand stood as it was taken, when the open photo holds another: its travel alone is laid. */
    private var carry: Carry? = null
    /** The latest option a wheel turned to, chosen once the last one's edit lands. */
    private val picks = Channel<Pair<String, String?>>(Channel.CONFLATED)
    /** The key a finger's detent lights under a held hand: the latest pressed, one in flight. */
    private val aims = Channel<String>(Channel.CONFLATED)

    /** `told`, handed to the screen that tells it if `mine`, and gone from here: no turn of the phone tells it twice. */
    fun claim(mine: (Ended) -> Boolean): Ended? {
        val t = ended?.takeIf(mine) ?: return null
        ended = null
        return t
    }

    /** Whether a work runs that the app's end would cut short: a roll opening, a Prepare, an export of any roll. */
    val working: Boolean get() = opening != null || prepRunning || Exports.running

    /** Preparing's screen gone for good: its negatives go with it, read by no other screen; behind Home, a run keeps them. */
    fun preparingGone() {
        if (step == Step.PREPARING || prepRunning || finale != null) return
        previewing?.cancel()
        measured.clear()
        negatives.clear()
        previews.clear()
        engine?.let { runCatching { it.forgetMeasured() } }
    }

    /** What the app does now, on which roll, held at once and written off the main thread: the next launch reads a kill against it. */
    private fun keepRecord() {
        val doing = when {
            exporting -> Doing.EXPORTING
            step == Step.PREPARING && finale == null || prepRunning -> Doing.PREPARING
            step == Step.HOME -> Doing.HOME
            else -> Doing.EDITOR
        }
        prefs.edit().putString("session", record(doing, folder)).apply()
    }

    /** The engine's write of the open photo's edits; a test lays its own. */
    internal var flusher: () -> String? = { core().flush() }
    private var keeping: Job? = null

    /**
     * An edit made: written `KEEP_AFTER_MS` after the last of a burst, so a kill costs at most that. Unwritten edits are
     * marked at once, the mark on disk a moment later, never on the frame that edits.
     */
    internal fun keepSoon(): Job {
        if (!prefs.getBoolean("dirty", false)) prefs.edit().putBoolean("dirty", true).apply()
        keeping?.cancel()
        return viewModelScope.launch {
            delay(KEEP_AFTER_MS)
            keep(false)
            keepMeta()
        }.also { keeping = it }
    }

    /** Built once a process, on whichever thread asks first: the strip's and the photo's calls may meet here. */
    private fun core(): Core = Engines.core ?: synchronized(Engines) {
        Engines.core ?: run {
            val app = getApplication<Application>()
            // The language the app's own words resolved to, so the engine's readouts set its decimal mark alike.
            val language = app.resources.configuration.locales[0].language
            spoken = language
            atDefaultPriority { Core(supportDir(app).path, File(app.cacheDir, "caches").path, language) }.also {
                Engines.core = it
                listen(it)
                // Bands told before it existed (a launch back into the last roll lays the editor first) are its own too.
                banded?.let { bands -> it.inset(bands, true) }
                it.inView(foreground)
            }
        }
    }

    /** The engine opened ahead of the first roll; a refusal is told by the open that needs it. */
    fun warm() {
        viewModelScope.launch(strip) { runCatching { core() } }
    }

    /** This model told when a photo's first frame lands or the screen refuses; the engine tells one model at a time. */
    private fun listen(core: Core) = core.watch(object : Watcher {
        override fun landed(photo: UInt) {
            viewModelScope.launch(Dispatchers.Main) { if (waiting == photo.toInt() && landing.landed(photo.toInt())) arrived(photo.toInt()) }
        }

        override fun presented(width: UInt, height: UInt) {
            viewModelScope.launch(Dispatchers.Main) { presented = IntSize(width.toInt(), height.toInt()) }
            viewModelScope.launch(Dispatchers.Main) { bare = false }
        }

        // Told on the main thread by a gesture, laid at once with no post; from the screen's thread, posted.
        override fun displayed(at: Displayed) {
            viewModelScope.launch(Dispatchers.Main.immediate) { this@RollModel.displayed = at }
        }

        // Laid on the engine's own thread, between two gestures: no step, and the offers on screen stay.
        override fun shared() {
            viewModelScope.launch(Dispatchers.Main) {
                if (photo != null && !photoClosed && !prepRunning) edited(keep = true, whole = true) { it.layShared() }
            }
        }

        override fun refused(reason: String) {
            viewModelScope.launch(Dispatchers.Main) {
                if (reason.contains("surface")) handoff = null
                refusedOn(reason, reason.contains("surface"))
            }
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
    private val trimming = object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            if (level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
            val deep = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
            engine?.let { Thread { runCatching { it.trim(deep) } }.start() }
            // Hidden, the tiles keep only what the screen comes back to; cached, only those in sight.
            viewModelScope.launch(Dispatchers.Main) {
                letGo(if (deep) 0 else TILE_REACH / 2)
                singles.letGo(if (deep) 0 else SINGLE_REACH / 2)
            }
            // Home's pockets and covers are the process's own, whatever screen the app is left from.
            if (deep) {
                letPocketsGo()
                letCoversGo()
            }
        }

        override fun onConfigurationChanged(newConfig: Configuration) {}

        override fun onLowMemory() {}
    }

    /** The wait for a new surface's first frame, let go after [FIRST_FRAME_MS] should the engine never tell it. */
    private var standing: Job? = null

    /** A new surface's first frame laid: the open photo's stand-in goes, unless another photo is opening meanwhile. */
    private fun surfaced() {
        val open = photo?.index?.toInt() ?: return
        if (waiting != open) return
        standing?.cancel()
        waiting = null
        landedOn = open
    }

    /** The screen's surface drawn on from now, `width` by `height` pixels. */
    fun attach(surface: Surface, width: Int, height: Int) {
        // A restored editor lays its surface before the engine is built: it waits for the photo.
        if (photo == null) {
            parked = Triple(surface, width, height)
            return
        }
        parked = null
        surfaced(width, height)
        val e = engine ?: return
        // A Compare held on the last surface ends with it: a split's seam counts that surface's pixels.
        if (comparing) compare(false)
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
        val ask = ++surfaceAsk
        // A new surface shows nothing yet, and lays the photo anew: what stands in for it lies there at once.
        bare = true
        viewModelScope.launch {
            val failed = withContext(surfacing) {
                // The ask is read under its lock alone; a detach waits only for a build that already took its window.
                val built = synchronized(buildLock) {
                    val window = synchronized(surfaceLock) { if (ask != surfaceAsk) 0L else Native.window(surface) }
                    if (window == 0L) return@withContext null
                    Trace.beginSection("oni.attach")
                    try {
                        runCatching { e.attach(window.toULong(), width.toUInt(), height.toUInt()) }.exceptionOrNull() ?: DONE
                    } finally {
                        Trace.endSection()
                    }
                }
                // A surface destroyed or replaced during the build: what was built on it goes before any frame is laid there.
                synchronized(surfaceLock) { if (ask != surfaceAsk && built === DONE) e.detach() }
                built
            }
            if (failed == null || ask != surfaceAsk) return@launch
            if (failed !== DONE) {
                handoff = null
                refusedOn(reasonOf(failed), true)
            }
            if (!pictures) photo?.let { laid = Laid(it.index.toInt(), e.displayed()) }
        }
    }

    /**
     * A surface of `width` by `height` takes the photo: a new surface is not a new photo, so `waiting` is left alone and
     * only the surface's own first frame is awaited, a still held over it until then.
     */
    internal fun surfaced(width: Int, height: Int) {
        presented = null
        val size = IntSize(width, height)
        // Made again under a photo already shown with no still taken (the app back on screen), its tile holds its place.
        val tile = photo?.index?.toInt()?.takeIf { waiting == null && !pictures }?.let { tiles[it] }
        handoff = handoff?.copy(size = size) ?: tile?.let { Handoff(it, null, SystemClock.uptimeMillis(), size) }
    }

    /** The open photo rendered again as a picture, when pictures stand in for the surface. */
    private fun redraw() {
        if (!pictures) return
        // The picture is the frame awaited here: the wait lifts as it lands, and as it fails.
        val index = photo?.index?.toInt()
        waiting = index
        viewModelScope.launch {
            picture = call(OTHER) { it.render(SHARP.toUInt(), false) }?.image()
            // Under a flight the picture waits for touchdown, as a surface's first frame does.
            if (waiting == index) if (index == null) waiting = null else if (landing.landed(index)) arrived(index)
            originalAhead()
        }
    }

    /** Before and its picture dropped: the photo changed or was edited. */
    private fun dropBefore() {
        before = null
        original = null
        originals++
    }

    /** The photo before any edit rendered on the engine's thread, kept unless the photo changed meanwhile. */
    private suspend fun originalAhead() {
        if (!pictures || original != null) return
        val round = originals
        val o = call(OTHER) { it.render(SHARP.toUInt(), true) }?.image() ?: return
        if (round != originals) return
        original = o
        if (comparing && peeking == null && before == null) before = o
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
        prefs.edit().putString("meta:$path", Meta(count, ready, r.photos.size, index, pos).text())
            .putBoolean("readonly:$path", readOnly != null).apply()
    }

    /** The open roll as the screen shows it now and the strip's tiles round its photo, written once its cover is drawn. */
    private class Kept(val strip: List<Pair<Int, Bitmap>>, val at: (cover: List<Int>, strip: List<Int>) -> Snapshot)

    private fun snapshot(): Kept? {
        val r = roll ?: return null
        val (f, index) = flat to shownIndex()
        val pos = r.photos.indices.filter { it != f }.indexOf(index) + 1
        return Kept(neighbours()) { cover, strip -> Snapshot(r, f, index, pos, cover, strip) }
    }

    /** Whether roll `path` was read-only as it was left, which its cover says. */
    fun locked(path: String): Boolean = prefs.getBoolean("readonly:$path", false)

    /**
     * Back on the screen: a folder that refused writes is tried again, and the edits held meanwhile written once it
     * takes one. Nothing is said while it still refuses, which the pill already says.
     */
    fun heal() = viewModelScope.launch {
        val path = folder ?: return@launch
        if (readOnly == null || engine == null || exporting || step == Step.PREPARING || prepRunning) return@launch
        // No words stand for a folder healed: `call` keeps null for a call the engine could not make.
        val refusal = call { it.heal().orEmpty() } ?: return@launch
        if (folder != path) return@launch
        if (refusal.isNotEmpty()) {
            readOnly = refusal
            return@launch
        }
        readOnly = null
        readOnlyCard = false
        changedReadOnly = false
        // A later loss of writing is told again.
        prefs.edit().putBoolean("readonly:$path", false).remove("readOnly:$path").apply()
        if (step == Step.EDITOR) tell(getApplication<Application>().getString(fr.courtillon.onimobile.R.string.writing_restored))
    }

    /** Roll `path`'s last export and the photos changed since, as it was left. */
    fun exportedRecord(path: String): Pair<Long, Int>? = exportedOf(prefs, path)

    /** The open roll's export record kept for its cover, read from the engine on its thread; none once it is gone. */
    private suspend fun keepExported(path: String) {
        withContext(work) { runCatching { core().exportRecord() } }.onSuccess { keepExported(path, it) }
    }

    private fun keepExported(path: String, record: ExportRecord?) {
        prefs.edit().apply {
            if (record == null) remove("exported:$path") else putString("exported:$path", "${record.atMs};${record.changed}")
        }.apply()
    }

    /**
     * Each photo's mark read again, off the strip's thread, which a tile may hold a whole decode. A step on the whole roll, or its
     * undo, gives the photos off screen another look: their tiles are drawn again, their files and weight no longer theirs.
     */
    private suspend fun readMarks() {
        val read = call(on = sizing) { it.frames() } ?: return
        val moved = relooked(marks, read) - setOfNotNull(photo?.index?.toInt())
        marks = read
        if (moved.isEmpty()) return
        unweigh(all = true)
        moved.forEach { i ->
            export.edited(i)
            if (loose) openList.getOrNull(i)?.let(singles::changed)
        }
        redrawTiles(moved)
    }

    /**
     * The photos the open roll's pile shows, top first (home.md §6.2): spaced through the roll and never the photo left
     * on, so a pile keeps its face from one visit to the next (owner, r31); none for a roll not open.
     */
    private fun pileChoice(): List<Int> {
        val r = roll ?: return emptyList()
        val f = flat
        val count = r.photos.indices.count { it != f }
        return pileTiles(r.photos.size, f, r.prepared, pileDepth(count))
    }

    /** The photo on the open roll's pile's top print: the grid's tile that flies onto it going Home. */
    fun pileTop(): Int? = pileChoice().firstOrNull()

    /** The photos on the open roll's pocket, the top one first. */
    fun pile(): List<Int> = pileChoice()

    /** The strip's tiles of `under` held now, each with its photo. */
    private fun held(under: List<Int>): List<Pair<Int, Bitmap>> = under.mapNotNull { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }

    /** Roll `path`'s pile facts kept from `r`, with `negatives` if given, else those kept already. */
    private fun keepPile(path: String, r: Roll, negatives: List<Boolean>? = null) {
        val was = negatives ?: PileFacts.parse(prefs.getString("pile:$path", null), null)?.negatives.orEmpty()
        prefs.edit().putString("pile:$path", PileFacts(r.film, r.stock, r.stockName, was, null).text()).apply()
    }

    /** Roll `path` seen now, which its pile's day says. */
    private fun seen(path: String) = prefs.edit().putLong("seen:$path", System.currentTimeMillis()).apply()

    /** The negatives of an unprepared roll laid as its pile, from the files' own previews, while Prepare waits. */
    private var negativesJob: Job? = null

    private fun keepNegatives(path: String, r: Roll) {
        negativesJob?.cancel()
        val left = opened
        val f = flat
        val count = r.photos.indices.count { it != f }
        val under = pileTiles(r.photos.size, f, r.prepared, pileDepth(count))
        negativesJob = viewModelScope.launch {
            val kept = mutableListOf<Pair<Int, Bitmap>>()
            for (i in under) {
                if (opened != left || folder != path) return@launch
                // One preview per call, so any work asked meanwhile goes before the next.
                attempt { it.photoPreview(i.toUInt(), PILE_SIDE.toUInt()) }.getOrNull()?.image()?.let { kept += i to it.asAndroidBitmap() }
            }
            if (opened != left || folder != path || roll?.prepared?.any { it } != false) return@launch
            keepTiles(path, kept, null, r)
        }
    }

    /** The strip's tiles round the open photo, which a snapshot keeps so a cold launch lays the strip as it stood. */
    private fun neighbours(): List<Pair<Int, Bitmap>> {
        val open = shownIndex()
        return (max(0, open - STRIP_BEFORE) until open - STRIP_BEFORE + STRIP_KEPT)
            .filter { it != open }.mapNotNull { i -> tiles[i]?.let { i to it.asAndroidBitmap() } }
    }

    /**
     * Roll `path`'s cover for the home screen, its first photo on top, and its snapshot: a roll is shown there, and
     * reopened cold, as it was left. Each file is written whole then renamed, so nothing ever reads one half written.
     */
    private suspend fun keepTiles(path: String, kept: List<Pair<Int, Bitmap>>, snapshot: Kept?, r: Roll?) {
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
                // No tile at hand leaves the pile kept as it was: an unprepared roll's negatives stay.
                if (cover.isNotEmpty()) {
                    cover.forEachIndexed { k, (_, b) -> write(b, "$k.jpg") }
                    for (k in cover.size until COVER_TILES) File(dir, "$k.jpg").delete()
                }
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
        if (r != null && cover.isNotEmpty()) keepPile(path, r, cover.map { (i, _) -> !r.prepared.getOrElse(i) { true } })
        covered++
    }

    /** The open photo's edits written now, on the engine's thread, so a long Prepare never holds the screen. */
    fun flush() = viewModelScope.launch {
        // A roll left for the home screen has had its cover kept as it was left, from its photo drawn anew; a restored
        // one is the snapshot itself, never written over itself.
        val path = folder
        val single = photo?.index?.toInt()?.takeIf { loose && live && step == Step.EDITOR && waiting == null && askedPhoto == null }
        if (single != null) launch {
            // A cold launch shows the photo whole on its tile, so the tile kept is as large as a cover.
            val main = attempt { it.render(COVER_SIDE.toUInt(), false) }.getOrNull()?.image()?.asAndroidBitmap() ?: return@launch
            val file = openList.getOrNull(single)?.takeIf { photo?.index?.toInt() == single } ?: return@launch
            withContext(Dispatchers.IO) { singles.keep(file, main) }
        } else if (step != Step.HOME && live && path != null && !loose) {
            keepMeta()
            val open = photo?.index?.toInt()
            val r = roll
            // The pile's top is the roll's first photo (owner, r33): without its tile at hand the pile is kept as it was.
            val choice = pileChoice().takeIf { r?.prepared?.any { it } == true }.orEmpty()
            val kept = held(choice).takeIf { it.firstOrNull()?.first == choice.firstOrNull() }.orEmpty()
            val snap = snapshot()
            launch { keepTiles(path, kept, snap, r) }
            // The strip's tile kept at once, then the photo drawn at the cover's size, which a cold launch shows whole.
            if (step == Step.EDITOR && open != null && open == kept.firstOrNull()?.first && engine != null) launch {
                val main = call { core -> runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }?.image()?.asAndroidBitmap() ?: return@launch
                if (folder == path && photo?.index?.toInt() == open) keepTiles(path, listOf(open to main) + kept.filter { it.first != open }, snap, r)
            }
        }
        // No engine, nothing to write: a launch left at once builds none.
        // A read-only roll's refusal is its known state, said by its chip: no fault.
        if (engine != null) {
            keep(false)
            if (step != Step.HOME && !loose) folder?.let { keepExported(it) }
        }
    }

    /** The open photo's edits written; a refusal is said with the way to try again, `again` when the person asked. */
    private suspend fun keep(again: Boolean) {
        val tried = withContext(work) { runCatching { flusher() } }
        kept(tried.getOrElse { reasonOf(it) }, again)
    }

    /** What the rolls at `paths` say of their photos, the open photo's edits written first; none if none was ever prepared. */
    suspend fun infos(paths: List<String>, version: String): RollInfos? {
        if (engine != null && live && folder in paths) keep(false)
        return withContext(Dispatchers.IO) { rollInfos(paths.map(::File), version) }
    }

    /** Whether the last flush was refused: the next one that holds says the writing is back. */
    private var unsaved = false
    /** The last write's refusal, said once until a write goes through. */
    private var refusedWrite: String? = null

    /** A flush's `refusal`, none if it held, said once on its card with the way to try again; one that holds after a refusal is told. */
    private fun kept(refusal: String?, again: Boolean) {
        if (refusal == null) {
            refusedWrite = null
            prefs.edit().putBoolean("dirty", false).apply()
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
        presented = null
        bare = true
        parked = null
        // Bumped under the lock: a build not yet begun is dropped, one under way drops itself when it ends.
        synchronized(surfaceLock) { surfaceAsk++ }
        // Android destroys the window once this returns: a build under way ends first, then the swapchain goes.
        Trace.beginSection("oni.detach")
        try { synchronized(buildLock) { engine?.detach() } } finally { Trace.endSection() }
        // Where the photo lay was this surface's: the next one tells its own.
        displayed = null
    }

    /** A pinch and a drag on the photo, in screen pixels, and what the engine says the hand felt of it. */
    fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float): Felt? {
        val e = engine ?: return null
        // Untold, the view stands fitted: its scale then is what a pinch is measured against, read once a photo.
        if (this.zoom == null && fit <= 0.0) e.zoom().let { if (it.fitted) fit = it.scale }
        val felt = e.gesture(zoom.toDouble(), x.toDouble(), y.toDouble(), dx.toDouble(), dy.toDouble())
        if (zoom != 1f) told(Zoom(felt.fitted, felt.scale))
        return felt
    }

    /** The view shown, the lawful one it comes to rest at, and where it lays the photo now: the engine holds them. */
    fun view(): View? = engine?.view()

    fun rest(): View? = engine?.rest()

    fun laid(): Displayed? = engine?.displayed()

    /** The view set whole, frame by frame; `held` by a spring, it may pass where a hand's pull reaches. */
    fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {
        // Takes only the engine's short view lock, never the core render lock (checked in the engine): safe per pinch frame.
        engine?.setView(scale, cx, cy, held)
    }

    /** How far, in pixels, a pan follows the hand past the photo's edge. */
    fun rubber(reach: Float) {
        engine?.rubber(reach.toDouble())
    }

    /** The pictures' box, in pixels: the photo is laid on it whole, nothing over its edges, with no surface under it. */
    fun stage(width: Int, height: Int) {
        val e = engine ?: return
        e.inset(Bands(0.0, 0.0, 0.0, 0.0), true)
        e.stage(width.toUInt(), height.toUInt())
    }

    /** A count bumped as a photo is asked for: what was moving the view of the one left stops there. */
    var photoAsks = 0
        private set

    /** The pinch's zoom kept and said, the figure leaving once the pinch has rested `ZOOM_SAID_MS`: one wait a pinch. */
    private fun told(z: Zoom) {
        if (z.fitted) fit = z.scale
        zoom = z
        zoomSaid = true
        zoomQuiet = SystemClock.uptimeMillis() + ZOOM_SAID_MS
        if (zoomSaying?.isActive == true) return
        zoomSaying = viewModelScope.launch {
            while (true) {
                val left = zoomQuiet - SystemClock.uptimeMillis()
                if (left <= 0) break
                delay(left)
            }
            zoomSaid = false
        }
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
        keepSetting("dial", id)
        keepSetting("dialBlock", dialBlock)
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

    /** The view at rest rendered sharp; the scale a spring brought it to is said, one left as it was is not said twice. */
    fun settle() {
        val e = engine ?: return
        e.settle()
        e.zoom().let { if (it != zoom) told(it) }
    }

    fun toggleZoom(x: Float, y: Float) {
        val e = engine ?: return
        e.toggleZoom(x.toDouble(), y.toDouble())
        told(e.zoom())
    }

    /** The last frame asked of the screen and the last one it laid: an edit's frame is in once the second reaches the first. */
    fun askedFrame(): Long = engine?.askedFrame()?.toLong() ?: 0L

    fun paintedFrame(): Long = engine?.paintedFrame()?.toLong() ?: 0L

    /** Where a double tap at `x`, `y` takes the view, nothing moved, for the loupe to carry it there. */
    fun toggled(x: Float, y: Float): View? = engine?.toggled(x.toDouble(), y.toDouble())

    /** The picture at `to` rendered ahead of the way there: the frame that says it stands, none to wait for at zero. */
    fun glide(to: View): Long = engine?.glide(to)?.toLong() ?: 0L

    /** A tap that a second one may turn into a zoom: what 100 % reads is built meanwhile. */
    fun nears() {
        engine?.nears()
    }

    /** The row of a digital photo's films comes or goes: those beside the photo's own are made ahead while it is there. */
    fun filmsShown(shown: Boolean) {
        engine?.filmsShown(shown)
    }

    /** The finger pressing at `x`, `y` on the engine's surface while the base is picked, drawn at `finger`: false off the photo. */
    fun loupeAt(x: Float, y: Float, finger: Offset = Offset(x, y)): Boolean {
        if (!picking || veiled) return false
        val at = engine?.onPhoto(x.toDouble(), y.toDouble()) ?: return false
        val p = displayed?.photo ?: return false
        // The pictures crop their own loupe; the surface's is the engine's.
        aim(finger, at[0], at[1], Size((p.right - p.left).toFloat(), (p.bottom - p.top).toFloat()), if (pictures) picture else null)
        return true
    }

    /** The finger pressing at `finger` on the pictures, over the photo's point `fx`, `fy`, the photo `shown` that large. */
    fun loupeAt(finger: Offset, fx: Double, fy: Double, shown: Size) {
        if (picking && !veiled) aim(finger, fx, fy, shown, picture)
    }

    private fun aim(finger: Offset, fx: Double, fy: Double, shown: Size, source: ImageBitmap?) {
        val l = loupe
        loupe = if (l == null || l.leaving) Loupe(++presses, finger, fx, fy, shown, null, Offset(fx.toFloat(), fy.toFloat()), null, false)
        else l.copy(finger = finger, fx = fx, fy = fy, shown = shown)
        aimed.value = Aim(presses, fx, fy, shown, source, displayed)
    }

    /** The finger lifted: the base picked where the loupe stood when `commit`, else nothing; the loupe leaves either way. */
    fun loupeLift(commit: Boolean) {
        val l = loupe ?: return
        if (loupeGone(commit) && commit) pickAt(l.fx, l.fy)
    }

    /** The loupe sent off, shrunk into its point where the base was `laid`; false where none stood. */
    private fun loupeGone(laid: Boolean): Boolean {
        aimed.value = null
        val l = loupe ?: return false
        if (l.leaving) return false
        val gone = l.copy(leaving = true, committed = laid)
        loupe = gone
        viewModelScope.launch {
            delay(DS.LoupeStyle.outMs.toLong())
            if (loupe === gone) loupe = null
        }
        return true
    }

    /** What the loupe shows at `a` and what a pick there reads, laid on it unless another press or a lift came since. */
    private suspend fun looked(a: Aim) {
        val side = (DS.LoupeStyle.diameter.value * getApplication<Application>().resources.displayMetrics.density).roundToInt()
        val e = engine ?: return
        val (picture, probe) = withContext(work) {
            val p = a.source?.let { cropped(it, a, side) }
                ?: runCatching { e.loupe(a.fx, a.fy, DS.LoupeStyle.magnify.toDouble(), side.toUInt()) }.getOrNull()?.bitmap()
            // The point gone meanwhile, nothing more is read: what the hand asked next would wait on it.
            p to if (aimed.value == null) null else runCatching { e.probeBase(a.fx, a.fy) }.getOrNull()
        }
        val l = loupe ?: return
        if (l.press != a.press || l.leaving) return
        // A picture that failed leaves the last one where it was read, never under another point.
        val seen = if (picture != null) Offset(a.fx.toFloat(), a.fy.toFloat()) else l.seen
        loupe = l.copy(picture = picture ?: l.picture, seen = seen, probe = probe)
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
        on: CoroutineDispatcher = work,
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
    private suspend fun <T> attempt(on: CoroutineDispatcher = work, f: (Core) -> T): Result<T> =
        withContext(on) { runCatching { f(core()) } }

    /** The engine's own words for what it refused. */
    private fun reasonOf(e: Throwable): String = (e as? OniException.Failed)?.reason ?: e.message ?: e.toString()

    /** Whether the hand waits on the open photo: one being read, or a step it asked that has not landed. */
    private val awaited: Boolean get() =
        waiting != null || busy || kindAsked != null || whitesAsked?.let { it.photo == onStage() } == true || (!live && step == Step.EDITOR)

    /** What the wait under way does, as the engine says it, else as the hand asked it; none for work with no name. */
    val underWay: EngineAct? get() = doing?.act ?: when {
        opening != null -> EngineAct.WAITING
        measuringRoll -> EngineAct.MEASURING
        waiting != null || kindAsked != null || !live && step == Step.EDITOR -> EngineAct.READING
        whitesAsked != null -> EngineAct.CONVERTING
        else -> null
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

    /** Rolls left before piles were kept: their facts read once from their snapshots, off the main thread. */
    private fun migratePiles(paths: List<String>) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val wrote = withContext(Dispatchers.IO) {
                paths.filter { !prefs.contains("pile:$it") }.count { path ->
                    val s = runCatching { Snapshot.of(File(coverOf(app, path), SNAPSHOT).readText()) }.getOrNull() ?: return@count false
                    val negatives = s.tiles.map { !s.roll.prepared.getOrElse(it) { true } }
                    prefs.edit().putString("pile:$path", PileFacts(s.roll.film, s.roll.stock, s.roll.stockName, negatives, null).text()).apply()
                    true
                }
            }
            if (wrote > 0) covered++
        }
    }

    /** Where each roll's folder stands, as last looked at; a roll not looked at yet is taken for there. */
    var presence by mutableStateOf(mapOf<String, Presence>())
    private var looking: Job? = null

    /** Every roll's folder looked at again, off the main thread: a card back in or taken out, a folder moved. */
    fun look() {
        val paths = rolls
        if (step == Step.HOME && !migrated) {
            migrated = true
            migratePiles(paths)
        }
        looking?.cancel()
        looking = viewModelScope.launch {
            presence = withContext(Dispatchers.IO) {
                val mounted = mountedRoots(getApplication())
                paths.associateWith { path -> presenceOf(path, { File(it).isDirectory }, mounted) }
            }
            singles.retry()
            listSingles()
        }
    }

    /** The single photos' list read again; unread, or with no access to look for their files, it stays as it was. */
    private suspend fun listSingles() {
        if (adding || !allowed()) return
        val now = withContext(Dispatchers.IO) { runCatching { singlesRead() } }.getOrNull() ?: return
        if (!adding && singles.leaving.isEmpty()) singles.list(now)
    }

    /** The roll just taken off the home screen, still listed until its removal is kept or undone. */
    var removed by mutableStateOf<String?>(null)
        private set

    /** Single photos `out` leave the grid with nothing asked; a removal still waiting is kept first. */
    fun takeOut(out: Collection<String>) {
        keepRemoval()
        singles.takeOut(out)
    }

    /** Roll `path` leaves the home screen with nothing asked; a removal still waiting is kept first. */
    fun remove(path: String) {
        keepRemoval()
        if (path in rolls) removed = path
    }

    /** The roll taken off comes back where it stood. */
    fun undoRemove() {
        removed = null
        singles.undo()
    }

    /** The waiting removal kept: the roll or the photos forgotten with all the phone held of them; no file of theirs is ever touched. */
    fun keepRemoval() {
        keepTakenOut()
        val path = removed ?: return
        removed = null
        rolls = rolls - path
        if (folder == path) {
            // The roll forgotten is no longer the one open: its Prepare stopped, its opens dropped, Home shown.
            if (prepRunning) stop()
            letRollGo()
            folder = null
        }
        forget(prefs, path, rolls)
        val cover = coverOf(getApplication(), path)
        viewModelScope.launch(Dispatchers.IO) { cover.deleteRecursively() }
    }

    /** The photos taken out forgotten by the engine too, their edits kept should they come back. */
    private fun keepTakenOut() {
        val out = singles.settle()
        if (out.isEmpty()) return
        // The open list holds them still: the next photo tapped opens the list anew.
        if (loose) letRollGo()
        // On the engine's thread, ahead of any open asked after it.
        viewModelScope.launch(work) {
            runCatching { singlesForget(out) }.onFailure { log("single photos not taken out: ${reasonOf(it)}") }
            singles.sweep(out)
        }
    }

    /** The open roll let go under Home, its opens dropped: what the engine holds next is another. */
    private fun letRollGo() {
        ticket++
        openJob?.cancel()
        openJob = null
        opening = null
        finale = null
        askedPhoto = null
        unmeasured = null
        scrubbing = null
        blocks = listOf()
        readOnly = null
        leftEditor.clear()
        dropped()
        busy = running > 0
    }

    /** Whether folder `new` holds too few of roll `old`'s photos to be taken for it without asking. */
    suspend fun unlike(old: String, new: String): Boolean = withContext(Dispatchers.IO) { likeness(namesOf(prefs, old), File(new).list()) < LIKE }

    /** Roll `old` found again in folder `new`: its place, what was kept of it and its cover follow it, then it opens there. */
    fun relink(old: String, new: String): Job {
        if (old != new && old in rolls) {
            rolls = rehomed(rolls, old, new)
            rehome(prefs, old, new, rolls)
            val app = getApplication<Application>()
            viewModelScope.launch(Dispatchers.IO) { recover(coverOf(app, old), coverOf(app, new)) }
            covered++
        }
        return openRoll(new, From.HERO)
    }

    /** Whether the file at `path` is still on the disk. */
    private fun exists(path: String): Boolean = File(path).isFile

    /** The pictures this roll's photos left the editor as, with their edits: their grid tiles' and what flies to the pile. */
    val leftEditor = mutableStateMapOf<Int, ImageBitmap>()

    /** Bumped as a roll is asked to open: work begun on the last one knows the engine has moved on. */
    private var opened = 0

    /**
     * Roll `path` opened, on its photo left or into Prepare, its wait shown `from` where it was asked (none at launch); a
     * later open or a stop drops its result, the engine's thread running on uninterrupted and the next open behind it.
     * With `keep`, it opens over the snapshot restored on the screen: its tiles stay when the folder holds the same photos.
     * With `prepare`, it goes to Prepare even when ready, as its card's Prepare again asks: at once for the roll held open,
     * read already.
     */
    fun openRoll(path: String, from: From = From.LAUNCH, keep: Boolean = false, prepare: Boolean = false): Job {
        // The engine prepares one roll at a time: another waits until it ends; its own roll returns to its screen.
        if (prepRunning) {
            if (path == folder) reenter() else notify(NoticeKind.PREPARE_WAITS, words = getApplication<Application>().getString(R.string.prepare_busy))
            return Job().apply { complete() }
        }
        if (finale != null && path != folder) finale = null
        keepRemoval()
        if (prepare && openJob == null && holds(path)) {
            openedFrom = from
            return startPrepare(anew = true)
        }
        space = if (path == apart) Space.PHOTOS else Space.ROLLS
        // Every job of the roll left is stopped, and what it still brings back is dropped: none lands on this one.
        ticket++
        if (path != folder) leftEditor.clear()
        if (path != folder) handAsked = null
        openJob?.cancel()
        negativesJob?.cancel()
        zoomSaying?.cancel()
        val asked = ticket
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val left = folder to rolls
            try {
                opened(path, from, keep, prepare)
            } catch (e: CancellationException) {
                // The engine has read this roll all the same: what was shown of the last one is no longer its, unless a later
                // open has laid its own meanwhile.
                if (!keep && (asked == ticket || openJob != null)) {
                    roll = null
                    photo = null
                    readOnly = null
                }
                if (folder == path && folder != left.first) {
                    folder = left.first
                    rolls = left.second
                    prefs.edit().putString("folder", folder).putString("rolls", rolls.joinToString("\n")).apply()
                }
                throw e
            } finally {
                if (openJob === coroutineContext[Job]) {
                    openJob = null
                    opening = null
                    // Other work may still run (a paste, a press): its wait stays.
                    busy = running > 0
                }
            }
        }
        openJob = job
        // A launch with no snapshot to stand on waits on its pile, as a tap there would; a snapshot's open shows the roll.
        val shown = if (from != From.LAUNCH) from else if (path == rolls.firstOrNull()) From.HERO else From.CARD
        opening = Opening(path, shown, SystemClock.uptimeMillis()).takeUnless { from == From.LAUNCH && keep }
        openedFrom = opening?.from
        // A single photo has no roll's grid under it: its own is Home's.
        grid = from != From.LAUNCH && path != apart
        busy = true
        job.start()
        return job
    }

    /** The open under way stopped at once; its result, still to come from the engine, is dropped. */
    fun cancelOpen() {
        val job = openJob ?: return
        // An open over a restored snapshot keeps it. Any other may have the engine on its own roll already: the last one is
        // let go here, so a tap on it reads it again and nothing asked of it lands on the other.
        if (opening != null) {
            ticket++
            roll = null
            photo = null
            readOnly = null
        }
        openJob = null
        opening = null
        busy = running > 0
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
    private suspend fun opened(path: String, from: From, keep: Boolean, prepare: Boolean = false) {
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
        // Another folder chosen from inside this one.
        val again = { choose(whole = true, at = path) }
        val way = route(path, ::look, { p ->
            withContext(work) { runCatching { reader(p) } }.getOrElse { e ->
                val retry = { openRoll(path, from, keep, prepare); Unit }
                raise(
                    if (path == apart) Trouble(OPEN_PHOTO, reasonOf(e), fault = true, recover = { reopenSingle() })
                    else Trouble(OPEN_ROLL, reasonOf(e), fault = true, recover = again, retry = retry),
                )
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
                    if (path == apart) goneSingle()
                    return
                }
                laid(way.path, way.roll, met == Meeting.Same, (met as? Meeting.Moved)?.index, prepare)
            }
            is Route.Rolls -> {
                if (keep) drop(path)
                slipped(Slip.Rolls(path, from, way.count))
            }
            is Route.Empty -> {
                if (keep) drop(path)
                if (path == apart) goneSingle() else slipped(Slip.Nothing(path, from, way.look))
            }
            Route.Refused -> if (keep) drop(path)
        }
    }

    /** A slip told on Home; it shakes what started the open, unless the app's own launch did. */
    private fun slipped(s: Slip) {
        slip = s
        if (s.from != From.LAUNCH) refused++
        // A folder of rolls: the chooser opens inside it at once, the slip saying why if they come back.
        if (s is Slip.Rolls && s.from != From.LAUNCH) choose(whole = true, at = s.path)
    }

    /** Roll `r`, read from `path`, made the open one, on its photo left or into Prepare. */
    private suspend fun laid(path: String, r: Roll, same: Boolean, moved: Int?, prepare: Boolean = false) {
        // A folder that refuses writes opens all the same, its chip the state; the system's words go to the log, and
        // the person is told once, on the roll's first open, what it means.
        readOnly = r.refusal
        val refusal = r.refusal
        if (refusal == null) prefs.edit().remove("readOnly:$path").apply() else {
            appendLog(getApplication(), "roll unwritable: $refusal")
            if (!prefs.getBoolean("readOnly:$path", false)) {
                prefs.edit().putBoolean("readOnly:$path", true).apply()
                raise(Trouble(READ_ONLY, refusal, fault = false, recover = { choose(whole = true, at = path) }))
            }
        }
        folder = path
        val asked = openList
        openList = emptyList()
        if (loose) {
            openList = withContext(Dispatchers.IO) { runCatching { singlesRead() } }.getOrNull()?.takeIf { it.size == r.photos.size } ?: singles.paths
            singles.list(openList)
            prefs.edit().putString("folder", path).apply()
            // The photo asked is known by its file: gone from the list, no other opens in its place, a namesake included.
            if (handAsked?.let(asked::getOrNull)?.let { it !in openList } == true) {
                handAsked = null
                dropped()
                return goneSingle()
            }
        } else {
            val all = listOf(path) + rolls.filter { it != path }
            // A roll pushed off the home screen leaves its choices behind with it.
            all.drop(ROLLS_KEPT).forEach { Prepare.forget(prefs, it) }
            rolls = all.take(ROLLS_KEPT)
            // Its photos' names are kept: a folder picked for it later is told from another roll's by them.
            prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).putString("names:$path", r.photos.joinToString("\n"))
                .putBoolean("readonly:$path", r.refusal != null).apply()
        }
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        finale = null
        if (!same) {
            rollKey++
            tiles.clear()
            stale.clear()
            generation++
            undeveloped()
        }
        unweigh(all = true)
        ending = null
        reward = null
        marks = List(r.photos.size) { UNMARKED }
        jpeg = prefs.getString("format:$path", null) != "tiff"
        picture = null
        buffers.clear()
        dropBefore()
        frame = null
        glimpse = null
        frameBy = null
        flatGiven = false
        frameFailed = false
        measured.clear()
        negatives.clear()
        previewing?.cancel()
        previews.clear()
        roll = r
        if (!loose) {
            keepPile(path, r)
            seen(path)
        }
        // Each frame's shape from its file's header, before the strip lays a tile: no pixel is read for it. Off the strip's
        // thread, where a tile of the roll left may still be drawn.
        val sizes = attempt(sizing) { it.frameSizes() }.getOrNull()
        unread.clear()
        unread.addAll(r.photos.indices.filter { sizes?.getOrNull(it) == null })
        aspects.clear()
        aspects.addAll(r.photos.indices.map { aspectOf(sizes?.getOrNull(it)) })
        unmeasured = null
        prep = Prepare(prefs, path, viewModelScope, lastStock).apply { open(r, ::exists) }
        // Said before any window is looked for on its scans; none for a roll that never chose one, so the last roll's never lands here.
        prep.choice.format.let { f -> attempt(sizing) { it.setFormat(f) } }
        export.close()
        export = session()
        takeUp(r)
        // A single photo is known by its file, wherever the list now puts it.
        val hand = if (loose) (handAsked?.let(asked::getOrNull) ?: storedSingle())?.let(openList::indexOf) else handAsked?.takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        handAsked = null
        val last = (if (loose) hand ?: 0 else moved ?: hand ?: storedPhoto(path)).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        readMarks()
        // The wait lasts until the next screen is there: the photo open, or Prepare's first step. The last roll's photo
        // stays laid under Home until this one's replaces it: its editor is never torn down.
        if (ready == null || prepare) toFilm(anew = true)
        else if (grid) {
            // A roll opened on its grid is there at once, its tiles drawn as they come while the photo opens under it.
            if (!same) photo = null
            live = true
            step = Step.EDITOR
            viewModelScope.launch { shown(ready, anew = true, under = true) }
        } else shown(ready, anew = true)
        if (r.prepared.none { it }) keepNegatives(path, r)
        // A scan's photos are told apart before the roll is laid on its film: one prepared already stands as it was left.
        if (!loose && r.refusal == null && r.prepared.none { it }) splits.seek(path, r.photos.map { "$path/$it" }) { folder == path && (step == Step.FILM || step == Step.WINDOW) }
    }

    /** The scans shown left whole, and what waited on them gone on with. */
    fun leaveWhole() {
        val s = splits.open ?: return
        // Looked at again and left as they were: those cut stay cut.
        if (s.asked) splits.close(s) else splits.done(s, whole = true)
        s.kept?.invoke()
    }

    /** `s`' scans cut into the photos shown; once these have flown to their places, the roll or the single photos are read again. */
    fun part(s: Split) = viewModelScope.launch {
        writeKept()
        val cut = splits.cut(s)
        snapshotFlow { s.flown }.first { it }
        cut.onFailure { raise(Trouble(OTHER, reasonOf(it), fault = true)) }
        if (cut.isSuccess && s.folder == apart) {
            if (step != Step.HOME) home()
            letRollGo()
            space = Space.PHOTOS
            listSingles()
        } else if (cut.isSuccess) openRoll(s.folder, From.KEY).join()
        if (cut.isSuccess) splits.done(s, whole = false) else splits.close(s)
    }

    /** Whether the open roll holds scans to part again, or parted already. */
    val parted: Boolean get() = !loose && readOnly == null && (roll?.photos?.any(::isCut) == true || folder?.let(splits::leftWhole)?.isNotEmpty() == true)

    /** The open roll's scans shown as they were parted, to be parted otherwise. */
    fun partAgain() {
        val path = folder ?: return
        val whole = splits.leftWhole(path).toSet()
        splits.ask(path, roll?.photos.orEmpty().map { "$path/$it" }.filter { isCut(it) || it in whole })
    }

    /** The open photo's scan shown to be parted by hand. */
    fun partPhoto() {
        val path = folder ?: return
        photo?.index?.toInt()?.let(::fileOf)?.let { splits.ask(path, listOf(it)) }
    }

    /**
     * Whether roll `path` is the one open, its folder still there: going back into it reads nothing again. A roll
     * restored and not yet opened by the engine is never held.
     */
    fun holds(path: String): Boolean = live && path == folder && roll != null && File(path).isDirectory

    /** Back from Preparing before it is ready: Home, the Prepare running on behind it; only Stop ends it. */
    fun leavePrepare() {
        if (step == Step.PREPARING && finale == null) step = Step.HOME
    }

    /** Back into the open roll: its editor never left the screen, so only Home goes; one never prepared starts Prepare. */
    fun reenter() {
        if (!live) return
        // A Prepare running behind Home, or ready there, is its screen to return to.
        if (prepRunning || finale != null) return run { step = Step.PREPARING }
        // Its first photo may still be opening, or be the one that will not: its grid is there all the same.
        if (photo != null || roll?.prepared?.any { it } == true) {
            grid = true
            step = Step.EDITOR
        } else startPrepare()
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /** The editor shown again, the effect a Prepare was opened for open in its tools. */
    private fun toEditor() {
        grid = false
        step = Step.EDITOR
        prepareAt = null
        returnTo?.let(::pick)
    }

    /**
     * Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. It
     * opens on the record's choices; a record left on the window's step opens that step again over this one. `at`
     * opens it at the step that brings an idle control in, `back` the control the panel comes back on once it ends; `anew`
     * from Home, where its Back returns.
     */
    fun startPrepare(at: PrepareStep? = null, back: String? = null, anew: Boolean = false): Job {
        prepareAt = at
        returnTo = back
        return launchBusy {
            if (exportFirst()) return@launchBusy
            exportShown = false
            toFilm(anew)
            if (at == PrepareStep.WINDOW && step == Step.FILM) toWindow().join()
        }
    }

    /** Roll `path`, whose Prepare was cut short, opened and prepared again from its first step. */
    fun prepareAgain(path: String) = viewModelScope.launch {
        openRoll(path, From.HERO).join()
        if (folder == path && step == Step.EDITOR) startPrepare()
    }

    /** A roll opened `anew` lets the last roll's photo go only as the step changes, so Home never shows between. */
    private suspend fun toFilm(anew: Boolean = false) {
        val t = ticket
        framing?.cancel()
        settled()
        val r = roll ?: return
        val path = folder ?: return
        val p = Prepare(prefs, path, viewModelScope, lastStock)
        val f = p.film(r)
        val stocked = FILMS.associateWith { film -> Stocked(call { it.stocks(film) } ?: listOf(), call { it.defaultStock(film) }) }
        if (t != ticket) return
        shelves = stocked
        brands = stocksOf(f)
        p.start(r, brands, stocked[f]?.default, again = photo != null && !anew, exists = ::exists)
        prep = p
        // A window its record keeps is this roll's own, whatever the last roll's came from.
        if (p.windowLaid) windowSource = WindowSource.ROLL
        filmFrom = openedFrom.takeIf { anew }
        flatUnread = false
        flatSent = false
        photoClosed = false
        if (anew) photo = null
        // The window step's photo is read now, to be found in place there; a colour roll has no such step, and none is read.
        shown = firstPhoto()
        if (film != Film.COLOUR) framing = viewModelScope.launch { loadFrame() }
        readPreviews()
        step = Step.FILM
        live = true
        if (p.resume) toWindow()
    }

    /**
     * The first photos' negatives read from their files' own previews, off the engine's other threads, as many as a screen
     * shows; once the pocket has its own, the engine decodes the whole roll behind them, so Prepare finds it read.
     */
    private fun readPreviews() {
        previewing?.cancel()
        val t = ticket
        val all = roll?.photos?.indices?.filter { it != flat }?.take(PREVIEWS) ?: return
        // The pocket's own come first, the one at its back before the one on top, as they fall into it.
        val under = pile().reversed()
        suspend fun read(photos: List<Int>) {
            for (i in photos) {
                if (i in previews) continue
                val read = attempt(reading) { it.photoPreview(i.toUInt(), TILE.toUInt()) }.getOrNull()?.image()
                if (t != ticket) return
                previews[i] = read ?: continue
                // A colour roll reads no photo: what its grid waits for is this preview.
                if (step == Step.PREPARING && !measures) negatives[i] = read
            }
        }
        previewing = viewModelScope.launch {
            read(under)
            if (t != ticket) return@launch
            attempt(reading) { it.prepareAhead(film) }
            read(all - under.toSet())
        }
    }

    /** Photo `i`'s negative from its file's own preview, once read. */
    fun previewOf(i: Int): ImageBitmap? = previews[i]

    /** Whether the Prepare under way measures its photos, each negative then shown as it is read, never before. */
    internal var measures = false
        private set

    /**
     * Photo `i` as Preparing's grid lays it: its negative, or its positive once the roll is written and no negative of it
     * can come any more.
     */
    fun asLaid(i: Int): ImageBitmap? = negatives[i] ?: tiles[i]?.takeIf { finale != null && (measures || previewing?.isActive != true) }

    /** Back from the window to the film's step, the stock chosen there kept. */
    fun backToFilm() {
        framing?.cancel()
        settled()
        prep.backToFilm()
        step = Step.FILM
    }

    /** Whether a Prepare must wait for the export under way, of any roll, the notice saying so: the engine counts one long step at a time. */
    private fun exportFirst(): Boolean = Exports.running.also { if (it) notify(NoticeKind.PREPARE_WAITS) }

    /** The film step's key: a colour roll is laid on the generic film at once. */
    fun filmNext() {
        if (film == Film.COLOUR) prepareGeneric() else toWindow()
    }

    private var laying = false

    /** A colour roll written on the generic film and the stock chosen, no photo read, then its first photo opened. */
    private fun prepareGeneric() {
        val chosen = stock ?: return
        if (laying || exportFirst()) return
        laying = true
        launchBusy { try { laidGeneric(chosen) } finally { laying = false } }
    }

    /**
     * The step's flat-field handed to the engine; one it refuses keeps the step, said on it, never in a dialog. False too
     * once the step is left meanwhile: what its key asked is given up with it.
     */
    private suspend fun flatLaid(): Boolean {
        val (t, p) = ticket to prep
        // From the ask on: a Back during the read gives the photo's own back behind it.
        flatSent = true
        val read = withContext(work) { runCatching { core().setFlat(flatFile) } }.isSuccess
        if (!filming(t, p)) return false
        flatUnread = !read
        if (!read) return false
        given = flatFile
        flatGiven = true
        return true
    }

    /** Whether the film step asked at `t` with choices `p` is still the one on screen. */
    private fun filming(t: Int, p: Prepare): Boolean = t == ticket && prep === p && step == Step.FILM

    private suspend fun laidGeneric(chosen: String) {
        if (!flatLaid()) return
        settled()
        val t = ticket
        started(measures = false)
        stopWanted = false
        commitAsked = false
        begun = false
        // Its black is looked for on its photos: as long as a measured one, no other roll opens under it and Stop ends it.
        prepRunning = true
        val watch = viewModelScope.launch {
            while (!seen(runCatching { withContext(Dispatchers.Default) { engine?.progress() } }.getOrNull())) delay(PreparingStyle.pollMs)
        }
        val tried = try { attempt(preparing) { it.prepareGeneric(chosen) } } finally {
            prepRunning = false
            watch.cancel()
        }
        val path = folder
        if (t != ticket || path == null) return
        tried.exceptionOrNull()?.let { e ->
            step = Step.FILM
            val res = getApplication<Application>().resources
            if (stopWanted) return notify(NoticeKind.PREP_STOPPED, null, Step.FILM, res.getString(R.string.prep_stopped_film))
            val why = attempt { it.prepareFailure() }.getOrNull()?.reason ?: reasonOf(e)
            return notify(NoticeKind.PREP_FAILED, NoticeAction.Details(why), Step.FILM, res.getString(R.string.prep_unwritten))
        }
        prep.prepared()
        finish(path, ((SystemClock.elapsedRealtime() - prepareBegan) / 1000).toInt(), partial = false)
    }

    /** Preparing's screen begun: nothing read yet, or the previews already there for a roll whose photos are not measured. */
    private fun started(measures: Boolean) {
        this.measures = measures
        photoClosed = true
        filmFrom = null
        finale = null
        measured.clear()
        negatives.clear()
        if (!measures) negatives.putAll(previews)
        prepareBegan = SystemClock.elapsedRealtime()
        grid = false
        step = Step.PREPARING
    }

    /** Whether the open roll is the single photos', each on its own film, no Prepare and no roll to measure. */
    val loose: Boolean get() = folder == apart

    /** Whether the open photo is a digital one, shot on a virtual film of its own, alone or in a roll the desktop laid. */
    val digital: Boolean get() = photo?.laidFilm == Film.DIGITAL

    /** Whether the open photo's stock is its own to choose: a digital photo's wherever it lies, a single negative's. */
    val takesStock: Boolean get() = digital || loose && photo?.laidFilm != null

    /** The engine prepares one roll at a time: a photo opened or added meanwhile waits, and is told so. */
    private fun preparingSaid(): Boolean {
        if (prepRunning) notify(NoticeKind.PREPARE_WAITS, words = getApplication<Application>().getString(R.string.prepare_busy))
        return prepRunning
    }

    /**
     * Photos picked one by one, at the head of Home's grid at once and laid on the film each reads; one alone goes on to
     * the editor, several stay on the grid.
     */
    fun addPhotos(picked: List<String>) {
        if (picked.isEmpty() || preparingSaid()) return
        keepRemoval()
        // The engine holds the single photos from here: the roll it held is read again when tapped.
        letRollGo()
        space = Space.PHOTOS
        adding = true
        val added = picked.distinct()
        singles.join(added)
        val t = ticket
        viewModelScope.launch {
            val strips = async { splits.among(added) }
            val laid = withContext(work) { runCatching { singlesAdd(added) } }
                .onFailure { raise(Trouble(OPEN_PHOTO, reasonOf(it), fault = true, recover = { addPhotos(picked) })) }.isSuccess
            adding = false
            listSingles()
            val alone = added.singleOrNull()
            val parted = strips.await()
            when {
                !laid -> {}
                parted.isNotEmpty() -> if (t == ticket && step == Step.HOME) splits.show(apart, parted) { if (alone != null && step == Step.HOME) openSingle(alone) }
                added.any { it !in singles.paths } -> tell(getApplication<Application>().getString(R.string.photos_refused))
                alone != null && t == ticket && step == Step.HOME && space == Space.PHOTOS -> openSingle(alone)
            }
        }
    }

    /**
     * Single photo `path` in the editor, whose Back leads to Home's grid: at once when the engine holds the list as the
     * grid shows it, else behind its own tile while the list opens. False when it is not to open now.
     */
    fun openSingle(path: String): Boolean {
        if (preparingSaid()) return false
        keepRemoval()
        val list = singles.paths
        val i = list.indexOf(path)
        if (i < 0) return false
        singles.want(i..i)
        if (loose && live && roll != null && photo != null && openList == list) {
            step = Step.EDITOR
            if (i != onStage() || unmeasured != null) open(i)
            return true
        }
        letRollGo()
        rollKey++
        undeveloped()
        folder = apart
        openList = list
        prep = Prepare(prefs, apart, viewModelScope, lastStock)
        list.forEachIndexed { k, p ->
            val tile = singles.tiles[p] ?: return@forEachIndexed
            tiles[k] = tile
            if (!singles.current(p)) stale += k
        }
        aspects.clear()
        aspects.addAll(List(list.size) { k -> tiles[k]?.let { it.width.toFloat() / it.height } ?: aspectOf(null) })
        roll = Roll("", list.map { File(it).name }, List(list.size) { true }, null, null, null, null)
        live = false
        step = Step.EDITOR
        waiting = i
        handAsked = i
        restoring = openRoll(apart, keep = true)
        return true
    }

    /** The single photo last open, by its file. */
    private fun storedSingle(): String? = (unwritten["single"] as? String) ?: prefs.getString("single", null)

    /** The single photo last open tried again, or the first of them. */
    private fun reopenSingle() {
        (storedSingle()?.takeIf { it in singles.paths } ?: singles.paths.firstOrNull())?.let(::openSingle)
    }

    /** A single photo whose file has gone since the grid showed it: the grid reads its list again, and says so. */
    private fun goneSingle() {
        tell(getApplication<Application>().getString(R.string.photo_gone))
        viewModelScope.launch { listSingles() }
    }

    /** Single photo `path`'s tile come to the grid: the editor's strip shows it too, `now` as the engine draws it. */
    private fun singleLanded(path: String, tile: ImageBitmap, now: Boolean) {
        val i = openList.indexOf(path).takeIf { it >= 0 && loose && roll != null && (now || it !in tiles) } ?: return
        tiles[i] = tile
        if (now) stale -= i else stale += i
    }

    /** What photo `i` left the editor as, for its tile until it is drawn again. */
    fun leftAs(i: Int): ImageBitmap? = if (loose) null else leftEditor[i]

    /** Photo `i` left the editor as `picture`, none for its own tile: a roll keeps it by its place, a single photo by its file. */
    fun leave(i: Int, picture: ImageBitmap?) {
        val path = if (loose) openList.getOrNull(i) else null
        when {
            path != null -> if (picture != null) singles.show(path, picture) else tiles[i]?.let { singles.passed(path, it) }
            picture == null -> leftEditor.remove(i)
            else -> leftEditor[i] = picture
        }
    }

    /**
     * The editor's Back: to its roll's grid, or for a single photo to Home, whose grid it lies on. The engine keeps a zoom
     * from one photo to the next, and a tile lands on a whole photo: the zoom ends here.
     */
    fun leaveEditor() {
        if (zoom?.fitted == false) fitView()
        if (loose) home() else grid = true
    }

    /** Each film type's stocks as last read for a single photo, so another photo's type finds its own at once. */
    internal val looseShelves = mutableStateMapOf<Film, List<Brand>>()

    /** The stocks the open single photo's Film setting lists, of its own film type. */
    val looseBrands: List<Brand> get() = photo?.laidFilm?.let { looseShelves[it] }.orEmpty()

    fun askLooseStocks() {
        val f = photo?.laidFilm ?: return
        viewModelScope.launch { call { it.stocks(f) }?.let { looseShelves[f] = it } }
    }

    /** A type a tap asked of single photo `photo`, until the photo is read as it. */
    private data class KindAsk(val photo: Int, val to: Film)

    private var kindAsked by mutableStateOf<KindAsk?>(null)
    private var kinding: Job? = null

    /** The open photo's type as a tap just asked it, lit before the engine answers; else the one it is read as. */
    val kindLit: Film? get() = photo?.let { p -> kindAsked?.takeIf { it.photo == p.index.toInt() }?.to ?: p.laidFilm }

    /**
     * The open single photo read as `f` where its picture misread it, the stocks of that type listed then; tapped faster than
     * it is read, only the latest waits.
     */
    fun chooseLooseFilm(f: Film) {
        if (kindLit == f) return
        kindAsked = KindAsk(handOn ?: return, f)
        if (kinding?.isActive == true) return
        kinding = viewModelScope.launch {
            while (true) {
                val next = kindAsked ?: break
                // A photo left takes no type meant for it, nor gives it to the next.
                if (onStage() == next.photo) {
                    edited { it.setFilm(next.to) }.join()
                    call { it.stocks(next.to) }?.let { looseShelves[next.to] = it }
                }
                if (kindAsked == next) kindAsked = null
            }
        }
    }

    /** The stock list of the open single photo's Film setting up. */
    var stockShown by mutableStateOf(false)

    /** A stock a tap asked of single photo `photo`, until its edit lands. */
    private data class StockAsk(val photo: Int, val key: String)

    private var stockAsked by mutableStateOf<StockAsk?>(null)
    private var stocking: Job? = null

    /** The open single photo's stock as a tap just asked it, lit before the engine answers; else the one it is laid on. */
    val stockLit: String? get() = photo?.let { p -> stockAsked?.takeIf { it.photo == p.index.toInt() }?.key ?: p.stock }

    /** The open single photo laid on stock `key`'s film, its base kept; tapped faster than films land, only the latest waits. */
    fun chooseLooseStock(key: String) {
        val p = photo ?: return
        if (stockLit == key) return
        p.laidFilm?.let { f -> prefs.edit().also { RecentStocks.took(prefs, it, f, key) }.apply() }
        stockAsked = StockAsk(handOn ?: return, key)
        if (stocking?.isActive == true) return
        stocking = viewModelScope.launch {
            while (true) {
                val next = stockAsked ?: break
                // A photo left takes no film meant for it, nor gives it to the next.
                if (onStage() == next.photo) edited { it.setStock(next.key) }.join()
                if (stockAsked == next) stockAsked = null
            }
        }
    }

    /** A conversion a tap asked of photo `photo`, until its edit lands. */
    private data class WhitesAsk(val photo: Int, val to: Whites)

    private var whitesAsked by mutableStateOf<WhitesAsk?>(null)
    private var converting: Job? = null

    /** The open photo's conversion as a tap just asked it, lit before the engine answers; else the one it stands on. */
    val whitesLit: Whites? get() = photo?.let { p -> whitesAsked?.takeIf { it.photo == p.index.toInt() }?.to ?: p.whites }

    /** The roll, or the open single photo, converted as `to` says; tapped faster than conversions land, only the latest waits. */
    fun convert(to: Whites) {
        if (whitesLit == to) return
        whitesAsked = WhitesAsk(handOn ?: return, to)
        if (converting?.isActive == true) return
        converting = viewModelScope.launch {
            while (true) {
                val next = whitesAsked ?: break
                // A photo left takes no conversion meant for it, nor gives it to the next; the others' pictures stand as they are.
                if (onStage() == next.photo) edited(repicture = false) { it.setWhites(next.to) }.join()
                if (whitesAsked == next) whitesAsked = null
            }
        }
    }

    /** The photo `photo` on each conversion, as the engine drew it last. */
    private data class Pictured(val photo: Int, val on: Map<Whites, ImageBitmap>)

    private var pictured by mutableStateOf<Pictured?>(null)

    /** The open photo on conversion `w`; none until it is drawn. */
    fun picturedOn(w: Whites): ImageBitmap? = pictured?.takeIf { it.photo == photo?.index?.toInt() }?.on?.get(w)

    /** Bumped by each edit that changes what the conversions' pictures show. */
    var repictured by mutableIntStateOf(0)
        private set

    /** The conversion the open photo is being drawn on, for its picture. */
    var picturing by mutableStateOf<Whites?>(null)
        private set

    /** The open photo drawn on every conversion it offers, the one it stands on first; what was drawn stays until its next lands. */
    suspend fun pictureConversions() {
        val p = photo ?: return
        val i = p.index.toInt()
        try {
            for (w in p.conversions.sortedByDescending { it == p.whites }) {
                picturing = w
                val drawn = quiet { it.whitesPicture(p.index, w, ConversionsStyle.side) }?.image() ?: continue
                if (photo?.index?.toInt() != i) return
                pictured = Pictured(i, pictured?.takeIf { it.photo == i }?.on.orEmpty() + (w to drawn))
            }
        } finally {
            picturing = null
        }
    }

    /** The conversions' pictures as a test lays them, no engine drawing them. */
    internal fun picture(on: Map<Whites, ImageBitmap>) {
        pictured = photo?.let { Pictured(it.index.toInt(), on) }
    }

    /** What ties the open photo's conversion to its roll; none for a photo with no conversion, or whose base is not answered. */
    val tie: Tie? get() {
        val p = photo ?: return null
        if (p.whites == null || p.awaitingBase || unmeasured != null) return null
        return when (p.linked) {
            true -> Tie.LINKED
            false -> Tie.ALONE
            null -> Tie.OFFERED
        }
    }

    /** The tie's key: a linked photo goes back to its own reading, one put back joins its roll's again, and a roll never read together is. */
    fun retie() {
        when (tie ?: return) {
            Tie.LINKED -> edited { it.setLinked(false) }
            Tie.ALONE -> edited { it.setLinked(true) }
            Tie.OFFERED -> improveAccuracy()
        }
    }

    /** The roll's photos are being read for its lights. */
    var measuringRoll by mutableStateOf(false)
        private set

    /**
     * Every photo read, each in its own window, the roll then converted as `to` says on what they say together, its base
     * kept: at once for photos already drawn, which were read as they were decoded.
     */
    fun measureRoll(to: Whites) {
        if (measuringRoll) return
        // The engine counts one long step at a time: a measure waits for the export under way, of any roll.
        if (Exports.running) {
            notify(NoticeKind.PREPARE_WAITS)
            return
        }
        measuringRoll = true
        val t = ticket
        launchBusy {
            // Told until the photo shows what it changed.
            try {
                val read = attempt(preparing) { it.measureRoll(to) }
                // A roll left meanwhile keeps its own lights, and says nothing of it here.
                if (t != ticket) return@launchBusy
                read.onFailure { raise(Trouble(OTHER, reasonOf(it), fault = true, recover = null)) }.onSuccess { edited(whole = true) {}.join() }
            } finally {
                measuringRoll = false
            }
        }
    }

    /** The rolls whose offer to measure was dismissed. */
    var accuracyDismissed by mutableStateOf(prefs.getStringSet("accuracyDismissed", emptySet())!!.toSet())
        private set

    /** What the offer is dismissed under: the roll's folder, or a single photo's own file. */
    private val offerKey: String? get() = if (loose) photo?.index?.toInt()?.let(openList::getOrNull) else folder

    /**
     * The offer to improve accuracy with the roll: a roll, or a single photo, whose photos were never read together, its
     * base answered, not dismissed.
     */
    val accuracyOffered: Boolean get() = tie == Tie.OFFERED && offerKey?.let { it !in accuracyDismissed } == true

    fun dismissAccuracy(of: String? = offerKey) {
        val key = of ?: return
        accuracyDismissed = accuracyDismissed + key
        keepSetting("accuracyDismissed", accuracyDismissed)
    }

    /** The photos that can be read with the open one, asked as the gathering opens. */
    var gatherable by mutableStateOf<List<Boolean>>(emptyList())
        private set

    /** The photos picked to be read with the open one; none while the sheet is shut. */
    var gathered by mutableStateOf<Set<Int>>(emptySet())
        private set

    var gathering by mutableStateOf(false)

    /** The offer's key: a roll is measured; a single photo opens the choice of the others to read with it. */
    fun improveAccuracy() {
        if (!loose) return measureRoll(photo?.whites ?: return)
        gathered = emptySet()
        gatherable = emptyList()
        gathering = true
        viewModelScope.launch { gatherable = call(OTHER) { it.readableTogether() } ?: emptyList() }
    }

    fun gather(index: Int) {
        if (gatherable.getOrNull(index) != true) return
        gathered = if (index in gathered) gathered - index else gathered + index
    }

    /** The open photo and those picked read together, each keeping its own base and conversion on the lights of them all. */
    fun readTogether() {
        if (gathered.isEmpty()) return
        val with = gathered.map { it.toUInt() }
        val offer = offerKey
        gathering = false
        launchBusy {
            var read = false
            edited(whole = true) { it.readTogether(with); read = true }.join()
            if (read) dismissAccuracy(offer)
        }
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
        // Home draws the roll with the film chosen here.
        covered++
        val format = prep.choice.format
        if (prep.leave() == Step.HOME) return home()
        if (prep.choice.format != format) launchFormat()
        if (flatSent) launchBusy { call { it.setFlat(flatFile) } }
        flatGiven = false
        toEditor()
        if (photoClosed) photo?.index?.toInt()?.let { open(it) }
    }

    /** The shown frame read again for the film and flat-field now chosen, the last one held until it lands. */
    private fun reframe() {
        framing?.cancel()
        framing = viewModelScope.launch { loadFrame() }
    }

    /** The stocks last used on film type `f`, the newest first: they lead the stock list. */
    fun recentStocks(f: Film): List<String> = RecentStocks.of(prefs, f)

    /** The stocks of film type `f`, by maker. */
    fun stocksOf(f: Film): List<Brand> = shelves[f]?.brands ?: brands.takeIf { f == film }.orEmpty()

    /** The stock the engine lays film type `f` on when none was chosen. */
    fun defaultOf(f: Film): String? = shelves[f]?.default

    /** Stock `key` of film type `of`: the roll's type is its stock's, and the frame shown is read again for another one. */
    fun chooseStock(key: String, of: Film = film) {
        if (of != film) {
            brands = stocksOf(of)
            prep.film(of, brands, key)
            if (step == Step.FILM && of != Film.COLOUR) reframe()
        }
        prep.stock(key)
    }

    /** The roll's frames said to be `f`, none for what their scans tell: every window found from here on is of that shape. */
    fun chooseFormat(f: FilmFormat?) {
        if (f == prep.choice.format) return
        prep.format(f)
        launchFormat()
    }

    private fun launchFormat() {
        val f = prep.choice.format
        viewModelScope.launch { attempt(sizing) { it.setFormat(f) } }
    }

    fun chooseFlat(file: String?) {
        flatUnread = false
        prep.flat(file)
        // The film beside the step is never the flat-field.
        if (shown == flat) {
            shown = firstPhoto()
            reframe()
        }
    }

    /** The window laid by the hand, written once it rests. */
    fun moveWindow(w: Window) = prep.moved(w)

    fun toWindow() = launchBusy {
        val (t, p) = ticket to prep
        if (!flatLaid()) return@launchBusy
        val found = withContext(work) { runCatching { core().foundWindow() } }.getOrNull()
        if (!filming(t, p)) return@launchBusy
        windowFound = found
        // The window in hand on this roll wins; else the one it was last prepared with, the one its photos hold, the last
        // roll's, the default.
        // Another format chosen, the one its photos hold comes before those laid for the last one.
        if (!prep.windowLaid) (windowFound?.takeIf { prep.reframed }?.let { it to WindowSource.FOUND } ?: windows.read(folder, windowFound)).let { (w, from) -> prep.opened(w); windowSource = from }
        prep.toWindow()
        if (shown == flat || roll?.photos?.indices?.contains(shown) != true) shown = firstPhoto()
        step = Step.WINDOW
        // The frame already in place stays unless it was read through another film or flat-field.
        if (frame == null || frameBy != Read(film, flatFile)) reframe()
    }

    /** The film and the flat-field the engine read a frame through. */
    private data class Read(val film: Film, val flat: String?)
    /** The flat-field last given to the engine, unknown until one is. */
    private var given: String? = null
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
    /** The Prepare asked to write the roll from the frames it has read so far. */
    private var commitAsked = false

    /** The engine's step seen begun: until then its counts are the last step's, and a stop would be cleared by it. */
    private fun seen(p: Progress?): Boolean {
        if (!begun && p?.running == true) {
            begun = true
            if (stopWanted) engine?.stop()
            if (commitAsked) engine?.commit()
        }
        return begun
    }

    fun prepare() {
        // A second tap before the screen shows the Prepare under way starts nothing: one run at a time.
        if (prepRunning || exportFirst()) return
        prepRunning = stock != null
        prepareRun()
    }

    private fun prepareRun() = viewModelScope.launch {
        val chosen = stock ?: return@launch
        val t = ticket
        stopWanted = false
        commitAsked = false
        askingStop = false
        folder?.let { windows.write(it, window) }
        begun = false
        settled()
        runs.value = FrameRun(total = (roll?.photos?.size ?: 0) - if (flat != null) 1 else 0)
        started(measures = true)
        prepRunning = true
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                // A count that cannot be read skips this poll: it never takes the Prepare down with it.
                val p = runCatching { withContext(Dispatchers.Default) { engine?.progress() } }.getOrNull()
                if (seen(p) && p != null) {
                    progress = p
                    val since = measured.size.toUInt()
                    val fresh = runCatching {
                        withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }
                    }.getOrNull().orEmpty()
                    read(fresh)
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
                // Brisk while the screen shows it, at the running clock's pace while away.
                delay(if (foreground) PreparingStyle.pollMs else DS.Motion.tickMs)
            }
        }
        // What the engine's thread was asked before (the flat-field chosen) lands first.
        withContext(work) {}
        // Prepare's end is its own to tell on the window step: a stop or a failure is a notice there, never a card.
        val tried = try { attempt(preparing) { it.prepare(film, chosen, window) } } finally { prepRunning = false }
        watch.cancel()
        progress = null
        // The roll forgotten or left meanwhile: its run ends with it, no screen of its own to show.
        if (t != ticket) return@launch runs.update { it?.copy(stopped = true) }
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
        val seconds = ((SystemClock.elapsedRealtime() - prepareBegan) / 1000).toInt()
        // The last frames measured before the run ended, which the watch may not have read.
        readMeasured()
        finish(path, seconds, partial = commitAsked)
    }

    /** The frames measured since the last read, each with its negative. */
    private suspend fun readMeasured() {
        val since = measured.size.toUInt()
        val fresh = withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }
        if (!fresh.isNullOrEmpty()) read(fresh)
    }

    private fun read(fresh: List<Shown>) {
        measured.addAll(fresh)
        for (it in fresh) it.negative?.let { n -> negatives[it.photo] = n }
    }

    /** The roll read again as prepared, then its finale: the grid's tiles are drawn anew, each turned as it lands. */
    private suspend fun finish(path: String, seconds: Int, partial: Boolean) {
        call(OTHER) { it.openRoll(path) }?.let {
            // A roll opened holds no flat-field: what the window step reads next is read once it is given again.
            flatGiven = false
            roll = it
            readOnly = it.refusal
            keepPile(path, it)
        }
        readMarks()
        tiles.clear()
        stale.clear()
        generation++
        undeveloped()
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        val first = roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto()
        val total = roll?.photos?.indices?.count { it != flat } ?: measured.size
        signed = false
        handing = null
        finale = Finale(first, if (measures) measured.size.coerceAtMost(total) else total, total, seconds, partial)
        develop()
    }

    /** The finale's ready moment, felt once: the roll's signature as its positives settle, or as it is handed over. */
    fun ready() {
        if (signed || finale == null) return
        signed = true
        readied++
    }

    /**
     * The roll left to the hand on its grid, the photo it opens on opening under it. A roll measured from its editor goes
     * back there instead, once that photo is open; a refused open leaves no photo behind it. A photo `tapped` to end the
     * wait is the one opened, and flies off that grid.
     */
    fun handOver(tapped: Int? = null) {
        val first = finale?.let { tapped ?: it.first } ?: return
        if (handing != null) return
        ready()
        if (returnTo == null) {
            finale = null
            toEditor()
            grid = true
            this.tapped = tapped
            viewModelScope.launch {
                shown(first, anew = true, under = true)
                if (grid) blackFound()
            }
            return
        }
        val t = ticket
        handing = viewModelScope.launch {
            val opened = openInEngine(first, t)
            if (t != ticket) return@launch
            finale = null
            handing = null
            if (!opened) {
                if (photo != null) toEditor() else step = Step.HOME
                return@launch
            }
            readPanel()
            toEditor()
            redraw()
            blackFound()
        }
    }

    /** Laid by the Prepare itself, the roll's black is told as a hand's is: its tool shows where it was read. */
    private fun blackFound() {
        if (photo?.baseLaid == true) rollBased()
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

    /** The Prepare under way written now from the frames it has read, the rest taking their reference. */
    fun commit() {
        commitAsked = true
        if (begun) engine?.commit()
    }

    /** Photo `index` opened; `anew`, the first of a roll just opened, the photo still shown being the last roll's. */
    fun open(index: Int, anew: Boolean = false): Job {
        // Asked by the hand before the engine stands behind a restored roll: its open lands on this photo, not the one kept.
        if (!live) handAsked = index
        return open(index, anew, false)
    }

    /** Whether an open not the roll's own (`anew`) was asked while a restored roll still opens. */
    private fun early(anew: Boolean) = !anew && !live && restoring?.isActive == true

    /** The photo the hand went to while a restored roll was still opening, which that open then lands on. */
    private var handAsked: Int? = null

    /** The same; `again` when the person asked for it after it refused. */
    private fun open(index: Int, anew: Boolean, again: Boolean) = viewModelScope.launch { shown(index, anew, again) }

    /** Photo `index` opened and brought on screen; `under` a grid already there, it lands without moving the screen. */
    private suspend fun shown(index: Int, anew: Boolean = false, again: Boolean = false, under: Boolean = false) {
        val t = ticket
        // The latest ask owns the selection: an earlier open still decoding lands without moving it.
        val ask = asks.ask()
        // Told at once, without the engine's lock: an open or a first frame of the photo left is called off.
        engine?.askPhoto(index.toUInt())
        askedPhoto = index
        scrubbing = null
        val left = if (anew) null else photo?.index?.toInt()
        if (left != index) editsOn = 0
        // An Undo offered on the photo left would take back a step of this one.
        if (left != index && notice?.action.let { it is NoticeAction.Undo || it is NoticeAction.Act && (it.label == R.string.undo || it.label == R.string.redo) }) notice = null
        if (left != index) aside = null
        picking = false
        comparing = false
        closeOffer()
        // A photo never measured is shown as it stands, the engine not asked: its key in the editor measures it.
        if (roll?.prepared?.getOrNull(index) == false && index != flat) {
            askedPhoto = null
            unmeasured = index
            // Nothing opens, so no first frame lifts the wait of a photo asked before it.
            waiting = null
            if (step == Step.PREPARING) step = Step.EDITOR
            return
        }
        unmeasured = null
        photoAsks++
        laid = null
        displayed = null
        landedOn = null
        readPlace(index, ask)
        // Its neighbours read now, the hand free to chain on; the photo left waits for this open to write its sidecar.
        ahead(index, ask, but = left)
        blend = 0f
        engine?.compare(0.0)
        zoom = null
        fit = 0.0
        // What still waits for the last command to land is the photo left's: laid on it, just ahead of this open.
        val option = picks.tryReceive().getOrNull()
        val key = crossed()
        // The pictures stand in for the surface, which lands no first frame to lift the wait.
        waiting = if (pictures) null else index
        // An open still queued when another photo is asked never reaches the engine: only the latest ask opens. Its panel
        // is read in the same call, so what lands is written at once, with no later wait for a newer ask to overtake.
        val o = attempt { core ->
            if (!anew) runCatching {
                option?.let { (id, k) -> core.choose(id, k) }
                key?.let(core::press)
            }
            asks.whileCurrent(ask) { core.openPhoto(index.toUInt()).let { openedAs = ask; OpenedPhoto(it, runCatching { core.panel() }, runCatching { core.rested() }) } }
        }.getOrElse { e ->
            // A swipe made before a restored roll's engine stands is no refusal: the roll's own open lands on it.
            if (t == ticket && asks.current(ask) && !early(anew)) refusedPhoto(index, reasonOf(e), again)
            null
        }
        if (t != ticket) return
        // A superseded open lands nothing, refusal or photo: the photo asked since owns the stage and its open follows.
        if (!asks.current(ask)) return
        askedPhoto = null
        if (o == null) {
            waiting = null
            // The last roll's photo is not this roll's to edit.
            if (anew) photo = null
            // A restored roll whose photo cannot open is no editor to stay in.
            if (!live && !early(anew)) folder?.let { drop(it) }
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return
        }
        refusals.remove(index)
        photo = o.photo
        live = true
        parked?.let { (surface, width, height) -> attach(surface, width, height) }
        fullSize = null
        readSize(index, ask)
        keepOpen(index)
        unweigh()
        laid = Laid(index, engine?.displayed())
        // The pictures await no first frame: their place is read as the open lands.
        if (pictures && displayed == null) displayed = laid?.at
        if (step == Step.PREPARING) readied++
        if (!under) step = Step.EDITOR
        blocks = o.panel.getOrElse { raise(Trouble(OTHER, reasonOf(it), fault = true)); listOf() }
        rested = o.rested.getOrElse { raise(Trouble(OTHER, reasonOf(it), fault = true)); rested }
        picture = null
        // A picture left with its photo, kept as a cover, is never filled again.
        buffers.clear()
        dropBefore()
        redraw()
        readMarks()
        if (left != null && left != index) tile(left, true)
        ahead(index, ask)
        // Found as it opened, a single photo's black is told as a hand's is.
        if (loose && o.photo.baseShown != null && o.photo.baseLaid && openFile?.let(blackTold::add) == true) based()
    }

    /**
     * Photo `index`'s place read beside its open, on `reading`, so its tile stands where its first frame will land, the
     * tile asked if not drawn; what lands for an open since abandoned is dropped.
     */
    private fun readPlace(index: Int, ask: Int) {
        val g = generation
        viewModelScope.launch {
            // Reads for a photo the hand has already left never start, so the latest ask's come next on `reading`.
            val at = attempt(reading) { core -> asks.whileCurrent(ask) { core.placed(index.toUInt()) } }.getOrNull()
            if (g == generation && laid == null && waiting == index) laid = Laid(index, at)
            stand(index, ask)
        }
        tile(index)
    }

    /**
     * Photo `index`'s shown size, read from the file's header, never decoded, off the open's and the previews' threads and
     * written only while its ask is the latest; unread, the pictures' own size stands for it.
     */
    private fun readSize(index: Int, ask: Int) {
        val t = ticket
        viewModelScope.launch {
            val size = attempt(sizing) { core -> asks.whileCurrent(ask) { core.frameSizes().getOrNull(index) } }.getOrNull()
            if (t == ticket && asks.current(ask)) fullSize = size
        }
    }

    /** Photo `index`'s neighbours' tiles and stand-ins asked ahead while its ask is the latest, the next first, `but` not yet. */
    private fun ahead(index: Int, ask: Int, but: Int? = null) {
        if (!asks.current(ask)) return
        val beside = listOf(index + 1, index - 1).filter { roll?.prepared?.getOrNull(it) == true && it != flat && it != but }
        beside.forEach { tile(it) }
        stands.keys.retainAll { it == index || it in beside }
        viewModelScope.launch { beside.forEach { stand(it, ask) } }
    }

    /**
     * Frame `i` passes under a finger as it moves the roll: its tile shown, asked if not drawn; nothing is opened,
     * decoded or rendered for it. None ends the scrub.
     */
    fun scrub(i: Int?) {
        scrubbing = i
        i?.let { tile(it) }
    }

    /** Photo `index` opened in the engine, the screen left as it is; false where it was refused. */
    private suspend fun openInEngine(index: Int, t: Int = ticket): Boolean {
        picking = false
        // The engine lays a photo opened whole, neither compared nor split.
        comparing = false
        blend = 0f
        splitAt = null
        peeking = null
        zoom = null
        fit = 0.0
        // The engine opens the photo asked last.
        engine?.askPhoto(index.toUInt())
        val p = call(OTHER) { it.openPhoto(index.toUInt()) } ?: return false
        // A roll opened or forgotten while this one opened takes nothing of it.
        if (t != ticket) return false
        photo = p
        unweigh()
        // The loupe the engine kept from the frame left is said as this one lands; a fitted view says nothing.
        engine?.let { e -> e.zoom().let { if (it.fitted) zoom = it else told(it) } }
        laid = Laid(index, engine?.displayed())
        // The pictures await no first frame: their place is read as the open lands.
        if (pictures && displayed == null) displayed = laid?.at
        keepOpen(index)
        return true
    }

    /** Photo `index` kept as the one its roll, or the single photos, reopen on. */
    private fun keepOpen(index: Int) = if (loose) openList.getOrNull(index)?.let { keepSetting("single", it) } else keepSetting("photo:$folder", index)

    /** The open photo's panel read, its last pictures dropped. */
    private suspend fun readPanel() {
        blocks = call { it.panel() } ?: listOf()
        dropBefore()
    }

    /**
     * The unmeasured photo on show joins its roll: the engine lays the roll's preparation on it and opens it, outside
     * its undo, and its tile is drawn again as it now stands.
     */
    fun measure() = viewModelScope.launch {
        val i = unmeasured ?: return@launch
        if (measuring) return@launch
        val left = photo?.index?.toInt()
        val t = ticket
        val g = generation
        measuring = true
        // As an open does: its first frame is awaited, a picture's as the surface's.
        waiting = i
        laid = null
        engine?.askPhoto(i.toUInt())
        val p = try { call { it.measurePhoto(i.toUInt()) } } finally { measuring = false }
        // Another roll since: nothing of this one lands on it.
        if (t != ticket || g != generation) return@launch
        if (p == null) {
            if (waiting == i) waiting = null
            return@launch
        }
        // Prepared now whatever is on show; only the photo still shown takes the rest, the open asked since owning the stage.
        if (unmeasured != i) {
            roll = roll?.let { r -> r.copy(prepared = r.prepared.mapIndexed { k, was -> was || k == i }) }
            if (waiting == i) waiting = null
            tile(i, true)
            return@launch
        }
        photo = p
        laid = Laid(i, engine?.displayed())
        // The pictures await no first frame: their place is read as the open lands.
        if (pictures && displayed == null) displayed = laid?.at
        roll = roll?.let { r -> r.copy(prepared = r.prepared.mapIndexed { k, was -> was || k == i }) }
        unmeasured = null
        keepSetting("photo:$folder", i)
        joined++
        blocks = call { it.panel() } ?: listOf()
        picture = null
        dropBefore()
        redraw()
        tile(i, true)
        if (left != null && left != i) tile(left, true)
    }

    /** Photo `index` refused to open: tried again the first time, the next measured photo opened after a second refusal. */
    private fun refusedPhoto(index: Int, reason: String, again: Boolean) {
        val times = (refusals[index] ?: 0) + 1
        refusals[index] = times
        val next = roll?.let { r -> (1 until r.photos.size).map { (index + it) % r.photos.size }.firstOrNull { r.prepared[it] && it != flat } }
        val onward = onwardAfter(times, next)
        val to = if (onward && next != null) next else index
        // A single photo refused as its list opened left no editor behind it: its list opens again on it.
        val recover = { if (loose && roll == null) openList.getOrNull(to)?.let(::openSingle) else open(to, false, true) }
        raise(Trouble(OPEN_PHOTO, reason, fault = true, recover = { recover() }, onward = onward), again)
    }

    /** Tile `i` of the strip, drawn once the open photo has landed, again when `fresh` says its photo changed. */
    fun tile(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i) && i !in stale) return
        if (fresh) stands.remove(i)
        if (fresh && loose) openList.getOrNull(i)?.let(singles::changed)
        if (i !in firstAsked) firstAsked.add(0, i)
        develop()
    }

    /** `f` on the strip's thread, a refusal answering none without a word: the tile it was for says so itself. */
    private suspend fun <T> quiet(f: (Core) -> T): T? = withContext(strip) { runCatching { f(core()) }.getOrNull() }

    /** The tiles asked first, the frame in the strip's gate and the tiles in sight, and the frames whose shape no header gave. */
    private val firstAsked = mutableStateListOf<Int>()
    private var wanted by mutableStateOf(0 to IntRange.EMPTY)
    private val unread = mutableSetOf<Int>()
    /** The one worker drawing the roll's tiles, and when the last one landed. */
    private var developing: Job? = null
    private var landedAt: Long? = null

    /** The frame in the strip's gate and the tiles in sight: the tiles are drawn outward from it, those in sight first. */
    fun want(gate: Int, seen: IntRange = gate - 2..gate + 2) {
        wanted = gate to seen
        letGo(TILE_REACH)
        develop()
    }

    /** The tiles lying farther than twice `reach` from those in sight let go, the open photo's kept: drawn again if come back to. */
    private fun letGo(reach: Int) {
        val open = photo?.index?.toInt()
        for (i in farTiles(tiles.keys.toList(), wanted.second, reach)) if (i != open) {
            tiles.remove(i)
            stale.remove(i)
        }
    }

    /** The tiles that could not be drawn asked once more, as the grid comes back: a photo may read now that could not. */
    fun retryFailed() {
        if (failed.isEmpty()) return
        failed.clear()
        develop()
    }

    /** What the strip kept of the tiles just cleared goes with them, their worker too. */
    private fun undeveloped() {
        stands.clear()
        retiling?.cancel()
        developing?.cancel()
        developing = null
        handOff()
        passed.clear()
        dressed.clear()
        failed.clear()
        lagging.clear()
        revealed.clear()
        shownAt.clear()
        firstAsked.clear()
        landedAt = null
    }

    /** The photo whose tile is being drawn, and the one read again behind the hand over the roll's new black. */
    var drawing by mutableStateOf<Int?>(null)
    var rereading by mutableStateOf<Int?>(null)
    private var heeding: Job? = null

    /** The photos the engine reads again behind the hand followed one after the other, until none is left. */
    private fun heedBehind() {
        heeding?.cancel()
        heeding = viewModelScope.launch {
            try {
                while (withContext(Dispatchers.Default) { engine?.readsBehind() } == true) {
                    rereading = withContext(Dispatchers.Default) { engine?.readingBehind() }?.toInt()
                    delay(PreparingStyle.pollMs)
                }
            } finally {
                rereading = null
            }
        }
    }

    /** Whether tile `i` waits on its photo's file. */
    fun reads(i: Int): Boolean = drawing == i && !tiles.containsKey(i) || rereading == i

    /** The worker started, if none draws this roll's tiles. */
    private fun develop() {
        if (developing?.isActive == true) return
        val g = generation
        developing = viewModelScope.launch {
            while (isActive) {
                // One tile at a time, chosen as it starts: a gate moved while one is drawn changes the next, never this one.
                val i = snapshotFlow { nextWanted() }.first { it != null } ?: return@launch
                // Once the editor's photo has landed, so a tile takes nothing from it; at once on a grid, where tiles are all there is.
                snapshotFlow { step == Step.EDITOR && (waiting == null || grid) || step == Step.PREPARING && finale != null }.first { it }
                firstAsked.remove(i)
                val lag = lagging[i]
                drawing = i
                val tile = try { quiet { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() } finally { drawing = null }
                if (g != generation) return@launch
                // A photo turned while its tile was drawn is asked again: this picture may be either side of the turn.
                if (tile == null) failed[i] = Unit else if (lagging[i] == lag) landed(i, tile)
            }
        }
    }

    private fun nextWanted(): Int? {
        val count = roll?.photos?.size ?: return null
        val (gate, seen) = wanted
        return firstAsked.firstOrNull() ?: nextTile(count, gate, seen, TILE_REACH) { tiles.containsKey(it) && it !in stale || it in failed }
    }

    /** Tile `i` drawn: shown in its turn among those landing with it, its shape its own where no header gave one. */
    private fun landed(i: Int, tile: ImageBitmap) {
        val now = SystemClock.uptimeMillis()
        if (!tiles.containsKey(i)) shownAt[i] = revealAt(now, landedAt, shownAt.values.maxOrNull())
        landedAt = now
        if (unread.remove(i) && i in aspects.indices && tile.height > 0) aspects[i] = tile.width.toFloat() / tile.height
        failed.remove(i)
        lagging.remove(i)
        stale.remove(i)
        tiles[i] = tile
        if (loose) openList.getOrNull(i)?.let { singles.passed(it, tile) }
        leftEditor.remove(i)
    }

    /** The open photo's tile taken from what the screen shows of it, with no render asked. */
    fun retile(i: Int, tile: ImageBitmap) {
        if (onStage() != i || askedPhoto != null || waiting != null || unmeasured != null) return
        // A look copied before its last edit was drawn takes its picture as it comes.
        copied?.let { if (it.on === blocks && it.from == fileOf(i)) copied = it.copy(face = tile) }
        failed.remove(i)
        lagging.remove(i)
        stale.remove(i)
        tiles[i] = tile
        if (loose) openList.getOrNull(i)?.let { singles.passed(it, tile) }
        leftEditor.remove(i)
    }

    /** The photo the editor stands on: the one asked while its open runs, else the one landed. */
    fun onStage(): Int? = askedPhoto ?: unmeasured ?: waiting ?: photo?.index?.toInt()

    /** The open photo turned or mirrored: its tile's shape at once, its old picture turned with it until the new one lands. */
    private fun turned(core: Core, quarters: Int) {
        val i = runCatching { core.photo() }.getOrNull()?.index?.toInt() ?: return
        val shape = runCatching { core.extent() }.getOrNull()
        viewModelScope.launch(Dispatchers.Main) {
            if (shape != null && i in aspects.indices) aspects[i] = aspectOf(shape)
            if (quarters != 0 && tiles.containsKey(i)) lagging[i] = (lagging[i] ?: 0) + quarters
            tile(i, true)
        }
    }

    /** Tile `i` drawn on the caller's own scope, so a cell scrolled away before its turn drops its tile; the old one shown until then. */
    suspend fun load(i: Int) {
        if (tiles.containsKey(i) && i !in stale) return
        snapshotFlow { waiting }.first { it == null }
        val g = generation
        val tile = call(OTHER, strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) {
            tiles[i] = tile
            stale.remove(i)
            leftEditor.remove(i)
        }
    }

    /** `f` laid on the photo the hand is on, on none if the engine never opens it; `whole`, on whatever is open: the roll's own, or a gesture's end. */
    private fun edited(keep: Boolean = false, repicture: Boolean = true, whole: Boolean = false, f: (Core) -> Unit) = viewModelScope.launch {
        val meant = meant()
        changed()
        // Any other edit closes the roll's offer, so its Undo never takes back a later step.
        if (!keep) closeOffer()
        dropBefore()
        unweigh()
        // A reset's or a paste's offer to take it back lasts only until the next edit.
        if (notice?.kind == NoticeKind.RESET || notice?.kind == NoticeKind.PASTED) notice = null
        // Edited since, the photo may take the look held again.
        openFile?.let { if (it in looked) looked = looked - it }
        // The edit and what it changed read in one trip to the engine's thread, written in one Main turn.
        val (b, r, p) = call(OTHER) {
            if (!whole && !meant()) return@call null
            f(it)
            Triple(it.panel(), it.rested(), runCatching { it.photo() })
        } ?: return@launch
        blocks = b
        photo = p.getOrElse { e -> raise(Trouble(OTHER, reasonOf(e), fault = true, recover = null)); null } ?: photo
        // On the grid no screen shows the open photo for its tile to be taken from: it is drawn.
        if (grid) photo?.index?.toInt()?.let { tile(it, true) }
        // A file written for this photo no longer says it.
        photo?.index?.toInt()?.let { export.edited(it) }
        rested = r
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        if (repicture) repictured++
        if (dusting.up) dusting.read()
        redraw()
        markSoon()
        keepSoon()
    }

    private var marking: Job? = null

    /** The strip's marks read again behind the edit, never holding its tail: the latest edit's read alone runs on. */
    private fun markSoon() {
        marking?.cancel()
        marking = viewModelScope.launch { readMarks() }
    }

    fun slide(id: String, at: Float) {
        changed()
        closeOffer()
        slides.trySend(Slid(Slide.One(id, at), carry, meant()))
    }

    /** The square's point under the finger at `across`, `up`, each from 0 to 1. */
    fun slideField(across: Float, up: Float) {
        changed()
        closeOffer()
        slides.trySend(Slid(Slide.Two(across, up), carry, meant()))
    }

    /** The photo whose square was last read, and where the balance's keys lie on it. */
    internal var placed by mutableStateOf<Pair<Int, List<Place>>?>(null)

    /** Where the balance's keys lie on the open photo's square; none until read, never another photo's. */
    val places: List<Place> get() = placed?.takeIf { it.first == photo?.index?.toInt() }?.second.orEmpty()

    /** Those places read again behind the hand; a photo that gives none leaves the square bare, its keys saying why once pressed. */
    suspend fun readPlaces() {
        val i = photo?.index?.toInt() ?: return
        val read = attempt(reading) { it.fieldPlaces() }.getOrNull() ?: return
        if (photo?.index?.toInt() == i) placed = i to read
    }

    /** A change made to a roll that keeps none: seen once by its pill. */
    private fun changed() {
        if (readOnly != null) changedReadOnly = true
    }

    fun grab() = grab(null)

    /**
     * A value taken by the hand where it shows it, `from`: read on a photo giving way to the next, or gliding to another
     * value, it is no place of the one the engine holds, which takes the hand's travel from its own.
     */
    internal fun grab(from: Slide?): Job {
        val meant = meant()
        carry = from?.takeIf { askedPhoto != null || it.stands(blocks) == false }?.let(::Carry)
        return viewModelScope.launch { call(OTHER) { if (meant()) it.beginGesture() } }
    }

    /** Key `id` pressed under the held hand, its photo shown at once; a detent crossed while one reads replaces it. */
    fun aim(id: String) {
        changed()
        closeOffer()
        aims.trySend(id)
    }

    /** The last step a lifted hand ended, done once its photo is the one shown. */
    var releasing: Job? = null
        private set

    /**
     * The value or key still waiting lands before the step ends, never after it as a step of its own; done once it lands.
     * Let go on key `landing`'s place, the key is pressed in the value's stead.
     */
    fun release(landing: String? = null): Job {
        val last = slides.tryReceive().getOrNull().takeIf { landing == null }
        val next = crossed()
        val key = landing ?: aims.tryReceive().getOrNull() ?: next
        val option = picks.tryReceive().getOrNull()
        val meant = meant()
        carry = null
        return edited(whole = true) {
            last?.lay(it)
            if (option != null && meant()) it.choose(option.first, option.second)
            // A key that finds nothing to read still lets the hand go, what it refused said on the screen.
            if (key != null && meant()) runCatching { it.press(key) }.onFailure { e ->
                viewModelScope.launch(Dispatchers.Main) { raise(Trouble(OTHER, reasonOf(e), fault = true, recover = null)) }
            }
            it.endGesture()
        }.also { releasing = it }
    }

    /** The interface covers the surface's edges by `bands`: the photo is laid in what they leave, sharp once `settled`. */
    fun inset(bands: Bands, settled: Boolean) {
        banded = bands
        engine?.inset(bands, settled)
    }

    /** The bands last told, kept for an engine built after them: the editor tells them only as its layout changes. */
    @Volatile private var banded: Bands? = null

    /** Control `id` back on its rest, a held gesture let go with it: one step, done once it lands. */
    fun rest(id: String): Job {
        // A value still on its way would land after the rest, as a step of its own.
        slides.tryReceive()
        return edited { it.restControl(id) }
    }

    /** Option `key` picked on its picture: a tap waits for the last one's edit, and only the latest waits at all; the others' pictures stand. */
    fun pick(id: String, key: String?) {
        picks.trySend(id to key)
    }

    /** Every control of `block` off its rest put back on it, in one gesture so it is one undo step. */
    fun restBlock(block: Block) = viewModelScope.launch {
        edited { core ->
            core.beginGesture()
            try {
                // As the photo it is laid on holds it, which may have opened since the menu was read.
                val now = core.panel().firstOrNull { categoryKey(it) == categoryKey(block) } ?: block
                now.controls.filterNot { it.atRest() }.forEach { core.restControl(it.id()) }
            } finally {
                core.endGesture()
            }
        }.join()
        did(getApplication<Application>().getString(R.string.block_restored), NoticeAction.Undo { undo() })
    }

    /** Per slider, whether its figure grows with the track, as the steps found it. */
    private val rising = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /**
     * Slider `id` laid where its fine readout reads `value` (a step of − or +), one undo step unless `held`. Every probe
     * draws on the surface, so the search walks out from where the slider stands and never visits a far end of the track.
     */
    fun enter(id: String, value: Double, held: Boolean = false) = edited { core -> sliderOf(core, id)?.let { entered(core, it, value, held) } }

    /**
     * Slider `id` moved `by` steps of its readout, or notches where it stands on them, from where the photo it is laid on
     * has it: the step to take while the next photo opens, the readout on screen being the last one's.
     */
    fun step(id: String, by: Int, held: Boolean) = edited { core ->
        val c = sliderOf(core, id) ?: return@edited
        val steps = c.notches.sorted()
        if (steps.size > 1) core.setSlider(id, steps[(nearestStep(steps, c.position) + by).coerceIn(0, steps.lastIndex)])
        else figureOf(c.readout)?.let { entered(core, c, it + by * stepOf(c.readout), held) }
    }

    private fun sliderOf(core: Core, id: String): Control.Slider? = core.panel().flatMap { it.controls }.firstOrNull { it.id() == id } as? Control.Slider

    private fun entered(core: Core, start: Control.Slider, value: Double, held: Boolean) {
        val id = start.id
        val from = figureOf(start.fine) ?: return
        if (from == value) return
        if (!held) core.beginGesture()
        try {
            val read = { at: Float -> (core.setSlider(id, at) as? Control.Slider)?.fine?.let(::figureOf) }
            val toward = value > from
            // Out from the slider's place, doubling, until the readout reaches the figure asked: short at `a`, there at `b`.
            var a = start.position
            var b = start.position
            // The side a figure grows on, once learnt, is tried first: no probe lands on the other.
            val first = if (rising[id] != false == toward) 1 else -1
            for (side in intArrayOf(first, -first)) {
                var reach = DS.EditorStyle.entryReach
                var last = start.position
                while (true) {
                    val at = (start.position + side * reach).coerceIn(0f, 1f)
                    val v = read(at) ?: break
                    if (v != from) rising[id] = (v > from) == (side > 0)
                    if (v != from && (v > from) != toward) break
                    if (v != from && ((v >= value) == toward || v == value)) { a = last; b = at; break }
                    last = at
                    if (at == 0f || at == 1f) { a = at; b = at; break }
                    reach *= 2
                }
                if (b != start.position) break
            }
            if (b == start.position) { core.setSlider(id, start.position); return }
            repeat(DS.EditorStyle.entrySteps) {
                val mid = (a + b) / 2
                val v = read(mid) ?: return@repeat
                if (v != value && (v < value) == toward) a = mid else b = mid
            }
            // The bound that reads the figure asked: past an end, the end.
            val near = { at: Float -> read(at)?.let { kotlin.math.abs(it - value) } ?: Double.MAX_VALUE }
            core.setSlider(id, if (near(a) < near(b)) a else b)
        } finally {
            if (!held) core.endGesture()
        }
    }


    /** The key whose reading of the photo runs: it shows it working, and no key is pressed again until it lands. */
    var pressing by mutableStateOf<String?>(null)
        private set

    fun press(id: String) {
        if (pressing != null) return
        pressing = id
        launchBusy {
            try { edited { it.press(id) }.join() } finally { pressing = null }
            // A key crossed on the wheel while one read is pressed once it lands, the last crossed alone.
            crossed()?.let(::press)
        }
    }

    private var pressedNext: String? = null

    /** The key still waiting for the one being read, taken: whoever lays it, it is laid once. */
    private fun crossed(): String? = pressedNext.also { pressedNext = null }

    /** Key `id` turned to on a wheel: pressed now, or once the read under way lands, a later turn replacing it. */
    fun turnTo(id: String) {
        if (pressing != null) pressedNext = id else press(id)
    }

    // Undone or redone, never under a held Before of one control: the step would land under the photo without it.
    fun undo(): Job? = if (peeking == null) stepped(redo = false) { it.undo() } else null

    fun redo(): Job? = if (peeking == null) stepped(redo = true) { it.redo() } else null

    /** What the last undo or redo took back, and a count bumped with each, which the readout says. */
    var told by mutableStateOf<Told?>(null)
        internal set
    var toldSerial by mutableIntStateOf(0)
        internal set

    /** A burst of turns begun: every turn until it ends is one undo step, none if it ends where it began. */
    fun turnBegan() = grab()

    fun turnEnded() = edited(whole = true) { it.endGesture() }

    /** The view set whole, `scale` against the full resolution, none fitted; light until `settle`. */
    fun view(scale: Double?, cx: Double, cy: Double) {
        engine?.setView(scale, cx, cy, true)
    }

    /** The view back at fit and sharp, its zoom read again. */
    fun fitView() {
        val e = engine ?: return
        e.setView(null, 0.5, 0.5, false)
        e.settle()
        zoom = e.zoom()
    }

    /** The open photo rendered as a picture once every command sent before this call is laid: one thread runs them in turn. */
    suspend fun repaint() {
        call { it.render(SHARP.toUInt(), false) }?.let { picture = it.image() }
    }

    fun mirror() = turn { it.mirror(); turned(it, 0) }

    /** The roll's orientation offered, taken or taken back, as the notice under the bar says it. */
    var offer by mutableStateOf<Offer?>(null)
    /** The roll's turn the strip last played, its tiles as they stood. */
    var wave by mutableStateOf<Wave?>(null)
        private set
    private var offering: Job? = null
    private var offers = 0
    private var waves = 0
    /** How the open photo and the roll stood before the turns the offer follows. */
    private var stood: Orientation? = null

    /** Nothing of the roll's orientation is said or offered any more. */
    private fun closeOffer() {
        offering?.cancel()
        offer = null
        wave = null
        stood = null
    }

    /** `notice` spent or swiped away, unless another has taken its place. */
    fun dismiss(notice: Offer) {
        if (offer == notice) closeOffer()
    }

    /** Whether this roll was offered an orientation once, which it never is again. */
    private fun oriented(): Boolean = prefs.getBoolean("oriented:$folder", false)

    /** A turn or a mirror of the open photo: the offer on screen follows it, one already taken closes. */
    private fun turn(f: (Core) -> Unit) = viewModelScope.launch {
        offering?.cancel()
        val shown = offer
        // The offer on screen stays through the turn, its life begun again; a roll already turned is done with.
        if (shown?.pending == true) offer = shown.copy(serial = ++offers) else if (shown != null) closeOffer()
        // Read before the first turn: where every other photo stood as this one, the strip's wave turns them as the hand did.
        if (stood == null && !oriented()) stood = call { it.orientation() }
        edited(keep = true, f = f).join()
        offerSoon()
    }

    /** A step of the history taken, then told against the panel as it stood before it. */
    private val steps = Mutex()

    private fun stepped(redo: Boolean, f: (Core) -> List<Change>) = viewModelScope.launch {
        // One step at a time: each diffs the panel the last one left, so quick taps each name their own control.
        val (was, changes) = steps.withLock {
            val was = blocks
            var changes = emptyList<Change>()
            edited(whole = true) { changes = f(it) }.join()
            was to changes
        }
        looked = emptySet()
        val t = told(changes, ordered(was), ordered(blocks), redo) ?: return@launch
        told = t
        toldSerial++
        // Named by the engine's own label for the step, or the control it moved first.
        val label = when (t) {
            is Told.Named -> t.label
            is Told.Moved -> ordered(blocks).flatMap { it.controls }.firstOrNull { it.id() == t.id }?.let {
                when (it) {
                    is Control.Slider -> it.label
                    is Control.Choice -> it.label
                    is Control.Keys -> it.label
                    is Control.Field -> it.label
                }
            } ?: return@launch
        }
        // Each step offers its way back: an undo Redo, a redo Undo.
        val back = if (redo) NoticeAction.Act(R.string.undo) { undo() } else NoticeAction.Act(R.string.redo) { redo() }
        did(getApplication<Application>().getString(if (redo) R.string.step_redone else R.string.step_undone, label), back)
    }

    /**
     * Every parameter back on its rest, Prepare's choices kept, at once: said once it lands, the bar's own Undo taking it back.
     */
    fun reset() = viewModelScope.launch {
        edited { it.reset() }.join()
        did(getApplication<Application>().getString(R.string.notice_reset), NoticeAction.Undo { undo() }, NoticeKind.RESET)
    }

    /**
     * Home's own Reset of roll `path`: the roll opens on its grid, so what goes back is seen, then every photo takes what
     * its Prepare laid, in one step a notice counts and offers to take back.
     */
    fun resetRoll(path: String) = viewModelScope.launch {
        if (holds(path)) reenter() else openRoll(path, From.CARD).join()
        // An open stopped, refused or led to Prepare leaves nothing to reset.
        if (folder != path || roll == null || step != Step.EDITOR || readOnly != null) return@launch
        launchBusy {
            // None once the engine refused it, which its own card says.
            var done: Int? = null
            edited(whole = true) { done = it.resetRoll().toInt() }.join()
            val laid = done ?: return@launchBusy
            val res = getApplication<Application>().resources
            if (laid == 0) notify(NoticeKind.SAID, words = res.getString(R.string.notice_reset_none))
            else notify(NoticeKind.RESET, NoticeAction.Undo { undo() }, words = res.getQuantityString(R.plurals.notice_reset_roll, laid, laid))
        }
    }

    /** The open photo's look as last copied, held across photos and rolls until another is copied or it is let go; none before. */
    var copied by mutableStateOf<HeldLook?>(null)
    /** Where its key lies on the window, for the photo that goes into it. */
    var lookAt: Rect? = null
    private var copies = 0
    /** The photos that stand as the look held left them, which its key offers nothing. */
    private var looked by mutableStateOf(emptySet<String>())

    /** Photo `i` of what is open, named as no other: a roll's by its folder. */
    private fun fileOf(i: Int): String? = if (loose) openList.getOrNull(i) else roll?.photos?.getOrNull(i)?.let { "$folder/$it" }
    private val openFile: String? get() = handOn?.let(::fileOf)

    /** What the held look's key does on the open photo: laid on it, let go on the photo it came from, nothing where it lies already. */
    val lookOffer: LookOffer? get() {
        // A photo never measured takes no look.
        val (look, at) = (copied?.takeIf { unmeasured == null } ?: return null) to (openFile ?: return null)
        return if (look.from == at) LookOffer.DROP else if (at in looked) null else LookOffer.PASTE
    }

    /** The open photo's look held, to be laid on others: its colour and details, never its frame or its turn. */
    fun copyLook() = viewModelScope.launch {
        val (i, from) = (handOn ?: return@launch) to (openFile ?: return@launch)
        val on = blocks
        val settings = call { it.copySettings() } ?: return@launch
        looked = emptySet()
        copied = HeldLook(settings, from, on, tiles[i], ++copies)
    }

    /** The look held let go: its key leaves the tools. */
    fun dropLook() {
        copied = null
        looked = emptySet()
    }

    /** The look held laid on the open photo alone. */
    fun pasteHere(): Job? = handOn?.takeIf { unmeasured == null }?.let { paste(listOf(it.toUInt())) }

    /** The look held laid on every photo of the roll. */
    fun pasteRoll(): Job? = paste(null)

    /** The photos the hand has passed with the held look, until it lies on them, and their tiles wearing it. */
    val passed = mutableStateListOf<Int>()
    val dressed = mutableStateMapOf<Int, ImageBitmap>()
    /** Those of the gesture under way, how many of them were drawn, and the worker drawing them in the order passed. */
    private val inHand = mutableStateListOf<Int>()
    private var drawnOf = 0
    private var dressing: Job? = null
    val passing: Boolean get() = inHand.isNotEmpty()

    /** Photo `i` passed with the held look, its tile drawn wearing it; false for one already passed and the one it came from. */
    fun pass(i: Int): Boolean {
        val look = copied ?: return false
        if (roll == null || i in passed || i == flat || fileOf(i) == look.from) return false
        passed += i
        inHand += i
        if (dressing?.isActive != true) dressing = viewModelScope.launch {
            while (drawnOf < inHand.size) {
                val next = inHand[drawnOf++]
                quiet { it.pastedTile(next.toUInt(), look.settings) }?.image()?.let { dressed[next] = it }
            }
        }
        return true
    }

    /** The hand lifts: the look laid on the photos it passed, in one step. */
    fun layPassed(): Job? {
        val on = inHand.toList()
        handOff()
        return if (on.isEmpty()) null else paste(on.map { it.toUInt() })
    }

    /** The gesture cut off: the photos it passed keep their own look. */
    fun unpass() {
        val on = inHand.toList()
        handOff()
        undress(on, keep = false)
    }

    private fun handOff() {
        dressing?.cancel()
        dressing = null
        inHand.clear()
        drawnOf = 0
    }

    /** The photos `on` no longer under the hand; `keep`, the tiles drawn wearing the look are now their own. */
    private fun undress(on: List<Int>, keep: Boolean) {
        passed -= on.toSet()
        for (i in on) {
            val tile = dressed.remove(i) ?: continue
            if (!keep) continue
            tiles[i] = tile
            stale.remove(i)
            leftEditor.remove(i)
        }
    }

    /**
     * The look held laid on `indices` of the roll, all of them if none, in one step, once the work under way lets it: said
     * as it lands, the bar's own Undo taking it back.
     */
    private fun paste(indices: List<UInt>?): Job? {
        val look = copied ?: return null
        if (roll == null) return null
        val on = rollKey
        val photos = indices?.map { it.toInt() } ?: roll?.photos?.indices?.toList().orEmpty()
        val files = photos.mapNotNull(::fileOf)
        return viewModelScope.launch {
            snapshotFlow { busy }.first { !it }
            // Another roll's photos: the tiles of the one left went with it.
            if (rollKey != on || roll == null) return@launch
            launchBusy {
                // None once the engine refused it, which its own card says.
                var laid: Int? = null
                edited(whole = true) { laid = it.pasteSettings(look.settings, indices).toInt() }.join()
                undress(photos, keep = laid != null)
                val count = laid ?: return@launchBusy
                looked = looked + files
                if (count == 0) return@launchBusy
                val res = getApplication<Application>().resources
                val words = if (indices == null || count > 1) res.getQuantityString(R.plurals.notice_pasted, count, count) else res.getString(R.string.look_pasted)
                did(words, NoticeAction.Undo { undo() }, NoticeKind.PASTED)
            }.join()
        }
    }

    /** The strip's tiles of `on` drawn again but the open photo's, which its screen gives; the nearest it drawn first. */
    private fun redrawTiles(on: List<Int>) {
        val open = photo?.index?.toInt() ?: 0
        // Each asked goes first in line: the farthest asked first, so the nearest is drawn first.
        on.filter { it != open && (tiles.containsKey(it) || it in failed) }
            .sortedByDescending { kotlin.math.abs(it - open) }
            .forEach { tile(it, true) }
    }

    /** The offer said a moment after the hand's last turn, once a roll; one on screen takes the new orientation. */
    private fun offerSoon() {
        offering?.cancel()
        offering = viewModelScope.launch {
            delay(OrientStyle.afterMs)
            val live = offer?.pending == true
            if (!live && oriented()) return@launch
            val now = call { it.orientation() } ?: return@launch
            val frames = roll?.photos?.indices?.count { it != flat } ?: 0
            if (!offered(now.apart.toInt(), frames)) {
                offer = null
                return@launch
            }
            prefs.edit().putBoolean("oriented:$folder", true).apply()
            offer = Offer(now.apart.toInt(), now.quarterTurns, now.mirrored, serial = ++offers)
        }
    }

    /** The offer taken: every other photo laid as the open one in one step of the engine, their tiles drawn again. */
    fun orientRoll() {
        val taken = offer?.takeIf { it.pending }
        if (busy) return
        launchBusy {
            offering?.cancel()
            changed()
            unweigh(all = true)
            val turned = call { it.orientRoll() }
            if (turned == null) return@launchBusy closeOffer()
            reshape()
            val now = call { it.photo() }
            photo = now ?: photo
            // The wave turns each tile only where every photo stood as the open one did: its turn is then theirs.
            val was = stood
            val by = if (was == null || was.apart != 0u || now == null) null
            else Turn.between(was.quarterTurns, was.mirrored, now.quarterTurns.toInt(), now.mirrored)
            offer = (taken ?: Offer(0, now?.quarterTurns?.toInt() ?: 0, now?.mirrored == true)).copy(turned = turned.toInt(), serial = ++offers)
            retile(by, besides())
        }
    }

    /** The roll's turn taken back from its notice: the engine's one step undone, every photo with it. */
    fun unorient() {
        val done = offer?.takeIf { it.turned != null && it.undone == null } ?: return
        if (busy) return
        launchBusy {
            var took = listOf<Change>()
            edited(keep = true, whole = true) { took = it.undo() }.join()
            val label = took.firstOrNull()?.label ?: return@launchBusy closeOffer()
            reshape()
            offer = done.copy(undone = label, serial = ++offers)
            // Only the tiles drawn turned are turned back: one still as it stood has nothing to undo.
            val last = wave
            retile(last?.by?.back(), tiles.filter { (i, tile) -> last != null && i in last.old && last.old[i] !== tile })
        }
    }

    /** Every frame's shape read again after the roll's turn, so the strip's cells stand as their photos now do. */
    private suspend fun reshape() {
        val sizes = quiet { it.frameSizes() } ?: return
        for (i in aspects.indices) sizes.getOrNull(i)?.let { aspects[i] = aspectOf(it) }
    }

    /** Every strip tile but the open photo's and the flat-field's, as it stands. */
    private fun besides(): Map<Int, ImageBitmap> {
        val open = photo?.index?.toInt()
        return tiles.filter { (i, _) -> i != open && i != flat }
    }

    /** The turned roll's tiles being drawn again. */
    private var retiling: Job? = null

    /**
     * The roll's tiles drawn again after its turn `by`, the nearest the open photo first; `old` those the wave turns. One is
     * asked at a time, so a roll left, or a turn taken back, leaves none queued before the tiles wanted next.
     */
    private fun retile(by: Turn?, old: Map<Int, ImageBitmap>) {
        val serial = ++waves
        wave = Wave(serial, by, old)
        val open = photo?.index?.toInt() ?: 0
        val g = generation
        retiling?.cancel()
        retiling = viewModelScope.launch {
            for (i in besides().keys.sortedBy { kotlin.math.abs(it - open) }) {
                if (g != generation) return@launch
                val tile = quiet { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: continue
                if (g != generation) return@launch
                tiles[i] = tile
                leftEditor.remove(i)
            }
        }
    }

    fun skipBase() = edited { it.skipBase() }

    /**
     * The base's point laid on the open photo where the engine shows the black it wears, looked for on this photo where it is
     * not known yet, else at its centre.
     */
    suspend fun placePoint() {
        val index = photo?.index
        val found = photo?.baseShown ?: attempt { it.findBase() }.getOrNull()
        if (photo?.index != index) return
        val on = found?.let { Offset(it.x.toFloat(), it.y.toFloat()) } ?: Offset(0.5f, 0.5f)
        basePoint = photo?.pose()?.laid(on) ?: on
        placedAt = basePoint
    }

    /** The point moved by `by`, a share of the photo across and down, kept on the photo. */
    fun dragPoint(by: Offset) {
        val at = basePoint ?: return
        basePoint = Offset((at.x + by.x).coerceIn(0f, 1f), (at.y + by.y).coerceIn(0f, 1f))
    }

    /** The point's loupe, open all the while it stands, over it at `finger`, the photo `shown` that large. */
    fun aimPoint(finger: Offset, shown: Size) {
        val at = basePoint ?: return
        if (!veiled) aim(finger, at.x.toDouble(), at.y.toDouble(), shown, if (pictures) picture else null)
    }

    /** Where the open photo lies: its frame on show, else the place read for it before its open. */
    fun photoRect(): Rect? = displayed?.photo?.rect() ?: laid?.takeIf { it.photo == photo?.index?.toInt() }?.at?.photo?.rect()

    /**
     * The point let go or confirmed: it goes at once, the hand free, and the base is picked under it, one undo step. Never
     * moved over a black read on bare film, it leaves that black as it is.
     */
    fun dropPoint() {
        val at = basePoint ?: return
        if (at == placedAt && photo?.baseLaid == true) return cancelPoint()
        basePoint = null
        loupeGone(laid = true)
        openFile?.let(blackTold::add)
        pickAt(at.x.toDouble(), at.y.toDouble())
    }

    /** The point taken off the photo, the base as it stands: nothing sent. */
    fun cancelPoint() {
        basePoint = null
        loupeGone(laid = false)
    }

    /** The photo flicked away under the point: nothing sent, the point back at `from` where the base is still asked. */
    fun passPoint(from: Offset?) {
        cancelPoint()
        if (photo?.awaitingBase == true) basePoint = from
    }

    /** The open photo measured inside `w`, on the photo as shown: what was read through its last window read again. */
    suspend fun layWindow(w: Window) {
        if (photo?.window != w) edited { it.setWindow(w) }.join()
    }

    /** The open photo's measuring window back where its picture was found on the scan. */
    fun resetWindow() = edited { it.resetWindow() }

    /** Picks of the film base the roll is still to be laid on. */
    private var bases by mutableIntStateOf(0)
    val basing: Boolean get() = bases > 0

    fun pickAt(x: Double, y: Double) {
        picking = false
        bases++
        basePicked++
        // No key waits on it: what the hand does next queues behind it on the engine's thread.
        viewModelScope.launch {
            var laid = false
            try { edited { it.pickBase(x, y); laid = true }.join() } finally { bases-- }
            if (!laid || photo?.awaitingBase != false) return@launch
            if (loose) based() else rollBased()
            heedBehind()
        }
    }

    /** The single photo's black said laid. */
    private fun based() = did(getApplication<Application>().resources.getString(R.string.notice_base_set), kind = NoticeKind.BASE_SET)

    /** The roll's one black said laid. */
    private fun rollBased() = did(getApplication<Application>().resources.getString(R.string.notice_roll_base_set), kind = NoticeKind.ROLL_BASE_SET)

    /** Before held over the photo whole, or let go at once; either ends a split. */
    fun compare(on: Boolean) {
        comparing = on
        if (splitAt != null) split(null, 0f)
        fade(if (on) 1f else 0f)
        if (on && !held) {
            held = true
            prefs.edit().putBoolean("held", true).apply()
        }
        // The picture stays drawn and its tag shows at once; Before lays over it as soon as it exists.
        if (on && pictures && before == null) original?.let { before = it } ?: viewModelScope.launch { originalAhead() }
    }

    /** Before laid over the photo by `t`, 0 to 1, frame by frame as a split is let go. */
    fun fade(t: Float) {
        blend = t
        // compare and split take only the engine's short view lock, as setView does (checked in the engine): safe per frame.
        if (!pictures) engine?.compare(t.toDouble())
    }

    /**
     * The photo without control `id` while a finger holds it, crossfading in as Before does; null brings the edit back.
     * Nothing is written and no step is made; a control already at rest says so awhile instead.
     */
    fun peek(id: String?) {
        // Under a turn's snapshot the photo cannot be seen: a hold begun there shows nothing.
        if (id != null && veiled) return
        val mine = ++peeks
        peeked?.cancel()
        // Frame by frame, on the clock the screen draws by.
        peeked = viewModelScope.launch(AndroidUiDispatcher.Main) {
            if (id == null) {
                if (blend > 0f) animate(blend, 0f, animationSpec = Motion.fadeOut((DS.Motion.fadeOutMs * blend).toInt())) { v, _ -> without(v) }
                // The reference made the photo before any edit again, whatever a hold left in flight.
                if (!pictures) call { it.compareWithout(null) }
                if (mine == peeks) {
                    peeking = null
                    if (pictures) before = null
                }
                return@launch
            }
            val shown = if (pictures) {
                val p = call { it.renderWithout(SHARP.toUInt(), id) }
                p?.image()?.also { before = it } != null
            } else call { it.compareWithout(id) } == true
            if (mine != peeks) return@launch
            if (!shown) return@launch rested(id)
            peeking = id
            animate(0f, 1f, animationSpec = Motion.fadeIn()) { v, _ -> if (mine == peeks) without(v) }
        }
    }

    /** One control's Before laid over the photo by `t`, the engine's crossfade or the pictures'. */
    private fun without(t: Float) {
        blend = t
        if (!pictures) engine?.compare(t.toDouble())
    }

    /** A hold on control `id`, which already stands at rest: said awhile, nothing rendered. */
    private fun rested(id: String) {
        atRest = id
        viewModelScope.launch {
            delay(DS.DialStyle.atRestMs)
            if (atRest == id) atRest = null
        }
    }

    /** The photo split at `x`, in the surface's pixels, Before left of it, `after` of the photo back right of it; null whole. */
    fun split(x: Float?, after: Float) {
        splitAt = x
        splitAfter = after
        if (!pictures) engine?.split(x?.toDouble(), after.toDouble())
    }

    /** The open photo, or the whole roll but its flat-field, written to the roll's `exports` folder. */
    fun readyExport() {
        // The pockets and covers of Home, a screen away, give their room to the photo held whole.
        letPocketsGo()
        letCoversGo()
        weigh()
        // Weighed first: its render beside the photo's whole decode is the most an export would take.
        val weighed = weighing
        making = viewModelScope.launch(readying) {
            weighed?.join()
            engine?.readyExport()
        }
    }

    /** The open photo being made ready, once it is weighed. */
    private var making: Job? = null

    /** The export's screen left: what [readyExport] made ready is given back, unless an export is writing it. */
    fun leaveExport() {
        making?.cancel()
        viewModelScope.launch(readying) { engine?.leaveExport() }
    }

    /** One at a time, in the order asked: a screen left at once would else be made ready after it was left. */
    private val readying = Dispatchers.IO.limitedParallelism(1)

    /** The session of the roll open, its choices remembered in `prefs` under the roll's folder. */
    private fun session(path: String? = folder): ExportSession = ExportSession(
        path = path.orEmpty(),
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
        failed = { e, which, before, total -> refused(e, path, which, before, total) },
        runner = { which, jpeg -> runOnProcess(which, jpeg) },
        stopping = { Exports.stop() },
        prepared = { i -> roll?.prepared?.getOrNull(i) != false },
    )

    /** The export of roll `r` still under way as it is opened again: its session takes it up, its count and its Stop with it. */
    private fun takeUp(r: Roll) {
        val job = Exports.job?.takeIf { it.running && it.isOf(folder, r.photos) } ?: return
        val which = job.indices.map { it.toInt() }
        if (ran != job.began) {
            ran = job.began
            exportAsked = which
            into = null
            exportedBefore = 0
        }
        val writes = if (job.sheet) Writes.SHEET else if (job.whole) Writes.ROLL else Writes.PHOTO
        export.adopt(which, ExportChoice(writes, job.jpeg), exportedBefore, exportedBefore + which.size) { ended(job.began) }
    }

    /** Where the open roll's exports go when not into its own folder. */
    private fun elsewhere(): String? = exportsFor(readOnly, roll?.name.orEmpty(), loose)

    /** The export of roll `path` ended by a failure, `before` of its `total` photos written by the runs ahead of `which`. */
    internal fun refused(e: Exported, path: String?, which: List<Int>, before: Int, total: Int) {
        val here = folder == path
        // The roll's own sheet, open, tells the failure in its ending; elsewhere it is a card, resumed at the first not written.
        if (here && exportShown) return
        val (rest, n) = resumed(which.map { it.toUInt() }, e.photos, before)
        // The photos are that roll's: with another one open, there is nothing here to resume.
        val resume = { if (folder == path) export.resume(rest.map { it.toInt() }, n, total); Unit }
        raise(Trouble(EXPORT, e.failure?.reason.orEmpty(), fault = true, n = n, total = total, recover = resume.takeIf { here }), before > 0)
    }

    /** Photo `i` opened for its film base to be picked, as the export's note sends the hand there. */
    fun pickBase(i: Int) = viewModelScope.launch {
        // The film base's control, open on it, lays the point to drag.
        open(i).join()
    }

    /** The open photo's weight forgotten as it changes, a weighing in flight with it; the roll's kept, its other photos unchanged. */
    private fun unweigh(all: Boolean = false) {
        weighing?.cancel()
        weights = if (all) emptyMap() else weights - false
    }

    /** The open photo and the whole roll weighed as the export sheet opens, so neither choice waits, and the room left read. */
    fun weigh() {
        val core = engine ?: return
        val r = roll ?: return
        val open = photo?.index ?: return
        val path = folder ?: return
        // The engine weighs nothing beside an export, whichever roll it writes.
        if (Exports.running) return
        weighing?.cancel()
        weighing = viewModelScope.launch {
            weighingNow = true
            try { weighed(core, r, open, path) } finally { if (weighing === coroutineContext[Job]) weighingNow = false }
        }
    }

    /** True while the sheet's estimates are read, which its line says in their place. */
    var weighingNow by mutableStateOf(false)
        private set

    private suspend fun weighed(core: Core, r: Roll, open: UInt, path: String) {
        val to = elsewhere() ?: path
        free = withContext(Dispatchers.IO) { runCatching { StatFs(standing(to)?.path).availableBytes }.getOrNull() }
        val all = export.exportable().map { it.toUInt() }
        for ((scope, which) in listOf(false to listOf(open), true to all)) {
            // An estimate refused leaves the format's purpose alone on the line: the export itself says what is wrong.
            withContext(scales) { runCatching { core.weigh(which) } }
                .onSuccess { weights = weights + (scope to it) }
                .onFailure { appendLog(getApplication(), "weigh refused: ${(it as? OniException.Failed)?.reason ?: it}") }
        }
    }

    /**
     * The TIFFs at `files` written again as JPEGs in the app's cache, one at a time on the export's thread, then handed
     * to `done`; a refusal is said.
     */
    fun shareAsJpeg(files: List<File>, done: (List<File>) -> Unit) {
        // The copies run on the export's own thread: behind a whole roll's export they would wait for its end.
        if (copying != null || files.isEmpty() || Exports.running) return
        val to = File(shareDir(getApplication()), File(folder ?: return).name).path
        copying = 0 to files.size
        viewModelScope.launch {
            try {
                val copies = files.mapIndexed { i, file ->
                    val copy = call(on = Exports.thread) { it.jpegCopy(file.path, to) } ?: return@launch
                    copying = i + 1 to files.size
                    File(copy)
                }
                done(copies)
            } finally {
                copying = null
            }
        }
    }

    /** Photos `which` of the roll written in `jpeg` or TIFF, a file already there written over under its name. */
    fun export(which: List<Int>, jpeg: Boolean) {
        if (which.isEmpty()) return
        exportedBefore = 0
        ending = null
        export.jpeg = jpeg
        export.resume(which, 0, which.size)
    }

    /** The open photo alone, or the whole roll but its flat-field. */
    fun export(all: Boolean, jpeg: Boolean) {
        val r = roll ?: return
        val open = photo?.index?.toInt() ?: return
        export(if (all) export.exportable() else listOf(open), jpeg)
    }

    /** The photos the ending left written now, in its format: those never written, and those edited since. */
    fun resume() {
        val e = ending ?: return
        val left = e.left { marks.getOrNull(it)?.currentIn(e.jpeg) == true }
        if (left.isEmpty()) return
        exportedBefore = e.asked.size - left.size - e.skipped.size
        nextInto = e
        if (!e.sheet) export.jpeg = e.jpeg
        export.resume(left, exportedBefore, e.asked.size)
    }

    /** The photo that failed twice passed over, the rest resumed. */
    fun skip() {
        val e = ending ?: return
        val at = e.failedAt ?: return
        val passed = e.copy(skipped = e.skipped + at)
        ending = passed
        if (passed.left { marks.getOrNull(it)?.currentIn(e.jpeg) == true }.isNotEmpty()) return resume()
        // Nothing is left to write: the export is over, or back to its choices when it wrote nothing.
        ending = if (passed.written.isEmpty()) null else passed.copy(how = How.DONE)
        if (ending == null) export.reconsider()
    }

    /** Photo `i`, passed over, written once more alone, merged into the ending as a resume is; a contact sheet, one file, whole. */
    fun retrySkipped(i: Int) {
        val e = ending ?: return
        if (i !in e.skipped) return
        ending = e.copy(skipped = e.skipped - i, tries = e.tries - i)
        nextInto = ending
        val again = if (e.sheet) e.asked - (e.skipped - i) else listOf(i)
        exportedBefore = e.asked.size - again.size - (e.skipped.size - 1)
        if (!e.sheet) export.jpeg = e.jpeg
        export.resume(again, exportedBefore, e.asked.size)
    }

    /** The ending the next run merges into, set by a resume. */
    private var nextInto: Ending? = null

    /**
     * One run of the session's export over `which`, handed to the process, which writes on whatever becomes of this
     * screen, then how it ended; null, nothing begun, while another export runs.
     */
    internal suspend fun runOnProcess(which: List<Int>, jpeg: Boolean): Exported? {
        val into = nextInto
        nextInto = null
        // The engine counts one long step at a time: an export waits for the roll being measured.
        if (measuringRoll) {
            notify(NoticeKind.PREPARE_WAITS, words = getApplication<Application>().getString(R.string.export_measuring))
            return null
        }
        if (into == null) {
            exportedBefore = 0
            ending = null
        }
        val r = roll ?: return null
        val path = folder ?: return null
        if (Exports.running) return null
        val sheet = export.sheet
        // A contact sheet is a JPEG whatever the roll's photos are exported in.
        if (!sheet) {
            this@RollModel.jpeg = jpeg
            prefs.edit().putString("format:$path", if (jpeg) "jpeg" else "tiff").apply()
        }
        reward = null
        val indices = which.map { it.toUInt() }
        val names = which.map { r.photos.getOrElse(it) { "" } }
        val drawn = tiles.mapValues { it.value.asAndroidBitmap() }
        // A roll whose folder takes no write, and single photos, go to the phone's pictures, where the Gallery finds them.
        val to = elsewhere()
        // The edits still on their way land first, on their own thread: the export reads each photo as it is kept.
        call { it.flush() }?.let { if (readOnly == null) raise(Trouble(KEEP, it, fault = true, recover = null)) }
        // The engine writes the roll it holds: with another opened meanwhile, these photos are no longer its own.
        if (folder != path) return null
        this@RollModel.into = into
        exportAsked = into?.asked ?: which
        if (!Exports.start(getApplication(), path, indices, names, jpeg, exportAsked.size > 1, drawn, to, sheet)) return null
        val began = Exports.job?.began
        ran = began
        return began?.let { ended(it) }
    }

    /** How the process's export begun at `began` ended, once it has; none once another took its place. */
    private suspend fun ended(began: Long): Exported? {
        val end = snapshotFlow { Exports.job }.first { it == null || it.began != began || !it.running }
        return end?.takeIf { it.began == began }?.let { j ->
            j.ended ?: Exported("", emptyList(), emptyList(), false, ExportFailure(null, false, j.failed.orEmpty()), emptyList(), 0.0)
        }
    }

    /**
     * This model's run ended: the marks read again, then the ending told over every run it resumed, the strip's pops. A
     * roll left meanwhile is told by its files' marks once opened again, never on the one open since.
     */
    internal suspend fun landed(job: ExportJob) {
        ran = null
        if (job.folder == folder) readMarks()
        // A refusal before any photo has no ending: it is said as any fault is.
        val written = job.ended ?: return
        val e = into?.then(written) ?: Ending.of(exportAsked, job.jpeg, written, job.sheet)
        into = null
        // A failure is the sheet's to tell; the log keeps the engine's words for the desktop.
        e.reason?.takeIf { e.how == How.FAILED }?.let { why ->
            appendLog(getApplication(), "export failed at photo ${e.failedAt?.let { e.position(it) } ?: "none"}: $why")
        }
        val here = roll?.let { job.isOf(folder, it.photos) } == true
        if (here) {
            ending = e
            if (!job.sheet) reward = Reward(written.photos.map { p -> p.toInt() }, ++rewards)
        }
        // A lone photo written behind the closed export is told by a notice, which offers to see it.
        if (e.how == How.DONE && e.asked.size == 1 && !(here && exportShown)) {
            notify(NoticeKind.PHOTO_EXPORTED, e.written.values.firstOrNull()?.let { NoticeAction.View(it) }, on = null)
        }
    }

    /** The export asked for the whole roll, over the screen it is on: its grid's own key. */
    fun exportWhole() {
        export.roll = true
        exportShown = true
    }

    /** The editor of the roll the process's export is of, its sheet open: where its notification leads; false with none to show. */
    fun showExport(): Boolean {
        val job = Exports.job ?: return false
        if (step == Step.PREPARING) return false
        keepRemoval()
        exportShown = true
        when {
            roll != null && folder == job.folder && photo != null -> step = Step.EDITOR
            job.folder == apart -> reopenSingle()
            else -> openRoll(job.folder)
        }
        return true
    }

    /**
     * Back to the home screen at once; the photo's edits are written behind it, then its cover kept, the open photo
     * rendered after them at the size the home screen shows it.
     */
    fun home() {
        // A restored roll the engine has not opened yet has nothing to write: its snapshot stays as it was.
        writeKept()
        if (!live) return abandon()
        finale = null
        returnTo = null
        prepareAt = null
        settled()
        step = Step.HOME
        exportShown = false
        // A photo open stays on its surface under Home, its first frame still awaited; with none, tiles wait for no frame.
        if (photo == null) waiting = null
        val path = folder ?: return
        val open = photo?.index?.toInt()
        space = if (loose) Space.PHOTOS else Space.ROLLS
        if (loose) return homeFromSingle(open)
        keepMeta()
        seen(path)
        val r = roll
        // An unprepared roll keeps the negatives laid as its pile; a prepared or partly prepared one is drawn anew.
        val choice = pileChoice().takeIf { r?.prepared?.any { it } == true }.orEmpty()
        // The roll's first photo on top whichever was open (owner, r33), drawn anew when it is the open one.
        val top = choice.firstOrNull()
        val small = top?.let { i -> tiles[i]?.asAndroidBitmap() }
        val under = choice.drop(1)
        val held = held(under).toMap()
        val left = opened
        val snap = snapshot()
        viewModelScope.launch {
            // The open photo drawn on the engine's thread behind its edits, before any other roll it is asked to open;
            // a photo that cannot be drawn keeps its strip tile, its own failure said where it is edited.
            var refusal: String? = null
            var record: Result<ExportRecord?>? = null
            val main = call { core ->
                refusal = core.flush()
                record = runCatching { core.exportRecord() }
                open?.takeIf { it == top }?.let { runCatching { core.render(COVER_SIDE.toUInt(), false) }.getOrNull() }
            }?.image()?.asAndroidBitmap()
            record?.onSuccess { keepExported(path, it) }
            // A refusal is said while the engine still holds this roll; once another is opening, a retry would write
            // that one, so the refusal goes to the log alone.
            if (opened == left) kept(refusal, false) else refusal?.let { log("edits of a roll left not saved: $it") }
            // A photo is asked by its place in the roll the engine holds: one drawn as another roll opened may be that one's.
            suspend fun drawn(i: Int, side: Int): Bitmap? = if (opened != left) null else
                attempt(strip) { it.thumbnail(i.toUInt(), side.toUInt()) }.getOrNull()?.image()?.asAndroidBitmap()?.takeIf { opened == left }
            // The under prints read at the pile's size on the strip's thread, unless another roll is opening.
            val others = under.mapNotNull { i ->
                val tile = held[i]?.takeIf { max(it.width, it.height) >= PILE_SIDE }
                    ?: drawn(i, PILE_SIDE)
                (tile ?: held[i])?.let { i to it }
            }
            val first = main ?: top?.let { i ->
                small?.takeIf { max(it.width, it.height) >= COVER_SIDE }
                    ?: drawn(i, COVER_SIDE)
                    ?: small
            }
            keepTiles(path, listOfNotNull(first?.let { top!! to it }) + others, snap, r)
        }
    }

    /** The edits of single photo `open` written, then its tile asked anew: drawn before them, it would show the photo as it was. */
    private fun homeFromSingle(open: Int?) {
        val left = opened
        val path = open?.let(openList::getOrNull)
        viewModelScope.launch {
            val refusal = withContext(work) { runCatching { flusher() } }.getOrElse { reasonOf(it) }
            if (opened == left) kept(refusal, false) else refusal?.let { log("edits of a photo left not saved: $it") }
            path?.let(singles::changed)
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
        askedPhoto = null
        scrubbing = null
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
        stands.clear()
        stale.clear()
        generation++
        live = true
        step = Step.HOME
    }

    /**
     * A launch's return to roll `last`, unless the app was left on Home. After a crash it stays on Home too, whose line says so: a photo that crashes the
     * engine would close the app at every launch, its update key out of reach.
     */
    internal fun goBack(last: String?) {
        if (last == null || ended == Ended.Crash || leftOnHome(prefs.getString("session", null)) || !File(last).isDirectory || !allowed()) return
        if (last == apart) storedSingle()?.let(::openSingle) else if (restore(last)) returns = waiting else openRoll(last)
    }

    /** The roll's photo this launch lands on, until its way back out of its pocket is taken. */
    private var returns: Int? = null

    /** That photo, told once, while it is still the one the launch lands on and nothing lies over it. */
    internal fun returning(): Int? = returns.also { returns = null }?.takeIf { !live && !exportShown && step == Step.EDITOR && it == onStage() }

    /** Off the main thread: a Prepare in flight holds the engine's lock for minutes. */
    override fun onCleared() {
        writeKept()
        getApplication<Application>().unregisterComponentCallbacks(trimming)
        engine?.let { e -> Thread { runCatching { e.flush() } }.start() }
        // The model's threads end with it; the engine, the process's own, stays for the next one.
        work.close()
        strip.close()
        reading.close()
        scales.close()
        preparing.close()
        sizing.close()
        surfacing.close()
        prints.close()
        super.onCleared()
    }

    // The class's last lines: on the main thread a launch runs at once, so it finds every state above already made.
    init {
        ended = readEnded(app, prefs)
        Engines.core?.let { listen(it) }
        // What an export refused is said on whichever screen is up, its cause in the log the dialog shares; the open
        // sheet tells it in its ending instead.
        viewModelScope.launch { snapshotFlow { Exports.job }.drop(1).filterNotNull().collect { j -> if (j.began != ran && j.failed != null && j.ended == null && !exportShown) raise(Trouble(OTHER, j.failed, fault = true, recover = null)) } }
        // The first is this launch's own state, laid once the last run's record is read.
        viewModelScope.launch { snapshotFlow { exporting }.drop(1).collect { keepRecord() } }
        // This model's run, once the process says it ended.
        viewModelScope.launch { snapshotFlow { Exports.job }.collect { j -> if (j != null && !j.running && j.began == ran) landed(j) } }
        viewModelScope.launch {
            val awaited = snapshotFlow {
                waiting?.let { Awaited(it, standIn(it) != null && (laid?.photo == it || !live) && landedOn != it, if (pictures) picture != null else !bare) }
            }
            develop(awaited, android.os.SystemClock::uptimeMillis) { develop = it }
        }
        // The finish read again on each landing, then every 30 s, each second in the last minute.
        viewModelScope.launch { follow(runs, readies, SystemClock::elapsedRealtime) }
        viewModelScope.launch {
            val asked = snapshotFlow {
                when {
                    comparing -> Work.HIDDEN
                    // It is told where its offer stood, on the count of its photos.
                    measuringRoll -> Work.NONE
                    // A restored editor stands drawn before its engine does: its touches wait, and say so.
                    awaited -> Work.UNDER_WAY
                    else -> Work.NONE
                }
            }
            signal(asked, SystemClock::uptimeMillis) { signalling = it }
        }
        viewModelScope.launch {
            // Read lock-free, off the thread the work holds.
            overhear(snapshotFlow { (prepRunning || awaited) to waiting }, { withContext(Dispatchers.Default) { engine?.doing() } }) { doing = it }
        }
        viewModelScope.launch {
            for (id in aims) {
                call(OTHER) { it.press(id) }
                call(OTHER) { it.panel() }?.let { blocks = it }
                photo = call(OTHER) { it.photo() } ?: photo
            }
        }
        // Every aim read in turn, the latest once one ends: a newer one never cuts a read short, so a slide keeps landing.
        viewModelScope.launch { aimed.collect { a -> if (a != null) looked(a) } }
        viewModelScope.launch { for ((id, key) in picks) edited(repicture = false) { it.choose(id, key) }.join() }
        // Notches follow one another on the engine's thread, each one's readout handed to Main without waiting for it,
        // so the next value is sent as soon as the last is laid; the slider alone is read back, the panel on the lift.
        viewModelScope.launch(work) {
            for (slide in slides) {
                val moved = runCatching { slide.lay(core()) }
                val drawn = if (pictures) runCatching { core().render((SHARP / 2).toUInt(), false) }.getOrNull() else null
                viewModelScope.launch(Dispatchers.Main) {
                    moved.onSuccess { c -> if (c != null) blocks = blocks.map { b -> b.copy(controls = b.controls.map { o -> if (o.id() == c.id()) c else o }) } }
                        .onFailure { e -> raise(Trouble(OTHER, reasonOf(e), fault = true, recover = null)) }
                    if (drawn != null) picture = buffers.fill(drawn, picture)
                }
            }
        }
        app.registerComponentCallbacks(trimming)
        // The roll left, on the photo left: drawn from its snapshot before the engine opens it, or opened plainly when no
        // whole snapshot was kept.
        val last = folder
        // A list of rolls kept before the single photos had their own grid holds them as one, with its pile.
        if (prefs.getString("rolls", null)?.split('\n')?.contains(apart) == true) {
            forget(prefs, apart, rolls)
            if (last == apart) prefs.edit().putString("folder", apart).apply()
            viewModelScope.launch(Dispatchers.IO) { coverOf(app, apart).deleteRecursively() }
        }
        // Edits still unwritten as the process ended leave their photo's tile behind it.
        if (prefs.getBoolean("dirty", false)) storedSingle()?.let(singles::changed)
        viewModelScope.launch(Dispatchers.IO) { trimmed(thumbnailFolder(app), THUMBNAILS_KEPT) }
        singles.start(viewModelScope)
        goBack(last)
    }
}

/** Where a held hand puts a value: a slider's place on its track, or the square's point, each from 0 to 1. */
internal sealed interface Slide {
    fun lay(core: Core): Control

    /** The same value where `blocks` has it; none where they hold no such one. */
    fun read(blocks: List<Block>): Slide?

    /** This place moved by as much as `at` lies off `from`. */
    fun by(from: Slide, at: Slide): Slide

    /** Whether `blocks` have the value here; none where they hold no such one. */
    fun stands(blocks: List<Block>): Boolean? = read(blocks)?.let { it == this }

    data class One(val id: String, val at: Float) : Slide {
        override fun lay(core: Core) = core.setSlider(id, at)
        override fun read(blocks: List<Block>) = (blocks.flatMap { it.controls }.firstOrNull { it.id() == id } as? Control.Slider)?.let { One(id, it.position) }
        override fun by(from: Slide, at: Slide) = if (from is One && at is One) One(id, (this.at + at.at - from.at).coerceIn(0f, 1f)) else at
    }

    data class Two(val across: Float, val up: Float) : Slide {
        override fun lay(core: Core) = core.setField(across, up)
        override fun read(blocks: List<Block>) = blocks.flatMap { it.controls }.firstNotNullOfOrNull { it as? Control.Field }?.let { Two(it.across.at, it.up.at) }
        override fun by(from: Slide, at: Slide) = if (from is Two && at is Two) Two((across + at.across - from.across).coerceIn(0f, 1f), (up + at.up - from.up).coerceIn(0f, 1f)) else at
    }
}

/** A value taken at `from` by a hand whose photo has it elsewhere: `start`, read once as its first move is laid. */
private class Carry(val from: Slide) {
    var start: Slide? = null
}

/** A place on its way to the engine: laid only on the photo it is `meant` for, `carry`'s travel alone where it has one. */
private class Slid(private val to: Slide, private val carry: Carry?, private val meant: () -> Boolean) {
    fun lay(core: Core): Control? {
        if (!meant()) return null
        val c = carry ?: return to.lay(core)
        val start = c.start ?: c.from.read(core.panel()).also { c.start = it } ?: return null
        return start.by(c.from, to).lay(core)
    }
}

/** `file` read at the coarsest halving that keeps `least` pixels on its long side: a card holds no hero's cover whole. */
fun decoded(file: File, least: Int): ImageBitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (2 * sample) >= least) sample *= 2
    // Uploaded ahead, so its first frame on screen waits on no texture.
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.apply { prepareToDraw() }?.asImageBitmap()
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
