package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ONI's own, drawn to Trinil's grid (24, 0.75 lattice, live area 2.25–21.75) and stroke (1.5, round); not part of Trinil.
private const val THERMOMETER = "M8.25 15V4.5a2.25 2.25 0 0 1 4.5 0V15a3.75 3.75 0 1 1-4.5 0Z" +
    "M10.5 18V9M15 5.25H17.25M15 8.25H17.25M15 11.25H17.25"

/** The Trinil path of each engine `Glyph` constant (r11/tiles.md §7.1). */
private val EFFECT_PATHS = mapOf(
    "BALANCE" to TrinilPaths.REFRESH_AUTO,
    "TEMPERATURE" to THERMOMETER,
    "TINT" to TrinilPaths.WATER_DROP,
    "FILTER" to TrinilPaths.INTERSECT,
    "SATURATION" to TrinilPaths.UNION,
    "EXPOSURE" to TrinilPaths.SUN,
    "CONTRAST" to TrinilPaths.CONTRAST,
    "HIGHLIGHTS" to TrinilPaths.LIGHT_POINT,
    "SHADOWS" to TrinilPaths.SHADOW_SOFT,
    "WHITE_POINT" to TrinilPaths.ALIGN_TOP,
    "BLACK_POINT" to TrinilPaths.ALIGN_BOTTOM,
    "SHOULDER" to TrinilPaths.CURVE,
    "PAPER" to TrinilPaths.TEXTILE,
    "COMPRESSION" to TrinilPaths.ARROW_MINIMIZE,
    "LIFT" to TrinilPaths.ARROW_COLLAPSE,
    "VIGNETTE" to TrinilPaths.VIEWPORT,
    "CHROME" to TrinilPaths.METALIC,
    "CANISTER" to TrinilPaths.FILM_ROLL,
    "APERTURE" to TrinilPaths.CAMERA_RANGEFINDER,
    "GRAIN" to TrinilPaths.DENOISE,
    "HALATION" to TrinilPaths.FORCE_FIELD,
    "BLOOM" to TrinilPaths.HDRI,
    "LIGHT" to TrinilPaths.LAMP_1,
    "LENS" to TrinilPaths.SPHERE,
    "MATRIX" to TrinilPaths.GRID,
    "SCAN" to TrinilPaths.FILE_SCAN,
    "CEILING" to TrinilPaths.ARROW_BAR_DOWN,
)

/** The Trinil path of each engine `BlockGlyph` constant (§7.2). */
private val CATEGORY_PATHS = mapOf(
    "FILM" to TrinilPaths.FILM_ROLL,
    "COLOUR" to TrinilPaths.COLOR_PALETTE,
    "LIGHTING" to TrinilPaths.LIGHT_BULB_ON,
    "TONE" to TrinilPaths.PRINTER,
    "PROOF" to TrinilPaths.DISPLAY,
    "EFFECTS" to TrinilPaths.SPARKLE,
    "FLAT_FIELD" to TrinilPaths.LIGHT_AERA,
    "LENS" to TrinilPaths.GLASSES,
    "FILTRATION" to TrinilPaths.FILTER,
    "HIGHLIGHT_DETAIL" to TrinilPaths.MOUNTAIN,
    "CAMERA_MATRIX" to TrinilPaths.CPU,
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

/** The black's point, laid on bare film: a target. */
fun baseIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.TARGET, size)

/** The measuring window: a frame inside the photo's. */
fun frameIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.VIEWPORT, size)

/** A single photo's type, negative or positive: a half-filled disc. */
fun kindOfPhotoIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.CONTRAST, size)

/** A negative's conversion: a palette. */
fun conversionIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.COLOR_PALETTE, size)

/** The camera's colour matrix: a chip. */
fun matrixIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.CPU, size)

/** An idle effect's lock, its line 1 dp so it stands small beside a glyph. */
fun lockIcon(size: Dp): ImageVector = trinilAt(TrinilPaths.LOCK_LOCKED, size, 1.dp)

/** Every constant `effectIcon` draws, in the engine's order, for the specimen. */
val EFFECT_GLYPHS = listOf(
    "BALANCE", "TEMPERATURE", "TINT", "FILTER", "SATURATION", "EXPOSURE", "CONTRAST", "HIGHLIGHTS", "SHADOWS",
    "WHITE_POINT", "BLACK_POINT", "SHOULDER", "PAPER", "COMPRESSION", "LIFT", "VIGNETTE", "CHROME", "CANISTER", "APERTURE",
    "GRAIN", "HALATION", "BLOOM", "LIGHT", "LENS", "MATRIX", "SCAN", "CEILING",
)

/** Every constant `categoryIcon` draws, in the engine's order. */
val CATEGORY_GLYPHS = listOf(
    "FILM", "COLOUR", "LIGHTING", "TONE", "PROOF", "EFFECTS", "FLAT_FIELD", "LENS",
    "FILTRATION", "HIGHLIGHT_DETAIL", "CAMERA_MATRIX", "SCAN_PROFILE",
)

/** The ONI addition's path, for the parse test. */
internal const val THERMOMETER_PATH = THERMOMETER

/** Pivoter's glyph, or Miroir's where `mirror`. */
fun geometryIcon(mirror: Boolean, size: Dp): ImageVector = trinilAt(if (mirror) TrinilPaths.MIRROR else TrinilPaths.ROTATE_90, size)
