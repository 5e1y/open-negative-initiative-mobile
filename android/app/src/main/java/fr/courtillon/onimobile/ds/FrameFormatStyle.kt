package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FilmFormat

/** The frames a film may hold, each a piece of its own film cut round them, on the canisters' cells. Lengths in mm where said. */
object FrameFormatStyle {
    /** A cell's least width, and how much of the last one in view is seen, so the row is seen to slide. */
    val cell = StockStyle.cell
    const val cut = 0.5f
    /** The row's ends from the screen's sides, those of the canisters, and the air over it and under it. */
    val side = FilmStepStyle.side
    val over = DS.Space.s
    /** The canister's own square, and the most of it a piece of film takes. */
    val room = FilmStepStyle.can
    val wide = 60.dp
    val tall = 46.dp

    /** A piece of film, in mm: how high its film is, the frames on it, how many, and whether it is perforated. */
    class Piece(val film: Float, val frame: Size, val frames: Int, val perforated: Boolean) {
        val long = frames * (frame.width + gap)
    }

    /** The bare film between two frames, half of it at each end, in mm. */
    const val gap = 2f
    private const val narrow = 35f
    private const val roll = 61.5f

    /** The way each camera is held level; none for the frames left to the scans. */
    fun piece(f: FilmFormat): Piece = when (f) {
        FilmFormat.FULL -> Piece(narrow, Size(36f, 24f), 1, true)
        FilmFormat.HALF -> Piece(narrow, Size(17f, 24f), 2, true)
        FilmFormat.SIX_FOUR_FIVE -> Piece(roll, Size(42f, 56f), 1, false)
        FilmFormat.SIX_SIX -> Piece(roll, Size(56f, 56f), 1, false)
        FilmFormat.SIX_SEVEN -> Piece(roll, Size(70f, 56f), 1, false)
        FilmFormat.SIX_NINE -> Piece(roll, Size(84f, 56f), 1, false)
        FilmFormat.PANORAMIC -> Piece(narrow, Size(65f, 24f), 1, true)
    }

    /** A perforation along the film and across it, how far apart they are and how far from the film's edge, in mm. */
    val hole = Size(2f, 2.8f)
    const val pitch = 4.75f
    const val holeEdge = 1.9f
    val holeCorner = 0.5.dp
    val corner = 1.dp

    /** Left to the scans: the finder's four corners, their size, how long and how thick each is. */
    val finder = Size(44f, 32f)
    val finderArm = 9.dp
    val finderStroke = 1.5.dp
    val finderCorner = 3.dp

    /** A negative's bare film, from its lit corner to the other, and the scene each frame holds, light and shade exchanged:
     * its sky, the densest at the horizon, then its ridges from the farthest to the nearest, whose shade is all but bare film. */
    class Inks(val lit: Color, val base: Color, val sky: Color, val horizon: Color, val ridges: List<Color>)
    private val colour = Inks(
        Color(0xFFD58A52), Color(0xFFB9683A), Color(0xFF7D4A33), Color(0xFF3D2822), listOf(Color(0xFF6E4030), Color(0xFF935538), Color(0xFFB56B40)),
    )
    private val grey = Inks(
        Color(0xFFC2C3C5), Color(0xFF9C9EA0), Color(0xFF626365), Color(0xFF29292B), listOf(Color(0xFF555658), Color(0xFF77787A), Color(0xFF98999B)),
    )
    fun inks(film: Film): Inks = if (film == Film.MONOCHROME) grey else colour

    /** Each ridge's line, evenly spaced over a scene `scene` times wider than high, in shares of its height: a frame shows its middle. */
    const val scene = 2.8f
    val ridges = listOf(
        floatArrayOf(0.5f, 0.6f, 0.52f, 0.38f, 0.5f, 0.56f, 0.44f, 0.54f),
        floatArrayOf(0.7f, 0.62f, 0.66f, 0.62f, 0.68f, 0.58f, 0.66f, 0.7f),
        floatArrayOf(0.84f, 0.76f, 0.72f, 0.8f, 0.86f, 0.82f, 0.74f, 0.78f),
    )
}
