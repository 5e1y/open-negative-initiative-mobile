package fr.courtillon.onimobile.roll

import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModelStore
import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.ui.Kept
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Core
import uniffi.oni_mobile_ffi.Displayed
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.NoHandle
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Watcher

/** An engine counting what is handed back, and telling its watcher. */
private class HeldCore : Core(NoHandle) {
    val trims = AtomicInteger()
    val laid = AtomicInteger()
    var watcher: Watcher? = null
    lateinit var open: Photo

    override fun watch(watcher: Watcher) { this.watcher = watcher }
    override fun trim(deep: Boolean) { trims.incrementAndGet() }
    override fun flush(): String? = null
    override fun layShared() { laid.incrementAndGet() }
    override fun panel(): List<Block> = emptyList()
    override fun rested(): Boolean = false
    override fun photo(): Photo = open
    override fun frames(): List<FrameMark> = emptyList()
    override fun displayed(): Displayed? = null
}

/** What the app gives back as the system caches it, whatever screen it was left from. */
@OptIn(ExperimentalCoroutinesApi::class)
class MemoryTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val core = HeldCore()

    @After
    fun after() {
        Kept.tiles.evictAll()
        Engines.core = null
        done()
    }

    /** Covers kept past half their room. */
    private fun fill() {
        val one = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888).asImageBitmap()
        var i = 0
        while (Kept.tiles.size() < Kept.tiles.maxSize() / 2) Kept.tiles.put("${i++}|1", 0L to listOf(one))
    }

    private fun until(what: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!what() && System.currentTimeMillis() < end) Thread.sleep(5)
        assertTrue("timed out", what())
    }

    @Test
    fun thePocketsAreGivenBackFromTheEditorToo() = alone {
        Engines.core = core
        val app = model(paparazzi.context, step = Step.EDITOR).getApplication<Application>()
        fill()
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertTrue("hidden alone, it keeps them", Kept.tiles.size() >= Kept.tiles.maxSize() / 2)
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertTrue(Kept.tiles.size() <= Kept.tiles.maxSize() / 4)
        until { core.trims.get() == 2 }
    }

    @Test
    fun aModelGoneGivesNothingBackAnyMore() = alone {
        Engines.core = core
        val m = model(paparazzi.context, step = Step.EDITOR)
        val app = m.getApplication<Application>()
        ViewModelStore().apply { put("m", m) }.clear()
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        Thread.sleep(100)
        assertEquals(0, core.trims.get())
    }

    @Test
    fun whatARollSaysTogetherIsLaidOnceItsPhotosAreRead() = alone {
        Engines.core = core
        val m = model(paparazzi.context, step = Step.EDITOR)
        val main = TestCoroutineScheduler()
        Dispatchers.setMain(StandardTestDispatcher(main))
        core.open = m.photo!!.copy(canUndo = !m.photo!!.canUndo)
        core.watcher!!.shared()
        until { main.advanceTimeBy(20); main.runCurrent(); m.photo == core.open }
        assertEquals(1, core.laid.get())
        // Twin: with no photo open there is nothing to lay it on.
        m.photo = null
        core.watcher!!.shared()
        repeat(20) { main.advanceTimeBy(20); main.runCurrent(); Thread.sleep(5) }
        assertEquals(1, core.laid.get())
    }
}
