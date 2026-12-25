package fr.courtillon.onimobile.roll

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.abs
import uniffi.oni_mobile_ffi.Control

/** One way a setting may leave the open photo: `key` as the engine takes it, and its name on the photo's picture. */
data class Variant(val key: String?, val name: String)

/** The variants setting `id` offers, the photo standing on `chosen`. */
data class Variants(val id: String, val options: List<Variant>, val chosen: String?)

/** A choice's options as variants, a maker's own under their name without it: the pictures leave a name two short lines. */
fun variants(c: Control.Choice): Variants = Variants(c.id, c.options.map { Variant(it.key, if (it.group == HOUSE) it.name else shortName(it.group, it.name)) }, c.chosen)

/** The house's own papers keep its name, which tells them from a maker's. */
private const val HOUSE = "ONI"

/** Whether the effect offers variants, chosen on the open photo's own pictures; an idle choice says why instead. */
val Effect.pictured: Boolean get() = when (this) {
    Effect.Kind, Effect.Lab -> true
    is Effect.Geometry -> mirror
    is Effect.Live -> control is Control.Choice && control.idleWhy() == null
    else -> false
}

/**
 * The open photo under each variant of a setting, laying none: `open` names the photo, `draw` has the engine draw it on option
 * `key` of setting `id`.
 */
@Stable
class Tried internal constructor(private val open: () -> Int?, private val draw: suspend (Int, String, String?) -> ImageBitmap?) {
    private data class On(val photo: Int, val pictures: Map<Pair<String, String?>, ImageBitmap>)

    private var on by mutableStateOf<On?>(null)

    /** The option being drawn, and of which setting. */
    private var at by mutableStateOf<Pair<String, String?>?>(null)
    val drawing: Boolean get() = at != null

    fun draws(id: String, key: String?): Boolean = at == id to key

    /** The open photo on option `key` of setting `id`; none until it is drawn. */
    fun picture(id: String, key: String?): ImageBitmap? = on?.takeIf { it.photo == open() }?.pictures?.get(id to key)

    /** The open photo drawn on every option of `l`, from the one chosen outward, as they lie in sight; what was drawn stays until its next lands. */
    suspend fun read(l: Variants) {
        val here = open() ?: return
        val from = l.options.indexOfFirst { it.key == l.chosen }.coerceAtLeast(0)
        try {
            for ((_, o) in l.options.withIndex().sortedBy { abs(it.index - from) }) {
                at = l.id to o.key
                val drawn = draw(here, l.id, o.key) ?: continue
                if (open() != here) return
                lay(l.id, mapOf(o.key to drawn))
            }
        } finally {
            at = null
        }
    }

    internal fun lay(id: String, pictures: Map<String?, ImageBitmap>) {
        val here = open() ?: return
        on = On(here, on?.takeIf { it.photo == here }?.pictures.orEmpty() + pictures.mapKeys { id to it.key })
    }
}
