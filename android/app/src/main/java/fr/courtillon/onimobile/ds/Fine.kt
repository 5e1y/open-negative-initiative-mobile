package fr.courtillon.onimobile.ds

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** What a hand does to a − or + key: a tap, a hold begun, each repeat while it holds, the hand off. */
internal interface StepHand {
    fun tapped()
    fun held()
    fun repeated()
    fun lifted()
}

/** A wait for the hand's lift: `up` none when another hand took the touch. */
private class Lifted(val up: PointerInputChange?)

/**
 * A small − or + beside a track: a 16 dp glyph in a 48 dp target, `ink2` at rest, `ink` pressed. A tap steps once;
 * held `stepHoldMs` it repeats every `stepRepeatMs` until lifted.
 */
@Composable
internal fun StepKey(icon: ImageVector, help: String, enabled: Boolean, hand: StepHand, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    val owner by rememberUpdatedState(hand)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(DS.Touch.target)
            .semantics {
                role = Role.Button
                contentDescription = help
                if (enabled) onClick { owner.tapped(); true } else disabled()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    try {
                        val first = withTimeoutOrNull(ToolsStyle.stepHoldMs) { Lifted(waitForUpOrCancellation()) }
                        if (first != null) {
                            if (first.up != null) {
                                haptics.tick()
                                owner.tapped()
                            }
                            return@awaitEachGesture
                        }
                        haptics.tick()
                        owner.held()
                        try {
                            while (withTimeoutOrNull(ToolsStyle.stepRepeatMs) { Lifted(waitForUpOrCancellation()) } == null) {
                                haptics.tick()
                                owner.repeated()
                            }
                        } finally {
                            owner.lifted()
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, Modifier.size(ToolsStyle.stepGlyph), if (!enabled) DS.Colour.inkOff else if (pressed) DS.Colour.ink else DS.Colour.ink2)
    }
}
