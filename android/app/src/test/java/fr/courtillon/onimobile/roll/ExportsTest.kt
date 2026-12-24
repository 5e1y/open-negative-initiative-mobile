package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.WorkingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** An engine that writes when the test lets it: its export holds its thread until released or stopped. */
private class FakeExporter : Exporter {
    val release = CountDownLatch(1)
    @Volatile var stopped = false
    @Volatile var asked: List<UInt> = emptyList()

    override fun sheet(indices: List<UInt>, to: String?) = export(indices, true, to)
    override fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported {
        asked = indices
        check(release.await(10, TimeUnit.SECONDS)) { "the export was never released" }
        val written = if (stopped) indices.take(1) else indices
        return Exported("/roll/exports", written.map { "/roll/exports/$it.jpg" }, written, stopped, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0)
    }

    override fun progress() = Progress(1u, asked.size.toUInt(), true, true, Stage.RENDERING, asked.getOrNull(1))

    override fun stop() {
        stopped = true
        release.countDown()
    }
}

/** The phone around a job, as a list of what it was told. */
private class HeardAround : Around {
    val heard = java.util.Collections.synchronizedList(mutableListOf<String>())
    override fun now() = 0L
    override fun began(job: ExportJob) { heard += "began" }
    override fun changed(job: ExportJob) { heard += "changed" }
    override fun ended(job: ExportJob) { heard += "ended" }
}

/** The process's export on a fake engine: one at a time, its end kept, a stop heard, the service let go. */
class ExportsTest {
    private val main = Executors.newSingleThreadExecutor()
    private val engine = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(main.asCoroutineDispatcher())
    private val around = HeardAround()

    private fun start(exporter: Exporter, indices: List<UInt> = listOf(0u, 1u, 2u)) = Exports.start(
        around, exporter, scope, engine.asCoroutineDispatcher(), main.asCoroutineDispatcher(),
        "/roll", indices, indices.map { "$it.CR3" }, jpeg = true, whole = true,
    )

    private fun ended(): ExportJob {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (Exports.job?.running != false || WorkingService.wanted.isNotEmpty()) {
            check(System.nanoTime() < until) { "the export never ended" }
            Thread.sleep(5)
        }
        return Exports.job!!
    }

    @After
    fun after() {
        scope.cancel()
        main.shutdownNow()
        engine.shutdownNow()
        Exports.job = null
    }

    @Test
    fun theExportNeverRunsOnTheScreensThread() {
        val screen = java.util.concurrent.atomic.AtomicReference<Thread>()
        main.submit { screen.set(Thread.currentThread()) }.get()
        val threads = java.util.Collections.synchronizedSet(mutableSetOf<Thread>())
        val exporter = object : Exporter {
            val inner = FakeExporter()
            override fun sheet(indices: List<UInt>, to: String?) = export(indices, true, to)
            override fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported {
                threads += Thread.currentThread()
                return inner.export(indices, jpeg, to)
            }
            override fun progress(): Progress {
                threads += Thread.currentThread()
                return inner.progress()
            }
            override fun stop() = inner.stop()
        }
        // The process's own export thread and the count's pool, as the app hands them.
        assertTrue(
            Exports.start(
                around, exporter, scope, Exports.thread, kotlinx.coroutines.Dispatchers.Default,
                "/roll", listOf(0u, 1u), listOf("0.CR3", "1.CR3"), jpeg = true, whole = true,
            ),
        )
        Thread.sleep(400)
        exporter.inner.release.countDown()
        ended()
        assertTrue(threads.any { it.name == "oni-export" })
        assertFalse(threads.contains(screen.get()))
    }

    @Test
    fun oneJobAtATime() {
        val first = FakeExporter()
        assertTrue(start(first))
        assertTrue(Exports.running)
        assertEquals(setOf(WorkingService.Reason.EXPORT), WorkingService.wanted)
        // A second export is refused while the first runs, and leaves it as it was.
        assertFalse(start(FakeExporter(), listOf(7u)))
        assertEquals(3, Exports.job?.total)
        first.release.countDown()
        ended()
        // Twin: once it has ended, the next one starts.
        val next = FakeExporter()
        assertTrue(start(next, listOf(7u)))
        next.release.countDown()
        assertEquals(1, ended().total)
    }

    @Test
    fun doneSetsItsEnd() {
        val exporter = FakeExporter()
        start(exporter)
        assertNull(Exports.job?.ended)
        exporter.release.countDown()
        val job = ended()
        assertEquals(3, job.written)
        // The last photo first: it lies nearest the pocket. Twin: not in the order asked.
        assertEquals(listOf(2u, 1u, 0u), exporter.asked)
        assertFalse(job.halted)
        assertEquals("roll", job.roll)
        assertEquals(listOf("began", "ended"), around.heard.filter { it != "changed" })
    }

    @Test
    fun aStopGivesAStoppedEnd() {
        val exporter = FakeExporter()
        start(exporter)
        // Asked before the engine is seen begun, the stop is held, then passed on: nothing else releases this export.
        Exports.stop()
        val job = ended()
        assertTrue(exporter.stopped)
        assertNotNull(job.ended)
        assertTrue(job.ended!!.stopped)
        assertTrue(job.halted)
        assertEquals(1, job.written)
    }

    @Test
    fun aRefusalIsAFailedEnd() {
        val refusing = object : Exporter {
            override fun sheet(indices: List<UInt>, to: String?) = export(indices, true, to)
            override fun export(indices: List<UInt>, jpeg: Boolean, to: String?): Exported = error("no room left")
            override fun progress() = Progress(0u, 0u, false, false, Stage.WAITING, null)
            override fun stop() = Unit
        }
        start(refusing)
        val job = ended()
        assertEquals("no room left", job.failed)
        assertTrue(job.halted)
        assertEquals(0, job.written)
    }

    @Test
    fun theServicesReasonsEndEmpty() {
        val exporter = FakeExporter()
        start(exporter)
        assertTrue(WorkingService.Reason.EXPORT in WorkingService.wanted)
        // A Prepare's own reason is no business of the export's end.
        WorkingService.want(WorkingService.Reason.PREPARE)
        exporter.release.countDown()
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (WorkingService.Reason.EXPORT in WorkingService.wanted) {
            check(System.nanoTime() < until) { "the export never let go" }
            Thread.sleep(5)
        }
        assertEquals(setOf(WorkingService.Reason.PREPARE), WorkingService.wanted)
        WorkingService.release(WorkingService.Reason.PREPARE)
        assertTrue(WorkingService.wanted.isEmpty())
    }
}
