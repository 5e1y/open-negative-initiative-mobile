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
import android.os.Build
import android.os.StatFs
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt
import uniffi.oni_mobile_ffi.BaseProbe
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import android.view.Surface
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.AndroidUiDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import fr.courtillon.onimobile.ds.DS
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Change
import uniffi.oni_mobile_ffi.Orientation
import fr.courtillon.onimobile.ds.OrientStyle
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Felt
import uniffi.oni_mobile_ffi.View
import uniffi.oni_mobile_ffi.Zoom
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.ExportRecord
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.PrepareStep
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Weights
import uniffi.oni_mobile_ffi.Window

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, FILM, WINDOW, PREPARING, EDITOR }

/** A strip tile's long side in pixels. */
internal const val TILE = 256
/** The side the finale develops the editor's first photo at: the Preparing screen shows it large, then the editor's wait. */
private const val HERO_SIDE = 1024
/** The side the photo renders at when the screen's surface cannot be drawn on and pictures stand in for it. */
private const val SHARP = 2400

/** The rolls the home screen offers again. */
private const val ROLLS_KEPT = 30

/** How long the zoom's tag stays after the view's last change of scale. */
private const val ZOOM_SAID_MS = 1200L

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

/** Where the loupe is asked for: the photo's point, its shown size, the picture to crop when pictures stand in. */
private data class Aim(val press: Int, val fx: Double, val fy: Double, val shown: Size, val source: ImageBitmap?)

/** An export just ended: the photos it wrote, whose marks pop in the strip, told apart by `serial`. */
data class Reward(val photos: List<Int>, val serial: Int)

/** One thread for the engine's calls, on a stack as deep as its own threads' (2 MB): a Java thread gets 1 MB. */
internal fun engineThread(name: String) = Executors.newSingleThreadExecutor { Thread(null, it, name, 16L shl 20) }.asCoroutineDispatcher()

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

/** A picture made a bitmap off the main thread: a large one is megabytes to copy, a frame's time and more. */
private suspend fun Picture.image(): ImageBitmap = withContext(Dispatchers.Default) { bitmap() }

/** A frame Prepare has measured: its photo, its negative as read, and whether it voted for the roll's reference. */
data class Shown(val photo: Int, val negative: ImageBitmap?, val voted: Boolean)

/**
 * A roll just prepared, played before the editor opens on `first`: `frames` the strip's frames in view turning positive
 * (`cascade`, else one crossfade), `partial` a run ended early, `held` reached while away and waiting on a key.
 */
