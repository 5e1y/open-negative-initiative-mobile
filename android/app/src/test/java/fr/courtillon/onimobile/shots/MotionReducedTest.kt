package fr.courtillon.onimobile.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.MotionPolicy
import fr.courtillon.onimobile.ds.Screens
import fr.courtillon.onimobile.ds.Surface
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import kotlin.math.abs

/** Every frame of a run, kept in order as where its red and its blue lie: whole frames would fill the heap. */
private class Reel : SnapshotHandler {
    val frames = mutableListOf<Seen>()

    override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int) = object : SnapshotHandler.FrameHandler {
        override fun handle(image: BufferedImage) {
            frames += Seen(box(image, red = true), box(image, red = false))
        }

        override fun close() {}
    }

    override fun close() {}
}

/** A frame's red square and blue square, each the box of its pixels, null where there is none. */
private class Seen(val red: IntArray?, val blue: IntArray?)

/** The box of the pixels where `red` leads (or blue, if not), null where there is none. */
private fun box(image: BufferedImage, red: Boolean): IntArray? {
    var (l, t, r, b) = listOf(Int.MAX_VALUE, Int.MAX_VALUE, -1, -1)
    for (y in 0 until image.height) for (x in 0 until image.width) {
        val p = image.getRGB(x, y)
        val (cr, cb) = (p shr 16 and 0xFF) to (p and 0xFF)
        val lead = if (red) cr - cb else cb - cr
        if (lead > LEAD) {
            l = minOf(l, x); t = minOf(t, y); r = maxOf(r, x); b = maxOf(b, y)
        }
    }
    return if (r < 0) null else intArrayOf(l, t, r, b)
}

/**
 * With the system's animations off, a screen lies in its place at once, never grown into it, and the one it replaces is
 * gone within the crossfade; with them on, the newcomer grows in.
 */
class MotionReducedTest {
    private val frames = Reel()

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = phone("fr"),
        theme = "android:Theme.Material.NoActionBar",
        snapshotHandler = frames,
        useDeviceResolution = true,
    )

    @After
    fun after() = done()

    /** The frames of a screen handed from blue to red `AT` ms in, under `reduced`, from the hand-over on. */
    private fun run(reduced: Boolean, still: Boolean = false): List<Seen> {
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                CompositionLocalProvider(LocalMotion provides MotionPolicy(reduced)) {
                    var shown by remember { mutableIntStateOf(0) }
                    LaunchedEffect(Unit) {
                        val start = withFrameNanos { it }
                        while (withFrameNanos { it } - start < AT * NS) Unit
                        shown = 1
                    }
                    Surface(ground = Ground.GROUND) {
                        Screens(shown, Modifier.fillMaxSize(), still = still) { n ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(SIDE.dp).background(if (n == 0) Color.Blue else Color.Red))
                            }
                        }
                    }
                }
            }
        }
        paparazzi.gif(view, "", 0, END, FPS)
        return frames.frames.toList().also { frames.frames.clear() }
    }

    @Test
    fun aScreenLiesInPlaceAtOnceAndTheLastIsGoneWithinTheCrossfade() {
        val all = run(reduced = true)
        val step = 1000 / FPS
        val final = all.last().red!!
        val after = all.drop((AT / step).toInt())
        val seen = after.mapNotNull { it.red }
        assertTrue("the newcomer shows", seen.isNotEmpty())
        // Within a pixel, an edge pixel half covered crossing the threshold as the square fades in.
        val off = seen.map { b -> b.indices.maxOf { abs(b[it] - final[it]) } }
        assertTrue("the newcomer never moves nor grows: $off", off.all { it <= 1 })
        // The last screen is gone once the crossfade and a frame or two have passed.
        val gone = ((DS.Motion.crossfadeMs + SLACK) / step)
        assertTrue("the last screen lingers", after.drop(gone).all { it.blue == null })
    }

    @Test
    fun withAnimationsOnTheNewcomerFadesInWithoutGrowing() {
        val all = run(reduced = false)
        val step = 1000 / FPS
        val final = all.last().red!!
        val sizes = all.drop((AT / step).toInt()).mapNotNull { it.red }.map { it[2] - it[0] }.distinct()
        // Direction §5: a screen comes by opacity alone; within a pixel for an edge crossing the threshold.
        assertTrue("it never grows: $sizes against ${final[2] - final[0]}", sizes.all { abs(it - (final[2] - final[0])) <= 1 })
    }

    @Test
    fun theFadeThroughNeverShowsBothScreensAtOnce() {
        val both = run(reduced = false).count { it.red != null && it.blue != null }
        assertTrue("both screens show together in $both frames", both == 0)
    }

    @Test
    fun underAFlightTheNewcomerLiesWholeAndTheLastGoesAtOnce() {
        val step = 1000 / FPS
        val after = run(reduced = false, still = true).drop((AT / step).toInt() + 2)
        assertTrue("the screens still crossfade under a flight", after.all { it.red != null && it.blue == null })
    }
}

/** The hand-over's time, the run's length and its frame rate, in ms and frames a second; a square's side in dp. */
private const val AT = 60L
private const val END = 600L
private const val FPS = 100
private const val NS = 1_000_000L
private const val SIDE = 160
/** A channel's lead over the other for a pixel to count as the square's. */
private const val LEAD = 24
/** Frames' worth of slack past the crossfade, in ms. */
private const val SLACK = 40
