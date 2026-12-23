package fr.courtillon.onimobile

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.content.ContentResolver
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.StrictMode
import android.os.Environment
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.provider.DocumentsContract
import android.provider.MediaStore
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
import fr.courtillon.onimobile.ds.Scenes
import fr.courtillon.onimobile.ds.animationsOff
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.layered
import fr.courtillon.onimobile.ds.leaving
import fr.courtillon.onimobile.ds.flightVacated
import fr.courtillon.onimobile.ds.Flight
import kotlinx.coroutines.CancellationException
import kotlin.math.max
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.activity.compose.PredictiveBackHandler
import fr.courtillon.onimobile.ds.animateChrome
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.courtillon.onimobile.ds.flightKey
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.roll.PICK
import fr.courtillon.onimobile.roll.PICK_PHOTOS
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ui.ToldNotices
import fr.courtillon.onimobile.ui.shareLog
import fr.courtillon.onimobile.ui.sharp
import fr.courtillon.onimobile.roll.asked
import fr.courtillon.onimobile.roll.lost
import fr.courtillon.onimobile.roll.resumed
import fr.courtillon.onimobile.roll.settled
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.update.Times
import fr.courtillon.onimobile.update.UpdateKey
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.ui.EngineCanisters
import fr.courtillon.onimobile.ui.KeptCanisters
import fr.courtillon.onimobile.ui.LocalShutter
import fr.courtillon.onimobile.ui.Shutter
import fr.courtillon.onimobile.ui.ProvideFlight
import fr.courtillon.onimobile.ui.ArrivalLayer
import fr.courtillon.onimobile.ui.HomewardLayer
import fr.courtillon.onimobile.ui.ProvidePockets
import fr.courtillon.onimobile.ui.back
import fr.courtillon.onimobile.ui.commit
import fr.courtillon.onimobile.ui.gridBack
import fr.courtillon.onimobile.ui.gridCollapsing
import fr.courtillon.onimobile.ui.gridSwipe
import fr.courtillon.onimobile.ui.homeOverGrid
import fr.courtillon.onimobile.ui.peek
import fr.courtillon.onimobile.ui.stills
import fr.courtillon.onimobile.ds.FlightLayer
import fr.courtillon.onimobile.ds.LocalFlight
import fr.courtillon.onimobile.ui.PrepareStage
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.Moments
import fr.courtillon.onimobile.ui.OpeningScreen
import fr.courtillon.onimobile.ui.PocketStudio
import fr.courtillon.onimobile.ui.PreparingStep
import fr.courtillon.onimobile.ui.GridScreen
import fr.courtillon.onimobile.ui.GridBack
import fr.courtillon.onimobile.ui.GridLayers
import fr.courtillon.onimobile.ui.LocalCovered
import fr.courtillon.onimobile.ui.LocalOverture
import fr.courtillon.onimobile.ui.Overture
import fr.courtillon.onimobile.ui.hurries
import fr.courtillon.onimobile.ui.withFoot
import fr.courtillon.onimobile.ui.GridFlight
import fr.courtillon.onimobile.ui.LocalGridFlight
import fr.courtillon.onimobile.ui.LocalArrival
import fr.courtillon.onimobile.ui.rememberGridFlight
import fr.courtillon.onimobile.ui.sharp
import fr.courtillon.onimobile.ui.ReturnLayer
import fr.courtillon.onimobile.ui.RollActs
import fr.courtillon.onimobile.ui.rememberHomeState
import fr.courtillon.onimobile.ui.Over

/** The folder a document tree names, on the device's own storage or a card. */
fun pathOf(tree: Uri): String? = pathOfId(DocumentsContract.getTreeDocumentId(tree))

/** The file a picked document is, on the device's own storage or a card; none for one another app serves. */
fun filePathOf(doc: Uri): String? {
    val id = runCatching { DocumentsContract.getDocumentId(doc) }.getOrNull() ?: return null
    return if (doc.authority == STORAGE || id.startsWith("raw:")) pathOfId(id) else null
}

