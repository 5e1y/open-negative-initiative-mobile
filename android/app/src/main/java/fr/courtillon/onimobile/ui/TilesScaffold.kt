package fr.courtillon.onimobile.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.roll.RollModel

// Temporary: deleted at integration (r11/tiles.md §17.4); the glyph pipeline's ds functions and the model's map replace it.

internal fun categoryIcon(name: String?, size: Dp): ImageVector = Icons.info

internal fun kindIcon(kind: String, size: Dp): ImageVector = Icons.info

internal fun baseIcon(size: Dp): ImageVector = Icons.info

internal fun lockIcon(size: Dp): ImageVector = Icons.lock

internal val RollModel.blockGlyphs: Map<String, String> get() = emptyMap()