data class Finale(
    val first: Int,
    val measured: Int,
    val total: Int,
    val seconds: Int,
    val partial: Boolean,
    val held: Boolean,
    val cascade: Boolean,
    val frames: List<Int>,
)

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
    /** The estimates' own thread: weighing an export renders a sample, which no edit waits behind. */
    private val scales = engineThread("oni-weigh")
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
    /** Each photo's shape as its tile shows it, its width over its height. */
    val aspects = mutableStateListOf<Float>()
    /** The tiles that could not be drawn, and the quarter turns a tile's picture lags its photo by until it is drawn again. */
    val failed = mutableStateListOf<Int>()
    val lagging = mutableStateMapOf<Int, Int>()
    /** The tiles the strip has shown once, which come at once from then on, and when each landed may first show. */
    val revealed = mutableSetOf<Int>()
    val shownAt = mutableMapOf<Int, Long>()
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
    /** The app come on the screen or left it; a finale left while it plays waits for the person's return. */
    fun inView(on: Boolean) {
        foreground = on
        if (!on) finale?.let { if (!it.held) finale = it.copy(held = true) }
    }

    var busy by mutableStateOf(false)
    var progress by mutableStateOf<Progress?>(null)
    /** Counts of the rolls made ready and the folders refused this run, each felt as it moves (`Moments`). */
    var readied by mutableIntStateOf(0)
        private set
    var refused by mutableIntStateOf(0)
        private set
    /** Counts the film bases a pick read, felt as it moves (`Moments`). */
    var basePicked by mutableIntStateOf(0)
        private set

    var film by mutableStateOf(Film.COLOUR)
    var brands by mutableStateOf(listOf<Brand>())
    var stock by mutableStateOf<String?>(null)
    var flat by mutableStateOf<Int?>(null)
    var shown by mutableStateOf(0)
    var frame by mutableStateOf<ImageBitmap?>(null)
    /** A photo's index and its glimpse: what Prepare kept of it small, in the frame's own geometry, shown until it is read. */
    var glimpse by mutableStateOf<Pair<Int, ImageBitmap>?>(null)
    /** Prepare's frames as they are measured, in that order, each its negative as the measure read it. */
    val measured = mutableStateListOf<Shown>()
    /** The pace those frames land at, which the beam keeps time with. */
    val pace = Pace()
    /** When the running Prepare began, on the clock that never jumps. */
    var prepareBegan by mutableStateOf(0L)
    /** The roll just prepared, played before the editor opens; null otherwise. */
    var finale by mutableStateOf<Finale?>(null)
    /** Whether the app is on the screen (started): a finale reached while away waits for the person. */
    var foreground by mutableStateOf(true)
        private set
    /** The Preparing strip's frames in view, left to right, as it last laid them. */
    var stripSeen: List<Int> = emptyList()
    /** The finale's open in the engine, which its hand-over waits on, and whether its ready moment was felt. */
    private var firstOpen: Deferred<Boolean>? = null
    private var handing: Job? = null
    private var signed = false
    var window by mutableStateOf(Window(0.08, 0.08, 0.84, 0.84))

    var photo by mutableStateOf<Photo?>(null)
    /** The open photo's number in the roll and the roll's count, its flat-field left out (`numbered`). */
    val where: Pair<Int, Int>? get() = photo?.index?.toInt()?.let { i -> roll?.photos?.size?.let { numbered(i, it, flat) } }
    var blocks by mutableStateOf(listOf<Block>())
    /** The photo whose first frame the screen still waits for, its tile standing in for it. */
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
    /** A photo's index and what the phone already held of it as it opened: its tile, else the cover its roll was left on. */
    var standIn by mutableStateOf<Pair<Int, ImageBitmap>?>(null)
    /** The photo the roll just opened was left on, which its cover shows; none once a photo has opened. */
    private var arriving: Int? = null

    /** The cover a roll was opened from, by the photo it shows: it stands in for that photo until its first frame. */
    var coverStandIn by mutableStateOf<Pair<Int, ImageBitmap>?>(null)
    /** The open photo as the screen showed it when the editor was left, and the cover count it was taken at. */
    var lastCover by mutableStateOf<Pair<Int, ImageBitmap>?>(null)
    var coveredAt = 0
    private val landing = Landing()

    /** What stands in for photo `i` until its first frame: the cover it was flown from, else what the phone held of it. */
    fun standIn(i: Int): ImageBitmap? =
        coverStandIn?.takeIf { it.first == i }?.second ?: standIn?.takeIf { it.first == i }?.second ?: tiles[i]

    /** The photo roll `path` was left on, as kept when it was opened. */
    fun leftOn(path: String): Int? = prefs.getInt("photo:$path", -1).takeIf { it >= 0 }

    /** A picture flies to the photo's place: the photo's first frame waits under it until `touchdown`. */
    fun takeOff() {
        landing.flying = true
    }

    fun touchdown() {
        landing.touchdown()?.let { if (waiting == it) arrived(it) }
    }

    /** Photo `i`'s first frame is on the screen: nothing stands in for it any more. */
    private fun arrived(i: Int) {
        waiting = null
        if (coverStandIn?.first == i) coverStandIn = null
    }
    /** The photo on show that its roll never measured, its tile on the stage; the engine keeps the photo left, its donor. */
    var unmeasured by mutableStateOf<Int?>(null)
    /** Whether that photo is being given the roll's preparation, and a count bumped each time one has joined its roll. */
    var measuring by mutableStateOf(false)
        private set
    var joined by mutableIntStateOf(0)
        private set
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
    /** The view's zoom as last told, and whether its tag still says it: awhile after each change, however the screen is laid. */
    var zoom by mutableStateOf<Zoom?>(null)
    var zoomSaid by mutableStateOf(false)
    private var zoomSaying: Job? = null
    /** Where the screen last laid the photo, its stage and its scale, as the engine told it. */
    var displayed by mutableStateOf<Displayed?>(null)
    /** A turn's snapshot covers the photo: the stage takes no gesture, so nothing edits a photo that cannot be seen. */
    var veiled by mutableStateOf(false)
    /** The Settings panel laid over the photo, kept across Prepare so an idle control's way back lands on it. */
    var panelOpen by mutableStateOf(false)
    /** The control a Prepare opened from its idle reason comes back on, and the Prepare step it opened at. */
    var returnTo by mutableStateOf<String?>(null)
    var prepareAt by mutableStateOf<PrepareStep?>(null)
    /** The panel's blocks folded by the hand, remembered by title as the desktop does. */
    var folded by mutableStateOf(prefs.getStringSet("folded", emptySet())!!.toSet())
    /** The surface refused: the photo is shown as pictures the engine renders, zoomed by the view itself. */
    var pictures by mutableStateOf(false)
    var picture by mutableStateOf<ImageBitmap?>(null)
    var before by mutableStateOf<ImageBitmap?>(null)
    var picking by mutableStateOf(false)
    /** The film base's loupe while a finger presses the photo to pick it; null otherwise. */
    var loupe by mutableStateOf<Loupe?>(null)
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
    val exportProgress: Progress? get() = exportJob?.takeIf { it.running }?.progress
    /** The photos the export writes, in order, and its end: what it wrote and where. */
    val exportNames: List<String> get() = exportJob?.names ?: emptyList()
    val exported: Exported? get() = exportJob?.ended
    /** Whether the export sheet lies open on the editor. */
    var exportShown by mutableStateOf(false)
    /** What an export would weigh in each format, the whole roll's under true, the open photo's under false. */
    var weights by mutableStateOf<Map<Boolean, Weights>>(emptyMap())
    /** The room left where the roll lies, in bytes, as the export sheet last opened; none if the system would not say. */
    var free by mutableStateOf<Long?>(null)
    private var weighing: Job? = null
    /** The JPEG copies made of the TIFFs being shared, and of how many; none while no share is readied. */
    var copying by mutableStateOf<Pair<Int, Int>?>(null)
    /** Why the open roll's folder takes no write, the system's own words; none while it takes one. */
    var readOnly by mutableStateOf<String?>(null)
    /** The read-only roll's card: laid the first time such a roll opens, again from its pill. */
    var readOnlyCard by mutableStateOf(false)
    /** Whether a read-only roll was changed since it opened, which its pill marks once. */
    var changedReadOnly by mutableStateOf(false)
        private set
    /** A passing fact the editor says awhile, by its string. */
    var notice by mutableStateOf<Int?>(null)

    private val slides = Channel<Pair<String, Float>>(Channel.CONFLATED)
    /** The key a finger's detent lights under a held hand: the latest pressed, one in flight. */
    private val aims = Channel<String>(Channel.CONFLATED)

    init {
        lastEnded(app)?.let { said = it }
        Engines.core?.let { listen(it) }
        // What an export refused is said on whichever screen is up, its cause in the log the dialog shares; the open
        // sheet tells it in its ending instead.
        viewModelScope.launch { snapshotFlow { Exports.job?.failed }.drop(1).filterNotNull().collect { if (!exportShown) said = it } }
        // This model's run, once the process says it ended.
        viewModelScope.launch { snapshotFlow { Exports.job }.collect { j -> if (j != null && !j.running && j.began == ran) landed(j) } }
        viewModelScope.launch {
            val awaited = snapshotFlow {
                waiting?.let { Awaited(it, standIn(it) != null && laid?.photo == it, if (pictures) picture != null else !bare) }
            }
            develop(awaited, android.os.SystemClock::uptimeMillis) { develop = it }
        }
        viewModelScope.launch {
            for (id in aims) {
                call { it.press(id) }
                call { it.panel() }?.let { blocks = it }
                photo = call { it.photo() } ?: photo
            }
        }
        // Every aim read in turn, the latest once one ends: a newer one never cuts a read short, so a slide keeps landing.
        viewModelScope.launch { aimed.collect { a -> if (a != null) looked(a) } }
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
            viewModelScope.launch(Dispatchers.Main) { if (waiting == photo.toInt() && landing.landed(photo.toInt())) arrived(photo.toInt()) }
        }

        override fun presented(width: UInt, height: UInt) {
            viewModelScope.launch(Dispatchers.Main) { presented = IntSize(width.toInt(), height.toInt()) }
            viewModelScope.launch(Dispatchers.Main) { bare = false }
        }

        override fun displayed(at: Displayed) {
            viewModelScope.launch(Dispatchers.Main) { this@RollModel.displayed = at }
        }

        override fun refused(reason: String) {
            viewModelScope.launch(Dispatchers.Main) {
                if (reason.contains("surface") && !pictures) {
                    pictures = true
                    waiting = null
                    handoff = null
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
        surfaced(width, height)
        val e = engine ?: return
        // A Compare held on the last surface ends with it: a split's seam counts that surface's pixels.
        if (comparing) compare(false)
        // A surface laid over a photo already open draws it anew: its tile stands in until that first frame lands.
        if (!pictures) photo?.let { waiting = it.index.toInt() }
        runCatching { e.attach(Native.window(surface).toULong(), width.toUInt(), height.toUInt()) }.onFailure {
            said = (it as? OniException.Failed)?.reason ?: it.message
            pictures = true
            waiting = null
            handoff = null
            redraw()
        }
        // A new surface shows nothing yet, and lays the photo anew: what stands in for it lies there at once.
        bare = true
        if (!pictures) photo?.let { laid = Laid(it.index.toInt(), e.displayed()) }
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

    /** The photo drawn on the surface, or as pictures where a phone's surface misbehaves. */
    fun togglePictures() {
        pictures = !pictures
        handoff = null
        // Pictures never land on the surface, so no first frame is left to wait for.
        if (pictures) waiting = null
        picture = null
        before = null
        redraw()
    }

    /** The open photo rendered again as a picture, when pictures stand in for the surface. */
    private fun redraw() {
        if (!pictures) return
        // The picture is the frame awaited here: the wait lifts as it lands, and as it fails.
        val index = photo?.index?.toInt()
        waiting = index
        viewModelScope.launch {
            picture = call { it.render(SHARP.toUInt(), false) }?.image()
            // Under a flight the picture waits for touchdown, as a surface's first frame does.
            if (waiting == index) if (index == null) waiting = null else if (landing.landed(index)) arrived(index)
        }
    }

    /** Roll `path`'s photo count and prepared count, as it was left. */
    fun meta(path: String): Pair<Int, Int>? = metaOf(prefs, path)

    /** A count bumped as a roll's cover is written, which the home screen reads again. */
    var covered by mutableStateOf(0)

    /** Home's covers for this session, never saved: the rolls whose covers have developed in, their tray, each cover's light. */
    val developed = mutableSetOf<String>()
    val tray = fr.courtillon.onimobile.ui.Tray()
    val lights = fr.courtillon.onimobile.ui.Lights(viewModelScope)

    /** One cover written at a time: the home screen's and the one kept as the app leaves the screen meet otherwise. */
    private val covering = Mutex()

    /** The open roll's photo count and prepared count, kept for its cover. */
    private fun keepMeta() {
        val path = folder ?: return
        val r = roll ?: return
        val count = r.photos.indices.count { it != flat }
        val ready = r.prepared.withIndex().count { (i, p) -> p && i != flat }
        prefs.edit().putString("meta:$path", "$count;$ready").putBoolean("readonly:$path", readOnly != null).apply()
    }

    /** Whether roll `path` was read-only as it was left, which its cover says. */
    fun locked(path: String): Boolean = prefs.getBoolean("readonly:$path", false)

    /** The read-only roll's card read and closed: it is not laid again unless its pill asks. */
    fun readOnlyTold() {
        readOnlyCard = false
        folder?.let { prefs.edit().putBoolean("readonly_told:$it", true).apply() }
    }

    /**
     * Back on the screen: a folder that refused writes is tried again, and the edits held meanwhile written once it
     * takes one. Nothing is said while it still refuses, which the pill already says.
     */
    fun heal() = viewModelScope.launch {
        val path = folder ?: return@launch
        if (readOnly == null || engine == null || exporting || step == Step.PREPARING) return@launch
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
        prefs.edit().putBoolean("readonly:$path", false).remove("readonly_told:$path").apply()
        if (step == Step.EDITOR) notice = fr.courtillon.onimobile.R.string.writing_restored
    }

    /** Roll `path`'s last export and the photos changed since, as it was left. */
    fun exportedRecord(path: String): Pair<Long, Int>? = exportedOf(prefs, path)

    /** The open roll's export record kept for its cover, read from the engine on its thread; none once it is gone. */
    private suspend fun keepExported(path: String) {
        val read = withContext(work) { runCatching { core().exportRecord() } }
        val record: ExportRecord? = read.getOrElse { return }
        prefs.edit().apply {
            if (record == null) remove("exported:$path") else putString("exported:$path", "${record.atMs};${record.changed}")
        }.apply()
    }

    /** Each photo's mark read again, on the strip's thread, which a tile holds only briefly. */
    private suspend fun readMarks() {
        call(strip) { it.frames() }?.let { marks = it }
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
        // A read-only roll's refusal is its known state, said by its pill: no fault.
        if (engine != null) {
            call { it.flush() }?.let { if (readOnly == null) said = it }
            if (step != Step.HOME) folder?.let { keepExported(it) }
        }
    }

    /** The surface let go before it is destroyed. */
    fun detach() {
        presented = null
        bare = true
        engine?.detach()
        // Where the photo lay was this surface's: the next one tells its own.
        displayed = null
    }

    /** A pinch and a drag on the photo, in screen pixels, and what the engine says the hand felt of it. */
    fun gesture(zoom: Float, x: Float, y: Float, dx: Float, dy: Float): Felt? {
        val e = engine ?: return null
        val felt = e.gesture(zoom.toDouble(), x.toDouble(), y.toDouble(), dx.toDouble(), dy.toDouble())
        if (zoom != 1f) told(e)
        return felt
    }

    /** The view shown, the lawful one it comes to rest at, and where it lays the photo now: the engine holds them. */
    fun view(): View? = engine?.view()

    fun rest(): View? = engine?.rest()

    fun laid(): Displayed? = engine?.displayed()

    /** The view set whole, frame by frame; `held` by a spring, it may pass where a hand's pull reaches. */
    fun setView(scale: Double?, cx: Double, cy: Double, held: Boolean) {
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
    var opening = 0
        private set

    private fun told(e: Core) {
        zoom = e.zoom()
        zoomSaid = true
        zoomSaying?.cancel()
        zoomSaying = viewModelScope.launch {
            delay(ZOOM_SAID_MS)
            zoomSaid = false
        }
    }

    /** The parameter a sideways drag on the photo turns, kept from one run to the next. */
    var dial by mutableStateOf(dialOf(prefs.getString("dial", null)))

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

    /** The view at rest rendered sharp; the scale a spring brought it to is said, one left as it was is not said twice. */
    fun settle() {
        val e = engine ?: return
        e.settle()
        if (e.zoom() != zoom) told(e)
    }

    fun toggleZoom(x: Float, y: Float) {
        val e = engine ?: return
        e.toggleZoom(x.toDouble(), y.toDouble())
        told(e)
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
        aimed.value = Aim(presses, fx, fy, shown, source)
    }

    /** The finger lifted: the base picked where the loupe stood when `commit`, else nothing; the loupe leaves either way. */
    fun loupeLift(commit: Boolean) {
        val l = loupe ?: return
        aimed.value = null
        if (l.leaving) return
        val gone = l.copy(leaving = true, committed = commit)
        loupe = gone
        if (commit) pickAt(l.fx, l.fy)
        viewModelScope.launch {
            delay(DS.LoupeStyle.outMs.toLong())
            if (loupe === gone) loupe = null
        }
    }

    /** What the loupe shows at `a` and what a pick there reads, laid on it unless another press or a lift came since. */
    private suspend fun looked(a: Aim) {
        val side = (DS.LoupeStyle.diameter.value * getApplication<Application>().resources.displayMetrics.density).roundToInt()
        val e = engine ?: return
        val (picture, probe) = withContext(work) {
            val p = a.source?.let { cropped(it, a, side) }
                ?: runCatching { e.loupe(a.fx, a.fy, DS.LoupeStyle.magnify.toDouble(), side.toUInt()) }.getOrNull()?.bitmap()
            p to runCatching { e.probeBase(a.fx, a.fy) }.getOrNull()
        }
        val l = loupe ?: return
        if (l.press != a.press || l.leaving) return
        // A picture that failed leaves the last one where it was read, never under another point.
        val seen = if (picture != null) Offset(a.fx.toFloat(), a.fy.toFloat()) else l.seen
        loupe = l.copy(picture = picture ?: l.picture, seen = seen, probe = probe)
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

    /** Where each roll's folder stands, as last looked at; a roll not looked at yet is taken for there. */
    var presence by mutableStateOf(mapOf<String, Presence>())
    private var looking: Job? = null

    /** Every roll's folder looked at again, off the main thread: a card back in or taken out, a folder moved. */
    fun look() {
        val paths = rolls
        looking?.cancel()
        looking = viewModelScope.launch {
            presence = withContext(Dispatchers.IO) {
                val mounted = mountedRoots(getApplication())
                paths.associateWith { path -> presenceOf(path, { File(it).isDirectory }, mounted) }
            }
        }
    }

    /** The roll just taken off the home screen, still listed until its removal is kept or undone. */
    var removed by mutableStateOf<String?>(null)
        private set

    /** Roll `path` leaves the home screen with nothing asked; a removal still waiting is kept first. */
    fun remove(path: String) {
        keepRemoval()
        if (path in rolls) removed = path
    }

    /** The roll taken off comes back where it stood. */
    fun undoRemove() {
        removed = null
    }

    /** The waiting removal kept: the roll forgotten with all the phone held of it; its folder and sidecars are never touched. */
    fun keepRemoval() {
        val path = removed ?: return
        removed = null
        rolls = rolls - path
        if (folder == path) {
            folder = null
            // The roll forgotten is no longer the one open.
            roll = null
            photo = null
            tiles.clear()
            generation++
        }
        forget(prefs, path, rolls)
        val cover = coverOf(getApplication(), path)
        viewModelScope.launch(Dispatchers.IO) { cover.deleteRecursively() }
    }

    /** Whether folder `new` holds too few of roll `old`'s photos to be taken for it without asking. */
    suspend fun unlike(old: String, new: String): Boolean = withContext(Dispatchers.IO) { likeness(namesOf(prefs, old), File(new).list()) < LIKE }

    /** Roll `old` found again in folder `new`: once it opens there, its place, what was kept of it and its cover follow it. */
    fun relink(old: String, new: String) = openRoll(new, was = old)

    /** Roll `path` opened; to its first step again where `prepare`; `was` is the folder it was known at, when found elsewhere. */
    fun openRoll(path: String, prepare: Boolean = false, was: String? = null) = launchBusy {
        keepRemoval()
        // No first frame is coming for the photo left: a tile asked from now waits for none.
        waiting = null
        displayed = null
        val r = call { it.openRoll(path) } ?: return@launchBusy
        if (r.photos.isEmpty()) {
            refused++
            tell(getApplication<Application>().getString(fr.courtillon.onimobile.R.string.no_photo))
            return@launchBusy
        }
        // The system's own words go to the log; the roll says it by its pill and, the first time, by its card.
        r.refusal?.let { appendLog(getApplication(), "roll unwritable: $it") }
        readOnly = r.refusal
        readOnlyCard = tellsReadOnly(r.refusal, prefs.getBoolean("readonly_told:$path", false))
        changedReadOnly = false
        notice = null
        // A roll found again keeps its place, what was kept of it and its cover under its new folder.
        if (was != null && was != path && was in rolls) {
            rolls = rehomed(rolls, was, path)
            rehome(prefs, was, path, rolls)
            withContext(Dispatchers.IO) { recover(coverOf(getApplication(), was), coverOf(getApplication(), path)) }
            covered++
        }
        folder = path
        rolls = (listOf(path) + rolls.filter { it != path }).take(ROLLS_KEPT)
        // Its photos' names are kept: a folder picked for it later is told from another roll's by them.
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).putString("names:$path", r.photos.joinToString("\n"))
            .putBoolean("readonly:$path", r.refusal != null).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its weights, its export's end.
        finale = null
        tiles.clear()
        generation++
        undeveloped()
        unweigh(all = true)
        ending = null
        reward = null
        marks = List(r.photos.size) { UNMARKED }
        jpeg = prefs.getString("format:$path", null) != "tiff"
        picture = null
        before = null
        frame = null
        glimpse = null
        measured.clear()
        roll = r
        photo = null
        // Each frame's shape from its file's header, before the strip lays a tile: no pixel is read for it.
        val sizes = quiet { it.frameSizes() }
        unread.clear()
        unread.addAll(r.photos.indices.filter { sizes?.getOrNull(it) == null })
        aspects.clear()
        aspects.addAll(r.photos.indices.map { aspectOf(sizes?.getOrNull(it)) })
        unmeasured = null
        flat = r.photos.indexOfFirst { it.lowercase().contains("flat") }.takeIf { it >= 0 }
        val last = prefs.getInt("photo:$path", -1).takeIf { it in r.photos.indices && r.prepared[it] && it != flat }
        val ready = last ?: r.prepared.withIndex().firstOrNull { (i, p) -> p && i != flat }?.index
        arriving = last
        readMarks()
        // Busy until the photo is open: the home screen's progress runs on to the editor.
        if (ready == null || prepare) startPrepare() else open(ready).join()
    }

    private fun firstPhoto(): Int = roll?.photos?.indices?.firstOrNull { it != flat } ?: 0

    /**
     * Prepare's first step, for a roll never prepared or prepared again: a wrong stock or window is never for good. `at`
     * opens it at the step that brings an idle control in, `back` the control the panel comes back on once it ends.
     */
    fun startPrepare(at: PrepareStep? = null, back: String? = null): Job {
        prepareAt = at
        returnTo = back
        // Opened for no control, the editor comes back as it always did, its panel closed.
        if (back == null) panelOpen = false
        return launchBusy {
            // The engine counts one long step at a time: a Prepare waits for the export under way, of any roll.
            if (Exports.running) {
                tell(getApplication<Application>().getString(fr.courtillon.onimobile.R.string.prepare_waits))
                return@launchBusy
            }
            exportShown = false
            framing?.cancel()
            // A roll prepared before starts again from its own film and stock.
            roll?.film?.let { film = it }
            brands = call { it.stocks(film) } ?: listOf()
            stock = roll?.stock?.takeIf { key -> brands.any { b -> b.stocks.any { it.key == key } } } ?: call { it.defaultStock(film) }
            step = Step.FILM
            if (at == PrepareStep.WINDOW) toWindowNow()
        }
    }

    /** The editor shown again, its panel open on the control a Prepare was opened for, that control's block unfolded. */
    private fun toEditor() {
        step = Step.EDITOR
        prepareAt = null
        val id = returnTo ?: return
        panelOpen = true
        blocks.firstOrNull { b -> b.controls.any { it.id() == id } }?.name?.let { if (it in folded) fold(it) }
    }

    /** Back from the window to the film's step, the stock chosen there kept. */
    fun backToFilm() {
        framing?.cancel()
        step = Step.FILM
    }

    /** Back from the film's step: to the photo still open, else home. */
    fun leaveFilm() {
        if (photo != null) toEditor() else home()
    }

    fun chooseFilm(f: Film) = launchBusy {
        film = f
        brands = call { it.stocks(f) } ?: listOf()
        stock = call { it.defaultStock(f) }
    }

    fun toWindow() = launchBusy { toWindowNow() }

    private suspend fun toWindowNow() {
        call { it.setFlat(flat?.toUInt()) } ?: return
        shown = firstPhoto()
        step = Step.WINDOW
        // A frame kept from an earlier visit may be another film's or flat-field's reading.
        frame = null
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

    /**
     * The shown frame read on the engine's thread, its glimpse asked beside it on the strip's, which never waits behind
     * that reading; the frame before stays until either answers, and what lands for a frame walked past is dropped.
     */
    private suspend fun loadFrame() = coroutineScope {
        val asked = shown
        val reading = async { call { it.preparePicture(asked.toUInt(), film, 1600u) }?.image() }
        val small = call(strip) { it.prepareGlimpse(asked.toUInt(), film) }?.image()
        // A frame read already needs no glimpse; one still awaited leaves the screen to it, or to a skeleton.
        if (!reading.isCompleted) {
            glimpseFor(asked, shown, small)?.let { glimpse = it }
            if (asked == shown) frame = null
        }
        val read = reading.await()
        if (asked == shown) frame = read
    }

    /** A stop asked of the Prepare under way, and whether the engine has begun it, which then hears it. */
    private var stopAsked = false
    private var begun = false
    /** The Prepare asked to write the roll from the frames it has read so far. */
    private var commitAsked = false

    /** The engine's step seen begun: until then its counts are the last step's, and a stop would be cleared by it. */
    private fun seen(p: Progress?): Boolean {
        if (!begun && p?.running == true) {
            begun = true
            if (stopAsked) engine?.stop()
            if (commitAsked) engine?.commit()
        }
        return begun
    }

    fun prepare() = viewModelScope.launch {
        val chosen = stock ?: return@launch
        stopAsked = false
        commitAsked = false
        begun = false
        finale = null
        measured.clear()
        pace.reset()
        prepareBegan = SystemClock.elapsedRealtime()
        step = Step.PREPARING
        val watch = launch {
            while (isActive) {
                // The count is read lock-free, off the strip's thread, which a tile holds on the engine.
                val p = withContext(Dispatchers.Default) { engine?.progress() }
                if (seen(p)) {
                    progress = p
                    readMeasured()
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
        val seconds = ((SystemClock.elapsedRealtime() - prepareBegan) / 1000).toInt()
        // The last frames measured before the run ended, which the watch may not have read.
        readMeasured()
        finish(path, seconds, partial = commitAsked)
    }

    /** The frames measured since the last read, each with its negative. */
    private suspend fun readMeasured() {
        val since = measured.size.toUInt()
        val fresh = withContext(Dispatchers.Default) { engine?.measured(since)?.map { Shown(it.photo.toInt(), it.negative?.bitmap(), it.voted) } }
        if (!fresh.isNullOrEmpty()) pace.landed(SystemClock.elapsedRealtime(), fresh.size)
        if (!fresh.isNullOrEmpty()) measured.addAll(fresh)
    }

    /**
     * The roll read again as prepared, then its finale: the positives of the photo the editor opens on and of the strip's
     * frames in view asked on both engine threads, the finale played once they are in or the wait is over, the photo
     * opened in the engine meanwhile.
     */
    private suspend fun finish(path: String, seconds: Int, partial: Boolean) {
        call { it.openRoll(path) }?.let {
            roll = it
            readOnly = it.refusal
        }
        readMarks()
        tiles.clear()
        generation++
        undeveloped()
        val g = generation
        // The first photo the roll holds prepared: a frame left unmeasured would open on its plain inversion.
        val first = roll?.prepared?.withIndex()?.firstOrNull { (i, p) -> p && i != flat }?.index ?: firstPhoto()
        val landed = measured.map { it.photo }.toSet()
        val frames = stripSeen.filter { it in landed && it != flat }
        val began = SystemClock.elapsedRealtime()
        // Asked on the model's scope, not the wait's: a positive late for the finale still lands in the editor's strip.
        val hero = viewModelScope.launch {
            call { it.thumbnail(first.toUInt(), HERO_SIDE.toUInt()) }?.image()?.let { if (g == generation) tiles[first] = it }
        }
        val seen = viewModelScope.launch {
            for (i in frames.filter { it != first }) {
                call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image()?.let { if (g == generation) tiles[i] = it }
            }
        }
        firstOpen = viewModelScope.async { openInEngine(first).also { if (it) readPanel() } }
        val cascade = withTimeoutOrNull(DS.FinaleStyle.waitMs) { joinAll(hero, seen) } != null
        appendLog(getApplication(), "finale: ${frames.size + 1} positives ${if (cascade) "in" else "not all in"} ${SystemClock.elapsedRealtime() - began} ms")
        if (g != generation) return
        val total = roll?.photos?.indices?.count { it != flat } ?: measured.size
        signed = false
        handing = null
        finale = Finale(first, measured.size.coerceAtMost(total), total, seconds, partial = partial, held = !foreground, cascade = cascade, frames = frames)
    }

    /** The finale's ready moment, felt once: the roll's signature as its positives settle, or as it is handed over. */
    fun ready() {
        if (signed || finale == null) return
        signed = true
        readied++
    }

    /** The editor takes the roll from the finale, once its photo is open in the engine; a refused open leaves it. */
    fun handOver() {
        if (finale == null || handing != null) return
        handing = viewModelScope.launch {
            ready()
            val opened = firstOpen?.await() == true
            firstOpen = null
            finale = null
            handing = null
            if (!opened) {
                // A refused open leaves no photo behind it: the progress screen is not the place to stay.
                if (photo != null) toEditor() else step = Step.HOME
                return@launch
            }
            toEditor()
            redraw()
        }
    }

    fun stop() {
        stopAsked = true
        if (begun) engine?.stop()
    }

    /** The Prepare under way written now from the frames it has read, the rest taking their reference. */
    fun commit() {
        commitAsked = true
        if (begun) engine?.commit()
    }

    fun open(index: Int) = viewModelScope.launch {
        closeOffer()
        val left = photo?.index?.toInt()
        picking = false
        comparing = false
        // A photo never measured is shown as it stands, the engine not asked: its key in the editor measures it.
        if (roll?.prepared?.getOrNull(index) == false && index != flat) {
            unmeasured = index
            if (step == Step.PREPARING) step = Step.EDITOR
            return@launch
        }
        unmeasured = null
        opening++
        // Its first frame is awaited, a picture's as the surface's; where it will lie is not known until it opens.
        waiting = index
        laid = null
        displayed = null
        lastCover = null
        if (coverStandIn?.first != index) coverStandIn = null
        val kept = arriving
        arriving = null
        val path = folder
        standIn = null
        // Found beside the open, never ahead of it; one found for a photo no longer awaited is dropped.
        launch {
            val found = standInOf(index, tiles[index], kept) { path?.let { coverPicture(File(coverOf(getApplication(), it), "0.jpg"), longSide(getApplication())) } }
            if (found != null && waiting == index) standIn = index to found
        }
        if (!openInEngine(index)) {
            waiting = null
            // A refused open leaves no photo behind it: the progress screen is not the place to stay.
            if (step == Step.PREPARING) step = if (photo != null) Step.EDITOR else Step.HOME
            return@launch
        }
        if (step == Step.PREPARING) readied++
        step = Step.EDITOR
        readPanel()
        redraw()
        if (left != null && left != index) tile(left, true)
    }

    /** Photo `index` opened in the engine, the screen left as it is; false where it was refused. */
    private suspend fun openInEngine(index: Int): Boolean {
        picking = false
        // The engine lays a photo opened whole, neither compared nor split.
        comparing = false
        blend = 0f
        splitAt = null
        peeking = null
        zoom = null
        val p = call { it.openPhoto(index.toUInt()) } ?: return false
        photo = p
        unweigh()
        // The loupe the engine kept from the frame left is said as this one lands; a fitted view says nothing.
        engine?.let { e -> e.zoom().let { if (it.fitted) zoom = it else told(e) } }
        laid = Laid(index, engine?.displayed())
        prefs.edit().putInt("photo:$folder", index).apply()
        return true
    }

    /** The open photo's panel read, its last pictures dropped. */
    private suspend fun readPanel() {
        blocks = call { it.panel() } ?: listOf()
        before = null
    }

    /**
     * The unmeasured photo on show joins its roll: the engine lays the roll's preparation on it and opens it, outside
     * its undo, and its tile is drawn again as it now stands.
     */
    fun measure() = viewModelScope.launch {
        val i = unmeasured ?: return@launch
        if (measuring) return@launch
        val left = photo?.index?.toInt()
        measuring = true
        // As an open does: its first frame is awaited, a picture's as the surface's.
        waiting = i
        laid = null
        val p = try { call { it.measurePhoto(i.toUInt()) } } finally { measuring = false }
        if (p == null) {
            waiting = null
            return@launch
        }
        photo = p
        laid = Laid(i, engine?.displayed())
        roll = roll?.let { r -> r.copy(prepared = r.prepared.mapIndexed { k, was -> was || k == i }) }
        unmeasured = null
        prefs.edit().putInt("photo:$folder", i).apply()
        joined++
        blocks = call { it.panel() } ?: listOf()
        picture = null
        before = null
        redraw()
        tile(i, true)
        if (left != null && left != i) tile(left, true)
    }

    /** Tile `i` of the strip, drawn before any other once the open photo has landed; again when `fresh` says its photo changed. */
    fun tile(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i)) return
        if (i !in asked) asked.add(0, i)
        develop()
    }

    /** `f` on the strip's thread, a refusal answering none without a word: the tile it was for says so itself. */
    private suspend fun <T> quiet(f: (Core) -> T): T? = withContext(strip) { runCatching { f(core()) }.getOrNull() }

    /** The tiles asked first, the frame in the strip's gate and the tiles in sight, and the frames whose shape no header gave. */
    private val asked = mutableStateListOf<Int>()
    private var wanted by mutableStateOf(0 to IntRange.EMPTY)
    private val unread = mutableSetOf<Int>()
    /** The one worker drawing the roll's tiles, and when the last one landed. */
    private var developing: Job? = null
    private var landedAt: Long? = null

    /** The frame in the strip's gate and the tiles in sight: the tiles are drawn outward from it, those in sight first. */
    fun want(gate: Int, seen: IntRange = gate - 2..gate + 2) {
        wanted = gate to seen
        develop()
    }

    /** What the strip kept of the tiles just cleared goes with them, their worker too. */
    private fun undeveloped() {
        developing?.cancel()
        developing = null
        failed.clear()
        lagging.clear()
        revealed.clear()
        shownAt.clear()
        asked.clear()
        landedAt = null
    }

    /** The worker started, if none draws this roll's tiles. */
    private fun develop() {
        if (developing?.isActive == true) return
        val g = generation
        developing = viewModelScope.launch {
            while (isActive) {
                // One tile at a time, chosen as it starts: a gate moved while one is drawn changes the next, never this one.
                val i = snapshotFlow { nextWanted() }.first { it != null } ?: return@launch
                // Only under the editor, once its photo has landed: a tile drawn then takes nothing from either.
                snapshotFlow { waiting == null && step == Step.EDITOR }.first { it }
                asked.remove(i)
                val lag = lagging[i]
                val tile = quiet { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image()
                if (g != generation) return@launch
                // A photo turned while its tile was drawn is asked again: this picture may be either side of the turn.
                if (tile == null) { if (i !in failed) failed.add(i) } else if (lagging[i] == lag) landed(i, tile)
            }
        }
    }

    private fun nextWanted(): Int? {
        val count = roll?.photos?.size ?: return null
        val (gate, seen) = wanted
        return asked.firstOrNull() ?: nextTile(count, gate, seen) { tiles.containsKey(it) || it in failed }
    }

    /** Tile `i` drawn: shown in its turn among those landing with it, its shape its own where no header gave one. */
    private fun landed(i: Int, tile: ImageBitmap) {
        val now = SystemClock.uptimeMillis()
        if (!tiles.containsKey(i)) shownAt[i] = revealAt(now, landedAt, shownAt.values.maxOrNull())
        landedAt = now
        if (unread.remove(i) && i in aspects.indices && tile.height > 0) aspects[i] = tile.width.toFloat() / tile.height
        failed.remove(i)
        lagging.remove(i)
        tiles[i] = tile
    }

    /** The open photo's tile taken from what the screen shows of it, with no render asked. */
    fun retile(i: Int, tile: ImageBitmap) {
        if (photo?.index?.toInt() != i) return
        failed.remove(i)
        lagging.remove(i)
        tiles[i] = tile
    }

    /** The open photo turned or mirrored: its tile's shape at once, its old picture turned with it until the new one lands. */
    private fun turned(core: Core, quarters: Int) {
        val i = photo?.index?.toInt() ?: return
        val shape = runCatching { core.extent() }.getOrNull()
        viewModelScope.launch(Dispatchers.Main) {
            if (shape != null && i in aspects.indices) aspects[i] = aspectOf(shape)
            if (quarters != 0 && tiles.containsKey(i)) lagging[i] = (lagging[i] ?: 0) + quarters
            tile(i, true)
        }
    }

    /** Tile `i` drawn on the caller's own scope, so a cell scrolled away before its turn drops its tile; the old one shown until then. */
    suspend fun load(i: Int, fresh: Boolean = false) {
        if (!fresh && tiles.containsKey(i)) return
        snapshotFlow { waiting }.first { it == null }
        val g = generation
        val tile = call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return
        if (g == generation) tiles[i] = tile
    }

    private fun edited(keep: Boolean = false, f: (Core) -> Unit) = viewModelScope.launch {
        changed()
        // Any other edit closes the roll's offer, so its Undo never takes back a later step.
        if (!keep) closeOffer()
        before = null
        unweigh()
        blocks = call { f(it); it.panel() } ?: return@launch
        photo = call { it.photo() } ?: photo
        // The base is no longer asked once skipped or undone: no pick is left armed to swallow a tap.
        if (photo?.awaitingBase != true) picking = false
        redraw()
        readMarks()
    }

    fun slide(id: String, at: Float) {
        changed()
        closeOffer()
        slides.trySend(id to at)
    }

    /** A change made to a roll that keeps none: seen once by its pill. */
    private fun changed() {
        if (readOnly != null) changedReadOnly = true
    }

    fun grab() = viewModelScope.launch { call { it.beginGesture() } }

    /** Key `id` pressed under the held hand, its photo shown at once; a detent crossed while one reads replaces it. */
    fun aim(id: String) {
        changed()
        closeOffer()
        aims.trySend(id)
    }

    /** The last step a lifted hand ended, done once its photo is the one shown. */
    var releasing: Job? = null
        private set

    /** The value or key still waiting lands before the step ends, never after it as a step of its own; done once it lands. */
    fun release(): Job {
        val last = slides.tryReceive().getOrNull()
        val key = aims.tryReceive().getOrNull()
        return edited {
            if (last != null) it.setSlider(last.first, last.second)
            // A key that finds nothing to read still lets the hand go.
            if (key != null) runCatching { it.press(key) }.onFailure { e -> said = (e as? OniException.Failed)?.reason ?: e.message }
            it.endGesture()
        }.also { releasing = it }
    }

    /** The interface covers the surface's edges by `bands`: the photo is laid in what they leave, sharp once `settled`. */
    fun inset(bands: Bands, settled: Boolean) {
        engine?.inset(bands, settled)
    }

    /** Control `id` back on its rest, a held gesture let go with it: one step, done once it lands. */
    fun rest(id: String): Job {
        // A value still on its way would land after the rest, as a step of its own.
        slides.tryReceive()
        return edited { it.restControl(id) }
    }

    fun choose(id: String, key: String?) = edited { it.choose(id, key) }

    fun switch(id: String, on: Boolean) = edited { it.switch(id, on) }

    fun press(id: String) = launchBusy { edited { it.press(id) }.join() }

    // Undone or redone, never under a held Before of one control: the step would land under the photo without it.
    fun undo() { if (peeking == null) edited { it.undo() } }

    fun redo() { if (peeking == null) edited { it.redo() } }

    fun reset() = edited { it.reset() }

    fun rotate(quarters: Int) = turn { it.rotate(quarters); turned(it, quarters) }

    /** A burst of turns begun: every turn until it ends is one undo step, none if it ends where it began. */
    fun turnBegan() = grab()

    fun turnEnded() = edited { it.endGesture() }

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
        edited(keep = true, f).join()
        offerSoon()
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
        val taken = offer?.takeIf { it.pending } ?: return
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
            offer = taken.copy(turned = turned.toInt(), serial = ++offers)
            retile(by, besides())
        }
    }

    /** The roll's turn taken back from its notice: the engine's one step undone, every photo with it. */
    fun unorient() {
        val done = offer?.takeIf { it.turned != null && it.undone == null } ?: return
        if (busy) return
        launchBusy {
            var took = listOf<Change>()
            edited(keep = true) { took = it.undo() }.join()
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

    /** The roll's tiles drawn again after its turn `by`, the nearest the open photo first; `old` those the wave turns. */
    private fun retile(by: Turn?, old: Map<Int, ImageBitmap>) {
        val serial = ++waves
        wave = Wave(serial, by, old)
        val open = photo?.index?.toInt() ?: 0
        val g = generation
        for (i in besides().keys.sortedBy { kotlin.math.abs(it - open) }) viewModelScope.launch {
            val tile = call(strip) { it.thumbnail(i.toUInt(), TILE.toUInt()) }?.image() ?: return@launch
            // A tile drawn for a turn since taken back is dropped: the later one draws it as it stands.
            if (g == generation && serial == waves) tiles[i] = tile
        }
    }

    fun skipBase() = edited { it.skipBase() }

    fun pickAt(x: Double, y: Double) {
        picking = false
        launchBusy {
            edited { it.pickBase(x, y) }.join()
            if (photo?.awaitingBase == false) basePicked++
        }
    }

    /** Before held over the photo whole, or let go at once; either ends a split. */
    fun compare(on: Boolean) {
        comparing = on
        if (splitAt != null) split(null, 0f)
        fade(if (on) 1f else 0f)
        if (pictures && on && before == null) viewModelScope.launch { before = call { it.render(SHARP.toUInt(), true) }?.image() }
    }

    /** Before laid over the photo by `t`, 0 to 1, frame by frame as a split is let go. */
    fun fade(t: Float) {
        blend = t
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
                if (blend > 0f) animate(blend, 0f, animationSpec = tween((DS.Motion.peekOutMs * blend).toInt(), easing = LinearEasing)) { v, _ -> without(v) }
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
            animate(0f, 1f, animationSpec = tween(DS.Motion.peekInMs, easing = LinearEasing)) { v, _ -> if (mine == peeks) without(v) }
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
    fun readyExport() = viewModelScope.launch(Dispatchers.IO) { engine?.readyExport() }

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
            free = withContext(Dispatchers.IO) { runCatching { StatFs(path).availableBytes }.getOrNull() }
            val all = r.photos.indices.filter { it != flat }.map { it.toUInt() }
            for ((scope, which) in listOf(false to listOf(open), true to all)) {
                // An estimate refused leaves the format's purpose alone on the line: the export itself says what is wrong.
                withContext(scales) { runCatching { core.weigh(which) } }
                    .onSuccess { weights = weights + (scope to it) }
                    .onFailure { appendLog(getApplication(), "weigh refused: ${(it as? OniException.Failed)?.reason ?: it}") }
            }
        }
    }

    /**
     * The TIFFs at `files` written again as JPEGs in the app's cache, one at a time on the export's thread, then handed
     * to `done`; a refusal is said.
     */
    fun shareAsJpeg(files: List<File>, done: (List<File>) -> Unit) {
        if (copying != null || files.isEmpty()) return
        val to = File(shareDir(getApplication()), File(folder ?: return).name).path
        copying = 0 to files.size
        viewModelScope.launch {
            try {
                val copies = files.mapIndexed { i, file ->
                    val copy = call(Exports.thread) { it.jpegCopy(file.path, to) } ?: return@launch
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
        run(which, jpeg, null)
    }

    /** The open photo alone, or the whole roll but its flat-field. */
    fun export(all: Boolean, jpeg: Boolean) {
        val r = roll ?: return
        val open = photo?.index?.toInt() ?: return
        export(if (all) r.photos.indices.filter { it != flat } else listOf(open), jpeg)
    }

    /** The photos the ending left written now, in its format: those never written, and those edited since. */
    fun resume() {
        val e = ending ?: return
        val left = e.left { marks.getOrNull(it)?.currentIn(e.jpeg) == true }
        if (left.isEmpty()) return
        exportedBefore = e.asked.size - left.size - e.skipped.size
        run(left, e.jpeg, e)
    }

    /** The photo that failed twice passed over, the rest resumed. */
    fun skip() {
        val e = ending ?: return
        val at = e.failedAt ?: return
        ending = e.copy(skipped = e.skipped + at)
        resume()
    }

    /**
     * One run of the export over `which`, handed to the process, which writes on whatever becomes of this screen; merged
     * into `into` when it resumes one. Refused while another export runs.
     */
    private fun run(which: List<Int>, jpeg: Boolean, into: Ending?) = viewModelScope.launch {
        val r = roll ?: return@launch
        val path = folder ?: return@launch
        if (Exports.running) return@launch
        this@RollModel.jpeg = jpeg
        prefs.edit().putString("format:$path", if (jpeg) "jpeg" else "tiff").apply()
        reward = null
        val indices = which.map { it.toUInt() }
        val names = which.map { r.photos.getOrElse(it) { "" } }
        val drawn = tiles.mapValues { it.value.asAndroidBitmap() }
        // The edits still on their way land first, on their own thread: the export reads each photo as it is kept.
        call { it.flush() }?.let { if (readOnly == null) said = it }
        this@RollModel.into = into
        exportAsked = into?.asked ?: which
        // A roll whose folder takes no write is exported to the phone's pictures, where the Gallery finds it.
        if (Exports.start(getApplication(), path, indices, names, jpeg, exportAsked.size > 1, drawn, exportsFor(readOnly, r.name))) ran = Exports.job?.began
    }

    /** This model's run ended: the marks read again, then the ending told over every run it resumed, the strip's pops. */
    private suspend fun landed(job: ExportJob) {
        ran = null
        readMarks()
        // A refusal before any photo has no ending: it is said as any fault is.
        val written = job.ended ?: return
        val e = into?.then(written) ?: Ending.of(exportAsked, job.jpeg, written)
        into = null
        // A failure is the sheet's to tell; the log keeps the engine's words for the desktop.
        e.reason?.takeIf { e.how == How.FAILED }?.let { why ->
            appendLog(getApplication(), "export failed at photo ${e.failedAt?.let { e.position(it) } ?: "none"}: $why")
        }
        ending = e
        reward = Reward(written.photos.map { p -> p.toInt() }, ++rewards)
    }

    fun stopExport() = Exports.stop()

    /** The editor of the roll the process's export is of, its sheet open: where its notification leads; false with none to show. */
    fun showExport(): Boolean {
        val job = Exports.job ?: return false
        if (step == Step.PREPARING) return false
        exportShown = true
        if (roll != null && folder == job.folder && photo != null) step = Step.EDITOR else openRoll(job.folder)
        return true
    }

    /**
     * Back to the home screen at once; the photo's edits are written behind it, then its cover kept, the open photo
     * rendered after them at the size the home screen shows it.
     */
    fun home() {
        keepMeta()
        finale = null
        returnTo = null
        prepareAt = null
        panelOpen = false
        step = Step.HOME
        exportShown = false
        // No first frame is coming once the editor is left: a tile asked from now waits for none.
        waiting = null
        standIn = null
        coverStandIn = null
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
            // Kept before the tiles, whose count the home screen reads both again on.
            keepExported(path)
            keepTiles(path, listOfNotNull(main ?: stale) + others)
        }
    }

    /** Off the main thread: a Prepare in flight holds the engine's lock for minutes. */
    override fun onCleared() {
        engine?.let { e -> Thread { runCatching { e.flush() } }.start() }
        // The model's threads end with it; the engine, the process's own, stays for the next one.
        work.close()
        strip.close()
        scales.close()
        super.onCleared()
    }
}
