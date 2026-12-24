package fr.courtillon.onimobile.roll

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.ExportFailure
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import java.io.File

/** How a tile of the strip reads an export: not in it, waiting, being written, written, changed since, or set aside. */
enum class ExportMark { NONE, WAITING, WRITING, WRITTEN, CHANGED, ASIDE }

/** What the export sheet shows, held by the session, so a sheet made again (a turn, a reopening) shows the same. */
sealed interface ExportPhase {
    data object Idle : ExportPhase

    /** `which` photos asked, `done` written, `at` the earliest in flight and its `stage`. */
    data class Running(val which: List<Int>, val done: Int = 0, val at: Int? = null, val stage: Stage = Stage.WAITING) : ExportPhase

    /** Every photo asked written; `whole` when that is the roll's every exportable photo; `bytes` the files' size. */
    data class Done(val exported: Exported, val bytes: Long, val whole: Boolean) : ExportPhase

    data class Stopped(val exported: Exported) : ExportPhase

    data class Failed(val exported: Exported) : ExportPhase
}

/** What an export writes: the open photo, each photo of the roll, or the whole roll on one contact sheet. */
enum class Writes(internal val key: String) { PHOTO("photo"), ROLL("roll"), SHEET("sheet") }

/** An export's choices: what it writes, in JPEG or TIFF. */
data class ExportChoice(val writes: Writes, val jpeg: Boolean)

/** The engine itself as an `Exporter`, its files in the roll's exports. */
class CoreExporter(private val core: Core) : Exporter {
    override fun export(indices: List<UInt>, jpeg: Boolean, to: String?) = core.export(indices, jpeg, to)
    override fun sheet(indices: List<UInt>, to: String?) = core.exportSheet(indices, to)
    override fun progress() = core.progress()
    override fun exported(since: UInt) = core.exported(since)
    override fun awaiting() = core.awaiting()
    override fun stop() = core.stop()
}