/**
 * The file a photo picked in the gallery or the files is, read in place through all-files access: a document of the
 * storage, or a media item's own file; none for one only a cloud holds.
 */
fun photoPathOf(resolver: ContentResolver, uri: Uri): String? {
    filePathOf(uri)?.let { return it }
    val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
    // A media document names its item as `image:12`, a download as `msf:12`; the picker's and MediaStore's end on the number.
    val media = id?.substringAfter(':', "")?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        ?: uri.lastPathSegment?.takeIf { it.all(Char::isDigit) }
        ?: return null
    @Suppress("DEPRECATION")
    val data = MediaStore.MediaColumns.DATA
    return runCatching {
        resolver.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), arrayOf(data), "${MediaStore.MediaColumns._ID}=?", arrayOf(media), null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()?.takeIf { File(it).canRead() }
}

/** The system's own files' provider, whose documents are named by their volume and path. */
private const val STORAGE = "com.android.externalstorage.documents"

private fun pathOfId(id: String?): String? {
    id ?: return null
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
    return DocumentsContract.buildDocumentUri(STORAGE, id)
}

/**
 * What the screen lays: Home, the roll's grid and the editor are one scene, so a photo open keeps its surface under
 * them and a tile grows into the editor from either grid; each other step is its own.
 */
internal enum class Scene { ROLL, OPENING, FILM, WINDOW, PREPARING }

internal fun sceneOf(step: Step): Scene = when (step) {
    Step.HOME, Step.EDITOR -> Scene.ROLL
    Step.OPENING -> Scene.OPENING
    Step.FILM -> Scene.FILM
    Step.WINDOW -> Scene.WINDOW
    Step.PREPARING -> Scene.PREPARING
}

/**
 * The open photo's editor, laid as long as one is open so its surface is never torn down, and `home` over it while Home
 * is the step: Home comes by fade-through under a print flying back, or at a held back swipe's share.
 */
@Composable
internal fun RollScene(m: RollModel, acts: RollActs = RollActs(), unfolds: () -> Boolean = { false }, home: @Composable () -> Unit) {
    val flight = LocalFlight.current
    val peek = layered(m.step == Step.HOME, if (flight.phase == Flight.Phase.BACK) DS.Motion.screenOutMs else 0)
    RollScene(m, { max(max(peek.alpha.value, flight.homeShare()), flight.homeOverGrid(m)) }, { peek.scale.value }, acts, unfolds, home)
}

/** A photo tapped as its roll was still turning positive, opened from this grid once its tile is laid and its pocket has landed. */
@Composable
private fun TapKept(m: RollModel, gf: GridFlight, open: (Int) -> Unit) {
    val i = m.tapped ?: return
    val arrival = LocalArrival.current
    LaunchedEffect(i) {
        try {
            while (arrival?.active == true || gf.square(i) == null) withFrameNanos { }
            if (m.grid) open(i)
        } finally {
            // The roll left first, the tap is spent too.
            m.takeTap()
        }
    }
}

