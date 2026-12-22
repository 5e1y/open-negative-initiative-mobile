package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The path of each engine `Glyph` constant (r11/tiles.md §7.1): Trinil's where it holds one, ONI's own on its grid otherwise. */
private val EFFECT_PATHS = mapOf(
    "BALANCE" to OniPaths.WHITE_BALANCE,
    "TEMPERATURE" to OniPaths.TEMPERATURE,
    "TINT" to TrinilPaths.WATER_DROP,
    "FILTER_RED" to OniPaths.FILTER_TOP,
    "FILTER_GREEN" to OniPaths.FILTER_LEFT,
    "FILTER_BLUE" to OniPaths.FILTER_RIGHT,
    "SATURATION" to OniPaths.SATURATION,
    "EXPOSURE" to OniPaths.EXPOSURE,
    "CONTRAST" to TrinilPaths.CONTRAST,
    "HIGHLIGHTS" to OniPaths.HIGHLIGHTS,
    "SHADOWS" to TrinilPaths.MOON,
    // The curve's two ends, and Trinil's own curve held at its middle.
    "WHITE_POINT" to OniPaths.WHITE_POINT,
    "BLACK_POINT" to OniPaths.BLACK_POINT,
    "SHOULDER" to TrinilPaths.CURVE,
    "PAPER" to OniPaths.PAPER,
    "COMPRESSION" to TrinilPaths.ARROW_MINIMIZE,
    "BLACK_LIFT" to OniPaths.BLACK_LIFT,
    "WHITE_LIFT" to OniPaths.WHITE_LIFT,
    "VIGNETTE" to OniPaths.VIGNETTE,
    "CHROME" to OniPaths.CHROME,
    "CANISTER" to TrinilPaths.FILM_ROLL,
    "APERTURE" to OniPaths.APERTURE,
    "GRAIN" to OniPaths.GRAIN,
    "GRAIN_SIZE" to OniPaths.GRAIN_SIZE,
    "HALATION" to OniPaths.HALATION,
    "HALATION_SIZE" to OniPaths.HALATION_SIZE,
    "BLOOM" to OniPaths.BLOOM,
    "LIGHT" to TrinilPaths.LIGHT_AERA,
    "LENS" to OniPaths.LENS,
    "MATRIX" to OniPaths.MATRIX,
    "SCAN" to TrinilPaths.FILE_SCAN,
    "CEILING" to OniPaths.HIGHLIGHT_CEILING,
)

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
    "CAMERA_MATRIX" to OniPaths.MATRIX,
    "SCAN_PROFILE" to TrinilPaths.SCAN,
)

/** An effect's glyph by the engine's `Glyph` constant ("BALANCE" … "CEILING"); none for "NONE" or a new one. */
fun effectIcon(name: String, size: Dp = DS.Touch.glyph): ImageVector? = EFFECT_PATHS[name]?.let { trinilAt(it, size) }

/** A category's glyph by the engine's `BlockGlyph` constant; a slider set for none or a new one. */
fun categoryIcon(name: String?, size: Dp): ImageVector = trinilAt(CATEGORY_PATHS[name] ?: TrinilPaths.SLIDERS_HORIZONTAL, size)

/** An unnamed effect's glyph by its control's kind: "SLIDER", "CHOICE", "SWITCH" or "KEYS"; a slider otherwise. */
fun kindIcon(kind: String, size: Dp): ImageVector = trinilAt(
    when (kind) {
        "CHOICE" -> TrinilPaths.LIST
        "SWITCH" -> TrinilPaths.TOGGLE_ON
        "KEYS" -> TrinilPaths.KEYBOARD
        else -> TrinilPaths.SLIDER_HORIZONTAL
    },
    size,
)

/** The black's point, laid on bare film: a pipette over the curve's black end. */
fun baseIcon(size: Dp): ImageVector = trinilAt(OniPaths.PICK_BLACK, size)

/** The measuring window: a frame inside the photo's. */
fun frameIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.VIEWPORT, size)

/** A single photo's type, negative or positive: a frame of two halves, minus and plus. */
fun kindOfPhotoIcon(size: Dp): ImageVector = trinilAt(OniPaths.PHOTO_KIND, size)

/** A negative's conversion: a palette. */
fun conversionIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.COLOR_PALETTE, size)

/** The camera's colour matrix: figures between brackets. */
fun matrixIcon(size: Dp): ImageVector = trinilAt(OniPaths.MATRIX, size)

/** An idle effect's lock, its line 1 dp so it stands small beside a glyph. */
fun lockIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.LOCK_LOCKED, size, 1.dp)

/** Every constant `effectIcon` draws, in the engine's order, for the specimen. */
val EFFECT_GLYPHS = EFFECT_PATHS.keys.toList()

/** Every constant `categoryIcon` draws, in the engine's order. */
val CATEGORY_GLYPHS = listOf(
    "FILM", "COLOUR", "LIGHTING", "TONE", "PROOF", "EFFECTS", "FLAT_FIELD", "LENS",
    "FILTRATION", "HIGHLIGHT_DETAIL", "CAMERA_MATRIX", "SCAN_PROFILE",
)

/** Pivoter's glyph, or Miroir's where `mirror`. */
fun geometryIcon(mirror: Boolean, size: Dp): ImageVector = trinilAt(if (mirror) TrinilPaths.MIRROR else TrinilPaths.ROTATE_90, size)
