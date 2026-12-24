package fr.courtillon.onimobile.ds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A photo in no roll (owner, 2026-12-24, « Tranches »): a print on its own, the very paper a pocket's prints are on. */
object LoosePrintStyle {
    /** Between two of them and from the screen's sides, and their paper's edge, a share of their side. */
    val gap = DS.Space.s
    val side = DS.Space.sm
    const val border = 0.035f
    val corner = 2.dp

    /** The three blank ones of an empty space: how wide and tall against their room, then each one's lean, side and rise. */
    const val wide = 0.48f
    const val tall = 0.64f
    const val room = 0.8f
    val fan = listOf(Triple(-9f, -0.17f, -0.03f), Triple(8f, 0.17f, -0.03f), Triple(-1.5f, 0f, 0f))
    const val fanBorder = 0.016f
}

/** The paper of a loose print `side` wide, there as far as `shown` says. */
fun Modifier.loosePaper(shown: () -> Float): Modifier = drawBehind {
    val a = shown()
    if (a > 0f) drawRoundRect(PocketStyle.paper, cornerRadius = CornerRadius(LoosePrintStyle.corner.toPx()), alpha = a)
}

/** A few blank prints fanned out, in a room `wide`: what a space of photos will hold. */
@Composable
internal fun BlankPrints(wide: Dp) {
    val s = LoosePrintStyle
    val shape = RoundedCornerShape(s.corner)
    Box(Modifier.size(wide, wide * s.room), contentAlignment = Alignment.Center) {
        for ((lean, across, up) in s.fan) Box(
            Modifier
                .graphicsLayer {
                    translationX = wide.toPx() * across
                    translationY = wide.toPx() * up
                    rotationZ = lean
                }
                .size(wide * s.wide, wide * s.tall)
                .shadow(PileStyle.printBlur, shape, ambientColor = PileStyle.printShadow, spotColor = PileStyle.printShadow)
                .background(PocketStyle.paper, shape)
                .padding(wide * s.fanBorder)
                .background(PocketStyle.blank),
        )
    }
}
