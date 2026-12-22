package fr.courtillon.onimobile.ds

/**
 * A pocket changed for another in the hand. Lengths are in `PocketStyle`'s units, angles in degrees, times in seconds; a
 * spring is its swings a second, then its damping.
 */
object ReelStyle {
    /** The pockets pass as on a belt, so far apart: one shape for the next, then several drawn at random, slower to settle. */
    const val apart = 404f
    const val beltSwings = 1.45f
    const val runSwings = 0.66f
    const val beltDamping = 0.9f
    /** One place off the middle a pocket is turned this much, smaller by this share and lower by so much; past `sight` it is gone. */
    const val passTurn = 26f
    const val passSmall = 0.055f
    const val passLow = 9f
    const val sight = 1.25f
    /** The belt starts once the prints are within `out` of clear, and lets them down once the pocket is this near its place. */
    const val out = 9f
    const val near = 0.05f

    /** The pocket turns over to show its other paper, coming this much nearer as it stands on its edge. */
    const val turnSwings = 0.92f
    const val turnDamping = 0.8f
    const val turnNear = 0.025f

    /** The prints rise this far over the highest edge, then drop back in. */
    const val clear = 34f
    const val riseSwings = 2.7f
    const val riseDamping = 0.78f
    const val dropSwings = 2.3f
    const val dropDamping = 0.74f
    /** Their fan: whole at rest, drawn together out of the pocket, more as it turns over, and in the air from Home. */
    const val fanSwings = 2.2f
    const val fanDamping = 0.8f
    const val fanOut = 0.62f
    const val fanTurned = 0.35f
    const val fanFlown = 0.42f
    /** They lean back from the belt's speed: degrees for a place a second, and the most. */
    const val leanTake = 0.8f
    const val leanMost = 5f

    /** The sticker peels off, waits higher, larger and more askew, then is pressed where the next pocket has it. */
    const val peelSwings = 2.3f
    const val peelDamping = 0.72f
    const val peelUp = 10f
    const val peelGrow = 0.08f
    const val peelLean = 7f
    const val spotSwings = 1.7f
    const val spotDamping = 0.85f

    /** How far the pocket gives as its prints land. */
    const val knock = 3.2f
    /** A pocket still closed opens this far before its prints leave it. */
    const val opens = 0.3f

    /** From its place on Home to the middle and back: nearer the eye and tipped halfway, turned a little as it leaves. */
    const val flySwings = 0.92f
    const val flyDamping = 0.82f
    const val flyNear = 0.055f
    const val flyTips = 7f
    const val kickSwings = 1.5f
    const val kick = -150f
    /** The fan is drawn together until this near its place, there and back. */
    const val flyOpens = 0.7f
    const val flyLands = 0.22f
    /** Home is covered between these shares of the way, and its other pockets have left by the end of it. */
    const val coverFrom = 0.3f
    const val coverTo = 0.85f

    /** The tools come one after the other, each over `toolMs`, this far apart, and leave together. */
    const val toolsAfter = 0.16f
    const val toolStep = 0.042f
    const val toolLast = 0.6f
    const val toolsMost = 7
    const val toolsLeave = 0.28f
    val toolsFrom = DS.Space.xl * 4
    val headFrom = -DS.Space.m

    /** The spring's own step, and how near its place it is still. */
    const val step = 1f / 240f
    const val longest = 0.05f
    const val rest = 0.002f
    const val restSpeed = 0.01f
}