/** Where an export's choices are kept between visits. */
interface ExportMemory {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

/** A photo's file standing in the roll's `exports` folder, on its way or written, as its tile says it. */
private fun ExportPhase.Running.landing(at: Int?, stage: Stage, done: Int) = copy(done = maxOf(this.done, done), at = at, stage = stage)

/**
 * One roll's exports: what the sheet offers and remembers (the scope and format, per roll), the export under way and
 * how it ended, each photo's mark in the strip, the finish told by the runs' one clock. Owned by the model and made
 * again for each roll; every call is on the main thread, the engine's on `work`, its lock-free reads on `poll`.
 */
class ExportSession(
    private val path: String,
    val photos: Int,
    val flat: Int?,
    private val engine: () -> Exporter?,
    private val memory: ExportMemory,
    private val scope: CoroutineScope,
    private val work: CoroutineDispatcher,
    private val poll: CoroutineDispatcher = Dispatchers.Default,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    private val log: (String) -> Unit = {},
    private val sizes: (List<String>) -> Long = { files -> files.sumOf { File(it).length() } },
    private val wrote: (List<String>) -> Unit = {},
    /** An export ended by a failure: `which` asked, `before` of the export's `total` written by the runs ahead of it. */
    private val failed: (e: Exported, which: List<Int>, before: Int, total: Int) -> Unit = { _, _, _, _ -> },
    /** What writes the photos asked and says how it ended: the process's export, or here the engine itself; null if refused. */
    private val runner: (suspend (which: List<Int>, jpeg: Boolean) -> Exported?)? = null,
    /** A stop asked before the engine began, held where the run is. */
    private val stopping: () -> Unit = {},
    /** Whether a photo has been measured: one that has not holds no conversion of its own, and no roll export takes it. */
    val prepared: (Int) -> Boolean = { true },
) {
    var phase by mutableStateOf<ExportPhase>(ExportPhase.Idle)
        private set

    /** Each photo's mark, read by its tile while it draws. */
    val marks = mutableStateListOf<ExportMark>().apply { repeat(photos) { add(ExportMark.NONE) } }

    private val landings = MutableSharedFlow<Int>(extraBufferCapacity = 64)

    /** Each photo as its file lands, in landing order. */
    val landed: SharedFlow<Int> = landings

    private val remembered = (memory.read(key()) ?: memory.read(LAST) ?: DEFAULT).split(';')

    /** What is written, and JPEG rather than TIFF: as last exported, until changed. */
    var writes by mutableStateOf(Writes.entries.find { it.key == remembered.getOrNull(0) } ?: Writes.PHOTO)
    var jpeg by mutableStateOf(remembered.getOrNull(1) != "tiff")

    /** The whole roll rather than the open photo. */
    var roll: Boolean
        get() = writes != Writes.PHOTO
        set(all) { writes = if (all) Writes.ROLL else Writes.PHOTO }

    /** The roll on one contact sheet, which needs two photos and is always a JPEG. */
    val sheet: Boolean get() = writes == Writes.SHEET && exportable().size > 1
    val choice: ExportChoice get() = ExportChoice(if (writes == Writes.SHEET && !sheet) Writes.ROLL else writes, jpeg || sheet)

    /** The choices as last exported in this session, none before. */
    var last by mutableStateOf<ExportChoice?>(null)
        private set

    /** Reconsidered after an export: the key says it does again what it did, when the choices are the same. */
    var again by mutableStateOf(false)
        private set

    /** The photos whose roll still awaits its film base, as their sidecars say. */
    var awaiting by mutableStateOf(listOf<Int>())
        internal set

    private val runs = MutableStateFlow<FrameRun?>(null)
    internal val readies = MutableStateFlow<Estimate>(Estimate.Idle)

    /** When the export under way will be done, by the clock Prepare's finish is told by. */
    val readyBy: StateFlow<Estimate> = readies
    val run: StateFlow<FrameRun?> = runs

    private val ticker = scope.launch { follow(runs, readies, now) }
    private var stale = false
    /** Stop asked, the export ending once the photo in hand is written. */
    var stopWanted by mutableStateOf(false)
        private set
    private var begun = false
    private var job: Job? = null

    val running: Boolean get() = phase is ExportPhase.Running

    /** The photos an export of the whole roll writes: every one measured, but the flat-field. */
    fun exportable(): List<Int> = (0 until photos).filter { it != flat && prepared(it) }

    /** The roll's photos an export of it leaves aside, not measured yet. */
    fun unmeasured(): List<Int> = (0 until photos).filter { it != flat && !prepared(it) }

    private fun key() = "export:$path"

    /** The sheet opened on photo `open`: what awaits its base read again, and the phase it reopens on. */
    fun open(open: Int?) {
        phase = reopenPhase(open)
        val e = engine() ?: return
        scope.launch {
            awaiting = withContext(work) { runCatching { e.awaiting() }.getOrDefault(emptyList()) }.map { it.toInt() }
        }
    }

    /**
     * The phase the sheet reopens on: an export under way stays; one done stays while nothing it wrote was edited, its
     * choices are still the ones shown and, for one photo, that photo is still the open one; anything else is Idle.
     */
    fun reopenPhase(open: Int?): ExportPhase = when (val p = phase) {
        is ExportPhase.Running -> p
        is ExportPhase.Done -> {
            val single = p.exported.photos.singleOrNull()?.toInt()
            if (!stale && last == choice && (roll || single == open)) p else ExportPhase.Idle
        }
        else -> ExportPhase.Idle
    }

    /** Back to the choices after an export, its key saying it does it again while they are unchanged. */
    fun reconsider() {
        if (running) return
        again = true
        phase = ExportPhase.Idle
    }

    /** The export screen closed: an end it `told` is told once, the choices next time, whatever was edited since it ended. */
    fun closed(told: Boolean) {
        if (told || phase is ExportPhase.Done) reconsider()
    }

    /** Photo `i` edited: a file written for it no longer says it, and an export done that wrote it is stale. */
    fun edited(i: Int) {
        if (marks.getOrNull(i) == ExportMark.WRITTEN) marks[i] = ExportMark.CHANGED
        val p = phase
        if (p is ExportPhase.Done && p.exported.photos.any { it.toInt() == i }) stale = true
    }

    /** The export of the open photo `open`, or the whole roll, as chosen; its choices remembered for this roll and the next. */
    fun start(open: Int?, only: List<Int>? = null): Job? {
        if (running) return null
        engine() ?: return null
        val which = only ?: if (roll) exportable() else listOfNotNull(open)
        if (which.isEmpty()) return null
        val value = "${choice.writes.key};${if (jpeg) "jpeg" else "tiff"}"
        memory.write(key(), value)
        // A contact sheet is this roll's own: the next roll opens on its photos.
        if (!sheet) memory.write(LAST, value)
        return run(which, 0, which.size)
    }

    /** The photos `which` left by a failed export written, `before` of its `total` already written. */
    fun resume(which: List<Int>, before: Int, total: Int): Job? = if (running || which.isEmpty()) null else run(which, before, total)

    /** The process's export of this roll already writing `which` as `choice`, taken up where it stands, `ended` waiting for its end. */
    fun adopt(which: List<Int>, choice: ExportChoice, before: Int, total: Int, ended: suspend () -> Exported?): Job? {
        if (running) return null
        writes = choice.writes
        // A contact sheet's JPEG says nothing of the roll's own format.
        if (choice.writes != Writes.SHEET) jpeg = choice.jpeg
        return run(which, before, total) { _, _ -> ended() }
    }

    private fun run(which: List<Int>, before: Int, total: Int, runner: (suspend (which: List<Int>, jpeg: Boolean) -> Exported?)? = this.runner): Job? {
        val e = engine() ?: return null
        val (writes, jpeg) = choice
        begin(which)
        val began = now()
        stopWanted = false
        begun = false
        return scope.launch {
            val watch = launch {
                while (isActive) {
                    // Read lock-free, off the engine's thread, which the export holds.
                    val p = withContext(poll) { runCatching { e.progress() }.getOrNull() }
                    if (p != null && seen(p, e)) {
                        progressed(p)
                        drain(e)
                    }
                    delay(POLL_MS)
                }
            }
            val out = runner?.let { run -> runCatching { run(which, jpeg) } }
                ?: withContext(work) { runCatching { which.map { it.toUInt() }.let { if (writes == Writes.SHEET) e.sheet(it, null) else e.export(it, jpeg, null) } } }
            watch.cancel()
            drain(e)
            // A run the process would not take, another export under way: nothing began.
            val ended = out.getOrElse { refused(it) } ?: return@launch idle()
            val bytes = withContext(io) { runCatching { sizes(ended.files) }.getOrDefault(0L) }
            log("export: ${ended.photos.size} of ${which.size} photos, ${writes.key}, ${if (jpeg) "jpeg" else "tiff"}, ${ended.total} s in all, " +
                "stages ${ended.seconds.joinToString(" ")} s, ${(now() - began) / 1000.0} s seen, ${ended.failure?.reason ?: if (ended.stopped) "stopped" else "done"}")
            wrote(ended.files)
            finish(ended, bytes)
            if (ended.failure != null) failed(ended, which, before, total)
        }.also { job = it }
    }

    /** A run that never began: the tiles unmarked, the choices back. */
    private fun idle() {
        for (i in marks.indices) marks[i] = ExportMark.NONE
        runs.value = null
        phase = ExportPhase.Idle
    }

    /** The engine's step seen begun: until then its counts are the last step's, and a stop would be cleared by it. */
    private fun seen(p: Progress, e: Exporter): Boolean {
        if (!begun && p.running) {
            begun = true
            if (stopWanted) e.stop()
        }
        return begun
    }

    /** The export ended by the hand at its next photo: the files written are kept. */
    fun stop() {
        if (!running) return
        stopWanted = true
        stopping()
        if (begun) engine()?.stop()
    }

    /** The photos landed since the last read, out of order as the engine's overlapping frames land them. */
    private suspend fun drain(e: Exporter) {
        if (!running) return
        val fresh = withContext(poll) { runCatching { e.exported(landedCount.toUInt()) }.getOrDefault(emptyList()) }
        fresh.forEach { landed(it.toInt()) }
    }

    private var landedCount = 0

    /** An export of `which` begun: its photos waiting, the flat-field set aside, every other tile unmarked. */
    internal fun begin(which: List<Int>) {
        last = choice
        again = false
        stale = false
        landedCount = 0
        val asked = which.toHashSet()
        for (i in 0 until photos) marks[i] = when {
            i in asked -> ExportMark.WAITING
            roll && i == flat -> ExportMark.ASIDE
            else -> ExportMark.NONE
        }
        phase = ExportPhase.Running(which)
        runs.value = FrameRun(which.size)
    }

    /** The engine's count read: the photo in flight marked as being written, the one before it back to waiting. */
    internal fun progressed(p: Progress) {
        val r = phase as? ExportPhase.Running ?: return
        val at = p.at?.toInt()
        for (i in r.which) if (marks[i] == ExportMark.WRITING && i != at) marks[i] = ExportMark.WAITING
        if (at != null && marks.getOrNull(at) == ExportMark.WAITING) marks[at] = ExportMark.WRITING
        phase = r.landing(at, p.stage, landedCount)
        runs.update { it?.copy(begunAt = it.begunAt ?: now()) }
    }

    /** Photo `i`'s file landed: its tile checked, the run's pace told, the moment felt. */
    internal fun landed(i: Int) {
        val r = phase as? ExportPhase.Running ?: return
        if (marks.getOrNull(i) == ExportMark.WRITTEN) return
        if (i in marks.indices) marks[i] = ExportMark.WRITTEN
        landedCount++
        phase = r.copy(done = maxOf(r.done, landedCount))
        val t = now()
        runs.update { it?.copy(done = landedCount, landedAt = it.landedAt + t, begunAt = it.begunAt ?: t) }
        landings.tryEmit(i)
    }

    /** The export's end: the tiles still waiting unmarked, the run told over, the phase its outcome. */
    internal fun finish(e: Exported, bytes: Long) {
        // A photo on a contact sheet has no file of its own.
        val onSheet = last?.writes == Writes.SHEET
        for (i in marks.indices) if (marks[i] == ExportMark.WAITING || marks[i] == ExportMark.WRITING || onSheet && marks[i] == ExportMark.WRITTEN) marks[i] = ExportMark.NONE
        val stopped = e.stopped || stopWanted
        runs.update { it?.copy(finished = e.failure == null && !stopped, stopped = stopped, failed = e.failure != null) }
        val l = last
        phase = when {
            e.failure != null -> ExportPhase.Failed(e)
            stopped -> ExportPhase.Stopped(e)
            else -> ExportPhase.Done(e, bytes, l != null && l.writes != Writes.PHOTO && e.photos.size == exportable().size)
        }
    }

    /** An export the engine refused outright: no file written, its words kept for the card. */
    private fun refused(t: Throwable) = Exported(
        folder = "",
        files = emptyList(),
        photos = emptyList(),
        stopped = false,
        failure = ExportFailure(null, false, (t as? OniException.Failed)?.reason ?: t.message ?: t.toString()),
        seconds = emptyList(),
        total = 0.0,
    )

    /** The session let go as another roll opens: its clock stops; an export under way runs to its end. */
    fun close() {
        if (!running) ticker.cancel()
    }

    companion object {
        private const val LAST = "export:last"
        private const val DEFAULT = "photo;jpeg"
        private const val POLL_MS = 250L
    }
}
