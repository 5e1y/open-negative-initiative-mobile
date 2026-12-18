package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Shaken sideways through `DS.Shake`'s offsets, the refusal felt, each time `trigger` rises: an impossible act refused
 * on the object it started from. A trigger that falls (to 0 while not this object's) shakes nothing.
 */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val haptics = LocalHaptics.current
    val x = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        val rose = trigger > seen
        seen = trigger
        if (!rose) return@LaunchedEffect
        haptics.refuse()
        val amps = DS.Shake.amps
        val step = DS.Shake.ms / (amps.size - 1)
        x.snapTo(0f)
        x.animateTo(
            0f,
            keyframes {
                durationMillis = DS.Shake.ms
                amps.forEachIndexed { i, a -> a.value at step * i }
            },
        )
    }
    graphicsLayer { translationX = x.value * density }
}
