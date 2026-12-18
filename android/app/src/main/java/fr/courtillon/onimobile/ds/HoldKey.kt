package fr.courtillon.onimobile.ds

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
import androidx.compose.ui.draw.drawWithContent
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
 * A neutral keycap that acts only once held `HoldStyle.holdMs`: while held it sits pressed and a lit face sweeps across
 * it, inside the cap's own shape, its words turning dark over it; let go early, the sweep drains; a tap says `hint`.
 * `shown` lays the sweep still, for the specimen.
 */
@Composable
fun HoldKey(text: String, hint: String, modifier: Modifier = Modifier, shown: Float? = null, held: () -> Unit) {
    val s = DS.HoldStyle
    val haptics = LocalHaptics.current
    val sweep = remember { motionShare(shown ?: 0f) }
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
                        sweep.runTo(1f, (s.holdMs * (1f - sweep.value)).toInt(), linear = true)
                        haptics.refuse()
                        act()
                    }
                    waitForUpOrCancellation()
                    down = false
                    if (filling.isActive) {
                        filling.cancel()
                        if (android.os.SystemClock.uptimeMillis() - at < s.tapMs) hinting = true
                        scope.launch { sweep.settleOn(0f) }
                    } else scope.launch { sweep.snapTo(0f) }
                }
            }
            .drawBehind {
                val depth = if (down) 1f else 0f
                cap(face, depth)
                // The lit face laid in the same cap, cut at the sweep: one shape, its walls still its own.
                val f = sweep.value
                if (f > 0f) clipRect(right = size.width * f) { cap(s.fill, depth) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Handover(hinting, align = Alignment.Center) { asking ->
            Quietly(if (asking) hint else text, Tone.PRIMARY)
        }
        // The same words dark, shown only where the lit face lies under them.
        Box(
            Modifier.matchParentSize().drawWithContent {
                val f = sweep.value
                if (f > 0f) clipRect(right = size.width * f) { this@drawWithContent.drawContent() }
            },
            contentAlignment = Alignment.Center,
        ) { Quietly(text, Tone.ON_LIGHT) }
    }
}

/** A key's words as a keycap carries them, in `tone`. */
@Composable
private fun Quietly(text: String, tone: Tone) {
    Label(text, Modifier.padding(horizontal = DS.ButtonStyle.smallPadding), role = TextRole.KEY, tone = tone)
}
