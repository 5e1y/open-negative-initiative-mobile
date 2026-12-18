package fr.courtillon.onimobile.ds

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A neutral keycap that acts only once held `HoldStyle.holdMs`: while held it sits pressed and a darker face sweeps
 * across it, inside the cap's own shape; let go early, the sweep drains; a plain tap says `hint` a moment in its place.
 * `shown` lays the sweep still, for the specimen.
 */
@Composable
fun HoldKey(text: String, hint: String, modifier: Modifier = Modifier, shown: Float? = null, held: () -> Unit) {
    val s = DS.HoldStyle
    val haptics = LocalHaptics.current
    val sweep = remember { Animatable(shown ?: 0f) }
    var down by remember { mutableStateOf(shown != null) }
    var hinting by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(held)
    val scope = rememberCoroutineScope()
    LaunchedEffect(hinting) {
        if (hinting) {
            delay(s.hintMs)
            hinting = false
        }
    }
    val face = DS.Colour.lifted
    val dark = Relief.lit(face, s.sweep)
    Box(
        modifier
            .height(s.height)
            .defaultMinSize(minWidth = s.height)
            .semantics {
                role = Role.Button
                contentDescription = text
                onLongClick(hint) {
                    act()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val at = android.os.SystemClock.uptimeMillis()
                    down = true
                    haptics.tick()
                    val filling = scope.launch {
                        sweep.animateTo(1f, tween((s.holdMs * (1f - sweep.value)).toInt(), easing = LinearEasing))
                        haptics.refuse()
                        act()
                    }
                    waitForUpOrCancellation()
                    down = false
                    if (filling.isActive) {
                        filling.cancel()
                        if (android.os.SystemClock.uptimeMillis() - at < s.tapMs) hinting = true
                        scope.launch { sweep.animateTo(0f, spring(s.drainDamping, s.drainStiffness)) }
                    } else scope.launch { sweep.snapTo(0f) }
                }
            }
            .drawBehind {
                val depth = if (down) 1f else 0f
                cap(face, depth)
                // The darker face laid in the same cap, cut at the sweep: one shape, its walls still its own.
                val f = sweep.value
                if (f > 0f) clipRect(right = size.width * f) { cap(dark, depth) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(hinting, label = "hint") { asking ->
            Quietly(if (asking) hint else text)
        }
    }
}

/** A key's words as a keycap carries them. */
@Composable
private fun Quietly(text: String) {
    Label(text, Modifier.padding(horizontal = DS.ButtonStyle.smallPadding), role = TextRole.BUTTON, tone = Tone.PRIMARY, weight = FontWeight.SemiBold)
}
