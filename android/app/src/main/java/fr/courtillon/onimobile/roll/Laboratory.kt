package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Control

/** The laboratory as the engine lays it on the open photo: its recipes, and how much of the one laid; none on a photo that takes none. */
class Laboratory(val block: Block, val recipes: Control.Choice, val amount: Control.Slider?)

fun laboratory(blocks: List<Block>): Laboratory? {
    val b = blocks.firstOrNull { it.laboratory } ?: return null
    val recipes = b.controls.firstNotNullOfOrNull { it as? Control.Choice } ?: return null
    return Laboratory(b, recipes, b.controls.firstNotNullOfOrNull { it as? Control.Slider })
}

/**
 * The open photo under each option of a choice, laying none: `open` names the photo, `draw` has the engine draw it on option
 * `key` of choice `id`.
 */
@Stable
class Tried internal constructor(private val open: () -> Int?, private val draw: suspend (Int, String, String?) -> ImageBitmap?) {
    private data class On(val photo: Int, val choice: String, val pictures: Map<String?, ImageBitmap>)

    private var on by mutableStateOf<On?>(null)

    /** The option being drawn, and of which choice. */
    private var at by mutableStateOf<Pair<String, String?>?>(null)
    val drawing: Boolean get() = at != null

    fun draws(c: Control.Choice, key: String?): Boolean = at == c.id to key

    /** The open photo on option `key` of `c`; none until it is drawn. */
    fun picture(c: Control.Choice, key: String?): ImageBitmap? = on?.takeIf { it.photo == open() && it.choice == c.id }?.pictures?.get(key)

    /** The open photo drawn on every option of `c`, the one chosen first; what was drawn stays until its next lands. */
    suspend fun read(c: Control.Choice) {
        val here = open() ?: return
        try {
            for (o in c.options.sortedByDescending { it.key == c.chosen }) {
                at = c.id to o.key
                val drawn = draw(here, c.id, o.key) ?: continue
                if (open() != here) return
                lay(c, mapOf(o.key to drawn))
            }
        } finally {
            at = null
        }
    }

    internal fun lay(c: Control.Choice, pictures: Map<String?, ImageBitmap>) {
        val here = open() ?: return
        on = On(here, c.id, on?.takeIf { it.photo == here && it.choice == c.id }?.pictures.orEmpty() + pictures)
    }
}
