package fr.courtillon.onimobile.shots

import android.app.Application
import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.leading
import fr.courtillon.onimobile.ui.tried
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** The films a digital photo is shot on, as the engine lists them: long, and their names of every length. */
internal val digitalFilms = listOf(
    "Générique" to listOf(
        "generic-neutral" to "Neutre",
        "generic-digital" to "Numérique",
    ),
    "Foma" to listOf(
        "foma-cine-ortho400" to "Foma Cine Ortho 400",
        "foma-fomapan100" to "Foma Fomapan 100",
        "foma-fomapan200" to "Foma Fomapan 200",
        "foma-fomapan400" to "Foma Fomapan 400",
        "foma-fomapan-cine100" to "Foma Fomapan Cine 100",
        "foma-fomapan-cine400" to "Foma Fomapan Cine 400",
        "foma-ortho400" to "Foma Ortho 400",
        "foma-retropan320" to "Foma Retropan 320",
    ),
    "Fujifilm" to listOf(
        "fujifilm-160nc" to "Fujifilm 160NC",
        "fujifilm-160nl" to "Fujifilm 160NL",
        "fujifilm-160npc" to "Fujifilm 160NPC",
        "fujifilm-160ns" to "Fujifilm 160NS",
        "fujifilm-200" to "Fujifilm 200",
        "fujifilm-400" to "Fujifilm 400",
        "fujifilm-acros" to "Fujifilm Acros",
        "fujifilm-c200" to "Fujifilm C200",
        "fujifilm-fujicolor100" to "Fujifilm Fujicolor 100",
        "fujifilm-natura1600" to "Fujifilm Natura 1600",
        "fujifilm-neopan400" to "Fujifilm Neopan 400",
        "fujifilm-neopan1600" to "Fujifilm Neopan 1600",
        "fujifilm-neopan-ortho" to "Fujifilm Neopan Ortho",
        "fujifilm-new-pro400" to "Fujifilm New Pro 400",
        "fujifilm-nexia400" to "Fujifilm Nexia 400",
        "fujifilm-nexia-a200" to "Fujifilm Nexia A200",
        "fujifilm-nexia-zoom-master800" to "Fujifilm Nexia Zoom Master 800",
        "fujifilm-pro160c" to "Fujifilm Pro 160C",
        "fujifilm-pro160nc" to "Fujifilm Pro 160NC",
        "fujifilm-pro160nh" to "Fujifilm Pro 160NH",
        "fujifilm-pro160ns" to "Fujifilm Pro 160NS",
        "fujifilm-pro160s" to "Fujifilm Pro 160S",
        "fujifilm-pro400h" to "Fujifilm Pro 400H",
        "fujifilm-pro800" to "Fujifilm Pro 800",
        "fujifilm-pro800z" to "Fujifilm Pro 800Z",
        "fujifilm-reala-ace" to "Fujifilm Reala Ace",
        "fujifilm-superia100" to "Fujifilm Superia 100",
        "fujifilm-superia200" to "Fujifilm Superia 200",
        "fujifilm-superia1600" to "Fujifilm Superia 1600",
        "fujifilm-superia-premium400" to "Fujifilm Superia Premium 400",
        "fujifilm-superia-reala" to "Fujifilm Superia Reala",
        "fujifilm-superia-venus400" to "Fujifilm Superia Venus 400",
        "fujifilm-superia-venus800" to "Fujifilm Superia Venus 800",
        "fujifilm-superia-xtra400" to "Fujifilm Superia X-TRA 400",
        "fujifilm-superia-xtra800" to "Fujifilm Superia X-TRA 800",
    ),
    "Ilford" to listOf(
        "ilford-delta100" to "Ilford Delta 100",
        "ilford-delta400" to "Ilford Delta 400",
        "ilford-delta3200" to "Ilford Delta 3200",
        "ilford-fp4" to "Ilford FP4",
        "ilford-hp5" to "Ilford HP5",
        "ilford-ortho" to "Ilford Ortho",
        "ilford-panf" to "Ilford Pan F",
        "ilford-sfx" to "Ilford SFX",
        "ilford-xp2" to "Ilford XP2",
    ),
    "Kodak" to listOf(
        "kodak-double-x" to "Kodak Double-X",
        "kodak-ektar100" to "Foma Fomapan 100",
        "kodak-gold200" to "Kodak Gold 200",
        "kodak-portra160" to "Kodak Portra 160",
        "kodak-portra160nc" to "Kodak Portra 160NC",
        "kodak-portra160vc" to "Kodak Portra 160VC",
        "kodak-portra400" to "Kodak Portra 400",
        "kodak-portra400nc" to "Kodak Portra 400NC",
        "kodak-portra400vc" to "Kodak Portra 400VC",
        "kodak-portra800" to "Kodak Portra 800",
        "kodak-portra800-push1" to "Kodak Portra 800 (Push 1)",
        "kodak-portra800-push2" to "Kodak Portra 800 (Push 2)",
        "kodak-tmax100" to "Kodak T-Max 100",
        "kodak-tmax400" to "Kodak T-Max 400",
        "kodak-tmax-p3200" to "Kodak T-Max P3200",
        "kodak-320txp" to "Kodak Tri-X 320",
        "kodak-400tx" to "Kodak Tri-X 400",
        "kodak-ultramax400" to "Kodak UltraMax 400",
        "kodak-verita200d" to "Kodak Verita 200D",
        "kodak-vision3-50d" to "Kodak Vision3 50D",
        "kodak-vision3-200t" to "Kodak Vision3 200T",
        "kodak-vision3-250d" to "Kodak Vision3 250D",
        "kodak-vision3-500t" to "Kodak Vision3 500T",
    ),
).map { (brand, stocks) -> Brand(brand, stocks.map { (key, name) -> Stock(key, name) }) }

