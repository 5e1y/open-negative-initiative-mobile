package fr.courtillon.onimobile.ds

import androidx.compose.ui.unit.dp

/** Scans parted into their photos, one after the other, then one of them up close. Times are in seconds. */
object SplitStyle {
    /** The scans over one another and off the screen's sides; one no wider than `narrow` of its height takes half a column. */
    val gap = DS.Space.sm
    val side = DS.Space.ml
    const val narrow = 1.2f
    val column = 480.dp
    /** One scan alone stands no taller than this share of its room. */
    const val alone = 0.94f
    /** What is left of the film once its photos are cut out of it, the white each lights up by, and how far it lifts. */
    const val film = 0.26f
    const val flash = 0.16f
    const val lifts = 0.045f

    /** The scans come up into place one after the other, then the first is cut. */
    const val comes = 0.32f
    const val comesApart = 0.045f
    val rises = 16.dp
    const val begins = 0.62f
    /** Its film goes dark over `dims` while its photos light up in turn, sooner on a scan of many. */
    const val dims = 0.42f
    const val cuts = 0.38f
    const val peak = 0.4f
    const val rests = 0.16f
    private const val many = 8
    fun apart(photos: Int) = if (photos > many) 0.028f else 0.042f
    /** How long before the next scan is cut. */
    fun next(photos: Int) = if (photos > many) 0.7f else if (photos > 2) 0.26f else 0.17f

    /** One scan up close: how long it takes there and back, and the air its photo keeps to the sides and over the keys. */
    const val opensMs = 380
    const val closesMs = 320
    val beside = 44.dp
    val over = 300.dp
    /** On its side, over the keys' band. */
    val overWide = 56.dp
    val band = 80.dp
    /** The grips come in over the last of the way. */
    const val gripsFrom = 0.6f
    /** The table is gone this far into it. */
    const val clears = 0.4f
    val bar = 36.dp
    val stroke = 4.dp
    val edge = 1.dp
    /** The least a photo may be drawn in to. */
    val least = 40.dp
    /** A flick carries on for this long at its pace before the photo nearest is taken. */
    const val flick = 0.12f
    /** A new photo keeps at least this share of the others' width between its neighbours. */
    const val fits = 0.3f
    val plus = 28.dp
    val plusStroke = 2.dp

    /** The keys at the foot: the air over them, and between the one and the word under it. */
    val footOver = DS.Space.sm
    /** The head's band over the grid the photos fly to, its count in it. */
    val head = 72.dp

    /** The photos fly to their places in the grid on this spring, one a little after the other, all gone within `spread`. */
    const val swings = 1.5f
    const val damping = 0.74f
    const val flies = 0.8f
    const val fliesApart = 0.026f
    const val spread = 0.42f
    /** The film goes out under them, their count comes in, and the grid rests a moment before the roll takes over. */
    const val goes = 0.22f
    const val counts = 0.26f
    const val stands = 0.35f

    /** The scans' long side as read, less where there are many, and the pixels of the one up close. */
    const val few = 12
    const val sideFew = 1080
    const val sideMany = 720
    const val closeSide = 4096
    const val closeArea = 12_000_000
}
