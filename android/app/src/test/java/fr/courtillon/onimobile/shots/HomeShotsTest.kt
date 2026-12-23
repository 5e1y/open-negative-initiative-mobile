package fr.courtillon.onimobile.shots

import android.os.SystemClock
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Opening
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.PICK
import fr.courtillon.onimobile.roll.Phase
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.io.File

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

    /** What the key opens, asked: a photo from the gallery or the files, or a roll's folder. */
    @Test
    fun homeOpen() {
        val m = model(paparazzi.context, french, Step.HOME)
        paparazzi.snapshot("home_open$suffix") { Screen { Home(m) { choosing = true } } }
    }

    /** A single prepared roll: no hero, one pocket at the top, the key. */
    @Test
    fun homeOneRoll() {
        val m = model(paparazzi.context, french, Step.HOME).apply { rolls = rolls.take(1) }
        paparazzi.snapshot("home_one_roll$suffix") { Screen { Home(m) } }
    }

    /** The second pocket held down while it opens, counted: its words handed over, its bar under them, a Stop by the pill. */
    @Test
    fun homeOpeningPile() {
        val m = opening(model(paparazzi.context, french, Step.HOME), From.CARD, 1).apply { progress = reading() }
        paparazzi.snapshot("home_opening_pile$suffix") { Screen { Home(m) } }
    }

    /** A folder the pill picked opening: it comes first as blank prints, its words and bar under it, a Stop by the pill. */
    @Test
    fun homeOpeningKey() {
        val m = opening(model(paparazzi.context, french, Step.HOME), From.KEY, null)
        paparazzi.snapshot("home_opening_key$suffix") { Screen { Home(m) } }
    }

    /** A first launch: the empty home, its key asking for access in a sheet before the picker. */
    @Test
    fun homeFirst() {
        val m = first(Phase.UNASKED)
        paparazzi.snapshot("home_first$suffix") { Screen { Home(m) } }
    }

    /** Access just given: the empty home as on any day, the picker opening on its own. */
    @Test
    fun homeFirstGranted() {
        val m = first(Phase.GRANTED, justGranted = true)
        paparazzi.snapshot("home_first_granted$suffix") { Screen { Home(m) } }
    }

    /** Back without access: the card in the words' place with the blue, the key a plain keycap. */
    @Test
    fun homeFirstRefused() {
        val m = first(Phase.REFUSED)
        paparazzi.snapshot("home_first_refused$suffix") { Screen { Home(m) } }
    }

    /** Refused with rolls kept: the card over them takes the blue, the key a plain keycap. */
    @Test
    fun homeRefusedRolls() {
        val m = model(paparazzi.context, french, Step.HOME).apply { access = AccessState(Phase.REFUSED, pending = PICK) }
        paparazzi.snapshot("home_refused_rolls$suffix") { Screen { Home(m) } }
    }

    /** A roll tapped without access: the card risen as a sheet over the dimmed home. */
    @Test
    fun homeAccessSheet() {
        val m = model(paparazzi.context, french, Step.HOME).apply { access = AccessState(Phase.REFUSED, lost = rolls.first()) }
        paparazzi.snapshot("home_access_sheet$suffix") { Screen { Home(m) } }
    }

    private fun first(phase: Phase, justGranted: Boolean = false) = model(paparazzi.context, french, Step.HOME).apply {
        rolls = emptyList()
        access = AccessState(phase, justGranted = justGranted)
    }

    /** A folder of rolls picked: a snackbar above the key says so, the picker opening inside it. */
    @Test
    fun homeSlipRolls() {
        val m = model(paparazzi.context, french, Step.HOME).apply { slip = slipRolls() }
        paparazzi.snapshot("home_slip_rolls$suffix") { Screen { Home(m) } }
    }

    /** A folder of nothing readable: what it holds instead, counted. */
    @Test
    fun homeSlipNothing() {
        val m = model(paparazzi.context, french, Step.HOME).apply { slip = slipNothing() }
        paparazzi.snapshot("home_slip_nothing$suffix") { Screen { Home(m) } }
    }

    /** An empty folder, with no roll opened before: the snackbar above the key on an empty home. */
    @Test
    fun homeSlipEmpty() {
        val m = model(paparazzi.context, french, Step.HOME).apply {
            rolls = emptyList()
            slip = slipNothing(found = emptyMap())
        }
        paparazzi.snapshot("home_slip_empty$suffix") { Screen { Home(m) } }
    }

    /** Scrolled: the status bar's room on the ground, the pockets fading under it. */
    @Test
    fun homeScrolled() {
        val m = statesModel(paparazzi.context, french)
        paparazzi.snapshot("home_scrolled$suffix") { Screen { Home(m, scrolled = 5) } }
    }

    /** Every state a pocket shows: colour and black and white, to prepare, partly, exported, read-only, ghosts, twins. */
    @Test
    fun homeStates() {
        val m = statesModel(paparazzi.context, french)
        paparazzi.snapshot("home_states$suffix") { Screen { Home(m) } }
    }
}