/** The model on a single digital photo shot on `stock`. */
internal fun RollModel.digital(stock: String): RollModel = single().apply {
    folder = apart
    picture = placeholder(900, 600, grey = tileSeed(3))
    frame = picture
    looseShelves[Film.DIGITAL] = digitalFilms
    photo = photo?.copy(hasBase = false, laidFilm = Film.DIGITAL, stock = stock, stockName = digitalFilms.flatMap { it.stocks }.first { it.key == stock }.name)
}

/** The films last tried on a digital photo, the newest first. */
internal val tried6 = listOf("kodak-gold200", "kodak-portra400", "fujifilm-superia-xtra400", "ilford-hp5", "kodak-vision3-500t", "fujifilm-pro400h")

/** The digital films used last, as the phone kept them. */
internal fun RollModel.used(keys: List<String>) = apply {
    getApplication<Application>().getSharedPreferences("oni", 0).edit().putString("stock:recent:DIGITAL", keys.joinToString("\n")).commit()
}

/** How long the row takes to come to rest, in ms, and the frames drawn meanwhile. */
private const val SETTLED = 900L
private const val FPS = 20

/** A digital photo's films to try, a second row of swatches over the effects', their makers over it. */
abstract class FilmRowShots(private val name: String, device: DeviceConfig) {
    @get:Rule
    val paparazzi = paparazzi("fr", device)

    @After
    fun after() = done()

    protected fun shot(name: String, stock: String, open: Effect? = Effect.Stock, used: List<String> = emptyList()) {
        val m = model(paparazzi.context).digital(stock).used(used)
        // Drawn until the makers' row has brought its lit word whole.
        paparazzi.gif(ComposeView(paparazzi.context).apply { setContent { Screen { EditorScreen(m, tool = open) } } }, name, 0, SETTLED, FPS)
    }

    @Test
    fun chosen() = shot("films_$name", "kodak-portra400")

    /** The films used last lead it, the photo's own among them. */
    @Test
    fun lately() = shot("films_lately_$name", "kodak-portra400", used = tried6)
}

class FilmRowTest : FilmRowShots("row", phone("fr")) {
    /** A new photo, on the neutral film: the row at its start. */
    @Test
    fun start() = shot("films_start", "generic-neutral")

    /** A tap lights its film before the engine answers, the latest of several alone. */
    @Test
    fun aTapLightsItsFilmAtOnce() {
        val m = model(paparazzi.context).digital("generic-neutral")
        for (key in listOf("kodak-gold200", "kodak-portra400")) {
            m.chooseLooseStock(key)
            assertEquals(key, m.stockLit)
        }
        assertEquals("generic-neutral", m.photo?.stock)
        // Twin: another photo opened meanwhile shows its own film.
        m.photo = m.photo?.copy(index = 5u, stock = "ilford-hp5")
        assertEquals("ilford-hp5", m.stockLit)
    }

