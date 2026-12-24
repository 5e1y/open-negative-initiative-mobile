package fr.courtillon.onimobile.shots

import androidx.compose.runtime.Composable
import fr.courtillon.onimobile.ui.StockSheet
import org.junit.After
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Stock

/** A colour list as long as the engine's own, its names whole as the engine gives them. */
internal val long = listOf(
    "Générique" to listOf("Azur générique", "Négatif couleur générique", "Redscale générique"),
    "Agfa" to listOf("Agfa Ultra 50", "Agfa Vista 400"),
    "CineStill" to listOf("CineStill 50D", "CineStill 400D", "CineStill 800T"),
    "Fujifilm" to listOf("Fujifilm C200", "Fujifilm Nexia Zoom Master 800", "Fujifilm Pro 400H", "Fujifilm Superia Premium 400", "Fujifilm Superia X-TRA 400"),
    "Kodak" to listOf("Kodak Ektar 100", "Kodak Gold 200", "Kodak Portra 160", "Kodak Portra 400", "Kodak UltraMax 400"),
    "Lomography" to listOf("Lomography LomoChrome Metropolis", "Lomography LomoChrome Turquoise"),
).map { (brand, names) -> Brand(brand, names.map { Stock(keys[it] ?: it, it) }) }

private val keys: Map<String, String> get() = mapOf(
    "Négatif couleur générique" to "generic-color-negative", "CineStill 800T" to "cinestill-800t", "Fujifilm Pro 400H" to "fujifilm-pro400h",
    "Fujifilm Superia X-TRA 400" to "fujifilm-superia-xtra400", "Kodak Ektar 100" to "kodak-ektar100", "Kodak Gold 200" to "kodak-gold200",
    "Kodak Portra 160" to "kodak-portra160", "Kodak Portra 400" to "kodak-portra400",
)

@Composable
private fun Stocks(searched: String? = null, films: List<Film>? = null) = StockSheet(
    true, Film.COLOUR, long, "kodak-portra400", {}, { listOf("kodak-portra400", "kodak-gold200", "cinestill-800t") },
    films = films, searched = searched,
) {}

/** The stock list upright: its shelves, a search, a search that finds nothing, a single photo's with its tabs. */
class StockSheetTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr"))

    @After
    fun after() = done()

    @Test
    fun open() = paparazzi.snapshot("stock_sheet") { Screen { Stocks() } }

    @Test
    fun searched() = paparazzi.snapshot("stock_sheet_searched") { Screen { Stocks("superia") } }

    @Test
    fun none() = paparazzi.snapshot("stock_sheet_none") { Screen { Stocks("velvia") } }

    @Test
    fun loose() = paparazzi.snapshot("stock_sheet_single") { Screen { Stocks(films = listOf(Film.COLOUR, Film.MONOCHROME, Film.DIGITAL)) } }
}

/** With type at 200 %: fewer to a row, every name whole. */
class StockSheetLargeTypeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phone("fr").copy(fontScale = 2f))

    @After
    fun after() = done()

    @Test
    fun open() = paparazzi.snapshot("stock_sheet_large_type") { Screen { Stocks() } }
}

class StockSheetLandscapeTest {
    @get:Rule
    val paparazzi = paparazzi("fr", phoneOnItsSide("fr"))

    @After
    fun after() = done()

    @Test
    fun open() = paparazzi.snapshot("stock_sheet_landscape") { Screen { Stocks() } }
}
