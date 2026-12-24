package fr.courtillon.onimobile.roll

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.courtillon.onimobile.ExportNotices
import fr.courtillon.onimobile.WorkingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Progress
import kotlin.coroutines.CoroutineContext

/** What an export asks of the engine: the photos written, how far it has gone, a stop. A test stands a fake in its place. */
interface Exporter {
    fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported
    /** The photos on one contact sheet, a JPEG. */
    fun sheet(indices: List<UInt>, to: String?): Exported
    fun progress(): Progress
    fun stop()
    /** The photos landed past the first `since`, in the order they landed. */
    fun exported(since: UInt): List<UInt> = emptyList()
    /** The photos still awaiting their film base. */
    fun awaiting(): List<UInt> = emptyList()
}

/** What an export asks of the phone around it: held in the foreground as it begins, each change told, its end made known. */
interface Around {
    fun now(): Long
    fun began(job: ExportJob)
    fun changed(job: ExportJob)
    fun ended(job: ExportJob)
}

/**
 * One export, running or ended: its roll, the photos it writes by index and name, how far the engine says it stands,
 * then how it ended, `failed` what a photo or the folder refused.
 */
data class ExportJob(
    val folder: String,
    val roll: String,
    val indices: List<UInt>,
    val names: List<String>,
    val jpeg: Boolean,
    /** Whether the whole roll was asked for, a lone photo otherwise. */
    val whole: Boolean,
    val began: Long,
    val progress: Progress? = null,
    val ended: Exported? = null,
    val failed: String? = null,
    /** Its photos go on one contact sheet, not to a file each. */
    val sheet: Boolean = false,
) {
    val total: Int get() = indices.size
    val running: Boolean get() = ended == null && failed == null
    /** Stopped by the hand or by a refusal, short of its last photo. */
    val halted: Boolean get() = failed != null || ended?.stopped == true
    /** The photos written, whichever way it ended. */
    val written: Int get() = ended?.files?.size ?: 0

    /** Whether it writes the roll at `folder` as it is open: the same photos in the same places, single photos being listed anew. */
    fun isOf(folder: String?, photos: List<String>): Boolean =
        folder == this.folder && indices.withIndex().all { (k, i) -> names.getOrNull(k) == photos.getOrNull(i.toInt()) }
}

/**
 * The process's one export. It outlives the activity and its model: started from a screen, it runs on its own engine
 * thread while the roll is edited, another opened or the app left, and its end waits here to be shown.
 */
object Exports {
    private const val POLL_MS = 250L

    /** The export under way, or the last one ended, kept until the next begins. */
    var job by mutableStateOf<ExportJob?>(null)
        internal set

    /** Whether an export runs, of any roll: the engine counts one long step at a time. */
    val running: Boolean get() = job?.running == true

    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    /** The export's own engine thread, which the copies made for a share also take, off the editor's. */
    internal val thread by lazy { engineThread("oni-export", batch = true) }
    private var exporter: Exporter? = null
    /** A stop asked, and whether the engine has begun the export, which alone then hears it. */
    @Volatile private var stopAsked = false
    @Volatile private var begun = false
    /** The roll's strip tiles as the screen held them when the export began, by photo. */
    private var tiles: Map<Int, Bitmap> = emptyMap()

    /** The strip's tile of photo `index`, if the screen had drawn it. */
    fun tile(index: Int): Bitmap? = tiles[index]

    /**
     * Photos `indices` of the roll at `folder` written as JPEG or TIFF, into `to` or else the roll's own exports, from
     * now and whatever becomes of the screen; false when an export already runs or no engine is up.
     */
    fun start(
        app: Context, folder: String, indices: List<UInt>, names: List<String>, jpeg: Boolean, whole: Boolean, tiles: Map<Int, Bitmap>,
        to: String? = null, sheet: Boolean = false,
    ): Boolean {
        val core = Engines.core ?: return false
        if (running) return false
        this.tiles = tiles
        return start(Phone(app.applicationContext), Engine(core), scope, thread, Dispatchers.Default, folder, indices, names, jpeg, whole, to, sheet)
    }

