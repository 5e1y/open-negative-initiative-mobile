package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/**
 * A key said beside its row's name: pressed, its words in `tone` in a small hollow, the tabs' own; else its words
 * alone, fainter. The two cross over as the key is pressed or let go, so neither is ever a line round the other.
 */
@Composable
fun Chip(text: String, pressed: Boolean, modifier: Modifier = Modifier, tone: Tone = Tone.PRIMARY) {
    val sunk by animateFloatAsState(if (pressed) 1f else 0f, tween(TurnMotion.fadeMs), label = "chip")
    Box(modifier.height(ChipStyle.height).semantics { selected = pressed }, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = sunk }.hollow(ChipStyle.height / 2))
        Box(Modifier.padding(horizontal = ChipStyle.padX)) {
            Label(text, Modifier.graphicsLayer { alpha = 1f - sunk }, role = TextRole.CAPTION, tone = Tone.TERTIARY)
            Label(text, Modifier.graphicsLayer { alpha = sunk }.clearAndSetSemantics {}, role = TextRole.CAPTION, tone = tone)
        }
    }
}

/**
 * The key that brings a value back on its rest: a small round keycap holding the reset glyph, there only while `shown`,
 * the value off its rest; it comes growing on POP and goes the way it came. `help` is its name.
 */
@Composable
fun ResetKey(shown: Boolean, help: String, modifier: Modifier = Modifier, enabled: Boolean = true, clicked: () -> Unit) {
    AnimatedVisibility(
        shown,
        modifier,
        enter = fadeIn(tween(DS.Motion.fadeInMs)) + scaleIn(Motion.pop(), RestStyle.enter),
        exit = fadeOut(tween(DS.Motion.fadeOutMs)) + scaleOut(tween(DS.Motion.fadeOutMs), RestStyle.enter),
    ) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val haptics = LocalHaptics.current
        // A keycap is felt as it goes down.
        LaunchedEffect(pressed) { if (pressed && enabled) haptics.tick() }
        val depth by animateFloatAsState(if (pressed && enabled) 1f else 0f, tween(DS.Motion.riseMs.toInt()), label = "press")
        Box(
            Modifier
                .size(RestStyle.key)
                .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = clicked)
                .semantics { contentDescription = help }
                .drawBehind { cap(DS.Colour.lifted, Offset.Zero, size, size.minDimension / 2, depth) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.reset, Modifier.size(RestStyle.glyph), DS.Ink.secondary) }
    }
}

/**
 * A state said beside what it is about (`ChipStyle`): one raised round shape lit at its top as a band is, a glyph and
 * `text` in the grey caption, no colour. With no `text` it is the glyph alone in a round, `help` its name.
 */
@Composable
fun Chip(icon: ImageVector, text: String, modifier: Modifier = Modifier, help: String = text, onClick: () -> Unit) {
    val s = DS.ChipStyle
    val face = modifier
        .clip(CircleShape)
        .raisedFace(s.fill)
        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = help }
    if (text.isEmpty()) {
        Box(face.size(s.round), contentAlignment = Alignment.Center) { Icon(icon, Modifier.size(s.roundGlyph), s.ink) }
        return
    }
    Row(
        face.height(s.height).padding(horizontal = s.padding),
        horizontalArrangement = Arrangement.spacedBy(s.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, Modifier.size(s.glyph), s.ink)
        Label(text, role = TextRole.CAPTION, tone = Tone.SECONDARY, emphasis = true)
    }
}
