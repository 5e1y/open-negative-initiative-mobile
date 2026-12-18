package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.ImageVector

/** An effect's glyph by the name of the engine's `Glyph` constant ("BALANCE" … "CEILING"); none for "NONE" or a new one. */
fun effectIcon(name: String): ImageVector? = when (name) {
    "BALANCE" -> Icons.balance
    "TEMPERATURE" -> Icons.temperature
    "TINT" -> Icons.tint
    "FILTER" -> Icons.filter
    "SATURATION" -> Icons.saturation
    "EXPOSURE" -> Icons.exposure
    "CONTRAST" -> Icons.contrast
    "HIGHLIGHTS" -> Icons.highlights
    "SHADOWS" -> Icons.shadows
    "WHITE_POINT" -> Icons.whitePoint
    "BLACK_POINT" -> Icons.blackPoint
    "SHOULDER" -> Icons.shoulder
    "PAPER" -> Icons.paper
    "COMPRESSION" -> Icons.compression
    "LIFT" -> Icons.lift
    "VIGNETTE" -> Icons.vignette
    "CHROME" -> Icons.chrome
    "CANISTER" -> Icons.canister
    "APERTURE" -> Icons.aperture
    "GRAIN" -> Icons.grain
    "HALATION" -> Icons.halation
    "BLOOM" -> Icons.bloom
    "LIGHT" -> Icons.light
    "LENS" -> Icons.lens
    "MATRIX" -> Icons.matrix
    "SCAN" -> Icons.scan
    "CEILING" -> Icons.ceiling
    else -> null
}

/** Every constant `effectIcon` draws, in the engine's order, for the specimen. */
val EFFECT_GLYPHS = listOf(
    "BALANCE", "TEMPERATURE", "TINT", "FILTER", "SATURATION", "EXPOSURE", "CONTRAST", "HIGHLIGHTS", "SHADOWS",
    "WHITE_POINT", "BLACK_POINT", "SHOULDER", "PAPER", "COMPRESSION", "LIFT", "VIGNETTE", "CHROME", "CANISTER", "APERTURE",
    "GRAIN", "HALATION", "BLOOM", "LIGHT", "LENS", "MATRIX", "SCAN", "CEILING",
)
