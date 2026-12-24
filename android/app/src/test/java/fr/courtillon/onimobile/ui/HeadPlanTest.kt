package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The head of an open roll's grid: where its pocket stands for each pixel scrolled, and which photos lie in it. */
class HeadPlanTest {
    private fun plan(count: Int = 36, shape: PocketShape = PocketShape.NOTCH, window: Size = Size(1080f, 2340f), shut: Boolean = false) =
        HeadPlan(window, 80f, 48f, Density(3f), 960f, shape, count, shut)

    @Test
    fun thePocketStandsClearOfThePhotosAllTheWayUp() {
        for (shape in PocketShape.entries) {
            val p = plan(shape = shape)
            assertFalse(shape.name, p.flat)
            for (i in 0..20) {
                val s = p.travel * i / 20
                assertTrue("${shape.name} at $i", p.pose(s).foot.y < p.top(0, s))
            }
            // In the bar: whole in the window, over the photos still to pass under it.
            val up = p.touched(p.travel)
            assertTrue("${shape.name} $up", up.right <= p.window.width && up.top >= 0f && up.bottom < p.bar)
            assertEquals(p.pose(p.travel), p.pose(p.travel + 900f))
        }
        // Twin: a foot led as the size is, eased, would be over the photos on its way.
        val p = plan()
        val eased = 0.25f * 0.25f * (3 - 0.5f)
        val foot = p.pose(0f).foot.y + (p.pose(p.travel).foot.y - p.pose(0f).foot.y) * eased
        assertTrue(foot > p.pose(p.travel / 4).foot.y + 40f)
    }

    @Test
    fun aRollOfAnyLengthSendsItsPocketUp() {
        for (count in listOf(1, 3, 12, 72)) {
            val p = plan(count)
            val rows = (count + p.columns - 1) / p.columns
            val most = p.tall + rows * p.pitch - (p.pitch - p.cell) + p.under - p.window.height
            assertTrue("$count photos", most >= p.travel - 0.5f)
        }
    }

    @Test
    fun aPhotoGoesUpOnceItIsUnderTheBarAndNeverBefore() {
        val p = plan()
        assertTrue(p.risen(0f).isEmpty())
        assertTrue(p.risen(p.travel).isEmpty())
        val row = p.risen(p.travel + p.pitch)
        assertEquals("the first of the first row alone", listOf(0), row.map { it.k })
        // Twin: a row further its three are in, the newest in front.
        val next = p.risen(p.travel + p.pitch * 1.78f)
        assertEquals(listOf(0, 1, 2), next.map { it.k })
        assertTrue(next.zipWithNext().all { (a, b) -> a.slot > b.slot })
    }

    @Test
    fun fiveAreSeenAtMostAndTheFanMovesWithoutAJump() {
        val p = plan(72)
        var was = p.risen(p.travel).associateBy { it.k }
        var s = p.travel
        while (s < p.travel + p.pitch * 8) {
            s += 3f
            val now = p.risen(s).associateBy { it.k }
            assertTrue("${now.size} at $s", now.size <= PocketStyle.prints + 2)
            for ((k, r) in now) was[k]?.let { assertTrue("photo $k at $s", kotlin.math.abs(it.slot - r.slot) < 0.12f) }
            was = now
        }
        assertEquals(PocketStyle.prints.toFloat() - 1, was.values.maxOf { it.slot }, 1f)
    }

    @Test
    fun aPhotoLeftIsShownUnderTheBarUnlessItWasInSightAtRest() {
        val p = plan()
        assertEquals(0f, p.start(0), 0f)
        assertEquals(0f, p.start(-1), 0f)
        for (k in 0 until 36) assertTrue("photo $k", p.sees(k, p.start(k)))
        // Twin: at rest the last one is out of sight.
        assertFalse(p.sees(35, 0f))
        val (first, up) = p.first(p.start(30))
        assertEquals(p.start(30), first / p.columns * p.pitch + up, 1f)
    }

    @Test
    fun onItsSideOrShortOfRoomThePocketStaysInTheBar() {
        for (p in listOf(plan(window = Size(2340f, 1080f)), plan(window = Size(1080f, 1100f)), plan(shut = true))) {
            assertTrue(p.flat)
            assertEquals(p.bar, p.tall, 0f)
            assertEquals(1f, p.share(0f), 0f)
        }
        assertFalse(plan().flat)
    }
}
