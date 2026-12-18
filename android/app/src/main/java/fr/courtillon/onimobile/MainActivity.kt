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
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.ProvideHaptics
import fr.courtillon.onimobile.ds.LocalMotion
import fr.courtillon.onimobile.ds.MotionPolicy
import fr.courtillon.onimobile.ds.Screens
import fr.courtillon.onimobile.ds.animationsOff
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.AccessDialog
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.FilmStep
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.Moments
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.Over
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

    /** Whether the system's animations are off (Remove animations), read again whenever the setting changes. */
    private val reduced = mutableStateOf(false)
    private val scale = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            reduced.value = animationsOff(this@MainActivity)
        }
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(scale)
        super.onDestroy()
    }

    /** On its side the bars stay hidden: a card's own window, once closed, hands the focus back with them shown. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        roll.speak(newConfig.locales[0].language)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        // The bars lie over the app's own black: no scrim of the system's between them.
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        // Whether the system's animations are off: only the opacity crossfade and what the finger drives play then.
        contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, scale)
        reduced.value = animationsOff(this)
        // The edits reach their sidecars as the app leaves the screen.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                roll.flush()
            }
        })
        // Recreated by a change of the phone's language, the activity hands it to an engine the model kept.
        roll.speak(resources.configuration.locales[0].language)
        // A launch goes back to the roll left, on the photo left: a new model, from a cold start or a process the system took.
        val last = roll.folder
        if (roll.roll == null && !roll.busy && roll.step == Step.HOME && last != null && java.io.File(last).isDirectory && Environment.isExternalStorageManager()) {
            roll.openRoll(last)
        }

        // One haptic grammar for the whole app, so its gap holds from one screen to the next.
        setContent { CompositionLocalProvider(LocalMotion provides MotionPolicy(reduced.value)) { ProvideHaptics {
            Moments(roll)
            var asking by remember { mutableStateOf(false) }
            // What the person asked while access was missing, done once they come back with it.
            var pending by rememberSaveable { mutableStateOf<String?>(null) }
            val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                uri?.let(::pathOf)?.let { roll.openRoll(it) }
            }
            // Rolls usually lie side by side: the picker opens beside the last one.
            val browse = { tree.launch(roll.folder?.let { File(it).parent }?.let(::documentOf)) }
            // A roll that could not open offers the picker again, at its own folder.
            DisposableEffect(tree) {
                roll.chooseAgain = { path -> tree.launch(documentOf(path)) }
                onDispose { roll.chooseAgain = null }
            }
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
                // The screen's notices and the trouble's one card at a time lie over them.
                Over(roll) {
                    Screens(roll.step, Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { step ->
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
            }
        } } }
    }
}
