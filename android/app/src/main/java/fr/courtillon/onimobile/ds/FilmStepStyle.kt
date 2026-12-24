package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Prepare's first step: the roll's pocket over a row of canisters and one key. Times are in seconds. */
object FilmStepStyle {
    /** The canisters under the pocket: how many, the square each is drawn on, and the four small ones that lead to all. */
    const val cans = 3
    val can = 64.dp
    val few = 32.dp
    /** The row's ends from the screen's sides. */
    val side = DS.Space.sm
    /** What is seen of the fifth card where a row slides, and the least width a card keeps for its name before that is given up. */
    private val peek = 28.dp
    private val least = 80.dp
    /** The one width of a canister's card and of a format's, four whole in a row `across` wide. */
    fun card(across: Dp): Dp = maxOf((across - side - peek) / (cans + 1), minOf(least, (across - side) / (cans + 1)))
    /** How many lines a canister's name may take. */
    const val lines = 2
    /** The flat-field's thumbnail, a frame's shape. */
    val flatWide = 36.dp
    val flatTall = 24.dp
    /** The air before it in its capsule. */
    val flatPad = DS.Space.m

    /** The pocket rises into place on a spring let go after `rises`, passing it once. */
    const val rises = 0.12f
    const val riseSwings = 1.3f
    const val riseDamping = 0.72f
    /** Its photos then fall in one by one, the one on top last: when the first may, how far apart, how long each takes. */
    const val falls = 0.62f
    const val fallsApart = 0.105f
    const val fallsFor = 0.46f
    /** How the fall slows into the pocket, and the longest it waits for a photo not read yet. */
    const val fallEase = 2.6f
    const val fallsWait = 3f
    /** The pocket gives as each lands, `knock` units at most, from this share of its fall. */
    const val knock = 3.4f
    const val knockFrom = 0.72f
    const val knockFades = 9f
    const val knockSwings = 15f
    /** How closed the fan stands while empty. */
    const val shut = 0.1f
    /** The canisters and the key come in, then the film offered lands by itself; after the last photo it rests this long. */
    const val rowComes = 0.95f
    const val filmComes = 1.62f
    const val rests = 0.25f
    /** A pocket brought from its place on Home comes on this spring; the film offered lands this long after. */
    const val comeSwings = 1.5f
    const val comeDamping = 0.68f
    const val offered = 0.62f

    /** A canister picked flies to the pocket, swelling as it goes, then its colours spread over the paper from it. */
    const val fliesMs = 480
    const val spreadsMs = 620
    const val swells = 0.16f
    val arc = 26.dp
    /** They start this share of the canister wide, and end this many of the pocket's diagonals. */
    const val spreadFrom = 0.3f
    const val spreadTo = 1.1f
    /** Past this share the canister in the air is the one on the paper; the pocket gives `pressed` units under it. */
    const val covered = 0.2f
    const val pressed = 2.5f

    /** On to the measuring window: the top print climbs out, flies to the frame's place, the pocket gone under the screen. */
    const val climbs = 0.27f
    const val flies = 0.72f
    const val sinksFrom = 0.29f
    const val sinks = 0.75f
    const val windowFrom = 1f
    const val windowBy = 0.22f
    /** The head and the canisters are gone this soon; the window comes in over the frame once it lies there. */
    const val away = 0.16f
    const val leap = windowFrom + windowBy
}
