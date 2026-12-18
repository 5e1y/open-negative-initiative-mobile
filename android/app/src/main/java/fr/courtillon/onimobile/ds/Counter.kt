package fr.courtillon.onimobile.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Where one stands among many, `index` (from 1) of `total`, with a `caption` under it, in a raised capsule: a key each
 * side steps by one, again and again while held, each step a tick; the number rolls the way it went, the total never.
 * With one alone the keys keep their room but are gone.
 */
@Composable
fun Counter(index: Int, total: Int, caption: String, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    var way by remember { mutableIntStateOf(1) }
    val many = total > 1
    val step = { by: Int ->
        way = by
        haptics.play(Word.TICK)
        onStep(by)
    }
    val s = DS.CounterStyle
    Row(
        modifier
            .defaultMinSize(minWidth = s.minWidth)
            .height(counterHeight())
            .clip(RoundedCornerShape(percent = 50))
            .background(DS.Colour.raised),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepKey(Icons.chevronLeft, stringResource(R.string.frame_previous), many) { step(-1) }
        val spoken = stringResource(R.string.frame_counter_desc, index, total, caption)
        Column(
            Modifier.weight(1f, fill = false).defaultMinSize(minWidth = s.centreMin).clearAndSetSemantics { contentDescription = spoken },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Rolling(index, way)
                Label(stringResource(R.string.counter_of, total), role = TextRole.NUMBER)
            }
            AnimatedContent(caption, transitionSpec = { fadeIn(Tweens.handover()) togetherWith fadeOut(Tweens.handover()) }, label = "caption") {
                Label(it, role = TextRole.CAPTION, tone = Tone.TERTIARY)
            }
        }
        StepKey(Icons.chevronRight, stringResource(R.string.frame_next), many) { step(1) }
    }
}

/** A counter's height: a thumb's target, or its two lines where the type is set larger than that holds. */
@Composable
fun counterHeight(): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(density) {
        val lines = measurer.measure("0", textStyle(TextRole.NUMBER), density = density).size.height +
            measurer.measure("0", textStyle(TextRole.CAPTION), density = density).size.height
        maxOf(DS.CounterStyle.height, with(density) { lines.toDp() })
    }
}

/** `number`'s digits, each rolling on its own, the new one coming from the way the count went (`way`). */
@Composable
private fun Rolling(number: Int, way: Int) {
    val travel = with(LocalDensity.current) { DS.CounterStyle.roll.roundToPx() }
    val reduced = reducedMotion()
    val style = textStyle(TextRole.NUMBER)
    val digits = number.toString()
    Row {
        // Keyed from the units up, so a digit keeps its place as the count gains one.
        for (i in digits.indices) key(digits.length - i) {
            AnimatedContent(
                digits[i],
                transitionSpec = {
                    if (reduced) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (slideInVertically(Tweens.roll()) { travel * way } + fadeIn(Tweens.roll())) togetherWith
                            (slideOutVertically(Tweens.roll()) { -travel * way } + fadeOut(Tweens.roll())) using SizeTransform(clip = false)
                    }
                },
                label = "digit",
            ) { BasicText(it.toString(), style = style) }
        }
    }
}

/** A step key: pressed it steps once, held it steps on until let go; `shown` false keeps its room and nothing else. */
@Composable
private fun StepKey(glyph: ImageVector, help: String, shown: Boolean, step: () -> Unit) {
    val latest by rememberUpdatedState(step)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val s = DS.CounterStyle
    Box(
        Modifier
            .size(DS.Touch.target)
            .alpha(if (shown) 1f else 0f)
            .then(
                if (!shown) Modifier.clearAndSetSemantics {} else Modifier
                    .semantics {
                        contentDescription = help
                        role = Role.Button
                        onClick { latest(); true }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown().consume()
                            pressed = true
                            latest()
                            val again = scope.launch {
                                delay(s.holdMs)
                                while (true) {
                                    latest()
                                    delay(s.repeatMs)
                                }
                            }
                            try {
                                waitForUpOrCancellation()?.consume()
                            } finally {
                                again.cancel()
                                pressed = false
                            }
                        }
                    },
            )
            .drawBehind { if (pressed) drawCircle(DS.Colour.hand, s.press.toPx() / 2) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyph, Modifier.size(s.glyph), if (pressed) DS.Ink.selected else DS.Ink.primary)
    }
}
