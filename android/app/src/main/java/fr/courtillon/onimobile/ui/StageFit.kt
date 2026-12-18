package fr.courtillon.onimobile.ui

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/** The half of a stage `stageW` wide a finger at `fingerX` turns from: 1 its right, -1 its left, 0 its very middle. */
internal fun stageHalf(stageW: Float, fingerX: Float): Int = sign(fingerX - stageW / 2).toInt()

/** The capsule's width on a phone on its side: `widest` at most, a `gutter` kept each side, a thinner one under `narrow`. */
internal fun readoutWidth(stageW: Float, widest: Float, gutter: Float, narrow: Float, narrowGutter: Float): Float =
    max(0f, if (stageW < narrow) stageW - 2 * narrowGutter else min(stageW - 2 * gutter, widest))

/** How far the capsule may slide off the thumb: `slide`, less where the stage would leave it under a `gutter`. */
internal fun readoutReach(stageW: Float, capsuleW: Float, gutter: Float, slide: Float): Float =
    max(0f, min(slide, (stageW - capsuleW) / 2 - gutter))

/** The capsule's slide across the stage, away from the half the finger turns in. */
internal fun readoutSlide(stageW: Float, capsuleW: Float, fingerX: Float, gutter: Float, slide: Float): Float =
    -stageHalf(stageW, fingerX) * readoutReach(stageW, capsuleW, gutter, slide)

/** The least a foot control keeps above the screen's foot: `least`, the gesture zone's `inset` where that is taller. */
internal fun gestureFloor(least: Float, inset: Float): Float = max(least, inset)

/** The capsule's lift on a phone on its side, where the stage's foot is the screen's: never under the `floor`. */
internal fun readoutLift(liftSide: Float, floor: Float): Float = max(liftSide, floor)

/**
 * The rows the column shows on a stage `stageH` tall: the largest odd count whose rows of `pitch`, the eyebrow's
 * `captionSlot` and a `margin` at each end fit, from `least` to `most`.
 */
internal fun carouselRows(stageH: Float, pitch: Float, captionSlot: Float, margin: Float, most: Int, least: Int): Int {
    val fit = floor((stageH - captionSlot - 2 * margin) / pitch).toInt()
    return (if (fit % 2 == 0) fit - 1 else fit).coerceIn(least, most)
}

/** A row's ink in a window of `rows`, `far` rows from the lens: whole inside it, gone by its edge half a row on. */
internal fun windowInk(far: Float, rows: Int): Float = ((rows / 2f - far) * 2).coerceIn(0f, 1f)
