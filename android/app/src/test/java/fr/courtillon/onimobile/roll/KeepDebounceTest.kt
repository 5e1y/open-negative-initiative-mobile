package fr.courtillon.onimobile.roll

import android.app.Application
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** Edits written once a burst of them ends, so a kill costs at most the burst's last moment. */
@OptIn(ExperimentalCoroutinesApi::class)
class KeepDebounceTest {
    // Only for layoutlib's context: nothing is rendered.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val main = StandardTestDispatcher()

    @After
    fun after() = done()

    private fun dirty(m: RollModel) = m.getApplication<Application>().getSharedPreferences("roll", 0).getBoolean("dirty", false)

    /** Main's queue run until `job` ends, the engine's thread answering meanwhile. */
    private fun settle(job: Job) {
        val until = System.currentTimeMillis() + 5_000
        while (!job.isCompleted && System.currentTimeMillis() < until) {
            main.scheduler.advanceUntilIdle()
            Thread.sleep(5)
        }
        assertTrue(job.isCompleted)
    }

    @Test
    fun aBurstOfEditsIsWrittenOnce() = alone {
        val m = model(paparazzi.context)
        Dispatchers.setMain(main)
        val writes = AtomicInteger()
        m.flusher = {
            writes.incrementAndGet()
            null
        }
        m.keepSoon()
        main.scheduler.advanceTimeBy(KEEP_AFTER_MS / 3)
        m.keepSoon()
        main.scheduler.advanceTimeBy(KEEP_AFTER_MS / 3)
        assertTrue(dirty(m))
        val last = m.keepSoon()
        settle(last)
        assertEquals(1, writes.get())
        assertFalse(dirty(m))
    }

    @Test
    fun aRefusedWriteKeepsTheEditsMarked() = alone {
        val m = model(paparazzi.context)
        Dispatchers.setMain(main)
        m.flusher = { "Read-only file system" }
        settle(m.keepSoon())
        assertTrue(dirty(m))
        assertEquals("Read-only file system", m.trouble?.reason)
        // Said once: the next refused write of the same words raises nothing more.
        m.closeTrouble()
        settle(m.keepSoon())
        assertEquals(null, m.trouble)
    }

    @Test
    fun theWriteNeverRunsOnTheScreensThread() = alone {
        val m = model(paparazzi.context)
        Dispatchers.setMain(main)
        val on = java.util.concurrent.atomic.AtomicReference<Thread>()
        m.flusher = {
            on.set(Thread.currentThread())
            null
        }
        val screen = Thread.currentThread()
        settle(m.keepSoon())
        assertEquals("oni-work", on.get().name)
        assertFalse(on.get() === screen)
    }
}
