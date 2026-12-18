package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The band behind the carousel, read off the map it is drawn from. */
class DimTest {
    // At one pixel a dp a row is 40 px: the lens 1002 px down lies on a pixel's centre, and so does every mark below.
    private val one = Density(1f)
    private val tall = 2004
    private val step = 1f / 255f

    private fun alpha(pixel: Int) = (pixel ushr 24) / 255f

    /** The portrait map's value at `y` px down the stage, a quarter's centre. */
    private fun upright(y: Int): Float {
        val map = one.dimPlan(tall, 0.5f, null).bake(1, tall)
        return alpha(map[(y - 2) / 4])
    }

    @Test
    fun uprightTheBandHoldsAboutTheLensThenFeathersToTheFarDim() {
        val st = DS.DimStyle
        val lens = tall / 2
        val hold = (st.nearRows * DS.DialStyle.item.value).toInt()
        val feather = st.feather.value.toInt()
        assertEquals(1, one.dimPlan(tall, 0.5f, null).grid(1, tall).width)
        assertEquals(tall / 4, one.dimPlan(tall, 0.5f, null).grid(1, tall).height)
        assertEquals(st.near, upright(lens), step)
        assertEquals(st.near, upright(lens + hold), step)
        assertEquals(st.near, upright(lens - hold), step)
        // Smoothstep's half at mid-feather: halfway between near and far.
        assertEquals(0.435f, upright(lens + hold + feather / 2), step)
        assertEquals(0.435f, upright(lens - hold - feather / 2), step)
        assertEquals(st.far, upright(lens + hold + feather), step)
        assertEquals(st.far, upright(tall - 2), step)
        assertEquals(st.far, upright(2), step)
        // Twin: a quarter into the feather is darker than its middle, a quarter from its end lighter.
        assertTrue(upright(lens + hold + feather / 4) > 0.435f + step)
        assertTrue(upright(lens + hold + 3 * feather / 4) < 0.435f - step)
    }

    @Test
    fun onItsSideTheBandHoldsToTheColumnAndTheRightStaysNearlyBare() {
        val st = DS.DimStyle
        val span = DimSpan(DS.DialStyle.columnLead, DS.DialStyle.width)
        val (w, h) = 1600 to 808
        val plan = one.dimPlan(h, 0.5f, span)
        val g = plan.grid(w, h)
        assertEquals(w / 8, g.width)
        assertEquals(h / 8, g.height)
        val map = plan.bake(w, h)
        val at = { col: Int, row: Int -> alpha(map[row * g.width + col]) }
        val lensRow = (h / 2 - 4) / 8
        // Over the column the band is the upright one, row for row.
        for (row in 0 until g.height) assertEquals(plan.v((row + 0.5f) * 8), at(10, row), step)
        assertEquals(st.near, at(10, lensRow), step)
        // Far right, the far dim alone, whatever the height.
        for (row in 0 until g.height) assertEquals(st.far, at(g.width - 1, row), step)
        // Twin: the hold ends 48 dp past the column, and the band is gone a feather further.
        val held = ((span.start + span.width + st.sideHold).value / 8).toInt() - 1
        assertEquals(st.near, at(held, lensRow), step)
        val gone = ((span.start + span.width + st.sideHold + st.sideFeather).value / 8).toInt() + 1
        assertEquals(st.far, at(gone, lensRow), step)
        assertTrue(at((held + gone) / 2, lensRow) in st.far + step..st.near - step)
    }

    @Test
    fun theBandIsTheCanvasGreyAndNothingElse() {
        val ground = DS.Colour.ground.toArgb() and 0xFFFFFF
        val r = ground shr 16 and 0xFF
        assertEquals(r, ground shr 8 and 0xFF)
        assertEquals(r, ground and 0xFF)
        val maps = listOf(
            Density(2.625f).dimPlan(1800, 0.5f, null).bake(1, 1800),
            Density(2.625f).dimPlan(1000, 0.5f, DimSpan(DS.DialStyle.columnLead, DS.DialStyle.width)).bake(2000, 1000),
        )
        for (map in maps) for (p in map) assertEquals(ground, p and 0xFFFFFF)
    }
}
