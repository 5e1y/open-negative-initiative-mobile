package fr.courtillon.onimobile.ds

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/** Whether a dialog lies in place over its dimmed screen rather than in a window of its own: the shots draw one window. */
val LocalDialogInPlace = staticCompositionLocalOf { false }

/** A question's keys: each closes the card, then runs what it does. */
class DialogKeys internal constructor(private val leave: (() -> Unit) -> Unit) {
    /** A key of `text`: the safe way is the one ACCENT, said first. */
    @Composable
    fun Key(text: String, kind: ButtonKind = ButtonKind.NEUTRAL, clicked: () -> Unit) {
        Button(text, Modifier.fillMaxWidth(), kind = kind) { leave(clicked) }
    }

    /** The key that erases what was done: a text key in the destructive ink, said last. */
    @Composable
    fun Discard(text: String, clicked: () -> Unit) {
        Button(text, Modifier.fillMaxWidth(), kind = ButtonKind.QUIET, words = Tone.DESTRUCTIVE) { leave(clicked) }
    }
}

/**
 * `ask::sheet`: a question on the fault sheet's chrome, anchored to the foot over ONI's scrim, its title, its message
 * under it, then its keys (`EqualKeys`).
 */
@Composable
fun Dialog(question: String, detail: String, dismissed: () -> Unit, keys: @Composable DialogKeys.() -> Unit) {
    CardWindow(dismissed) { leave ->
        CardTitle(question)
        if (detail.isNotEmpty()) CardWords(detail, Modifier.padding(top = DS.TroubleStyle.keptGap))
        EqualKeys(Modifier.padding(top = DS.TroubleStyle.keyGap)) { DialogKeys(leave).keys() }
    }
}

/**
 * Keys of one width: two side by side, halves of the width, the first said at the end where the thumb is; three, or
 * a label longer than a half, stacked whole width in the order said.
 */
@Composable
fun EqualKeys(modifier: Modifier = Modifier, keys: @Composable () -> Unit) {
    Layout(keys, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = DS.Rhythm.keys.roundToPx()
        val width = constraints.maxWidth
        val half = (width - gap) / 2
        val side = measurables.size == 2 && measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val each = if (side) half else width
        val placed = measurables.map { it.measure(Constraints.fixedWidth(each)) }
        val height = if (side) placed.maxOf { it.height } else placed.sumOf { it.height } + gap * (placed.size - 1).coerceAtLeast(0)
        layout(width, height) {
            if (side) {
                placed[1].place(0, 0)
                placed[0].place(half + gap, 0)
            } else {
                var y = 0
                for (p in placed) {
                    p.place(0, y)
                    y += p.height + gap
                }
            }
        }
    }
}
