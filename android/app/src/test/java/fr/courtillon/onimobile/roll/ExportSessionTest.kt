package fr.courtillon.onimobile.roll

import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.ExportFailure
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.OniException
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Stage

/** `photos` written to the roll's folder. */
private fun wrote(photos: List<UInt>, stopped: Boolean) =
    Exported("/r/exports", photos.map { "$it.jpg" }, photos, stopped, null, listOf(1.0, 1.0, 1.0, 1.0), 4.0)

/** One roll's exports without the engine: what is remembered and when, the phases, each tile's mark. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportSessionTest {
    /** Each session's own scope: no child of the test, so a finished export leaves nothing the test waits on. */
    private val scopes = mutableListOf<Job>()

    @After
    fun after() = scopes.forEach { it.cancel() }

    /**
     * `body` run in a snapshot of its own, never applied: its writes never reach the global snapshot, whose one watcher
     * in the JVM (Compose's, started by an earlier screenshot) would otherwise be left waiting for a looper that is gone.
     */
    private fun isolated(body: suspend TestScope.() -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter { runTest { body() } }
        } finally {
            own.dispose()
        }
    }

    private class Kept(vararg pairs: Pair<String, String>) : ExportMemory {
        val map = mutableMapOf(*pairs)
        override fun read(key: String) = map[key]
        override fun write(key: String, value: String) {
            map[key] = value
        }
    }

    /** An engine writing each asked photo in the order `order` gives, or failing with `refuse`. */
    private class Fake(val order: (List<UInt>) -> List<UInt> = { it }, val refuse: String? = null) : Exporter {
        var written = listOf<UInt>()
        var stops = 0
        var running = false
        override fun sheet(which: List<UInt>, to: String?): Exported = export(which, true, to).copy(files = listOf("/r/exports/sheet.jpg"))
        override fun export(which: List<UInt>, jpeg: Boolean, to: String?): Exported {
            refuse?.let { throw OniException.Failed(it) }
            written = order(which)
            return wrote(written, stops > 0)
        }
        override fun progress() = Progress(written.size.toUInt(), 0u, running, running, Stage.RENDERING, null)
        override fun exported(since: UInt) = written.drop(since.toInt())
        override fun awaiting() = listOf(2u)
        override fun stop() {
            stops++
        }
    }

    private fun TestScope.session(
        memory: ExportMemory = Kept(),
        engine: Exporter? = Fake(),
        path: String = "/r",
        dispatcher: kotlinx.coroutines.CoroutineDispatcher = StandardTestDispatcher(testScheduler),
        prepared: (Int) -> Boolean = { true },
    ) = ExportSession(
        path = path, photos = 6, flat = 5, engine = { engine }, memory = memory,
        scope = CoroutineScope(dispatcher + Job().also { scopes += it }),
        work = dispatcher, poll = dispatcher, io = dispatcher,
        now = { testScheduler.currentTime }, sizes = { it.size * 1000L }, prepared = prepared,
    )

    @Test
    fun choicesAreRememberedPerRollSeededByTheLastAndWrittenOnlyOnStart() = isolated {
        val memory = Kept("export:last" to "roll;tiff", "export:/b" to "photo;jpeg")
        val a = session(memory, path = "/a")
        assertTrue(a.roll)
        assertFalse(a.jpeg)
        val b = session(memory, path = "/b")
        assertFalse(b.roll)
        assertTrue(b.jpeg)
        a.jpeg = true
        assertNull(memory.map["export:/a"])
        a.start(open = 0)
        assertEquals("roll;jpeg", memory.map["export:/a"])
        assertEquals("roll;jpeg", memory.map["export:last"])
        val fresh = session(Kept(), path = "/c")
        assertFalse(fresh.roll)
        assertTrue(fresh.jpeg)
    }

    @Test
    fun theRollRunsThenEndsDoneWholeEveryTileWrittenTheFlatFieldAside() = isolated {
        val s = session(Kept("export:/r" to "roll;jpeg"))
        s.start(open = 3)
        assertTrue(s.phase is ExportPhase.Running)
        assertEquals(ExportMark.ASIDE, s.marks[5])
        assertEquals(ExportMark.WAITING, s.marks[0])
        advanceUntilIdle()
        val done = s.phase as ExportPhase.Done
        assertTrue(done.whole)
        assertEquals(5000L, done.bytes)
        assertEquals(List(5) { ExportMark.WRITTEN } + ExportMark.ASIDE, s.marks.toList())
        assertTrue(s.run.value!!.finished)
    }

    @Test
    fun aContactSheetIsOneJpegThatMarksNoPhotoAndStaysThisRolls() = isolated {
        val memory = Kept("export:/r" to "roll;tiff")
        val s = session(memory)
        s.writes = Writes.SHEET
        assertTrue(s.sheet && s.roll && s.choice.jpeg)
        s.start(open = 3)
        advanceUntilIdle()
        val done = s.phase as ExportPhase.Done
        assertEquals(listOf("/r/exports/sheet.jpg"), done.exported.files)
        assertTrue(done.whole)
        assertTrue(s.marks.none { it == ExportMark.WRITTEN })
        // The roll opens on it again, its photos still a TIFF each; the next roll opens on the photos.
        assertTrue(session(memory).run { sheet && !jpeg })
        assertFalse(session(memory, path = "/other").sheet)
        // Twin: the roll itself written marks its photos.
        s.writes = Writes.ROLL
        assertFalse(s.choice.jpeg)
        s.start(open = 3)
        advanceUntilIdle()
        assertTrue(s.marks.any { it == ExportMark.WRITTEN })
    }

    @Test
    fun onePhotoIsNeverWhole() = isolated {
        val s = session()
        s.start(open = 3)
        advanceUntilIdle()
        assertFalse((s.phase as ExportPhase.Done).whole)
        assertEquals(ExportMark.NONE, s.marks[5])
        assertEquals(ExportMark.WRITTEN, s.marks[3])
    }

    @Test
    fun landingsOutOfOrderAreCountedOnceAndToldInTheirOrder() = isolated {
        val s = session(dispatcher = UnconfinedTestDispatcher(testScheduler))
        val told = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { s.landed.toList(told) }
        s.begin(listOf(0, 1, 2))
        s.progressed(Progress(0u, 3u, true, true, Stage.RENDERING, 1u))
        assertEquals(ExportMark.WRITING, s.marks[1])
        s.landed(2)
        s.landed(0)
        s.landed(2)
        assertEquals(2, (s.phase as ExportPhase.Running).done)
        assertEquals(listOf(2, 0), told)
        s.progressed(Progress(2u, 3u, true, true, Stage.ENCODING, null))
        assertEquals(ExportMark.WAITING, s.marks[1])
        // Ended, so the run's clock rests.
        s.finish(wrote(listOf(2u, 0u), stopped = true), 0)
        assertEquals(ExportMark.NONE, s.marks[1])
    }

    @Test
    fun anEditMarksTheTileChangedAndLeavesTheDoneExportStale() = isolated {
        val s = session()
        s.start(open = 3)
        advanceUntilIdle()
        assertTrue(s.reopenPhase(3) is ExportPhase.Done)
        s.edited(4)
        assertTrue(s.reopenPhase(3) is ExportPhase.Done)
        s.edited(3)
        assertEquals(ExportMark.CHANGED, s.marks[3])
        assertEquals(ExportPhase.Idle, s.reopenPhase(3))
    }

    @Test
    fun aDonePhotoReopensOnlyOnThatPhotoAndTheSameChoices() = isolated {
        val s = session()
        s.start(open = 3)
        advanceUntilIdle()
        assertEquals(ExportPhase.Idle, s.reopenPhase(4))
        assertTrue(s.reopenPhase(3) is ExportPhase.Done)
        s.jpeg = false
        assertEquals(ExportPhase.Idle, s.reopenPhase(3))
    }

    @Test
    fun reconsideringOffersTheSameAgain() = isolated {
        val s = session()
        s.start(open = 3)
        advanceUntilIdle()
        s.reconsider()
        assertTrue(s.again)
        assertEquals(ExportPhase.Idle, s.phase)
    }

    @Test
    fun aRefusalEndsFailedWithItsWords() = isolated {
        val s = session(engine = Fake(refuse = "disk full"))
        s.start(open = 1)
        advanceUntilIdle()
        val failed = s.phase as ExportPhase.Failed
        assertEquals("disk full", failed.exported.failure?.reason)
        assertEquals(ExportMark.NONE, s.marks[1])
        assertTrue(s.run.value!!.failed)
    }

    @Test
    fun aStopBeforeTheEngineBeganWaitsForItsStepAndEndsStopped() = isolated {
        val engine = Fake()
        val s = session(engine = engine)
        s.begin(listOf(0))
        s.stop()
        assertEquals(0, engine.stops)
        s.finish(Exported("", listOf("a.jpg"), listOf(0u), stopped = false, failure = null, seconds = listOf(), total = 0.0), 0)
        assertTrue(s.phase is ExportPhase.Stopped)
    }

    @Test
    fun aFailureKeepsWhatWasWritten() = isolated {
        val s = session()
        s.begin(listOf(0, 1))
        s.landed(0)
        s.finish(Exported("", listOf("a.jpg"), listOf(0u), false, ExportFailure(1u, true, "no room"), listOf(), 0.0), 0)
        assertEquals(ExportMark.WRITTEN, s.marks[0])
        assertEquals(ExportMark.NONE, s.marks[1])
        assertTrue(s.phase is ExportPhase.Failed)
    }

    @Test
    fun anEndToldGivesTheChoicesBackEvenOnceAPhotoWasEdited() = isolated {
        val s = session(Kept("export:/r" to "roll;jpeg"))
        s.start(open = 3)
        advanceUntilIdle()
        s.edited(3)
        s.open(3)
        // Its end still told, the phase already back at rest: closing the screen must leave it for the choices.
        assertEquals(ExportPhase.Idle, s.phase)
        assertFalse(s.again)
        s.closed(told = true)
        assertTrue(s.again)
        // Twin: a halt left as it stands is told again.
        val halted = session()
        halted.begin(listOf(0, 1))
        halted.finish(wrote(listOf(0u), stopped = true), 0)
        halted.closed(told = false)
        assertTrue(halted.phase is ExportPhase.Stopped)
    }

    @Test
    fun aPhotoNeverMeasuredIsLeftOutOfTheRollAndItsSheet() = isolated {
        val engine = Fake()
        val s = session(Kept("export:/r" to "roll;jpeg"), engine, prepared = { it != 1 })
        assertEquals(listOf(0, 2, 3, 4), s.exportable())
        assertEquals(listOf(1), s.unmeasured())
        s.start(open = 3)
        advanceUntilIdle()
        assertEquals(listOf(0u, 2u, 3u, 4u), engine.written)
        assertTrue((s.phase as ExportPhase.Done).whole)
        s.writes = Writes.SHEET
        s.start(open = 3)
        advanceUntilIdle()
        assertEquals(listOf(0u, 2u, 3u, 4u), engine.written)
    }

    @Test
    fun aRollOpenedAgainTakesItsExportUpWhereItStands() = isolated {
        val engine = Fake().apply { written = listOf(4u, 3u); running = true }
        val s = session(Kept("export:/r" to "photo;tiff"), engine)
        val end = kotlinx.coroutines.CompletableDeferred<Exported?>()
        s.adopt(listOf(0, 2, 3, 4), ExportChoice(Writes.ROLL, jpeg = true), 0, 4) { end.await() }
        testScheduler.advanceTimeBy(1000)
        assertEquals(2, (s.phase as ExportPhase.Running).done)
        assertEquals(ExportMark.WRITTEN, s.marks[3])
        assertEquals(ExportMark.WAITING, s.marks[0])
        assertEquals(ExportChoice(Writes.ROLL, jpeg = true), s.last)
        s.stop()
        assertEquals("the export under way hears the stop", 1, engine.stops)
        end.complete(wrote(listOf(4u, 3u), stopped = true))
        advanceUntilIdle()
        assertTrue(s.phase is ExportPhase.Stopped)
    }
}
