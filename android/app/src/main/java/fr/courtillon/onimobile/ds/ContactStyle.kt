package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp

/** The export's screen: the roll's photos laid as one contact sheet over its open pocket. Times are in seconds. */
object ContactStyle {
    /** The sheet stands this far under the screen's safe top and over the pocket's highest part; its air to the sides. */
    val top = 56.dp
    val over = 16.dp
    val aside = 24.dp
    val gap = 3.dp
    /** It keeps at least this height, however tall the pocket and the keys. */
    val least = 96.dp
    /** A frame's width over its height, and the one of a roll shot mostly upright. */
    const val aspect = 1.5f
    const val upright = 1 / 1.5f
    const val columnsMost = 12
    /** What a last row half empty and a sheet narrower than its room each cost a layout; a better one gains this much. */
    const val holes = 0.3f
    const val wide = 0.5f
    const val gains = 1.06f
    /** Where the free height goes: this share of it over the sheet. */
    const val rests = 0.55f
    /** One photo alone: no wider than this, this share of the room's height at the most. */
    val alone = 268.dp
    const val aloneTall = 0.9f
    /** A photo that does not go, exported already as it stands. */
    const val stays = 0.3f

    /** The open photo steps back into the sheet as the others come out from behind it, the far ones last. */
    const val opens = 0.8f
    const val closes = 0.5f
    const val spreads = 0.6f
    const val later = 0.42f
    const val comes = 0.58f
    const val behind = 0.92f
    /** How soon the ground covers the editor, as a share of the opening. */
    const val covers = 0.35f
    /** The pocket rises from under the screen on a spring let go after `rises`. */
    const val rises = 0.14f
    const val risesSwings = 1.3f
    const val risesDamping = 0.6f
    const val settles = 1.4f

    /** The roll's pocket is made this long after the editor opens, in milliseconds: never while the photo comes. */
    const val aheadMs = 1500L

    /** Pulled toward the pocket: how far the sheet follows the finger, held ever more, and from where letting go exports. */
    val pull = 150.dp
    const val pullMost = 1.15f
    const val pullGoes = 0.5f
    val pullDrop = 46.dp
    const val pullNears = 0.16f
    /** The share of the pull the farthest row follows. */
    const val pullFar = 0.35f
    const val pullBack = 7f

    /** The pocket's width in the screen, and its foot's air over the keys: this share of the height past `short`. */
    const val pocket = 0.94f
    const val air = 0.38f
    val short = 520.dp
    val airLeast = 24.dp
    val airMost = 120.dp
    fun foot(height: Dp): Dp = ((height - short) * air).coerceIn(airLeast, airMost)
    /** The keys on a phone on its side. */
    val side = 320.dp
    /** The most of the screen's height the keys may take before they scroll. */
    const val keysMost = 0.62f
    /** The scopes and the formats share a line this wide, the size of the words told in; narrower, each has its own. */
    val abreast = 344.dp
}
