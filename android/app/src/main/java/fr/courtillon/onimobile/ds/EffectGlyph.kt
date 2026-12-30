package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The path of each engine `Glyph` constant (r11/tiles.md §7.1): Trinil's where it holds one, ONI's own on its grid otherwise. */
private val EFFECT_PATHS = mapOf(
    "BALANCE" to OniPaths.WHITE_BALANCE,
    "TEMPERATURE" to OniPaths.TEMPERATURE,
    "TINT" to TrinilPaths.WATER_DROP,
    // An ink is a drop, a light a disc, each with its letter.
    "CYAN" to OniPaths.INK_C,
    "MAGENTA" to OniPaths.INK_M,
    "YELLOW" to OniPaths.INK_Y,
    "RED" to OniPaths.LIGHT_R,
    "GREEN" to OniPaths.LIGHT_G,
    "BLUE" to OniPaths.LIGHT_B,
    "SATURATION" to OniPaths.SATURATION,
    "COLOUR_SAUCE" to OniPaths.COLOUR_SAUCE,
    "HUE_BANDS" to OniPaths.HUE_BANDS,
    "EXPOSURE" to OniPaths.EXPOSURE,
    "CONTRAST" to TrinilPaths.CONTRAST,
    "HIGHLIGHTS" to OniPaths.HIGHLIGHTS,
    "SHADOWS" to TrinilPaths.MOON,
    // Trinil's curve, held at either end.
    "WHITE_POINT" to OniPaths.WHITE_POINT,
    "BLACK_POINT" to OniPaths.BLACK_POINT,
    "HYPER_TONE" to OniPaths.HYPER_TONE,
    "SHOULDER" to OniPaths.SECRET_SAUCE,
    "PAPER" to OniPaths.PAPER,
    "COMPRESSION" to TrinilPaths.ARROW_MINIMIZE,
    "BLACK_LIFT" to OniPaths.BLACK_LIFT,
    "WHITE_LIFT" to OniPaths.WHITE_LIFT,
    "VIGNETTE" to OniPaths.VIGNETTE,
    "VIGNETTE_REACH" to OniPaths.VIGNETTE_REACH,
    "VIGNETTE_SHAPE" to OniPaths.VIGNETTE_SHAPE,
    "CHROME" to OniPaths.CHROME,
    "CANISTER" to TrinilPaths.FILM_ROLL,
    "APERTURE" to OniPaths.APERTURE,
    "GRAIN" to OniPaths.GRAIN,
    "GRAIN_SIZE" to OniPaths.GRAIN_SIZE,
    "HALATION" to OniPaths.HALATION,
    "HALATION_SIZE" to OniPaths.HALATION_SIZE,
    "BLOOM" to OniPaths.BLOOM,
    "FILM_EDGE" to OniPaths.FILM_EDGE,
    "LIGHT" to TrinilPaths.LIGHT_AERA,
    "LENS" to OniPaths.LENS,
    "SCAN" to TrinilPaths.FILE_SCAN,
    "CEILING" to OniPaths.HIGHLIGHT_CEILING,
    "FIELD" to OniPaths.FIELD,
)

/** The letters French reads otherwise: jaune and vert. */
private val FRENCH_PATHS = mapOf("YELLOW" to OniPaths.INK_J, "GREEN" to OniPaths.LIGHT_V)

/** The path of each engine `BlockGlyph` constant (§7.2). */
private val CATEGORY_PATHS = mapOf(
    "FILM" to TrinilPaths.FILM_ROLL,
    "COLOUR" to TrinilPaths.COLOR_PALETTE,
    "LIGHTING" to TrinilPaths.LIGHT_BULB_ON,
    "TONE" to TrinilPaths.PRINTER,
    "PROOF" to TrinilPaths.DISPLAY,
    "EFFECTS" to TrinilPaths.SPARKLE,
    "FLAT_FIELD" to TrinilPaths.LIGHT_AERA,
    "LENS" to OniPaths.LENS,
    "FILTRATION" to OniPaths.FILTER,
    "HIGHLIGHT_DETAIL" to OniPaths.HIGHLIGHT_CEILING,
    "SCAN_PROFILE" to TrinilPaths.SCAN,
)

/** An effect's glyph by the engine's `Glyph` constant ("BALANCE" … "CEILING"), its letter `french` or English; none for "NONE" or a new one. */
fun effectIcon(name: String, size: Dp = DS.Touch.glyph, french: Boolean = false): ImageVector? =
    (FRENCH_PATHS[name].takeIf { french } ?: EFFECT_PATHS[name])?.let { trinilAt(it, size) }

/** A category's glyph by the engine's `BlockGlyph` constant; a slider set for none or a new one. */
fun categoryIcon(name: String?, size: Dp): ImageVector = trinilAt(CATEGORY_PATHS[name] ?: TrinilPaths.SLIDERS_HORIZONTAL, size)

/** An unnamed effect's glyph by its control's kind: "SLIDER", "CHOICE" or "KEYS"; a slider otherwise. */
fun kindIcon(kind: String, size: Dp): ImageVector = trinilAt(
    when (kind) {
        "CHOICE" -> TrinilPaths.LIST
        "KEYS" -> TrinilPaths.KEYBOARD
        else -> TrinilPaths.SLIDER_HORIZONTAL
    },
    size,
)

/** The black's point, laid on bare film: a pipette over the curve's black end. */
fun baseIcon(size: Dp): ImageVector = trinilAt(OniPaths.PICK_BLACK, size)

/** The measuring window: a frame inside the photo's. */
fun frameIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.VIEWPORT, size)

/** The dust and scratches healed: a bandage. */
fun dustIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.BANDAGE, size)

/** The laboratory for ruined negatives: a flask. */
fun labIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.LAB_FLASK, size)

/** The amount of what is laid, over its picture: a slider's tracks. */
fun doseIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.SLIDERS_HORIZONTAL, size)

/** A single photo's type, negative or positive: a frame of two halves, minus and plus. */
fun kindOfPhotoIcon(size: Dp): ImageVector = trinilAt(OniPaths.PHOTO_KIND, size)

/** A negative's conversion: a palette. */
fun conversionIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.COLOR_PALETTE, size)

/** An idle effect's lock, its line 1 dp so it stands small beside a glyph. */
fun lockIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.LOCK_LOCKED, size, 1.dp)

/** Every constant `effectIcon` draws, in the engine's order, for the specimen. */
val EFFECT_GLYPHS = EFFECT_PATHS.keys.toList()

/** Every constant `categoryIcon` draws, in the engine's order. */
val CATEGORY_GLYPHS = listOf(
    "FILM", "COLOUR", "LIGHTING", "TONE", "PROOF", "EFFECTS", "FLAT_FIELD", "LENS",
    "FILTRATION", "HIGHLIGHT_DETAIL", "SCAN_PROFILE",
)

/** The crop's tool: two corners laid across. */
fun cropIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.CROP, size)

/** The photo turned over. */
fun mirrorIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.MIRROR, size)
