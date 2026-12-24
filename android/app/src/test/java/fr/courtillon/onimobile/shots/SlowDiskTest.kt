package fr.courtillon.onimobile.shots

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.Arrival
import fr.courtillon.onimobile.ui.ArrivalLayer
import fr.courtillon.onimobile.ui.LocalArrival
import fr.courtillon.onimobile.ui.LocalPerches
import fr.courtillon.onimobile.ui.LocalWorkshop
import fr.courtillon.onimobile.ui.Perches
import fr.courtillon.onimobile.ui.ProvidePockets
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Act
import uniffi.oni_mobile_ffi.Doing

/** A roll opened from a slow disk, its frames laid side by side to look at: the disk waited for, then each photo counted. */
abstract class SlowDisk(private val suffix: String, device: DeviceConfig) {
    private var arrival: Arrival? = null
    private var perches: Perches? = null
    private var middle = false
    private val strip = Strip { arrival?.waits == true || middle && perches?.waiting != null }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = device, theme = "android:Theme.Material.NoActionBar", snapshotHandler = strip, useDeviceResolution = true)

    @After
    fun after() = done()

    private fun said(act: Act, done: Int = 0) = Doing(act, done.toUInt(), if (act == Act.READING) 23u else 0u, emptyList(), null)

    private suspend fun frames(n: Int) = repeat(n) { withFrameNanos {} }

    /** The engine heard: the disk silent for `silent` frames, then its 23 photos one after the other. */
    private suspend fun RollModel.heard(silent: Int = 36) {
        doing = said(Act.WAITING)
        frames(silent)
        for (n in 0..23) {
            doing = said(Act.READING, n)
            frames(2)
        }
    }

    private fun play(ms: Long, m: RollModel, then: suspend (RollModel) -> Unit) {
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                Screen {
                    ProvidePockets(m) {
                        val a = LocalArrival.current!!.also { arrival = it }
                        val shop = LocalWorkshop.current!!
                        perches = LocalPerches.current
                        Box(Modifier.fillMaxSize()) {
                            RollScene(m) { Home(m) }
                            ArrivalLayer(m)
                        }
                        LaunchedEffect(Unit) {
                            frames(HELD)
                            if (!middle) shop.atHome(m.folder!!)!!.let { (face, box) -> a.begin(m.folder!!, face, box) }
                            then(m)
                        }
                    }
                }
            }
        }
        paparazzi.gif(view, "slow", 0, ms, FPS)
    }

    private fun home() = model(paparazzi.context, step = Step.HOME).apply { looks.set(folder!!, PocketLook(PocketShape.NOTCH, PocketPaper.WOVE)) }

    /** Its pocket at the foot, the line under it, then its grid, whose tiles are drawn one after the other. */
    @Test
    fun opened() {
        val m = home()
        val drawn = HashMap(m.tiles)
        play(6000, m) {
            m.opening = Opening(m.folder!!, From.CARD, SystemClock.uptimeMillis())
            m.heard()
            m.opening = null
            m.tiles.clear()
            m.grid = true
            m.step = Step.EDITOR
            for (i in 0 until 23) {
                m.drawing = i
                frames(if (i < 3) 14 else 2)
                m.tiles[i] = drawn[i] ?: placeholder(288, 192, grey = tileSeed(i))
            }
            m.drawing = null
        }
        strip.save("slow_disk_opened$suffix", from = HELD, most = 60, every = 3)
        assertTrue(strip.playing.any { it })
        assertEquals("the line goes as the grid is laid", false, strip.playing.last())
    }

    /** A roll still to prepare leaves for the middle, then goes home as the hand stops it. */
    @Test
    fun stopped() {
        middle = true
        val m = home()
        val to = m.rolls[2]
        play(4600, m) {
            m.opening = Opening(to, From.CARD, SystemClock.uptimeMillis())
            m.heard()
            m.opening = null
            m.doing = null
        }
        strip.save("slow_disk_stopped$suffix", from = HELD, most = 60, every = 2)
        assertTrue(strip.playing.any { it })
        assertEquals("Home is as it was", false, strip.playing.last())
    }

    private companion object {
        const val HELD = 12
        const val FPS = 30
    }
}

class SlowDiskTest : SlowDisk("", phone("fr"))

class SlowDiskSideTest : SlowDisk("_side", phoneOnItsSide("fr"))
