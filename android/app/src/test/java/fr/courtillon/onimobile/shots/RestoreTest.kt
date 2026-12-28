package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Ended
import fr.courtillon.onimobile.ui.endText
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.SNAPSHOT
import fr.courtillon.onimobile.roll.Snapshot
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.coverOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** A cold launch's restore, on the model as the app builds it: layoutlib lends the context, no engine is loaded. */
@OptIn(ExperimentalCoroutinesApi::class)
class RestoreTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val scheduler = TestCoroutineScheduler()
    private val path = File("build/restore-roll").apply { mkdirs() }.absolutePath

    private fun model(): RollModel {
        Dispatchers.setMain(StandardTestDispatcher(scheduler))
        return RollModel(FakeApp(paparazzi.context)).held()
    }

    private fun snapshotFile(m: RollModel) = File(coverOf(m.getApplication<android.app.Application>(), path), SNAPSHOT)

    /** The engine's thread answered and its answer taken on the main thread. */
    private fun settle(m: RollModel) {
        repeat(100) {
            scheduler.advanceUntilIdle()
            if (!m.busy) return
            Thread.sleep(50)
        }
    }

    @After
    fun after() = done()

    /** On the phone the main thread runs what the model launches at once, inside its constructor: no state may still be missing. */
    @Test
    fun aLaunchReadsNoStateBeforeItIsThere() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
        // Fails on what a launched coroutine throws, which ends the app on the phone.
        runTest { alone { assertEquals(Step.HOME, RollModel(FakeApp(paparazzi.context)).held().step) } }
    }

    @Test
    fun noSnapshotOrAPartialOneLeavesHome() = alone {
        val m = model()
        snapshotFile(m).delete()
        assertFalse(m.restore(path))
        assertEquals(Step.HOME, m.step)
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText("{\"name\":\"2024-11")
        assertFalse(m.restore(path))
        assertEquals(Step.HOME, m.step)
        assertNull(m.roll)
        assertTrue(m.live)
    }

    @Test
    fun aSnapshotLaysTheEditorOnItsPhoto() = alone {
        val m = model()
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText(Snapshot(roll(), frames.lastIndex, 11, 12, listOf(11)).json())
        assertTrue(m.restore(path))
        assertEquals(Step.EDITOR, m.step)
        assertEquals(roll().copy(refusal = null), m.roll)
        assertEquals(11, m.waiting)
        assertFalse(m.live)
    }

    @Test
    fun aRollStillToPrepareOpensOnItsName() = alone {
        val m = model()
        val bare = roll().copy(prepared = frames.map { false }, film = null, stock = null)
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText(Snapshot(bare, null, 0, 1, listOf()).json())
        assertTrue(m.restore(path))
        assertEquals(Step.OPENING, m.step)
        assertNull(m.waiting)
    }

    @Test
    fun aLaunchAfterACrashStaysOnHome() = alone {
        val m = model()
        m.allowed = { true }
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText(Snapshot(roll(), frames.lastIndex, 11, 12, listOf(11)).json())
        m.ended = Ended.Crash
        m.goBack(path)
        assertEquals(Step.HOME, m.step)
        assertNull(m.roll)
        assertFalse(m.busy)
        // Its line is still to be told, and the roll keeps where it was left.
        assertEquals(Ended.Crash, m.ended)
        assertTrue(snapshotFile(m).isFile)
        assertNull(m.returning())
        // The log it hands on says how it ended, on which version and phone; twin: memory taken back says so instead.
        val said = { t: Ended -> endText(paparazzi.context.resources, t, "0.1", "Android 17") }
        assertTrue(said(Ended.Crash).endsWith("\nONI mobile 0.1\nAndroid 17"))
        assertTrue(said(Ended.Memory(true)) != said(Ended.Crash))
        // Twin: memory taken back by the phone goes back to the photo.
        m.ended = Ended.Memory(true)
        m.goBack(path)
        assertEquals(Step.EDITOR, m.step)
        // That photo comes back out of its pocket, once.
        assertEquals(11, m.returning())
        assertNull(m.returning())
    }

    @Test
    fun anAppLeftOnHomeOpensThere() = alone {
        val m = model()
        m.allowed = { true }
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText(Snapshot(roll(), frames.lastIndex, 11, 12, listOf(11)).json())
        m.step = Step.HOME
        m.goBack(path)
        assertEquals(Step.HOME, m.step)
        assertNull(m.returning())
        // Twin: left in the editor, it goes back to the photo.
        m.step = Step.EDITOR
        m.goBack(path)
        assertEquals(11, m.returning())
    }

    /** Back before the engine answers: home at once, the engine's late answer dropped, the snapshot kept for next time. */
    @Test
    fun backBeforeTheEngineKeepsHomeAndTheSnapshot() = alone {
        val m = model()
        snapshotFile(m).apply { parentFile!!.mkdirs() }.writeText(Snapshot(roll(), frames.lastIndex, 11, 12, listOf(11)).json())
        assertTrue(m.restore(path))
        // The open goes to the engine's thread, which has no engine here and answers late with a refusal.
        scheduler.runCurrent()
        m.abandon()
        settle(m)
        assertEquals(Step.HOME, m.step)
        assertNull(m.roll)
        assertTrue(m.live)
        assertTrue(snapshotFile(m).isFile)
        // Twin: the same late refusal without Back drops the snapshot it could not open.
        val n = model()
        assertTrue(n.restore(path))
        scheduler.runCurrent()
        settle(n)
        assertEquals(Step.HOME, n.step)
        assertFalse(snapshotFile(n).isFile)
    }
}
