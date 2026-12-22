package fr.courtillon.onimobile.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val ASKED = "notify_asked"

/**
 * Leave to notify, asked once, as a roll's export first begins: what is done with it then. The export runs whatever
 * the answer, which only decides whether its progress and its end show outside the app.
 */
@Composable
internal fun notifyAsk(): (then: () -> Unit) -> Unit {
    // A screen laid outside an activity has no one to ask.
    if (LocalActivityResultRegistryOwner.current == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return { it() }
    val context = LocalContext.current
    var after by remember { mutableStateOf<(() -> Unit)?>(null) }
    val asking = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        after?.invoke()
        after = null
    }
    return { then ->
        val prefs = context.getSharedPreferences("roll", Context.MODE_PRIVATE)
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted || prefs.getBoolean(ASKED, false)) then() else {
            prefs.edit().putBoolean(ASKED, true).apply()
            after = then
            asking.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
