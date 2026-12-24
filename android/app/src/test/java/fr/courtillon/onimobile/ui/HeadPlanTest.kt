package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.SpineStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** The head of an open roll's grid: where its pocket stands for each pixel scrolled, and what its spine shows. */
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
                val pose = p.pose(s)
                val spine = SpineStyle.deep * sin(Math.toRadians(pose.tilt.rise.toDouble())).toFloat() * pose.scale * 960f / PocketStyle.wide
                assertTrue("${shape.name} at $i", pose.foot.y + spine < p.top(0, s))
            }
            // In the bar: its spine alone, whole in the window and as wide as on Home, over the photos still to pass under it.
            assertEquals(SpineStyle.lies, p.pose(p.travel).tilt.rise, 0f)
            assertEquals(1f, p.pose(p.travel).scale, 0f)
            val up = p.touched(p.travel)
            assertTrue("${shape.name} $up", up.right <= p.window.width && up.top >= 0f && up.bottom <= p.bar + 8f)
            assertEquals(p.pose(p.travel), p.pose(p.travel + 900f))
        }
        // Twin: a foot led as the size is, eased, would be over the photos on its way.
        val p = plan()
        val eased = 0.25f * 0.25f * (3 - 0.5f)
        val foot = p.pose(0f).foot.y + (p.pose(p.travel).foot.y - p.pose(0f).foot.y) * eased
        assertTrue(foot > p.pose(p.travel / 4).foot.y + 20f)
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
