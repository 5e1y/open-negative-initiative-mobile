package fr.courtillon.onimobile

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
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

    /** Asked once, at the first Prepare: a long run's notification and its end need the person's leave on API 33+. */
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The notification reads the run the screen reads, so the two never disagree.
        WorkingService.source = WorkingService.Source(roll.run, roll.readyBy) { roll.roll?.name.orEmpty() }
        asked(intent)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        // The bars lie over the app's own black: no scrim of the system's between them.
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        // The edits reach their sidecars as the app leaves the screen.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                WorkingService.visible = true
                // Back on screen, a run's end is seen here: its notice goes.
                getSystemService(NotificationManager::class.java).cancel(WorkingService.ENDED)
            }

            override fun onStop(owner: LifecycleOwner) {
                WorkingService.visible = false
                roll.flush()
            }
        })
        // A launch goes back to the roll left, on the photo left: a new model, from a cold start or a process the system took.
        val last = roll.folder
        if (roll.roll == null && !roll.busy && roll.step == Step.HOME && last != null && java.io.File(last).isDirectory && Environment.isExternalStorageManager()) {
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
            // A Prepare or an export runs for minutes: a screen that sleeps would stop the app and starve them.
            val view = LocalView.current
            val long = roll.step == Step.PREPARING || roll.exporting
            DisposableEffect(long) {
                view.keepScreenOn = long
                // A process whose screen is away is cached, then frozen ten seconds on: a foreground service keeps it running.
                // The service ends itself once in the foreground: stopped before, the system would end the app.
                if (long) {
                    if (roll.step == Step.PREPARING) askNotifications()
                    WorkingService.wanted = true
                    startForegroundService(Intent(this@MainActivity, WorkingService::class.java))
                }
                onDispose {
                    view.keepScreenOn = false
                    WorkingService.wanted = false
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
        asked(intent)
    }

    /** The notification's Stop… opens the app on the stop's question; it never stops by itself. */
    private fun asked(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkingService.ASK_STOP, false) != true) return
        intent.removeExtra(WorkingService.ASK_STOP)
        if (roll.step == Step.PREPARING) roll.askingStop = true
    }

    /** The notifications' leave, asked once ever, at the first Prepare. */
    private fun askNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        if (prefs.getBoolean("notif_asked", false)) return
        prefs.edit().putBoolean("notif_asked", true).apply()
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