    @Test
    fun theRowHoldsEveryFilmUnderItsMakerInTheListsOrder() {
        val films = tried(digitalFilms)
        assertEquals(digitalFilms.flatMap { it.stocks }, films.map { it.stock })
        assertEquals(digitalFilms.size - 1, films.count { it.leads })
        assertEquals("Portra 400", films.first { it.stock.key == "kodak-portra400" }.name)
        // Twin: the first maker's run opens on no divider.
        assertFalse(films.first().leads)
    }

    /** A new photo, on the neutral film: the last used are still what is seen first. */
    @Test
    fun latelyOnANewPhoto() = shot("films_lately_new", "generic-neutral", used = tried6)

    @Test
    fun theLastUsedLeadTheRowEachStillUnderItsMaker() {
        val films = tried(digitalFilms, tried6)
        assertEquals(tried6, films.take(6).map { it.stock.key })
        assertEquals(digitalFilms.flatMap { it.stocks }, films.drop(6).map { it.stock })
        assertEquals("Gold 200", films.first().name)
        // The first maker's run now opens on a divider, and one film's two places are told apart.
        assertTrue(films[6].leads && films[6].maker == "Générique")
        assertEquals(films.size, films.map { it.key }.distinct().size)
    }

    /** Films tried under a maker move nothing in sight; the row gone back to shows them first, and another photo starts on them. */
    @Test
    fun aFilmTriedLeadsOnceTheHandGoesBack() {
        val m = model(paparazzi.context).digital("generic-neutral").used(tried6.drop(3))
        val opened = mutableListOf<Float>()
        val tried = mutableListOf<Float>()
        val back = mutableListOf<Float>()
        val next = mutableListOf<Float>()
        paparazzi.fingered(m, 6000, touches = {
            pause(20)
            opened += checkNotNull(named("Ilford HP5")).left
            press("Foma", whole = true)
            pause(40)
            tried += checkNotNull(named("Foma Fomapan 100")).left
            press("Foma Fomapan 100")
            tried += checkNotNull(named("Foma Fomapan 100")).left
            press("Récentes")
            pause(40)
            back += checkNotNull(named("Foma Fomapan 100")).left
            back += checkNotNull(named("Ilford HP5")).left
            press("Foma", whole = true)
            m.photo = m.photo?.copy(index = 5u, stock = "ilford-hp5")
            pause(40)
            next += checkNotNull(named("Foma Fomapan 100")).left
        }) { EditorScreen(m, tool = Effect.Stock) }
        assertEquals("foma-fomapan100", m.recentStocks(Film.DIGITAL).first())
        assertEquals("still under the finger", tried[0], tried[1], 1f)
        assertEquals("first of the row", opened[0], back[0], 1f)
        assertTrue("the others after it", back[1] > back[0])
        assertEquals("another photo starts on them", opened[0], next[0], 1f)
    }

    /** A digital photo opened, nothing touched: its films are there, whatever setting the last photo was left on. */
    @Test
    fun opened() = shot("films_opened", "kodak-portra400", open = null)

    @Test
    fun aDigitalPhotosFilmsLeadUntilAHandChooses() {
        assertEquals(Effect.Stock, leading(null, handed = false, digital = true))
        assertEquals(Effect.Kind, leading(Effect.Kind, handed = true, digital = true))
        // Twins: a setting taken up stays open on the next photo; a negative opens on its settings.
        assertEquals(null, leading(null, handed = true, digital = true))
        assertEquals(null, leading(null, handed = false, digital = false))
    }

    /** A digital photo of a roll laid on the desktop chooses its film too. */
    @Test
    fun aDigitalPhotoTakesItsFilmWhereverItLies() {
        val m = model(paparazzi.context).digital("kodak-portra400").apply { folder = "/roll" }
        assertTrue(m.takesStock && !m.loose)
        // Twin: a roll's negative keeps the roll's film.
        m.photo = m.photo?.copy(laidFilm = Film.COLOUR)
        assertFalse(m.takesStock)
    }

    /** Twin: another effect open, the row gives its place back to the control. */
    @Test
    fun away() = shot("films_away", "kodak-portra400", Effect.Kind)
}

class FilmRowCompactTest : FilmRowShots("row_compact", phone("fr").copy(screenWidth = 945, screenHeight = 1680))

class FilmRowLargeTypeTest : FilmRowShots("row_large_type", phone("fr").copy(fontScale = 2f))

class FilmRowLandscapeTest : FilmRowShots("row_landscape", phoneOnItsSide("fr"))
