package fr.courtillon.onimobile.shots

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.roll.Drive
import fr.courtillon.onimobile.roll.Folders
import fr.courtillon.onimobile.roll.PRINT_SIDE
import fr.courtillon.onimobile.ui.FolderSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** The chooser under a finger: a folder gone into, its prints flying to their tiles, a photo opened, the whole put away. */
class FolderTripTest {
    private val strip = Strip { false }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone("fr"), theme = "android:Theme.Material.NoActionBar", snapshotHandler = strip, useDeviceResolution = true)

    private val top = File(scratch, "folder_trip").absoluteFile
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val chosen = mutableListOf<List<String>>()

    @After
    fun after() {
        scope.cancel()
        top.deleteRecursively()
    }

    private fun View.touch(x: Float, y: Float) {
        val down = SystemClock.uptimeMillis()
        for ((action, at) in listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40)) {
            MotionEvent.obtain(down, at, action, x, y, 0).let { dispatchTouchEvent(it); it.recycle() }
        }
    }

    /** The chooser over the disk's rolls, touched at each place of `at` once `RISEN` frames have passed, then again. */
    private fun play(vararg at: Pair<Float, Float>): Folders {
        for (roll in listOf("A", "B")) repeat(12) { File(top, "$roll/P${10 + it}.nef").run { parentFile!!.mkdirs(); createNewFile() } }
        val f = Folders(scope, Dispatchers.Unconfined, { listOf(Drive("SSD", top.path)) }) { null }
        f.ask(top.path, whole = true)
        for (path in f.shelf!!.folders.flatMap { File(it).listFiles()!!.map(File::getPath) }) {
            f.pictures[path] = scene(PRINT_SIDE, PRINT_SIDE * 2 / 3, path.hashCode() and 0x3F)
        }
        val view = ComposeView(paparazzi.context)
        view.setContent {
            Screen { FolderSheet(f) { chosen += it } }
            LaunchedEffect(Unit) {
                for ((x, y) in at) {
                    repeat(RISEN) { withFrameNanos {} }
                    view.touch(x, y)
                }
            }
        }
        paparazzi.gif(view, "folder_trip", 0, 1000L * (RISEN * (at.size + 1)) / FPS, FPS)
        return f
    }

    @Test
    fun intoAFolderThenAPhoto() {
        val f = play(ROW, TILE)
        strip.save("folders_trip", from = RISEN - 1, most = 10, every = 1)
        assertEquals("A", File(f.shelf!!.path).name)
        assertEquals(listOf(listOf(f.shelf!!.photos[1])), chosen)
    }

    @Test
    fun awayAtOnce() {
        val f = play(ROW, AWAY)
        assertFalse(f.open)
        assertTrue("nothing is opened", chosen.isEmpty())
        // Twin: the foot's bare middle puts nothing away.
        assertTrue(play(ROW, 540f to AWAY.second).open)
    }

    private companion object {
        const val FPS = 30
        const val RISEN = 24
        /** The first folder's row, the second tile of its first row, Annuler, on a phone of 1080 by 2400. */
        val ROW = 600f to 640f
        val TILE = 540f to 800f
        val AWAY = 176f to 2290f
    }
}
