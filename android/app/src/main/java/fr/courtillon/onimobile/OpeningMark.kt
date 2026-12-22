package fr.courtillon.onimobile

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.window.SplashScreenView
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import fr.courtillon.onimobile.ds.OpeningStyle
import fr.courtillon.onimobile.ui.Overture

/**
 * The system's splash handed over to the first screen: the mark let finish, then handed whole to Home's `overture` where
 * it `plays`, else opened as it fades; gone at once if `reduced`. `covers` is told while it hides that screen, never where
 * the system shows none.
 */
internal fun Activity.openOnMark(reduced: () -> Boolean, overture: Overture, plays: () -> Boolean, covers: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    splashScreen.setOnExitAnimationListener { view ->
        val icon = view.iconView
        if (reduced()) return@setOnExitAnimationListener view.remove()
        covers(true)
        if (icon != null && icon.width > 0 && plays()) handed(view, icon, overture) { covers(false) }
        else opened(view) { covers(false) }
    }
}

/** How long the mark still draws itself, in ms: its start is told on the wall clock's own instants; none told, nothing is waited for. */
@RequiresApi(Build.VERSION_CODES.S)
private fun left(view: SplashScreenView): Long {
    val began = view.iconAnimationStart?.toEpochMilli() ?: return 0L
    return (OpeningStyle.mostMs - (System.currentTimeMillis() - began)).coerceIn(0L, OpeningStyle.mostMs)
}

/** The splash gone at once from over the same mark `overture` has drawn under it, two frames being enough for it to stand there. */
@RequiresApi(Build.VERSION_CODES.S)
private fun handed(view: SplashScreenView, icon: View, overture: Overture, leaves: () -> Unit) {
    val at = IntArray(2).also(icon::getLocationInWindow)
    overture.hold(Offset(at[0] + icon.width / 2f, at[1] + icon.height / 2f), icon.width / (OpeningStyle.iconWide * OpeningStyle.iconShown))
    view.postDelayed({
        view.postOnAnimation {
            view.postOnAnimation {
                view.remove()
                leaves()
                overture.begin()
            }
        }
    }, left(view))
}

@RequiresApi(Build.VERSION_CODES.S)
private fun opened(view: SplashScreenView, leaves: () -> Unit) {
    val left = left(view)
    view.postDelayed(leaves, left)
    view.iconView?.animate()?.scaleX(OpeningStyle.grow)?.scaleY(OpeningStyle.grow)?.alpha(0f)
        ?.setStartDelay(left)?.setDuration(OpeningStyle.outMs)?.setInterpolator(AccelerateInterpolator())?.start()
    view.animate().alpha(0f).setStartDelay(left).setDuration(OpeningStyle.outMs).setInterpolator(DecelerateInterpolator()).withEndAction { view.remove() }.start()
}