/**
 * A roll opening for two seconds, so every sign of its wait shows: from roll `at`'s print, or from a folder the key
 * picked, never opened before, when `at` is null.
 */
internal fun opening(m: RollModel, from: From, at: Int?) = m.apply {
    busy = true
    val path = at?.let { rolls[it] } ?: File(File(rolls.first()).parentFile, "2025-01 Tri-X 400").path
    opening = Opening(path, from, SystemClock.uptimeMillis() - 2_000)
}

class HomeFrenchTest : HomeShots("fr", false, "")
class HomeFrenchLandscapeTest : HomeShots("fr", true, "_landscape")
class HomeEnglishTest : HomeShots("en", false, "_en")
class HomeEnglishLandscapeTest : HomeShots("en", true, "_en_landscape")

/** Home at a large font scale, upright and on its side: names shrink or wrap on their pocket, no word is cut. */
abstract class HomeLargeText(landscape: Boolean, private val suffix: String, scale: Float = 1.5f, private val name: String = "large_text") {
    @get:Rule
    val paparazzi = paparazzi("fr", (if (landscape) phoneOnItsSide("fr") else phone("fr")).copy(fontScale = scale))

    @After
    fun after() = done()

    @Test
    fun home() {
        val m = model(paparazzi.context, true, Step.HOME)
        paparazzi.snapshot("home_$name$suffix") { Screen { Home(m) } }
    }

    @Test
    fun homeEmpty() {
        if (name != "large_text") return
        val m = model(paparazzi.context, true, Step.HOME).apply { rolls = emptyList() }
        paparazzi.snapshot("home_empty_large_text$suffix") { Screen { Home(m) } }
    }

    @Test
    fun homeAccessSheet() {
        if (name != "large_text") return
        val m = model(paparazzi.context, true, Step.HOME).apply { access = AccessState(Phase.UNASKED, lost = PICK) }
        paparazzi.snapshot("home_access_sheet_large_text$suffix") { Screen { Home(m) } }
    }
}

class HomeLargeTextTest : HomeLargeText(false, "")
class HomeLargeTextLandscapeTest : HomeLargeText(true, "_landscape")

class HomeHugeTextTest : HomeLargeText(false, "", 2f, "huge_text")
class HomeHugeTextLandscapeTest : HomeLargeText(true, "_landscape", 2f, "huge_text")

/** Home on the smallest phone held upright, 360 by 640 dp: the empty pocket smaller. */
class HomeSmallTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

    @After
    fun after() = done()

    @Test
    fun home() {
        val m = statesModel(paparazzi.context, true)
        paparazzi.snapshot("home_small") { Screen { Home(m) } }
    }

    @Test
    fun homeEmpty() {
        val m = model(paparazzi.context, true, Step.HOME).apply { rolls = emptyList() }
        paparazzi.snapshot("home_empty_small") { Screen { Home(m) } }
    }
}

/** An open counted by the engine, 12 of its 36 photos read. */
private fun reading() = exportingProgress().copy(done = 12u, total = 36u)
