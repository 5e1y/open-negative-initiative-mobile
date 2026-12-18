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
import fr.courtillon.onimobile.ds.ProvideHaptics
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File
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
import fr.courtillon.onimobile.ui.AccessDialog
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.Moments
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

/** The document a folder is to the system's picker, the inverse of [pathOf]: where the picker opens. */
fun documentOf(path: String): Uri? {
    val own = Environment.getExternalStorageDirectory().path
    val id = when {
        path == own -> "primary:"
        path.startsWith("$own/") -> "primary:" + path.removePrefix("$own/")
        // Above the phone's own storage (`/storage/emulated`) lies no volume the picker knows.
        own.startsWith("$path/") -> return null
        path.startsWith("/storage/") -> path.removePrefix("/storage/").let { "${it.substringBefore('/')}:${it.substringAfter('/', "")}" }
        else -> return null
    }
    return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", id)
}

/** What [MainActivity] does once all-files access is granted, when it is a pick: else it is the roll's path. */
private const val PICK = ""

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

            // An export that ends while the screen is in the hand is seen on it, never notified.
            override fun onResume(owner: LifecycleOwner) {
                WorkingService.front = true
            }

            override fun onPause(owner: LifecycleOwner) {
                WorkingService.front = false
            }
        })
        // A launch goes back to the roll left, on the photo left: a new model, from a cold start or a process the system took.
        val last = roll.folder
        // An export's notification leads to its roll, its sheet open, before any roll left.
        val led = savedInstanceState == null && led(intent)
        if (!led && roll.roll == null && !roll.busy && roll.step == Step.HOME && last != null && java.io.File(last).isDirectory && Environment.isExternalStorageManager()) {
            roll.openRoll(last)
        }

        // One haptic grammar for the whole app, so its gap holds from one screen to the next.
        setContent { ProvideHaptics {
            Moments(roll)
            var asking by remember { mutableStateOf(false) }
            // What the person asked while access was missing, done once they come back with it.
            var pending by rememberSaveable { mutableStateOf<String?>(null) }
            val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                uri?.let(::pathOf)?.let { roll.openRoll(it) }
            }
            // Rolls usually lie side by side: the picker opens beside the last one.
            val browse = { tree.launch(roll.folder?.let { File(it).parent }?.let(::documentOf)) }
            val pick = {
                if (Environment.isExternalStorageManager()) browse() else {
                    pending = PICK
                    asking = true
                }
            }
            val resume: (String) -> Unit = { path ->
                if (Environment.isExternalStorageManager()) roll.openRoll(path) else {
                    pending = path
                    asking = true
                }
            }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                val p = pending
                if (p != null && Environment.isExternalStorageManager()) {
                    pending = null
                    if (p == PICK) browse() else roll.openRoll(p)
                }
            }
            // A Prepare runs for minutes: a screen that sleeps would stop the app and starve it.
            val view = LocalView.current
            val long = roll.step == Step.PREPARING
            // An export runs on under a sleeping screen: only its sheet, watched, keeps the screen lit.
            val lit = long || (roll.exportShown && roll.exporting)
            DisposableEffect(lit) {
                view.keepScreenOn = lit
                onDispose { view.keepScreenOn = false }
            }
            DisposableEffect(long) {
                // A process whose screen is away is cached, then frozen ten seconds on: a foreground service keeps it running.
                // The service ends itself once in the foreground: stopped before, the system would end the app.
                if (long) {
                    WorkingService.want(WorkingService.Reason.PREPARE)
                    startForegroundService(Intent(this@MainActivity, WorkingService::class.java))
                }
                onDispose { if (long) WorkingService.release(WorkingService.Reason.PREPARE) }
            }
            // On its side the phone gives the photo its whole height: the system's bars hide, a swipe from an edge
            // brings them back awhile.
            val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            LaunchedEffect(wide) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (wide) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            // Preparing holds its own Back, which asks before it stops.
            BackHandler(roll.step != Step.HOME && roll.step != Step.PREPARING) {
                when (roll.step) {
                    Step.FILM -> roll.leaveFilm()
                    Step.WINDOW -> roll.backToFilm()
                    else -> roll.home()
                }
            }
            Surface(Modifier.fillMaxSize(), ground = Ground.GROUND) {
                // Each screen comes in over the last, a breath larger as it settles, the last fading under it.
                // Only the sides are kept here: each screen keeps off the bars itself, its sheets running on under them.
                AnimatedContent(
                    roll.step,
                    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    transitionSpec = {
                        (fadeIn(tween(DS.Motion.screenMs)) + scaleIn(tween(DS.Motion.screenMs), DS.Motion.screenFrom)) togetherWith
                            fadeOut(tween(DS.Motion.screenOutMs))
                    },
                    label = "screen",
                ) { step ->
                    Box(Modifier.fillMaxSize()) {
                        when (step) {
                            Step.HOME -> HomeScreen(roll, pick, resume, asking)
                            Step.FILM -> FilmStep(roll)
                            Step.WINDOW -> WindowStep(roll)
                            Step.PREPARING -> PreparingStep(roll)
                            Step.EDITOR -> EditorScreen(roll)
                        }
                    }
                }
                if (asking) AccessDialog({
                    asking = false
                    pending = null
                }) {
                    asking = false
                    // Some systems hold no page for this app alone: the list of every app takes its place.
                    try {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                    } catch (_: ActivityNotFoundException) {
                        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                }
                roll.said?.let { said ->
                    Dialog(said, "", { roll.said = null }) {
                        // What went wrong is in the engine's log, which names nothing of the person's: it goes where it is read.
                        if (roll.fault) Button(stringResource(R.string.share_log), kind = ButtonKind.KEYCAP) { shareLog(this@MainActivity) }
                        Button(stringResource(R.string.got_it)) { roll.said = null }
                    }
                }
            }
        } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        led(intent)
    }

    /** An export's notification followed to its roll's sheet, once: false for any other intent, or with no export left to show. */
    private fun led(intent: Intent?): Boolean {
        if (intent?.getBooleanExtra(ExportNotices.EXTRA_EXPORT, false) != true) return false
        intent.removeExtra(ExportNotices.EXTRA_EXPORT)
        return Environment.isExternalStorageManager() && roll.showExport()
    }
}
