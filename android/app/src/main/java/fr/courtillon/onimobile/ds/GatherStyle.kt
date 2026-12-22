package fr.courtillon.onimobile.ds

/** Photos put back in their pocket, then the pocket shut in the middle of the screen. Times are in seconds. */
object GatherStyle {
    /** The pocket as it waits open for its photos, over its foot's place: its size, how it leans back. */
    const val scale = 0.8f
    /** It takes at most this much of the screen's height open, then shut, on a phone on its side. */
    const val tall = 0.4f
    const val shutTall = 0.7f
    const val rise = 16f
    /** How open its fan's mouth stands meanwhile, and how the prints in it are spread. */
    const val mouth = 1f
    const val fan = 0.35f
    /** A print goes this many units under its slot once in, out of sight behind the pocket's front. */
    const val falls = 96f
    /** The photos leave at most this far apart. */
    const val turnMost = 0.11f

    /** Every photo in, the pocket comes to the middle on a spring let go after `comesFrom`, larger, turning as it does. */
    const val comesFrom = 0.1f
    const val comesSwings = 1.15f
    const val comesDamping = 0.62f
    const val atHeight = 0.5f
    const val shutScale = 0.9f
    const val shutRise = 8f
    const val turns = -18f
    const val turnsBy = 2.2f
    /** It shuts from here, over its own time with a flap or without one, then its sticker is pressed on. */
    const val shutsFrom = 0.45f
    const val presses = 0.32f
    /** It gives this many times a print's knock as the sticker is pressed, and rests this long before it is done. */
    const val pressKnock = 5f
    const val rests = 0.3f

    /** From the last photo in to the pocket at rest, `flapped` or not. */
    fun shuts(flapped: Boolean): Float = shutsFrom + (if (flapped) PocketStyle.foldMs else PocketStyle.sinkMs) / 1000f + presses + rests
}
