package fr.courtillon.onimobile.ds

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.graphics.luminance
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A pocket: where its prints lie, when it opens, how they lean with the scroll, the colours it takes from its canister. */
class PocketTest {
    private val laid = PocketLayout(PocketStyle.wide)

    @Test
    fun anOpenFanStandsHigherAndWiderThanAShutOne() {
        val (shut, open) = List(5) { laid.print(it, 5, 0f) } to List(5) { laid.print(it, 5, 1f) }
        for (k in 0 until 5) assertTrue("print $k rises", open[k].rect.top < shut[k].rect.top)
        assertTrue(open.first().rect.right - open.last().rect.left > shut.first().rect.right - shut.last().rect.left)
        // Shut, each print still shows over the front; open, none stands past the room the pocket is given.
        assertTrue(shut.all { it.rect.top < laid.slit })
        assertTrue(open.all { it.rect.top >= 0f })
    }

    @Test
    fun theFirstPrintIsTheRightmostAndTheFanIsEven() {
        val fan = List(5) { laid.print(it, 5, 1f) }
        assertTrue(fan.zipWithNext().all { (a, b) -> a.rect.center.x > b.rect.center.x && a.lean > b.lean })
        assertEquals(0f, fan[2].lean, 1e-4f)
        assertEquals(laid.box.width / 2, laid.print(0, 1, 1f).rect.center.x, 1e-3f)
    }

    @Test
    fun theFingerTakesUpThePrintItIsOver() {
        val under = List(5) { laid.under(laid.box.width * (0.18f + 0.16f * it), 5) }
        assertEquals(listOf(4, 3, 2, 1, 0), under)
        assertEquals(4, laid.under(-10f, 5))
        assertEquals(0, laid.under(laid.box.width + 10f, 5))
    }

    @Test
    fun aPocketIsWholeNearTheMiddleAndShutAtTheEdges() {
        fun open(at: Float) = pocketOpen(at, PocketStyle.near, PocketStyle.plateau, PocketStyle.fall)
        assertEquals(1f, open(PocketStyle.near), 0f)
        assertEquals(1f, open(PocketStyle.near + PocketStyle.plateau), 1e-4f)
        assertEquals(0f, open(1f), 1e-4f)
        assertTrue(open(0.75f) in 0.05f..0.95f)
    }

    /** A frame every 16 ms. */
    private class Frames : MonotonicFrameClock {
        private var now = 0L
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            now += 16_000_000L
            return onFrame(now)
        }
    }

    /** The lean of the prints through a brisk scroll of half a second and the rest after it, one a frame. */
    private suspend fun leans(damping: Float): List<Float> = withContext(Frames()) {
        val out = mutableListOf<Float>()
        var t = 0f
        swing(PocketStyle.swayStiffness, damping, 0f, { dt ->
            t += dt
            if (t < 0.5f) PocketStyle.swayMost else null
        }) { out += it }
        out
    }

    @Test
    fun thePrintsLeanAndSettleWithoutEverPassingTheirPlace() = runTest {
        val calm = leans(PocketStyle.swayDamping)
        assertTrue(calm.max() in 1f..PocketStyle.swayMost + 1e-3f)
        assertTrue("never past upright: ${calm.min()}", calm.min() >= -1e-3f)
        assertEquals(0f, calm.last(), 0.02f)
        // Twin: a loose spring passes both.
        val loose = leans(0.4f)
        assertTrue(loose.max() > PocketStyle.swayMost && loose.min() < -0.05f)
    }

    private fun coloursOf(stock: String): PocketColours {
        val art = ImageIO.read(File("src/test/resources/canisters/$stock.png"))
        return pocketColours(art.getRGB(0, 0, art.width, art.width.coerceAtMost(art.height), null, 0, art.width), art.width)
    }

    @Test
    fun aPocketTakesItsFilmsColours() {
        val ektar = coloursOf("kodak-ektar100").face
        assertTrue("Ektar is yellow: $ektar", ektar.red > 0.7f && ektar.green > 0.5f && ektar.blue < 0.45f)
        val cine = coloursOf("cinestill-800t").face
        assertTrue("CineStill 800T is red: $cine", cine.red > 0.6f && cine.green < 0.4f && cine.blue < 0.4f)
        val hp5 = coloursOf("ilford-hp5").face
        assertTrue("HP5 is white: $hp5", hp5.luminance() > 0.7f)
    }

    @Test
    fun aNameIsReadableOnEveryPocket() {
        val stocks = File("src/test/resources/canisters").listFiles()!!.map { it.nameWithoutExtension }
        for (stock in stocks) coloursOf(stock).run { assertTrue("$stock: ${contrast(face, ink)}", contrast(face, ink) >= 4.5f) }
        // Twin: white on Ektar's yellow is not.
        assertFalse(contrast(coloursOf("kodak-ektar100").face, PocketStyle.inkLight) >= 4.5f)
        assertTrue(abs(contrast(PocketStyle.inkLight, PocketStyle.inkLight) - 1f) < 1e-4f)
    }
}
