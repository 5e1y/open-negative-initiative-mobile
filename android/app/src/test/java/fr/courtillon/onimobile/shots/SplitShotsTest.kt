package fr.courtillon.onimobile.shots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.roll.Split
import fr.courtillon.onimobile.roll.SplitScan
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.SplitHold
import fr.courtillon.onimobile.ui.SplitPage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A scan of `n` photos side by side on a strip of film, as a flatbed hands it over, its photos' places known. */
private fun strip(n: Int, seed: Int, tall: Int = 300, each: Float = 1.5f, name: String = "strip$seed"): SplitScan {
    val (edge, gap) = tall / 6 to tall / 20
    val own = tall - 2 * edge
    val w = (own * each).toInt()
    val wide = gap + n * (w + gap)
    val film = android.graphics.Bitmap.createBitmap(wide, tall, android.graphics.Bitmap.Config.ARGB_8888)
    film.eraseColor(0xFFB9744A.toInt())
    val on = android.graphics.Canvas(film)
    val places = (0 until n).map { i ->
        val x = gap + i * (w + gap)
        on.drawBitmap(scene(w, own, seed + i).asAndroidBitmap(), x.toFloat(), edge.toFloat(), null)
        Rect(x / wide.toFloat(), edge / tall.toFloat(), (x + w) / wide.toFloat(), (edge + own) / tall.toFloat())
    }
    return read(SplitScan("/roll/$name.tif", wide / tall.toFloat(), places), film.asImageBitmap())
}

private fun read(s: SplitScan, picture: ImageBitmap) = s.apply {
    this.picture = picture
    read = true
}

private fun strips() = Split("/roll", listOf(strip(6, 1), strip(6, 11), strip(5, 21), strip(6, 31)), asked = false)

/** Two half frames on a scan, side by side on the phone two by two. */
private fun halves() = Split("/roll", List(4) { strip(2, 41 + 2 * it, tall = 400, each = 0.7f) }, asked = false)

/** The scans of several photos parted: told apart, up close, and the photos on their way to their places. */
class SplitShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    private fun shot(name: String, s: Split, hold: SplitHold) = paparazzi.snapshot(name) { Screen { SplitPage(m, s, hold) } }

    @Test
    fun counting() = shot("split_counting", strips(), SplitHold(at = 1.05f))

    @Test
    fun table() = shot("split_table", strips(), SplitHold(at = 4f))

    @Test
    fun halvesInTwos() = shot("split_halves", halves().also { it.scans[2].leaveWhole(true) }, SplitHold(at = 4f))

    @Test
    fun alone() = shot("split_alone", Split("/singles", listOf(strip(2, 51, tall = 500, each = 0.7f)), asked = false), SplitHold(at = 4f))

    @Test
    fun near() = shot("split_near", strips(), SplitHold(at = 4f, near = 1))

    @Test
    fun takenOut() = shot("split_near_out", strips().also { it.scans[1].takeOut(0, true) }, SplitHold(at = 4f, near = 1))

    @Test
    fun nearWhole() = shot("split_near_whole", strips().also { it.scans[1].leaveWhole(true) }, SplitHold(at = 4f, near = 1))

    @Test
    fun flying() = shot("split_flying", strips(), SplitHold(at = 4f, flying = 0.3f))

    @Test
    fun landed() = shot("split_landed", strips(), SplitHold(at = 4f, flying = 2f))
}

class SplitLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun table() = paparazzi.snapshot("split_table_landscape") { Screen { SplitPage(model(paparazzi.context), strips(), SplitHold(at = 4f)) } }

    @Test
    fun near() = paparazzi.snapshot("split_near_landscape") { Screen { SplitPage(model(paparazzi.context), strips(), SplitHold(at = 4f, near = 1)) } }
}

class SplitLargeTextTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 1.3f))

    @After
    fun after() = done()

    @Test
    fun near() = paparazzi.snapshot("split_near_large_text") { Screen { SplitPage(model(paparazzi.context), strips(), SplitHold(at = 4f, near = 1)) } }
}

/** A roll parted, at its first step: the word that parts it again beside the flat-field's. */
class SplitAgainShotsTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    @After
    fun after() = done()

    @Test
    fun film() = paparazzi.snapshot("split_again") {
        val m = model(paparazzi.context, step = Step.FILM).allTiles().apply { roll = roll!!.copy(photos = roll!!.photos.map { "$it.oniframe" }) }
        Screen { Inspected { FilmStep(m) } }
    }
}

/** The hand on a scan up close: a side follows its finger, and stops at the photo beside. */
class SplitGestureTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** Photo 0's right side after the finger drew its grip `by` across. The photo keeps 44 dp to a 1080 px screen's sides. */
    private fun drawn(by: Float): Split {
        val s = strips()
        val grip = Offset(1080 - 44 * density, 1200f)
        paparazzi.fingered(m, 2500, touches = { drag(grip, listOf(Offset(by, 0f)), steps = 8, rest = 3) }) { SplitPage(m, s, SplitHold(at = 4f, near = 0)) }
        return s
    }

    private val density = 420 / 160f
    private val side = DS.Touch.target.value * density

    @Test
    fun aSideFollowsTheFinger() {
        val (own, now) = strips().scans[0].views[0].place to drawn(-2 * side).scans[0].views[0].place
        assertTrue("the side came in: ${now.right} from ${own.right}", now.right < own.right - 0.02f)
        assertEquals("the other sides stay", own.left, now.left, 1e-4f)
    }

    // Twin: as far outwards, the side stops at the photo beside it and goes no further.
    @Test
    fun aSideStopsAtTheNextPhoto() {
        val views = drawn(side).scans[0].views
        assertEquals(views[1].place.left, views[0].place.right, 1e-3f)
    }
}
