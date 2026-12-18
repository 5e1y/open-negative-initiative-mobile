package fr.courtillon.onimobile.ds

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt

/**
 * A bar's key that holds a state: its glyph bare while off; on, a well the tabs' own presses in under it, the glyph
 * a hair lower in it and its parts traded. TalkBack reads it a switch named `help`, saying `stateOn` or `stateOff`.
 * It fills the box its bar gives it; `depth` holds it still at that depth, for the specimen.
 */
@Composable
fun ToggleKey(
    on: Boolean,
    help: String,
    stateOn: String,
    stateOff: String,
    glyph: ToggleGlyph,
    modifier: Modifier = Modifier,
    depth: Float? = null,
    changed: (Boolean) -> Unit,
) {
    val moving = toggled(on)
    val still = remember(depth) { depth?.let { mutableFloatStateOf(it) } }
    val deep = still ?: moving.depth
    val swap = still ?: moving.swap
    // Pressed as its neighbours are: a tick as it goes down, the hand's veil under the finger.
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val haptics = LocalHaptics.current
    LaunchedEffect(pressed) { if (pressed) haptics.tick() }
    val veil = fade(pressed)
    Box(
        modifier
            .toggleable(on, touch, null, role = Role.Switch) { changed(it) }
            .semantics {
                contentDescription = help
                stateDescription = if (on) stateOn else stateOff
            }
            .drawWithCache {
                val side = DS.ButtonStyle.sunk.roundToPx().toFloat()
                // On whole pixels, as a layout centres a box, so the well's rim falls where the export key's does.
                val at = Offset(((size.width - side) / 2).roundToInt().toFloat(), ((size.height - side) / 2).roundToInt().toFloat())
                val well = hollow(at, Size(side, side), side / 2, DS.HollowStyle.control)
                val corner = CornerRadius(DS.Corner.well.toPx())
                // Read in the draw alone, so a frame of the motion draws again and composes nothing.
                onDrawBehind {
                    val d = deep.value
                    if (d > 0f) {
                        well.under(this, DS.HollowStyle.control.floor, d)
                        well.over(this, d, d)
                    }
                    val v = veil.value
                    if (v > 0f) {
                        // Lit, the veil keeps to the well; off, it fills the key as a glyph key's does.
                        if (on) drawCircle(DS.Colour.pressed, side / 2, at + Offset(side / 2, side / 2), alpha = v)
                        else drawRoundRect(DS.Colour.pressed, cornerRadius = corner, alpha = v)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(DS.ButtonStyle.icon).drawWithCache {
                val outline = Path()
                onDrawBehind {
                    glyph.outline(swap.value, outline)
                    translate(top = DS.ButtonStyle.litDrop.toPx() * deep.value) { with(glyph) { draw(outline, DS.Ink.selected) } }
                }
            },
        )
    }
}
