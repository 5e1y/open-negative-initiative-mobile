package fr.courtillon.onimobile.ds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State

/** A bare glyph's press, a bar key's: the veil's light, its growth from `veilFrom`, the glyph's scale. */
class ItemPress(private val light: State<Float>, private val depth: State<Float>, private val reduced: Boolean) {
    val veil: Float get() = light.value
    val grown: Float get() = if (reduced) 1f else BarKeyStyle.veilFrom + (1f - BarKeyStyle.veilFrom) * depth.value
    val held: Float get() = if (reduced) 1f else 1f - (1f - BarKeyStyle.glyphHeld) * depth.value
}

/** The press of a bare glyph `pressed` or let go; with motion reduced the veil shows and hides without growth. */
@Composable
fun itemPress(pressed: Boolean): ItemPress = ItemPress(fade(pressed), pressDepth(pressed), reducedMotion())

/** A section's name as the overline over the zone sets it, in capitals. */
fun overlined(name: String): String = name.uppercase()
