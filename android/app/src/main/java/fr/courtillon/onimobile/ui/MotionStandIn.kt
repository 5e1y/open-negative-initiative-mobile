// stand-in for w1-06: the motion verbs this item reads, by the names w1-06 gives them, for the integrator to drop.
package fr.courtillon.onimobile.ui

import android.provider.Settings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import fr.courtillon.onimobile.ds.HandoffStyle

/** Where a spring of a share may stop: a thousandth, under a pixel of a column's travel. */
internal const val FLOAT = 0.001f

/** SHEET: sheets and the photo refitted beside them. */
internal fun <T> sheetSpring(threshold: T? = null): SpringSpec<T> = spring(HandoffStyle.sheetDamping, HandoffStyle.sheetStiffness, threshold)

/** A sheet and what it moves, on SHEET. */
@Composable
internal fun animateSheet(target: Float): State<Float> = animateFloatAsState(target, sheetSpring(FLOAT), label = "sheet")

/** Whether the system's animations are off: the app's own then keep to one short crossfade. */
@Composable
internal fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) { runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
}

/** A clock at its own pace whatever the system's scale, for the one crossfade left when animations are off. */
internal val Driven: MotionDurationScale = object : MotionDurationScale {
    override val scaleFactor = 1f
}
