package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.ds.Grip
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.cropFormats
import fr.courtillon.onimobile.roll.croppingOf
import fr.courtillon.onimobile.ui.EditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The crop's tool open on a photo as the engine opened it, `side`s of its picture. */
private fun RollModel.cropped(w: Int, h: Int) = apply {
    val photo = scene(w, h, 5)
    picture = photo
    frame = photo
    cropping.stand(croppingOf(w = w * 6.0, h = h * 6.0), photo)
}

/** The crop's tool: the photo whole under its frame, its formats over its angle. */
abstract class CropShots(private val name: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun photo(w: Int = 1200, h: Int = 800) = model(paparazzi.context).cropped(w, h)

    protected fun shot(state: String, m: RollModel) =
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = Effect.Crop, raised = true) } } }, "crop_${name}_$state", 0, 1400L, 20)

    @Test
    fun opened() = shot("opened", photo())

    @Test
    fun framed() = shot("framed", photo().apply {
        cropping.lean(-4.5)
        cropping.choose(cropFormats[2])
        cropping.choose(cropFormats[2])
        cropping.slide(-700.0, 0.0)
    })

    @Test
    fun leaning() = shot("leaning", photo().apply {
        cropping.lean(6.2)
        cropping.straightening = true
    })
}

class CropTest : CropShots("phone", phone("fr")) {
    @Test
    fun tall() = shot("tall", photo(800, 1200).apply { cropping.draw(cropping.cut, Grip.TR, -900.0, 1200.0) })

    @Test
    fun turned() = shot("turned", photo().apply { cropping.quarter() })

    @Test
    fun mirrored() = shot("mirrored", photo().apply { cropping.mirror() })

    /** Under a finger, `m` as the tool left it. */
    private fun hand(m: RollModel, touches: suspend Finger.() -> Unit) = paparazzi.fingered(m, 3000, touches = {
        pause(30)
        touches()
    }) { EditorScreen(m, tool = Effect.Crop, raised = true) }

    private fun Finger.frame() = checkNotNull(named("Cadre du recadrage"))

    @Test
    fun aSideFollowsTheFinger() {
        val m = photo()
        val whole = m.cropping.cut
        hand(m) {
            val f = frame()
            drag(Offset(f.right - 50f, f.center.y), listOf(Offset(-f.width / 4, 0f)), steps = 12)
        }
        val drawn = m.cropping.cut
        assertEquals("its right side alone", whole.x - whole.w / 2, drawn.x - drawn.w / 2, 0.01)
        assertEquals(whole.h, drawn.h, 0.01)
        assertTrue("${drawn.w} of ${whole.w}", drawn.w / whole.w in 0.65..0.8)
    }

    @Test
    fun aFingerInTheMiddleCarriesThePhoto() {
        val m = photo().apply { cropping.choose(cropFormats[1]) }
        val was = m.cropping.cut
        hand(m) { drag(frame().center, listOf(Offset(120f, 0f)), steps = 12) }
        val slid = m.cropping.cut
        assertTrue("the photo goes with the finger, so its frame shows more of its left", slid.x < was.x)
        assertEquals(was.w, slid.w, 0.01)
    }

    /** The photo stands back while a handle is held past the frame's room, so a small frame grows in one drag. */
    @Test
    fun heldAtTheEdgeAHandleGoesOnGrowing() {
        val m = photo().apply { cropping.draw(cropping.cut, Grip.BR, -3800.0, -2500.0) }
        val was = m.cropping.cut.w
        hand(m) { frame().let { drag(Offset(it.right - 50f, it.center.y), listOf(Offset(48f, 0f)), steps = 6, rest = 30) } }
        val grown = m.cropping.cut.w / was
        assertTrue("$grown times, where the finger's own way is a twentieth", grown > 1.5)
    }

    /** Turned over by its key, the photo's frame goes to the other side with it, and back at a second tap. */
    @Test
    fun theMirrorsKeyTurnsThePhotoOver() {
        val m = photo().apply { cropping.draw(cropping.cut, Grip.R, -1800.0, 0.0) }
        val was = m.cropping.cut
        hand(m) { press("Miroir") }
        assertTrue(m.cropping.mirrored)
        assertEquals(-was.x, m.cropping.cut.x, 0.01)
        assertEquals(was.w, m.cropping.cut.w, 0.01)
    }

    @Test
    fun backLeavesThePhotoAsItWas() {
        val m = photo().apply { cropping.quarter() }
        hand(m) { press("Annuler le recadrage") }
        assertFalse(m.cropping.up)
        assertEquals(0, m.cropping.quarters)
        assertNull("its picture let go once the photo is back", m.cropping.picture)
        assertFalse(m.veiled)
    }
}

class CropSideTest : CropShots("side", phoneOnItsSide("fr"))
