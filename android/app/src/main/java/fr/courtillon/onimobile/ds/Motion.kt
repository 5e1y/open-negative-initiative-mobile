package fr.courtillon.onimobile.ds

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Whether the person turned animations off (the system's animator scale at 0): motion gives way to plain fades. */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    // A system that will not say is taken as one that animates.
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}
