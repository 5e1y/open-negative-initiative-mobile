package fr.courtillon.onimobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.R
import fr.courtillon.onimobile.ds.ButtonSize
import fr.courtillon.onimobile.ds.Glyph
import fr.courtillon.onimobile.ds.IconButton
import fr.courtillon.onimobile.ds.Icons
import fr.courtillon.onimobile.ds.Motion
import fr.courtillon.onimobile.ds.RotateGlyph
import fr.courtillon.onimobile.roll.RollModel

/** The degrees in a quarter turn. */
private const val QUARTER = 90f

/** Where a frame lying at `from` degrees goes to lie `quarters` quarter turns from the scan: the nearest such angle. */
internal fun turned(from: Float, quarters: Int): Float = from + ((quarters * QUARTER - from) % 360f + 540f) % 360f - 180f

/**
 * The bar's Rotate: lit on a photo no longer as scanned, its frame lying as the photo does and turning there by the
 * shortest way as the photo or its turn changes; laid as the editor opens, it stands there at once.
 */
@Composable
internal fun RotateKey(m: RollModel, enabled: Boolean = true, act: () -> Unit = { m.rotate(1) }) {
    val p = m.photo
    val quarters = p?.quarterTurns?.toInt() ?: 0
    // A key of its own once a photo is open, so the first photo's turn and hollow are laid, never animated.
    key(p == null) {
        val turn = remember { Animatable(quarters * QUARTER) }
        val pop = Motion.pop<Float>()
        LaunchedEffect(quarters) { turn.animateTo(turned(turn.targetValue, quarters), pop) }
        IconButton(
            stringResource(R.string.rotate),
            { ink -> RotateGlyph({ turn.value }, ink = ink) },
            size = ButtonSize.SMALL,
            enabled = enabled,
            lit = quarters != 0,
            state = when {
                p == null -> null
                quarters == 0 -> stringResource(R.string.as_scanned)
                else -> stringResource(R.string.rotated_by, quarters * QUARTER.toInt())
            },
        ) { act() }
    }
}

/** The bar's Mirror: lit on a photo flipped, its glyph flipped with it so the filled half changes sides. */
@Composable
internal fun MirrorKey(m: RollModel, enabled: Boolean = true, act: () -> Unit = { m.mirror() }) {
    val p = m.photo
    val mirrored = p?.mirrored == true
    key(p == null) {
        val flip by animateFloatAsState(if (mirrored) -1f else 1f, Motion.pop(), label = "flip")
        IconButton(
            stringResource(R.string.mirror),
            { ink -> Glyph(Icons.mirror, Modifier.graphicsLayer { scaleX = flip }, ink) },
            size = ButtonSize.SMALL,
            enabled = enabled,
            lit = mirrored,
            state = if (p == null) null else stringResource(if (mirrored) R.string.mirror_on else R.string.mirror_off),
        ) { act() }
    }
}

/** A history key's state: what there is none of where it cannot act (`can` is not true), nothing said where it can. */
@Composable
internal fun nothing(can: Boolean?, none: Int): String? = if (can == true) null else stringResource(none)
