package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.PICK_PHOTOS
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** Home's photos: none, one, a few, many, their tiles still to come, picked and taken out; upright and on its side. */
abstract class SinglesShots(private val locale: String, landscape: Boolean, private val suffix: String, scale: Float = 1f) {
    @get:Rule
    val paparazzi = paparazzi(locale, (if (landscape) phoneOnItsSide(locale) else phone(locale)).copy(fontScale = scale))

    @After
    fun after() = done()

    private fun photos(n: Int, blank: Set<Int> = emptySet(), laid: RollModel.(List<String>) -> Unit = {}): RollModel =
        model(paparazzi.context, locale == "fr", Step.HOME).apply { laid(singles(n, blank)) }

    @Test
    fun none() = photos(0).let { m -> paparazzi.snapshot("photos_none$suffix") { Screen { Home(m) } } }

    @Test
    fun one() = photos(1).let { m -> paparazzi.snapshot("photos_one$suffix") { Screen { Home(m) } } }

    @Test
    fun three() = photos(3).let { m -> paparazzi.snapshot("photos_three$suffix") { Screen { Home(m) } } }

    @Test
    fun forty() = photos(40).let { m -> paparazzi.snapshot("photos_forty$suffix") { Screen { Home(m) } } }

    @Test
    fun scrolled() = photos(40).let { m -> paparazzi.snapshot("photos_scrolled$suffix") { Screen { Home(m, scrolled = 6, offset = 90) } } }

    /** Just added: the photos at the head stand as their quiet squares, one could not be read, the key says it works. */
    @Test
    fun toCome() {
        val m = photos(14, blank = setOf(0, 1, 2, 7)) { singles.unread[it[7]] = Unit }
        paparazzi.snapshot("photos_to_come$suffix") { Screen { Home(m) } }
    }

    @Test
    fun picking() {
        lateinit var all: List<String>
        val m = photos(14) { all = it }
        paparazzi.snapshot("photos_picking$suffix") { Screen { Home(m) { picked = setOf(all[1], all[4], all[5]) } } }
    }

    @Test
    fun takenOut() {
        val m = photos(14) { takeOut(it.take(3)) }
        paparazzi.snapshot("photos_taken_out$suffix") { Screen { Home(m) } }
    }

    @Test
    fun from() = photos(5).let { m -> paparazzi.snapshot("photos_from$suffix") { Screen { Home(m) { choosing = true } } } }

    @Test
    fun refused() {
        val m = photos(5) { access = AccessState(Phase.REFUSED, pending = PICK_PHOTOS) }
        paparazzi.snapshot("photos_refused$suffix") { Screen { Home(m) } }
    }
}

class SinglesFrenchTest : SinglesShots("fr", false, "")
class SinglesFrenchLandscapeTest : SinglesShots("fr", true, "_landscape")
class SinglesEnglishTest : SinglesShots("en", false, "_en")
class SinglesLargeTextTest : SinglesShots("fr", false, "_large_text", 1.5f)
class SinglesHugeTextLandscapeTest : SinglesShots("fr", true, "_huge_text_landscape", 2f)

/** On the smallest phone, 360 by 640 dp, the two spaces and the key still share a row. */
class SinglesSmallTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

    @After
    fun after() = done()

    @Test
    fun none() {
        val m = model(paparazzi.context, true, Step.HOME).apply { singles(0) }
        paparazzi.snapshot("photos_none_small") { Screen { Home(m) } }
    }

    @Test
    fun few() {
        val m = model(paparazzi.context, true, Step.HOME).apply { singles(4) }
        paparazzi.snapshot("photos_few_small") { Screen { Home(m) } }
    }
}
