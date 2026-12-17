package fr.courtillon.onimobile

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.courtillon.onimobile.ui.shareLog
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.DS
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import fr.courtillon.onimobile.ds.Button
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.WindowStep

/** The folder a document tree names, on the device's own storage or a card. */
fun pathOf(tree: Uri): String? {
    val id = DocumentsContract.getTreeDocumentId(tree) ?: return null
    if (id.startsWith("raw:")) return id.removePrefix("raw:")
    val volume = id.substringBefore(':')
    val inside = id.substringAfter(':', "")
    val root = if (volume == "primary") Environment.getExternalStorageDirectory().path else "/storage/$volume"
    return if (inside.isEmpty()) root else "$root/$inside"
}

class MainActivity : ComponentActivity() {
    private val roll: RollModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        // The bars lie over the app's own black: no scrim of the system's between them.
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        // The edits reach their sidecars as the app leaves the screen.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                roll.flush()
            }
        })
        // A launch goes back to the roll left, on the photo left: a new model, from a cold start or a process the system took.
        val last = roll.folder
        if (roll.roll == null && !roll.busy && roll.step == Step.HOME && last != null && java.io.File(last).isDirectory && Environment.isExternalStorageManager()) {
            roll.openRoll(last)
        }

        setContent {
            var asking by remember { mutableStateOf(false) }
            val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                uri?.let(::pathOf)?.let { roll.openRoll(it) }
            }
            val pick = {
                if (Environment.isExternalStorageManager()) tree.launch(null) else asking = true
            }
            val resume: (String) -> Unit = { path ->
                if (Environment.isExternalStorageManager()) roll.openRoll(path) else asking = true
            }
            // A Prepare or an export runs for minutes: a screen that sleeps would stop the app and starve them.
            val view = LocalView.current
            val long = roll.step == Step.PREPARING || roll.exporting
            DisposableEffect(long) {
                view.keepScreenOn = long
                // A process whose screen is away is cached, then frozen ten seconds on: a foreground service keeps it running.
                val service = Intent(this@MainActivity, WorkingService::class.java)
                if (long) startForegroundService(service)
                onDispose {
                    view.keepScreenOn = false
                    stopService(service)
                }
            }
            // On its side the phone gives the photo its whole height: the system's bars hide, a swipe from an edge
            // brings them back awhile.
            val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            LaunchedEffect(wide) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (wide) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            BackHandler(roll.step != Step.HOME) {
                when (roll.step) {
                    Step.WINDOW -> roll.startPrepare()
                    Step.PREPARING -> roll.stop()
                    else -> roll.home()
                }
            }
            Surface(Modifier.fillMaxSize(), ground = Ground.CANVAS) {
                // Each screen comes in over the last, a breath larger as it settles, the last fading under it.
                AnimatedContent(
                    roll.step,
                    Modifier.fillMaxSize().safeDrawingPadding(),
                    transitionSpec = {
                        (fadeIn(tween(DS.Motion.screenMs)) + scaleIn(tween(DS.Motion.screenMs), DS.Motion.screenFrom)) togetherWith
                            fadeOut(tween(DS.Motion.screenOutMs))
                    },
                    label = "screen",
                ) { step ->
                    Box(Modifier.fillMaxSize()) {
                        when (step) {
                            Step.HOME -> HomeScreen(roll, pick, resume)
                            Step.FILM -> FilmStep(roll)
                            Step.WINDOW -> WindowStep(roll)
                            Step.PREPARING -> PreparingStep(roll)
                            Step.EDITOR -> EditorScreen(roll)
                        }
                    }
                }
                if (asking) {
                    Dialog(stringResource(R.string.access_title), stringResource(R.string.access_note), { asking = false }) {
                        Button(stringResource(R.string.allow), kind = ButtonKind.ACCENT) {
                            asking = false
                            // Some systems hold no page for this app alone: the list of every app takes its place.
                            try {
                                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                            } catch (_: ActivityNotFoundException) {
                                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        }
                    }
                }
                roll.said?.let { said ->
                    Dialog(said, "", { roll.said = null }) {
                        // What went wrong is in the engine's log, which names nothing of the person's: it goes where it is read.
                        Button(stringResource(R.string.share_log), kind = ButtonKind.KEYCAP) { shareLog(this@MainActivity) }
                        Button(stringResource(R.string.ok)) { roll.said = null }
                    }
                }
            }
        }
    }
}
