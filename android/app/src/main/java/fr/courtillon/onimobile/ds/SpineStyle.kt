package fr.courtillon.onimobile.ds

/**
 * A pocket's spine (owner, 2026-12-24, « Tranches »): what it shows lying on Home's shelf and as the title of its open
 * roll. In `PocketStyle`'s units, its shares of the spine's height; angles are in degrees.
 */
object SpineStyle {
    /** How thick a pocket is, and its corner. */
    const val deep = 32f
    const val corner = 2f
    /** The accent's strip at its start, then its name: where it begins, its foot, its size, its air before the folds. */
    const val strip = 9f
    const val nameAt = 22f
    const val nameFoot = 22.5f
    const val name = 18f
    const val nameAir = 16f
    /** Its two folds, from here to the canister, or to the end of one with none. */
    val folds = listOf(0.36f, 0.64f)
    const val foldFrom = 254f
    const val foldCanned = 64f
    const val foldBare = 10f
    /** The canister lying in it: its middle from the end, its height standing. */
    const val canEnd = 32f
    const val canTall = 50f

    /** A pocket lies with its spine to the eye, stands leant back a little; past `upFrom` it begins to lie, from `shut` on its prints are shut in it. */
    const val lies = 90f
    const val stands = 9f
    const val upFrom = 20f
    const val shut = 0.98f
    /** Where the eye of a pocket with none of its own would stand over its foot. */
    const val eye = 108f
    /** Its sheets go into the dark as it lies down, over these degrees; how far over the front's edge and past its sides that dark reaches. */
    const val shadeFrom = 20f
    const val shadeBy = 80f
    const val over = 42f
    const val air = 2f
}
