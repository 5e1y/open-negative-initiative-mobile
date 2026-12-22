package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize

/** One of a row's choices: what it looks like, its name under it, on a plate once it is the one taken. */
@Composable
private fun Choice(name: String, taken: Boolean, picked: () -> Unit, picture: @Composable () -> Unit) {
    val s = PocketStudioStyle
    val haptics = LocalHaptics.current
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val press = itemPress(down)
    val face by fade(taken)
    Column(
        Modifier
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = taken
            }
            .clickable(touch, null) {
                if (!taken) haptics.tick()
                picked()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DS.Rhythm.under),
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(s.corner)).drawBehind { drawRect(DS.Colour.chosen, alpha = face) }.padding(s.plate)
                .graphicsLayer { scaleX = press.held; scaleY = press.held },
        ) { picture() }
        Label(name, role = TextRole.CAPTION, tone = if (taken) Tone.INK else Tone.INK2, emphasis = taken)
    }
}

/** A shape to choose, drawn as the pocket itself, small, in the look being made and `film`'s colours, `far` places from the one taken. */
@Composable
fun ShapeChoice(name: String, look: PocketLook, film: PocketColours?, taken: Boolean, far: Int = 0, picked: () -> Unit) {
    val s = PocketStudioStyle
    val prints = remember { List(s.prints) { PilePrint.Blank } }
    Choice(name, taken, picked) {
        Box(Modifier.width(s.shape).height(s.shapeTall).clearAndSetSemantics {}, contentAlignment = Alignment.BottomCenter) {
            Pocket(prints, "", null, null, look = look, film = film, waits = s.wave(far))
        }
    }
}

/** A paper to choose: a swatch of it under the pocket's own light, in the colour the look gives it. */
@Composable
fun PaperChoice(name: String, look: PocketLook, film: PocketColours?, taken: Boolean, picked: () -> Unit) {
    val s = PocketStudioStyle
    val side = with(LocalDensity.current) { s.paper.roundToPx() }
    val swatch = rememberSwatch(look, film, side)
    val come = fade(swatch != null)
    Choice(name, taken, picked) {
        Spacer(
            Modifier.size(s.paper).clip(RoundedCornerShape(DS.Corner.inner(s.corner, s.plate))).background(DS.Colour.control)
                .graphicsLayer { alpha = come.value }
                .drawBehind { swatch?.let { drawImage(it, dstSize = IntSize(side, side)) } },
        )
    }
}