    /** The same on what a test hands it: `engine` runs the export, `poll` reads its count beside it. */
    internal fun start(
        around: Around, exporter: Exporter, scope: CoroutineScope, engine: CoroutineContext, poll: CoroutineContext,
        folder: String, indices: List<UInt>, names: List<String>, jpeg: Boolean, whole: Boolean, to: String? = null, sheet: Boolean = false,
    ): Boolean {
        if (running || indices.isEmpty()) return false
        val fresh = ExportJob(folder, java.io.File(folder).name, indices, names, jpeg, whole, around.now(), sheet = sheet)
        this.exporter = exporter
        stopAsked = false
        begun = false
        job = fresh
        WorkingService.want(WorkingService.Reason.EXPORT)
        // A service the system refuses to start leaves no export running for ever, every later one refused behind it.
        try {
            around.began(fresh)
        } catch (e: RuntimeException) {
            job = null
            WorkingService.release(WorkingService.Reason.EXPORT)
            return false
        }
        scope.launch {
            val watch = launch {
                while (isActive) {
                    // The count is read lock-free, beside the export that holds its own thread.
                    // A count that cannot be read skips this poll: it never takes the export down with it.
                    val p = runCatching { withContext(poll) { exporter.progress() } }.getOrNull()
                    if (p != null && heard(p)) job?.takeIf { it.running && it.progress != p }?.let { told(around, it.copy(progress = p)) }
                    delay(POLL_MS)
                }
            }
            // The last photo first: on screen each leaves its sheet from the row nearest the pocket. A contact sheet is
            // printed from its top.
            val result = withContext(engine) { runCatching { if (sheet) exporter.sheet(indices, to) else exporter.export(indices.asReversed(), jpeg, to) } }
            watch.cancel()
            val ended = result.getOrNull()
            // A photo or the folder refused keeps the files written before it; an export that never began has none.
            val failed = ended?.failure?.reason
                ?: result.exceptionOrNull()?.let { (it as? OniException.Failed)?.reason ?: it.message ?: it.toString() }
            val last = (job ?: fresh).copy(ended = ended, failed = failed)
            this@Exports.exporter = null
            job = last
            try {
                around.ended(last)
            } finally {
                WorkingService.release(WorkingService.Reason.EXPORT)
            }
        }
        return true
    }

    private fun told(around: Around, next: ExportJob) {
        job = next
        around.changed(next)
    }

    /** The engine's export seen begun: until then its count is the last step's, and its start would clear a stop. */
    private fun heard(p: Progress): Boolean {
        if (!begun && p.running) {
            begun = true
            if (stopAsked) exporter?.stop()
        }
        return begun
    }

    /** The export under way ended after the photo in flight; what it wrote is kept. */
    fun stop() {
        if (!running) return
        stopAsked = true
        if (begun) exporter?.stop()
    }

    private class Engine(private val core: Core) : Exporter {
        override fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported = core.export(indices, jpeg, to)
        override fun sheet(indices: List<UInt>, to: String?): Exported = core.exportSheet(indices, to)
        override fun progress(): Progress = core.progress()
        override fun stop() = core.stop()
    }

    /** The phone itself: the service that holds the process and carries the notification, the Gallery, the log. */
    private class Phone(private val app: Context) : Around {
        override fun now(): Long = SystemClock.elapsedRealtime()

        override fun began(job: ExportJob) {
            app.startForegroundService(Intent(app, WorkingService::class.java))
        }

        override fun changed(job: ExportJob) = WorkingService.told()

        override fun ended(job: ExportJob) {
            // The Gallery and the Files app list a file only once it is scanned.
            val files = job.ended?.files.orEmpty()
            if (files.isNotEmpty()) {
                val types = files.map { if (it.endsWith(".jpg", ignoreCase = true)) "image/jpeg" else "image/tiff" }
                MediaScannerConnection.scanFile(app, files.toTypedArray(), types.toTypedArray(), null)
            }
            val how = job.failed?.let { "failed: $it" } ?: if (job.ended?.stopped == true) "stopped" else "done"
            appendLog(app, "export ended: ${job.written} of ${job.total} written, $how")
            // Its files are checked and its picture decoded off the main thread.
            scope.launch(Dispatchers.IO) { ExportNotices.ended(app, job) }
        }
    }
}
