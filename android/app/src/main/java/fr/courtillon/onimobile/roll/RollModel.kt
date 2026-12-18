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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import fr.courtillon.onimobile.ds.DS
import uniffi.oni_mobile_ffi.Watcher
import uniffi.oni_mobile_ffi.Bands
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.Zoom
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.ExportRecord
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.PrepareStep
import uniffi.oni_mobile_ffi.Picture
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Window

/** The screens of the one roll the phone holds, in the order a roll walks them. */
enum class Step { HOME, FILM, WINDOW, PREPARING, EDITOR }

private const val TILE = 256
/** The side the finale develops the editor's first photo at: the Preparing screen shows it large, then the editor's wait. */
private const val HERO_SIDE = 1024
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
private fun engineThread(name: String) = Executors.newSingleThreadExecutor { Thread(null, it, name, 16L shl 20) }.asCoroutineDispatcher()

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
    /** The roll just prepared, played before the editor opens; null otherwise. */
    var finale by mutableStateOf<Finale?>(null)
    /** Whether the app is on the screen (started): a finale reached while away waits for the person. */
    var foreground by mutableStateOf(true)
        private set
    /** The Preparing strip's frames in view, left to right, as it last laid them. */
    var stripSeen: List<Int> = emptyList()
    /** The finale's open in the engine, which its hand-over waits on, and whether its ready moment was felt. */
    private var opening: Deferred<Boolean>? = null
    private var handing: Job? = null
    private var signed = false
    var window by mutableStateOf(Window(0.08, 0.08, 0.84, 0.84))

    var photo by mutableStateOf<Photo?>(null)
    /** The open photo's number in the roll and the roll's count, its flat-field left out (`numbered`). */
    val where: Pair<Int, Int>? get() = photo?.index?.toInt()?.let { i -> roll?.photos?.size?.let { numbered(i, it, flat) } }
    var blocks by mutableStateOf(listOf<Block>())
    /** The photo whose first frame the screen still waits for, its tile standing in for it. */
    var waiting by mutableStateOf<Int?>(null)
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
    /** The view's zoom as last told, and a count bumped each time the hand changes it, which the readout shows awhile. */
    var zoom by mutableStateOf<Zoom?>(null)
    var zoomTold by mutableStateOf(0)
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
    var exporting by mutableStateOf(false)
    /** The photos the export under way writes, every run of it, in order, and how many earlier runs wrote. */
    var exportNames by mutableStateOf(listOf<String>())
    var exportedBefore by mutableIntStateOf(0)
    /** The export's end as the sheet tells it, over every run that resumed it; none once another begins. */
    var ending by mutableStateOf<Ending?>(null)
    /** The roll's folder refuses writing: its edits and exports cannot land there. */
    val readOnly: Boolean get() = roll?.refusal != null
    /** Each photo's work mark as the engine reads it: retouched, exported as it stands, or changed since. */
    var marks by mutableStateOf<List<FrameMark>>(emptyList())
    /** The format the roll was last exported in, JPEG unless TIFF. */
    var jpeg by mutableStateOf(true)
    /** The last export's written photos, which the strip pops in turn. */
    var reward by mutableStateOf<Reward?>(null)
    private var rewards = 0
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
        // A Compare held on the last surface ends with it: a split's seam counts that surface's pixels.
        if (comparing) compare(false)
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
        if (engine != null) {
            call { it.flush() }?.let { said = it }
            if (step != Step.HOME) folder?.let { keepExported(it) }
        }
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
        val e = engine ?: return
        // The view a hand left loose comes back at once to the lawful one it rests at.
        e.rest().let { e.setView(it.scale, it.cx, it.cy, false) }
        e.settle()
    }

    fun toggleZoom(x: Float, y: Float) {
        val e = engine ?: return
        e.toggleZoom(x.toDouble(), y.toDouble())
        told(e)
    }

    /** The finger pressing at `x`, `y` on the engine's surface while the base is picked: false off the photo. */
    fun loupeAt(x: Float, y: Float): Boolean {
        if (!picking || veiled) return false
        val at = engine?.onPhoto(x.toDouble(), y.toDouble()) ?: return false
        val p = displayed?.photo ?: return false
        aim(Offset(x, y), at[0], at[1], Size((p.right - p.left).toFloat(), (p.bottom - p.top).toFloat()), null)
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
        rolls = (listOf(path) + rolls.filter { it != path }).take(ROLLS_KEPT)
        prefs.edit().putString("folder", path).putString("rolls", rolls.joinToString("\n")).apply()
        // Nothing of the last roll is shown on this one: its tiles, its pictures, its frames, its export.
        finale = null
        tiles.clear()
        generation++
        ending = null
        exportNames = emptyList()
        reward = null
        marks = List(r.photos.size) { UNMARKED }
        jpeg = prefs.getString("format:$path", null) != "tiff"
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
        readMarks()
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
        if (!fresh.isNullOrEmpty()) measured.addAll(fresh)
    }

    /**
     * The roll read again as prepared, then its finale: the positives of the photo the editor opens on and of the strip's
     * frames in view asked on both engine threads, the finale played once they are in or the wait is over, the photo
     * opened in the engine meanwhile.
     */
    private suspend fun finish(path: String, seconds: Int, partial: Boolean) {
        call { it.openRoll(path) }?.let { roll = it }
        readMarks()
        tiles.clear()
        generation++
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
        opening = viewModelScope.async { openInEngine(first).also { if (it) readPanel() } }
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
            val opened = opening?.await() == true
            opening = null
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
        val left = photo?.index?.toInt()
        // The pictures stand in for the surface, which lands no first frame to lift the wait.
        waiting = if (pictures) null else index
        if (!openInEngine(index)) {
            waiting = null
            return@launch
        }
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
        prefs.edit().putInt("photo:$folder", index).apply()
        return true
    }

    /** The open photo's panel read, its last pictures dropped. */
    private suspend fun readPanel() {
        blocks = call { it.panel() } ?: listOf()
        picture = null
        before = null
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
        readMarks()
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
        engine?.inset(Bands(0.0, 0.0, 0.0, bottom.toDouble()), settled)
    }

    fun rest(id: String) = edited { it.restSlider(id) }

    fun choose(id: String, key: String?) = edited { it.choose(id, key) }

    fun switch(id: String, on: Boolean) = edited { it.switch(id, on) }

    fun press(id: String) = launchBusy { edited { it.press(id) }.join() }

    // Undone or redone, never under a held Before of one control: the step would land under the photo without it.
    fun undo() { if (peeking == null) edited { it.undo() } }

    fun redo() { if (peeking == null) edited { it.redo() } }

    fun reset() = edited { it.reset() }

    fun rotate(quarters: Int) = edited { it.rotate(quarters) }

    /** A burst of turns begun: every turn until it ends is one undo step, none if it ends where it began. */
    fun turnBegan() = grab()

    fun turnEnded() = edited { it.endGesture() }

    /** The view set whole, `scale` against the full resolution, none fitted; light until `settle`. */
    fun view(scale: Double?, cx: Double, cy: Double) {
        engine?.setView(scale, cx, cy)
    }

    /** The view back at fit and sharp, its zoom read again. */
    fun fitView() {
        val e = engine ?: return
        e.setView(null, 0.5, 0.5)
        e.settle()
        zoom = e.zoom()
    }

    /** The open photo rendered as a picture once every command sent before this call is laid: one thread runs them in turn. */
    suspend fun repaint() {
        call { it.render(SHARP.toUInt(), false) }?.let { picture = it.image() }
    }

    fun mirror() = edited { it.mirror() }

    fun skipBase() = edited { it.skipBase() }

    fun pickAt(x: Double, y: Double) {
        picking = false
        launchBusy { edited { it.pickBase(x, y) }.join() }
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

    /** Photos `which` of the roll written in `jpeg` or TIFF, a file already there written over under its name. */
    fun export(which: List<Int>, jpeg: Boolean) {
        val r = roll ?: return
        if (which.isEmpty()) return
        this.jpeg = jpeg
        folder?.let { prefs.edit().putString("format:$it", if (jpeg) "jpeg" else "tiff").apply() }
        exportNames = which.map { r.photos.getOrElse(it) { "" } }
        exportedBefore = 0
        ending = null
        run(which, jpeg, null)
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

    /** One run of the export over `which`, merged into `into` when it resumes one. */
    private fun run(which: List<Int>, jpeg: Boolean, into: Ending?) = viewModelScope.launch {
        reward = null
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
        val written = call { it.export(which.map { i -> i.toUInt() }, jpeg, null) }
        watch.cancel()
        progress = null
        // The marks read before the end is told, so the sheet's next offer and the strip's pops stand on them.
        readMarks()
        exporting = false
        written ?: return@launch
        val asked = into?.asked ?: which
        val e = into?.then(written) ?: Ending.of(asked, jpeg, written)
        // A failure is the sheet's to tell; the log keeps the engine's words for the desktop.
        e.reason?.takeIf { e.how == How.FAILED }?.let { why ->
            appendLog(getApplication(), "export failed at photo ${e.failedAt?.let { e.position(it) } ?: "none"}: $why")
        }
        ending = e
        scan(written.files)
        reward = Reward(written.photos.map { p -> p.toInt() }, ++rewards)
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
        super.onCleared()
    }
}