/** The same, Home at `alpha` and `scale` over the editor: a shot holds it part way. */
@Composable
internal fun RollScene(m: RollModel, alpha: () -> Float, scale: () -> Float, acts: RollActs = RollActs(), unfolds: () -> Boolean = { false }, home: @Composable () -> Unit) {
    val there by remember(alpha) { derivedStateOf { alpha() > 0f } }
    val flight = LocalFlight.current
    val gf = rememberGridFlight(m)
    // A single photo's tile lies on Home itself, which is then its grid: one progress between it and the editor.
    val fromHome = m.loose
    // The editor fades out under Home, never both half seen; its photo is the flight's meanwhile.
    val editor = leaving(m.step == Step.HOME && !(fromHome && gf.flying))
    // The roll's grid over its editor, one progress between them: a tile tapped grows into the photo, Back shrinks it home.
    val grid = layered(m.step == Step.EDITOR && m.grid)
    val gridThere by remember { derivedStateOf { grid.alpha.value > 0f } }
    GridBack(m, gf, flight)
    // The grid's pile-top tile out of sight still leaves for its pile, from the edge of the grid nearest it.
    SideEffect {
        flight.reckon = { key ->
            if (key != flightKey(m.folder)) null
            else m.pileTop()?.let { top -> gf.reckoned(top, m.roll?.photos?.indices?.filter { it != m.flat }.orEmpty()) }
        }
    }
    CompositionLocalProvider(LocalGridFlight provides gf) {
        Box(Modifier.fillMaxSize()) {
            // Under the grid or Home the editor is neither seen nor read: TalkBack never walks into it.
            val hidden = if (m.step == Step.HOME || m.grid) Modifier.clearAndSetSemantics {} else Modifier
            // From Home to the grid or back it has no part, even as the grid fades over it.
            val between = m.grid && (m.step == Step.HOME || LocalArrival.current?.active == true || flight.aloft()?.second == false)
            if (m.photo != null || m.step == Step.EDITOR) {
                Box(Modifier.fillMaxSize().flightVacated(flight).graphicsLayer { this.alpha = if (between) 0f else editor.value }.then(hidden)) { EditorScreen(m, shown = m.step != Step.HOME && !m.grid) }
            }
            val open = open@{ i: Int ->
                // One tile at a time goes in; a photo still on its way home holds back no tap.
                if (gf.flying && !gf.homebound()) return@open
                // Compared with the photo the stage stands on, a pending open included, not the one last landed.
                if (i != m.onStage() || m.unmeasured != null) m.open(i)
                m.grid = false
                gf.open(i, m.standIn(i)) { m.sharp(i, flight) }
            }
            if (!fromHome && (gridThere || gf.flying)) GridLayers(m, gf, { grid.alpha.value }, Modifier.ownTouches()) {
                Box(Modifier.fillMaxSize().gridCollapsing(m)) {
                    GridScreen(m, back = { if (!gf.flying) flight.gridBack(m) }, acts, unfolds, open = open)
                }
                TapKept(m, gf, open)
            }
            // Opaque, and every touch its own: nothing of the editor under it shows or answers.
            // Home laid, unseen, while a print or a photo flies back to it: its pile or its tile is where the flight lands.
            if (there || flight.aloft()?.second == false || fromHome && gf.flying) GridLayers(m, gf, alpha, Modifier.ownTouches(), mine = fromHome) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale()
                        scaleY = scale()
                    },
                ) { home() }
            }
            ReturnLayer(m, gf)
        }
    }
}

/** The screen shrinking toward `DS.Motion.backScale` as a back swipe goes; still when the system's animations are off. */
@Composable
private fun Modifier.backSwiped(share: () -> Float): Modifier {
    if (LocalMotion.current.reduced) return this
    return graphicsLayer {
        val k = 1f - (1f - DS.Motion.backScale) * share()
        scaleX = k
        scaleY = k
    }
}

/**
 * Every touch on this layer kept by it: a hit here ends the hit test, so nothing under it answers. Nothing is consumed,
 * which would cancel its own lists' drags still under the touch slop.
 */
private fun Modifier.ownTouches() = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

class MainActivity : ComponentActivity() {
    private val roll: RollModel by viewModels()
    /** Takes the photo's still as the phone turns, and the side the phone was last laid for. */
    private val shutter = Shutter()
    private var facing = Configuration.ORIENTATION_UNDEFINED

