package fr.courtillon.onimobile

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Choreographer
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.coverOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The ground round the photo is the canvas in After and in Before alike, on the phone's own surface and on the pictures
 * standing in for it. Run on the owner's phone alone (`connectedDebugAndroidTest`), never an emulator.
 */
@RunWith(AndroidJUnit4::class)
class BeforeGroundTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val roll = File(context.filesDir, "before-ground")
    private val ground = DS.Colour.ground.toArgb()
    private val prefs = context.getSharedPreferences("roll", 0)
    private lateinit var kept: Map<String, *>
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var m: RollModel
    private val copier = HandlerThread("pixel-copy").apply { start() }

    @Before
    fun lay() {
        // The person's rolls and lessons as they stand, given back once the test is done.
        kept = prefs.all.toMap()
        roll.deleteRecursively()
        roll.mkdirs()
        for (i in 0 until FRAMES) negative(File(roll, "frame$i.jpg"), i)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { m = ViewModelProvider(it)[RollModel::class.java] }
        // A launch reopens the roll left last: it is let finish before the test's own opens.
        until("the launch's own roll") { !m.busy }
        main {
            m.learnt()
            m.openRoll(roll.path)
        }
        // A roll never prepared goes through Prepare with its stock and window as laid.
        val ours = { m.folder == roll.path && !m.busy }
        until("the roll") { ours() && (m.step == Step.FILM || m.step == Step.EDITOR && m.photo != null) }
        if (m.step == Step.FILM) {
            main { m.toWindow() }
            until("the window", PREPARE_MS) { ours() && m.step == Step.WINDOW }
            main { m.prepare() }
        }
        until("the editor", PREPARE_MS) { ours() && m.step == Step.EDITOR && m.photo != null }
    }

    @After
    fun clear() {
        scenario.close()
        copier.quitSafely()
        prefs.edit().clear().apply {
            for ((k, v) in kept) when (v) {
                is String -> putString(k, v)
                is Int -> putInt(k, v)
                is Long -> putLong(k, v)
                is Float -> putFloat(k, v)
                is Boolean -> putBoolean(k, v)
                is Set<*> -> putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }.commit()
        coverOf(context, roll.path).deleteRecursively()
        roll.deleteRecursively()
    }

    @Test
    fun theSurfacesGroundIsTheCanvasInAfterAndBefore() {
        until("the first frame") { m.waiting == null }
        val surface = surface()
        val size = Rect(0, 0, surface.width, surface.height)
        // A photo opens fitted, where the engine says it lies on the surface.
        val photo = displayed()
        val after = copy(surface, size)
        main { m.compare(true) }
        settle()
        val before = copy(surface, size)
        main { m.compare(false) }
        settle()
        assertGround(after, before, photo, top = 0)
    }

    @Test
    fun thePicturesGroundIsTheCanvasInAfterAndBefore() {
        until("the first frame") { m.waiting == null }
        val stage = IntArray(2).let { at ->
            val s = surface()
            main { s.getLocationInWindow(at) }
            Rect(at[0], at[1], at[0] + s.width, at[1] + s.height)
        }
        main { m.togglePictures() }
        val shown = got("the picture") { m.picture }
        val after = copy(stage)
        main { m.compare(true) }
        got("the picture before") { m.before }
        settle()
        val before = copy(stage)
        main { m.compare(false) }
        // Fitted as `ContentScale.Fit` lays it, centred in the stage.
        val fit = minOf(stage.width().toFloat() / shown.width, stage.height().toFloat() / shown.height)
        val (w, h) = shown.width * fit to shown.height * fit
        val photo = Rect(
            ((stage.width() - w) / 2).toInt(),
            ((stage.height() - h) / 2).toInt(),
            ((stage.width() + w) / 2).toInt(),
            ((stage.height() + h) / 2).toInt(),
        )
        // The Before badge lies in the stage's top band, over the ground: that band alone is not judged.
        val badge = with(context.resources.displayMetrics) { ((DS.TagStyle.height + DS.Space.s * 2).value * density).toInt() }
        assertGround(after, before, photo, top = badge)
    }

    /** Every pixel off `photo`, but its filtered edge and the rows above `top`, the canvas in both shots. */
    private fun assertGround(after: Bitmap, before: Bitmap, photo: Rect, top: Int) {
        assertTrue("no photo found on the stage: $photo", photo.width() > 0 && photo.height() > 0)
        val edge = Rect(photo).apply { inset(-EDGE, -EDGE) }
        var off = 0
        for (y in top until after.height) for (x in 0 until after.width) {
            if (edge.contains(x, y)) continue
            off++
            val (a, b) = after.getPixel(x, y) to before.getPixel(x, y)
            if (a != ground || b != ground) {
                assertEquals("After at $x, $y", hex(ground), hex(a))
                assertEquals("Before at $x, $y", hex(ground), hex(b))
            }
        }
        // Twin: the check judged ground, not an empty margin.
        assertTrue("no ground round the photo: $photo in ${after.width} by ${after.height}", off > 0)
    }

    /** The photo's rect on the surface, as the engine last told it, whole pixels round it. */
    private fun displayed(): Rect {
        val b = got("where the photo lies") { m.displayed }.photo
        return Rect(b.left.toInt(), b.top.toInt(), kotlin.math.ceil(b.right).toInt(), kotlin.math.ceil(b.bottom).toInt())
    }

    private fun surface(): SurfaceView {
        var found: SurfaceView? = null
        scenario.onActivity { found = find(it.window.decorView) }
        return checkNotNull(found) { "no SurfaceView: the photo is not on the engine's surface" }
    }

    private fun find(v: View): SurfaceView? = when (v) {
        is SurfaceView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    private fun copy(surface: SurfaceView, size: Rect): Bitmap {
        val into = Bitmap.createBitmap(size.width(), size.height(), Bitmap.Config.ARGB_8888)
        copied { done -> PixelCopy.request(surface, into, done, Handler(copier.looper)) }
        return into
    }

    private fun copy(area: Rect): Bitmap {
        val into = Bitmap.createBitmap(area.width(), area.height(), Bitmap.Config.ARGB_8888)
        var window: android.view.Window? = null
        scenario.onActivity { window = it.window }
        copied { done -> PixelCopy.request(window!!, area, into, done, Handler(copier.looper)) }
        return into
    }

    private fun copied(request: (PixelCopy.OnPixelCopyFinishedListener) -> Unit) {
        val latch = CountDownLatch(1)
        var result = -1
        request { result = it; latch.countDown() }
        assertTrue("PixelCopy timed out", latch.await(5, TimeUnit.SECONDS))
        assertEquals("PixelCopy", PixelCopy.SUCCESS, result)
    }

    /** Before's blend has come to rest, whatever its crossfade, and two frames have drawn it. */
    private fun settle() {
        Thread.sleep(SETTLE_MS)
        frames(2)
    }

    /** `n` frames of the screen go by: the engine has drawn what it was told by then. */
    private fun frames(n: Int) {
        val latch = CountDownLatch(n)
        main {
            val tick = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    latch.countDown()
                    if (latch.count > 0) Choreographer.getInstance().postFrameCallback(this)
                }
            }
            Choreographer.getInstance().postFrameCallback(tick)
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    private fun main(f: () -> Unit) = instrumentation.runOnMainSync(f)

    private fun until(what: String, timeoutMs: Long = WAIT_MS, read: () -> Boolean) {
        got(what, timeoutMs) { if (read()) true else null }
    }

    /** What `read` answers on the main thread once it answers, within `timeoutMs`. */
    private fun <T : Any> got(what: String, timeoutMs: Long = WAIT_MS, read: () -> T?): T {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (true) {
            var got: T? = null
            main { got = read() }
            got?.let { return it }
            check(SystemClock.uptimeMillis() < end) { "$what did not come in $timeoutMs ms (said: ${m.said})" }
            Thread.sleep(POLL_MS)
        }
    }

    private fun hex(c: Int) = "#%08X".format(c)

    /** A colour negative of the test's own: an orange base, a gradient of densities, a frame's worth of shapes. */
    private fun negative(into: File, i: Int) {
        val b = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(Color.rgb(222, 140, 92))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(100f, 0f, 1100f, 0f, Color.rgb(200, 120, 80), Color.rgb(60, 30, 20), Shader.TileMode.CLAMP)
        c.drawRect(100f, 80f, 1100f, 720f, paint)
        paint.shader = null
        paint.color = Color.rgb(90 + 30 * i, 50, 40)
        c.drawCircle(400f + 120f * i, 400f, 140f, paint)
        into.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        b.recycle()
    }

    private companion object {
        const val FRAMES = 3
        const val WAIT_MS = 60_000L
        const val PREPARE_MS = 300_000L
        const val POLL_MS = 100L
        /** Longer than any crossfade between After and Before. */
        const val SETTLE_MS = 500L
        /** The blit's filtered edge round the photo, in pixels either side of it. */
        const val EDGE = 2
    }
}
