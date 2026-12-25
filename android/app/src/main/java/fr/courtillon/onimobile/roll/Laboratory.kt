package fr.courtillon.onimobile.roll

import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control

/** The laboratory as the engine lays it on the open photo: its recipes, and how much of the one laid; none on a photo that takes none. */
class Laboratory(val block: Block, val recipes: Control.Choice, val amount: Control.Slider?)

fun laboratory(blocks: List<Block>): Laboratory? {
    val b = blocks.firstOrNull { it.laboratory } ?: return null
    val recipes = b.controls.firstNotNullOfOrNull { it as? Control.Choice } ?: return null
    return Laboratory(b, recipes, b.controls.firstNotNullOfOrNull { it as? Control.Slider })
}