    /**
     * On its side the editor gives the photo its whole height (owner's call): the system's bars hide, a swipe from an
     * edge brings them back awhile; its grid hides them too, so going between the two moves nothing (r33). Every other
     * screen keeps them, laid edge to edge inside their insets.
     */
    private fun bars() {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (photoWhole()) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun photoWhole() = facing == Configuration.ORIENTATION_LANDSCAPE && (roll.step == Step.EDITOR || roll.step == Step.PREPARING)

    override fun onConfigurationChanged(newConfig: Configuration) {
        // The photo's still is taken and the bars change before the new layout, so one frame commits them all.
        if (newConfig.orientation != facing) {
            shutter.take()
            facing = newConfig.orientation
            bars()
        }
        super.onConfigurationChanged(newConfig)
        roll.speak(newConfig.locales[0].language)
    }

    /** Whether the system's animations are off (Remove animations), read again whenever the setting changes. */
    private val reduced = mutableStateOf(false)
    /** Whether the system's splash still hides the first screen. */
    private val covered = mutableStateOf(false)
    /** The opening onto Home, handed the splash's mark. */
    private val overture = Overture()
    private val scale = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            reduced.value = animationsOff(this@MainActivity)
        }
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(scale)
        super.onDestroy()
    }

    /** The editor's bars stay hidden on its side: a card's own window, once closed, hands the focus back with them shown. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && photoWhole()) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
    }

    /** Asked once, at the first Prepare: a long run's notification and its end need the person's leave on API 33+. */
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** The system's page for ONI's all-files access; true when it holds none and the list of every app opened instead. */
    private fun openSettings(): Boolean = try {
        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        false
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) watchMainThread()
        super.onCreate(savedInstanceState)
        // The notification reads the run the screen reads, so the two never disagree.
        WorkingService.source = WorkingService.Source(roll.run, roll.readyBy) { roll.roll?.name.orEmpty() }
        asked(intent)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        // The bars lie over the app's own black: no scrim of the system's between them.
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        // The phone turned, the old screen turns a quarter with it as the new one turns in (owner, r33: no crossfade).
        window.attributes = window.attributes.apply { rotationAnimation = android.view.WindowManager.LayoutParams.ROTATION_ANIMATION_ROTATE }
        // The JPEG copies the last run made to be shared are let go.
        fr.courtillon.onimobile.roll.sweepShared(this)
        if (EngineCanisters.kept == null) EngineCanisters.kept = KeptCanisters(File(cacheDir, "canisters"), packageManager.getPackageInfo(packageName, 0).lastUpdateTime)
        facing = resources.configuration.orientation
        // Whether the system's animations are off: only the opacity crossfade and what the finger drives play then.
        contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, scale)
        reduced.value = animationsOff(this)
        openOnMark({ reduced.value }, overture, { roll.step == Step.HOME }) { covered.value = it }
        // The edits reach their sidecars as the app leaves the screen; a roll made ready meanwhile waits for its return.
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                roll.inView(true)
                WorkingService.visible = true
                // Back on screen, a run's end is seen here: its notice goes.
                getSystemService(NotificationManager::class.java).cancel(WorkingService.ENDED)
            }
            override fun onStop(owner: LifecycleOwner) {
                roll.inView(false)
                WorkingService.visible = false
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
        // An export's notification leads to its roll, its sheet open.
        if (savedInstanceState == null) led(intent)
        // Recreated by a change of the phone's language, the activity hands it to an engine the model kept.
        roll.speak(resources.configuration.locales[0].language)
        // A restored photo is the first frame: it is held, the system's splash on the ground, until its stand-in is read.
        if (!roll.live) {
            val content = findViewById<View>(android.R.id.content)
            val deadline = SystemClock.uptimeMillis() + DS.Motion.coldHoldMs
            content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!roll.drawable && SystemClock.uptimeMillis() < deadline) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            })
        }

        // One haptic grammar for the whole app, so its gap holds from one screen to the next.
        setContent { CompositionLocalProvider(LocalMotion provides MotionPolicy(reduced.value)) { ProvideHaptics { ProvideFlight(roll) { ProvidePockets(roll) { CompositionLocalProvider(LocalCovered provides covered, LocalOverture provides overture) {
            val flight = LocalFlight.current
            Moments(roll)
            // The first frame out, the engine opens behind it, so the first roll touched finds it ready.
            LaunchedEffect(Unit) {
                repeat(2) { withFrameNanos { } }
                roll.warm()
            }
            // What the person asked while access was missing, run once they come back with it and its check is seen.
            var run by rememberSaveable { mutableStateOf<String?>(null) }
            val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                uri?.let(::pathOf)?.let { roll.openRoll(it, From.KEY) }
            }
            // Single photos from the gallery or the files, several at once, each read where it lies.
            val picked: (List<Uri>) -> Unit = { uris ->
                val paths = uris.mapNotNull { photoPathOf(contentResolver, it) }
                if (paths.size < uris.size) roll.tell(getString(R.string.photos_away))
                roll.addPhotos(paths)
            }
            val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(), picked)
            val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), picked)
            // Rolls usually lie side by side: the picker opens beside the last one.
            val browse = { tree.launch(roll.rolls.firstOrNull()?.let { File(it).parent }?.let(::documentOf)) }
            val home = rememberHomeState(roll)
            // A roll that could not open offers the picker again, at its own folder.
            DisposableEffect(tree) {
                roll.chooseAgain = { path -> tree.launch(documentOf(path)) }
                onDispose { roll.chooseAgain = null }
            }
            // The picker opened inside the folder a slip names: its rolls, or what lies beside it.
            val browseAt: (String) -> Unit = { path -> tree.launch(documentOf(path)) }
            // Straight to the system's page, no question first: the card has said why.
            val allow: (String?) -> Unit = { target ->
                val listed = openSettings()
                roll.access = asked(roll.access, target, listed)
            }
            val pick = { if (Environment.isExternalStorageManager()) browse() else allow(PICK) }
            // The roll still open is gone back into as it was left; any other is read.
            val resume: (String, From) -> Unit = { path, from ->
                if (roll.holds(path)) roll.reenter()
                else if (Environment.isExternalStorageManager()) roll.openRoll(path, from)
                else roll.access = lost(roll.access, path)
            }
            // A single photo is read where it lies: with no access to it, the sheet rises for it.
            val single: (String) -> Boolean = { path ->
                if (Environment.isExternalStorageManager()) roll.openSingle(path) else {
                    roll.access = lost(roll.access, path)
                    false
                }
            }
            // A roll's own actions on the home screen: prepared again, looked for where its folder was, shown in Files.
            val relink = rememberRelink(roll)
            val files = rememberFiles()
            // The roll whose pocket is being dressed, over Home.
            var dressed by rememberSaveable { mutableStateOf<String?>(null) }
            val acts = remember(relink, files) {
                RollActs(
                    again = { path -> if (Environment.isExternalStorageManager()) roll.openRoll(path, From.CARD, prepare = true) else allow(path) },
                    relink = { path -> if (Environment.isExternalStorageManager()) relink.find(path) else allow(null) },
                    files = files,
                    look = { path -> dressed = path },
                )
            }
            if (roll.step == Step.HOME) WatchCards(roll)
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                // A card put back, an access given again: a read-only roll's folder is tried anew.
                roll.heal()
                // A card made writable again, or locked, while the app was away: the chip follows.
                roll.probe()
                val (now, given) = resumed(roll.access, Environment.isExternalStorageManager())
                roll.access = now
                if (given != null) run = given
                // Access taken back under an open roll: Home, where the card says so; the roll stays one of the rolls.
                if (now.phase != Phase.GRANTED && roll.step != Step.HOME && roll.step != Step.PREPARING && !roll.prepRunning) roll.home()
            }
            // Access just given: its check is drawn and held, then what was asked runs on its own.
            LaunchedEffect(roll.access.justGranted) {
                if (!roll.access.justGranted) return@LaunchedEffect
                delay(DS.Motion.fadeInMs + DS.Motion.grantHoldMs)
                val target = run
                run = null
                roll.access = settled(roll.access)
                when (target) {
                    null -> {}
                    PICK, PICK_PHOTOS -> home.choosing = true
                    in roll.singles.paths -> single(target)
                    else -> if (roll.holds(target)) roll.reenter() else roll.openRoll(target, if (target == roll.rolls.firstOrNull()) From.HERO else From.CARD)
                }
            }
            // A Prepare runs for minutes: a screen that sleeps would stop the app and starve it. A roll ready, its finale
            // playing or waiting, has no work left to keep.
            val view = LocalView.current
            val long = roll.prepRunning && roll.finale == null
            // An export or a Prepare runs on under a sleeping screen: only its own screen, watched, keeps it lit.
            val lit = (long && roll.step == Step.PREPARING) || (roll.exportShown && roll.exporting)
            DisposableEffect(lit) {
                view.keepScreenOn = lit
                onDispose { view.keepScreenOn = false }
            }
            DisposableEffect(long) {
                // A process whose screen is away is cached, then frozen ten seconds on: a foreground service keeps it running.
                // The service ends itself once in the foreground: stopped before, the system would end the app.
                if (long) {
                    if (roll.step == Step.PREPARING) askNotifications()
                    WorkingService.want(WorkingService.Reason.PREPARE)
                    startForegroundService(Intent(this@MainActivity, WorkingService::class.java))
                }
                onDispose { if (long) WorkingService.release(WorkingService.Reason.PREPARE) }
            }
            // The bars follow the screen as well as the turn: only the roll's editor and grid on its side hide them.
            LaunchedEffect(roll.step) { bars() }
            // Preparing handles its own Back (it asks to stop); a restored roll's Back stops its open. Prepare's steps shrink with the
            // swipe; the editor's photo is scrubbed toward its pile, and once let go flies onto it.
            val stepBack = roll.live && (roll.step == Step.FILM || roll.step == Step.WINDOW)
            val editing = roll.live && roll.step == Step.EDITOR
            // A restored editor's Back goes to its grid too (before the engine stands behind it); its grid's stops the open.
            BackHandler(!roll.live || (roll.step != Step.HOME && roll.step != Step.PREPARING && !stepBack && !editing)) {
                if (!roll.live && roll.step == Step.EDITOR && !roll.grid) roll.leaveEditor() else if (!roll.live) roll.abandon() else flight.back(roll)
            }
            // The editor's Back goes to its photo's grid (RollScene's GridBack shrinks it home, swipe or press), the roll's grid's to Home.
            BackHandler(editing) { if (roll.grid) flight.gridBack(roll) else roll.leaveEditor() }
            // The grid's swipe is its open tile's: scrubbed toward its pile as the grid collapses after it.
            PredictiveBackHandler(editing && roll.grid) { progress -> flight.gridSwipe(roll, progress) }
            val swiping = remember { mutableFloatStateOf(0f) }
            PredictiveBackHandler(stepBack) { progress ->
                // The editor's swipe is the photo's: copied at the first progress, scrubbed toward its pile.
                val editor = roll.step == Step.EDITOR
                var first = true
                try {
                    progress.collect {
                        if (!editor) swiping.floatValue = it.progress
                        else {
                            if (first) flight.peek(roll)
                            first = false
                            flight.scrub(it.progress)
                        }
                    }
                    when (roll.step) {
                        Step.FILM -> roll.leaveFilm()
                        Step.WINDOW -> roll.backToFilm()
                        else -> if (editor) flight.commit(roll) else flight.back(roll)
                    }
                } catch (e: CancellationException) {
                    if (editor) flight.recall()
                    throw e
                } finally {
                    swiping.floatValue = 0f
                }
            }
            val swiped by animateChrome(swiping.floatValue)
            Surface(Modifier.fillMaxSize().hurries(overture), ground = Ground.GROUND) {
                // Each screen comes in over the last, a breath larger as it settles, the last fading under it.
                // Only the sides are kept here: each screen keeps off the bars itself, its sheets running on under them.
                // The screen's notices and the trouble's one card at a time lie over them. Prepare's two steps are one
                // screen: the film stays while only the step's words change; under a picture in the air they only fade.
                Over(roll) {
                    val scene = sceneOf(roll.step).let { if (it == Scene.WINDOW) Scene.FILM else it }
                    // A roll prepared lies on the very grid it opens on: the one takes the other's place unseen.
                    val from = remember { arrayOf(scene) }
                    val same = remember(scene) { from[0] == Scene.PREPARING && scene == Scene.ROLL && roll.grid }
                    SideEffect { from[0] = scene }
                    Scenes(scene, Modifier.fillMaxSize().backSwiped { swiped }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), still = same || flight.stills(roll) && !roll.grid,
                        // A roll opened from Home to be prepared brings its own pocket in.
                        over = roll.step == Step.FILM && roll.filmFrom != null) { scene ->
                        Box(Modifier.fillMaxSize()) {
                            when (scene) {
                                Scene.ROLL -> CompositionLocalProvider(LocalShutter provides shutter) {
                                    // The grid a Prepare ends on, its first time only: its pocket then comes down out of the bar.
                                    val unfolds = remember { booleanArrayOf(same) }
                                    RollScene(roll, acts, { unfolds[0].also { unfolds[0] = false } }) {
                                        HomeScreen(
                                            roll, pick, resume, home, browse = browseAt, allow = allow, details = ::crashLog, held = relink.doubt != null, acts = acts, single = single,
                                            gallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                            files = { documents.launch(arrayOf("image/*", "application/octet-stream")) },
                                        )
                                        // Out of the way of an open, a picking, a long run and a print in the air.
                                        if (roll.opening == null && home.picked.isEmpty() && !roll.prepRunning && !roll.exporting &&
                                            flight.phase == Flight.Phase.IDLE && dressed == null
                                        ) Box(Modifier.withFoot()) { UpdateKey(starting = { roll.flush() }) { Times(roll::waited) } }
                                    }
                                    // Over Home or the roll's grid, whichever its pocket is dressed from.
                                    PocketStudio(roll, dressed) { dressed = null }
                                }
                                Scene.OPENING -> OpeningScreen(roll)
                                Scene.FILM, Scene.WINDOW -> PrepareStage(roll)
                                Scene.PREPARING -> PreparingStep(roll)
                            }
                        }
                    }
                    // How the last run ended, told by the screen the launch landed on.
                    ToldNotices(roll, ::crashLog)
                    RelinkDoubt(roll, relink)
                }
                HomewardLayer()
                ArrivalLayer(roll)
                FlightLayer()
            }
        } } } } } }
    }

    /** The log handed on after a crash, its body saying what happened. */
    private fun crashLog() = shareLog(this, getString(R.string.share_the_log), getString(R.string.told_crash))

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        asked(intent)
        led(intent)
    }

    /** An export's notification followed to its roll's sheet, once: false for any other intent, or with no export left to show. */
    private fun led(intent: Intent?): Boolean {
        if (intent?.getBooleanExtra(ExportNotices.EXTRA_EXPORT, false) != true) return false
        intent.removeExtra(ExportNotices.EXTRA_EXPORT)
        return Environment.isExternalStorageManager() && roll.showExport()
    }

    /** The notification's Stop… opens the app on the stop's question; it never stops by itself. */
    private fun asked(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkingService.ASK_STOP, false) != true) return
        intent.removeExtra(WorkingService.ASK_STOP)
        if (roll.step != Step.PREPARING && roll.prepRunning) roll.reenter()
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

/** A debug build says in Logcat each disk access and slow call the main thread makes, and each closable left open. */
private fun watchMainThread() {
    StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectCustomSlowCalls().detectNetwork().penaltyLog().build())
    StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectActivityLeaks().penaltyLog().build())
}
