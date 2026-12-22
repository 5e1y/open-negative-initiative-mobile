package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * The app's opening (owner, 2026-12-22): the desktop's mark drawn in by the system's splash (`splash_mark.xml`), whose
 * notches are then the canisters of Home's rolls; each flies onto its own pocket as it rises. Times are in seconds but
 * where they say otherwise.
 */
object OpeningStyle {
    const val mostMs = 600L
    /** Onto any other screen than Home the mark grows to this as it goes, as an iris opened on what lies under it. */
    const val outMs = 260L
    const val grow = 1.7f

    /** The system lays the splash's picture `iconWide` across and gives its view the middle `iconShown` of it. */
    const val iconWide = 288f
    const val iconShown = 2f / 3f
    /** The mark in the logo's own units, `markUnit` of the picture's each: its top notch, turned about `centre` for the others, and its half disc. */
    const val markUnit = 2f
    const val notches = 12
    const val notch = "M35.3327 0.9C36.2695 0.9 37.1975 0.940502 38.115 1.01994C39.6222 1.15046 40.7386 2.48071 40.6083 3.99115C40.4781 5.50159 39.1506 6.62028 37.6433 6.48977C36.8825 6.42389 36.1119 6.3902 35.3327 6.3902C34.5536 6.3902 33.783 6.42389 33.0222 6.48977C31.5149 6.62028 30.1874 5.50159 30.0572 3.99115C29.9269 2.48071 31.0433 1.15046 32.5505 1.01994C33.468 0.940501 34.396 0.9 35.3327 0.9Z"
    const val disc = "M35.3327 49.7628C35.3327 51.2789 36.565 52.5276 38.0631 52.316C39.6937 52.0858 41.2925 51.6496 42.8206 51.0153C45.1945 50.0299 47.3515 48.5856 49.1684 46.7649C50.9854 44.9441 52.4266 42.7826 53.41 40.4036C54.3933 38.0247 54.8994 35.475 54.8994 32.9C54.8994 30.3251 54.3933 27.7754 53.41 25.3964C52.4266 23.0175 50.9854 20.8559 49.1684 19.0352C47.3515 17.2144 45.1945 15.7701 42.8206 14.7847C41.2925 14.1504 39.6937 13.7143 38.0631 13.484C36.565 13.2724 35.3327 14.5212 35.3327 16.0373V49.7628Z"
    val centre = Offset(35.3327f, 32.9f)
    /** How far from the centre a notch's own middle lies. */
    const val ring = 29.14f

    /** The mark whole is held at most this long for the pockets in sight to be made. */
    const val readyMost = 0.3f
    /** A notch shrinks into its canister over `notchFor`, each `notchLag` after the last; the disc turns edge-on. */
    const val notchFor = 0.17f
    const val notchLag = 0.008f
    const val discFor = 0.2f

    /** The notches the canisters come out of, in degrees from the top: as many canisters fly at most. */
    val from = listOf(330f, 30f, 180f, 90f, 210f, 150f)
    /** One comes out over `bornFor`, passing its size by `bornOver`, and steps off the ring to `off` of its radius. */
    const val bornFor = 0.24f
    const val bornOver = 1.4f
    const val bornScale = 0.87f
    const val off = 1.65f
    const val offFor = 0.3f
    /** It leaves for its pocket and lands on it, each next one at most `landLag` after, all within `landWithin`. */
    const val leaves = 0.02f
    const val lands = 0.42f
    const val landLag = 0.09f
    const val landWithin = 0.27f
    /** On its way it comes this near the eye, in a pocket's units, tips by these degrees and grows by this. */
    const val near = 90f
    const val tipRise = -30f
    const val tipTurn = 20f
    const val tipLean = 8f
    const val swell = 0.18f

    /** The pockets come up from under the screen: `riseOver` of its height and `riseEach` more for each, leant back by `riseTilt`. */
    const val riseFor = 0.62f
    const val riseLag = 0.05f
    const val riseOver = 0.95f
    val riseEach = 60.dp
    const val riseTilt = -14f
    /** One struck by its canister gives this much. */
    val knock = 5.dp
    /** Its prints wait this many units under its edge, their fan this open, and come out on a spring as it lands. */
    const val under = 6f
    const val fanFrom = 0.3f
    const val outAfter = 0.02f
    const val outSwings = 1.55f
    const val outDamping = 0.62f
    const val outFor = 0.68f

    /** The tabs and the key come up at the foot. */
    const val footAt = 0.45f
    const val footFor = 0.42f

    /** A touch hurries what is left by this much: Home is under the finger at once. */
    const val hurried = 5f
}
