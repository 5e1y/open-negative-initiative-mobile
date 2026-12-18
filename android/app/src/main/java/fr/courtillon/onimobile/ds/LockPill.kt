package fr.courtillon.onimobile.ds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// stand-in for w1-28: its Chip and DS.ChipStyle, redrawn as one raised shape with no stroke, take this pill's place.

/** A state's pill: a slip of the raised grey beside what it is about, a glyph and words in grey; `round` its glyph alone. */
object LockPillStyle {
    val height = 28.dp
    val padding = 10.dp
    val glyph = 12.dp
    val gap = 6.dp
    val round = 32.dp
    val roundGlyph = 14.dp
    val fill = DS.Colour.raised
    val ink = Tone.SECONDARY
    val weight = FontWeight.Medium
    /** How far above its place it comes from, and how long it takes to fade once its state is gone. */
    val enterFrom = 8.dp
    const val leaveMs = 240
    /** Marked once: grown this far on the press's spring, back on the pop's. */
    const val pulse = 1.06f
    // stand-in for w1-06: SETTLE, PRESS and POP as its motion verbs name them.
    const val settleDamping = 0.72f
    const val settleStiffness = 273f
    const val pressDamping = 0.62f
    const val pressStiffness = 3263f
    const val popDamping = 0.55f
    const val popStiffness = 1542f
}

/** The raised grey in a full round, the veil's lit top inside it: it lies on its bar and casts nothing. */
private fun Modifier.slip(): Modifier = drawWithCache {
    val box = rounded(size, size.height / 2)
    val shape = Path().apply { addRoundRect(box) }
    val top = TopLight(box, this)
    onDrawBehind {
        drawPath(shape, LockPillStyle.fill)
        top.draw(this)
    }
}

/**
 * A state said beside what it is about: `icon` and `text` in grey on a raised slip, no colour. With no `text` it is the
 * glyph alone in a round, `help` its name. A finger's whole target takes the tap, the slip drawn at its centre.
 */
@Composable
internal fun LockPill(icon: ImageVector, text: String, modifier: Modifier = Modifier, help: String = text, onClick: () -> Unit) {
    val s = LockPillStyle
    Box(
        modifier
            .sizeIn(minWidth = DS.Touch.target, minHeight = DS.Touch.target)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = help },
        contentAlignment = Alignment.Center,
    ) {
        if (text.isEmpty()) {
            Box(Modifier.size(s.round).slip(), contentAlignment = Alignment.Center) { Icon(icon, Modifier.size(s.roundGlyph), ink(s.ink)) }
            return@Box
        }
        Row(
            Modifier.height(s.height).slip().padding(horizontal = s.padding),
            horizontalArrangement = Arrangement.spacedBy(s.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, Modifier.size(s.glyph), ink(s.ink))
            Label(text, role = TextRole.CAPTION, tone = s.ink, weight = s.weight)
        }
    }
}
