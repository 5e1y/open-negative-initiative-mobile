package fr.courtillon.onimobile.ds

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI

// stand-in for w1-06
/**
 * The direction's springs the panel moves on, from the desktop's pairs (stiffness is (2π / response)²): SETTLE for a
 * fold, POP for a chosen pill and a switch's knob, REVEAL for a glide and a catch; none while animations are off.
 */
object PanelMotion {
    private fun stiffness(response: Float): Float = (2 * PI / response).let { (it * it).toFloat() }

    fun <T> settle(threshold: T? = null): SpringSpec<T> = spring(Tokens.Motion.settleDamping, stiffness(Tokens.Motion.settleResponse), threshold)
    fun <T> pop(threshold: T? = null): SpringSpec<T> = spring(Tokens.Motion.liftDamping, stiffness(Tokens.Motion.liftResponse), threshold)
    fun <T> reveal(threshold: T? = null): SpringSpec<T> = spring(Tokens.Motion.revealDamping, stiffness(Tokens.Motion.revealResponse), threshold)

    /** Whether the system's animations are off (Remove animations sets the animator scale to 0). */
    @Composable
    fun reduced(): Boolean {
        val context = LocalContext.current
        return remember(context) {
            runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
        }
    }
}

/** This spring, or the move made at once while animations are off. */
fun <T> SpringSpec<T>.unless(reduced: Boolean): FiniteAnimationSpec<T> = if (reduced) snap() else this
