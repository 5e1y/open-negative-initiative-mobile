package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.AccessDialog
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The home screen in each state, upright and on its side, in French and in English: `suffix` names the variant. */
abstract class HomeShots(locale: String, landscape: Boolean, private val suffix: String) {
    @get:Rule
    val paparazzi = paparazzi(locale, if (landscape) phoneOnItsSide(locale) else phone(locale))

    private val french = locale == "fr"

    @After
    fun after() = done()

    @Test
    fun home() {
        val m = model(paparazzi.context, french, Step.HOME)
        paparazzi.snapshot("home$suffix") { Screen { Home(m) } }
    }

    @Test
    fun homeEmpty() {
        val m = model(paparazzi.context, french, Step.HOME)
        m.rolls = emptyList()
        paparazzi.snapshot("home_empty$suffix") { Screen { Home(m) } }
    }

    /** A roll opening: the key stays blue and its words stay, the covers wait. */
    @Test
    fun homeBusy() {
        val m = model(paparazzi.context, french, Step.HOME)
        m.busy = true
        paparazzi.snapshot("home_busy$suffix") { Screen { Home(m) } }
    }

    /** All-files access asked for: Autoriser is the one blue, the open key a plain keycap under the dialog. */
    @Test
    fun homeAccess() {
        val m = model(paparazzi.context, french, Step.HOME)
        paparazzi.snapshot("home_access$suffix") {
            Screen {
                Home(m, asking = true)
                AccessDialog({}) {}
            }
        }
    }

    /** Scrolled past the masthead: the mark pinned small at the top, the grid fading under it. */
    @Test
    fun homeScrolled() {
        val m = statesModel(paparazzi.context, french)
        paparazzi.snapshot("home_scrolled$suffix") { Screen { Home(m, scrolled = 5) } }
    }

    /** Every promise a cover makes: where it opens, what is ready, to prepare, a count, nothing known, and twins. */
    @Test
    fun homeStates() {
        val m = statesModel(paparazzi.context, french)
        paparazzi.snapshot("home_states$suffix") { Screen { Home(m) } }
    }
}

class HomeFrenchTest : HomeShots("fr", false, "")
class HomeFrenchLandscapeTest : HomeShots("fr", true, "_landscape")
class HomeEnglishTest : HomeShots("en", false, "_en")
class HomeEnglishLandscapeTest : HomeShots("en", true, "_en_landscape")
