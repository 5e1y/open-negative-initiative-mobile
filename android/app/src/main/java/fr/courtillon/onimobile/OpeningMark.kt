package fr.courtillon.onimobile

import android.app.Activity
import android.os.Build
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.window.SplashScreenView
import androidx.annotation.RequiresApi
import fr.courtillon.onimobile.ds.OpeningStyle

/**
 * The system's splash handed over to the first screen: the mark let finish, then opened as it fades; gone at once if
 * `reduced`. `covers` is told while it hides that screen, never where the system shows none.
 */
internal fun Activity.openOnMark(reduced: () -> Boolean, covers: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    splashScreen.setOnExitAnimationListener { view ->
        if (reduced()) view.remove() else {
            covers(true)
            opened(view) { covers(false) }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun opened(view: SplashScreenView, leaves: () -> Unit) {
    // The mark's start is told on the wall clock's own instants; none told, there is nothing to wait for.
    val began = view.iconAnimationStart?.toEpochMilli()
    val left = if (began == null) 0L else (OpeningStyle.mostMs - (System.currentTimeMillis() - began)).coerceIn(0L, OpeningStyle.mostMs)
    view.postDelayed(leaves, left)
    view.iconView?.animate()?.scaleX(OpeningStyle.grow)?.scaleY(OpeningStyle.grow)?.alpha(0f)
        ?.setStartDelay(left)?.setDuration(OpeningStyle.outMs)?.setInterpolator(AccelerateInterpolator())?.start()
    view.animate().alpha(0f).setStartDelay(left).setDuration(OpeningStyle.outMs).setInterpolator(DecelerateInterpolator()).withEndAction { view.remove() }.start()
}
