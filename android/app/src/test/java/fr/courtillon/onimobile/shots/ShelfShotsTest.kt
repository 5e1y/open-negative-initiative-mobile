package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Home's shelf as the finger takes it from one roll to the next. */
class ShelfShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    @After
    fun after() = done()

    @Test
    fun oneRollUp() = shelf("shelf_1", 1, 0)

    /** Between two rolls: one lies down as the other stands. */
    @Test
    fun between() = shelf("shelf_between", 1, 138)

    @Test
    fun last() = shelf("shelf_last", 99, 0)

    private fun shelf(name: String, index: Int, offset: Int) {
        val m = model(paparazzi.context, true, Step.HOME)
        paparazzi.snapshot(name) { Screen { Home(m, scrolled = index, offset = offset) } }
    }
}
