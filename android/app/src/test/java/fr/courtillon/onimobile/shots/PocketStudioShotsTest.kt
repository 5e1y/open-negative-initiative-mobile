package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.PocketLook
import fr.courtillon.onimobile.ds.PocketPaper
import fr.courtillon.onimobile.ds.PocketShape
import fr.courtillon.onimobile.ds.PocketTint
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Rule
import org.junit.Test

/** The screen a roll's pocket is dressed on: upright, on its side, in English, on a small phone and in large text. */
abstract class PocketStudioShots(private val french: Boolean, private val suffix: String, config: app.cash.paparazzi.DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi(if (french) "fr" else "en", config)

    @After
    fun after() = done()

    protected fun shot(name: String, look: PocketLook) {
        val m = model(paparazzi.context, french, Step.HOME)
        val path = m.rolls.first()
        m.looks.set(path, look)
        paparazzi.snapshot("pocket_studio_$name$suffix") { Screen { Dressed(m, path) } }
    }

    @Test
    fun string() = shot("string", PocketLook(PocketShape.STRING, PocketPaper.KRAFT, PocketTint.BARE))
}

class PocketStudioTest : PocketStudioShots(true, "", phone("fr")) {
    @Test
    fun envelope() = shot("envelope", PocketLook(PocketShape.ENVELOPE, PocketPaper.LAID, PocketTint.FILM))

    @Test
    fun case() = shot("case", PocketLook(PocketShape.CASE, PocketPaper.CANVAS, PocketTint.BLACK))
}
class PocketStudioLandscapeTest : PocketStudioShots(true, "_landscape", phoneOnItsSide("fr"))
class PocketStudioEnglishTest : PocketStudioShots(false, "_en", phone("en"))
class PocketStudioSmallTest : PocketStudioShots(true, "_small", phone("fr").copy(screenWidth = 945, screenHeight = 1680))
class PocketStudioHugeTextTest : PocketStudioShots(true, "_huge_text", phone("fr").copy(fontScale = 2f))
