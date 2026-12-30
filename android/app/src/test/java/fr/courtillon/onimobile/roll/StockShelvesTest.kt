package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** The stock list's shelves: what leads them, and what a search as people type it finds. */
class StockShelvesTest {
    private val brands = listOf(
        Brand("Générique", listOf(Stock("generic", "Négatif couleur générique"))),
        Brand("CineStill", listOf(Stock("800t", "CineStill 800T"))),
        Brand("Kodak", listOf(Stock("portra400", "Kodak Portra 400"), Stock("portra800", "Kodak Portra 800"), Stock("trix", "Kodak Tri-X 400"))),
        Brand("Lomography", listOf(Stock("lomo800", "Lomography Color Negative 800"))),
    )

    private fun found(query: String) = shelves(brands, listOf("portra800"), query).flatMap { it.stocks }.map { it.key }

    @Test
    fun theLastUsedLeadThenEveryMaker() {
        val all = shelves(brands, listOf("portra800", "gone", "800t"), " ")
        assertEquals(listOf(null, "Générique", "CineStill", "Kodak", "Lomography"), all.map { it.brand })
        assertEquals(listOf("portra800", "800t"), all.first().stocks.map { it.key })
        // None used yet, or none of this type: no empty shelf.
        assertEquals("Générique", shelves(brands, listOf("gone"), "").first().brand)
    }

    @Test
    fun aSearchReadsWordsAsTheyAreTyped() {
        assertEquals(listOf("portra400"), found("portra 400"))
        assertEquals(listOf("portra400"), found("PORT400"))
        assertEquals(listOf("trix"), found("trix"))
        assertEquals(listOf("trix"), found("tri-x"))
        assertEquals(listOf("generic"), found("negatif generique"))
        assertEquals(listOf("portra400", "portra800", "trix"), found("kodak"))
        assertEquals(emptyList<String>(), found("velvia"))
        // The words as typed win: "800t" is one film, not every 800 with a t in its name.
        assertEquals(listOf("800t"), found("800t"))
        // Twin: its letter and its figures alone would have let another in.
        assertTrue("lomo800" in found("800 t"))
    }

    @Test
    fun aNameLeavesItsMakersWordOut() {
        assertEquals("Portra 400", shortName("Kodak", "Kodak Portra 400"))
        assertEquals("Négatif couleur", shortName("Générique", "Négatif couleur générique"))
        assertEquals("Digital", shortName("Generic", "Digital"))
        assertEquals("Kodak", shortName("Kodak", "Kodak"))
        assertNotEquals("chrome", shortName("Lomo", "Lomochrome"))
    }

    @Test
    fun theLastUsedAreKeptNewestFirstOneFilmTypeAtATime() {
        val prefs = Prefs()
        fun took(key: String, film: Film = Film.COLOUR) = prefs.edit().also { RecentStocks.took(prefs, it, film, key) }.apply()
        prefs.edit().putString("stock:last:COLOUR", "gold").apply()
        // An older build kept the last one alone: it leads until another is used.
        assertEquals(listOf("gold"), RecentStocks.of(prefs, Film.COLOUR))
        listOf("a", "b", "a", "c", "d").forEach { took(it) }
        assertEquals(listOf("d", "c", "a", "b"), RecentStocks.of(prefs, Film.COLOUR))
        took("hp5", Film.MONOCHROME)
        assertEquals(listOf("hp5"), RecentStocks.of(prefs, Film.MONOCHROME))
        assertEquals("d", RecentStocks.of(prefs, Film.COLOUR).first())
        // A digital photo's films keep six.
        listOf("a", "b", "c", "d", "e", "f", "g").forEach { took(it, Film.DIGITAL) }
        assertEquals(listOf("g", "f", "e", "d", "c", "b"), RecentStocks.of(prefs, Film.DIGITAL))
    }
}
