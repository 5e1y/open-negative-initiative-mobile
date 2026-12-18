package fr.courtillon.onimobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt

/**
 * The strip's place widening into the docked column: at `open` 0 the strip alone, at 1 the panel whole, slid in from
 * the screen's edge over the strip. Its width is read as it is laid, so the stage beside it follows with no recomposition.
 */
@Composable
internal fun Dock(open: () -> Float, modifier: Modifier = Modifier, strip: @Composable () -> Unit, panel: @Composable () -> Unit) {
    Layout(listOf(strip, panel), modifier.clipToBounds()) { (strips, panels), constraints ->
        val loose = constraints.copy(minWidth = 0)
        val under = strips.map { it.measure(loose) }
        val over = panels.map { it.measure(loose) }
        val narrow = under.maxOfOrNull { it.width } ?: 0
        val full = over.maxOfOrNull { it.width } ?: narrow
        val share = open().coerceAtLeast(0f)
        val width = (narrow + (full - narrow) * share).roundToInt().coerceIn(0, constraints.maxWidth)
        layout(width, constraints.maxHeight) {
            // The strip keeps to the screen's edge as the column widens; the panel comes from past that edge.
            under.forEach { it.place(width - it.width, 0) }
            over.forEach { it.place(width - (it.width * share).roundToInt(), 0) }
        }
    }
}
