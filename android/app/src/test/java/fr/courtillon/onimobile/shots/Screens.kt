package fr.courtillon.onimobile.shots

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.LocalCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.NightMode
import fr.courtillon.onimobile.ds.Ground
import fr.courtillon.onimobile.ds.LocalDialogInPlace
import fr.courtillon.onimobile.ds.LocalHaptics
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.ds.Surface
import fr.courtillon.onimobile.roll.AccessState
import fr.courtillon.onimobile.roll.From
import fr.courtillon.onimobile.roll.Phase
import fr.courtillon.onimobile.roll.Look
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Slip
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.Waits
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.File
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Progress
import uniffi.oni_mobile_ffi.Readout
import uniffi.oni_mobile_ffi.Roll
import uniffi.oni_mobile_ffi.Stage
import uniffi.oni_mobile_ffi.Stock

/** The same phone on its side. */
fun phoneOnItsSide(locale: String) = phone(locale).copy(screenWidth = 2400, screenHeight = 1080, orientation = com.android.resources.ScreenOrientation.LANDSCAPE)

/** A phone of 412 by 915 dp at 2.625 (420 dpi), dark, in `locale`. */
fun phone(locale: String) = DeviceConfig(
    screenWidth = 1080,
    screenHeight = 2400,
    xdpi = 420,
    ydpi = 420,
    density = Density.create(420),
    nightMode = NightMode.NIGHT,
    locale = locale,
)

/** Preferences held in memory: the model reads and writes a few, none outlives the test. */
private class Memory : SharedPreferences, SharedPreferences.Editor {
    private val values = mutableMapOf<String, Any?>()
    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) = values[key] as MutableSet<String>? ?: defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun edit(): SharedPreferences.Editor = this
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun putString(key: String, value: String?) = apply { values[key] = value }
    override fun putStringSet(key: String, values: MutableSet<String>?) = apply { this.values[key] = values }
    override fun putInt(key: String, value: Int) = apply { values[key] = value }
    override fun putLong(key: String, value: Long) = apply { values[key] = value }
    override fun putFloat(key: String, value: Float) = apply { values[key] = value }
    override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
    override fun remove(key: String) = apply { values.remove(key) }
    override fun clear() = apply { values.clear() }
    override fun commit() = true
    override fun apply() {}
}

/**
 * The application the model is built on: layoutlib's context for resources and strings, preferences in memory, and
 * no system service (the model then skips how the last run ended).
 */
class FakeApp(base: Context) : Application() {
    init {
        attachBaseContext(object : ContextWrapper(base) {
            private val prefs = Memory()
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
            override fun getSystemServiceName(serviceClass: Class<*>): String? = null
            override fun getSystemService(name: String): Any? = null
            override fun getApplicationContext(): Context = this@FakeApp
        })
    }
}

/** The screen as `MainActivity` lays it: the window's ground under the step shown, Back taken by no one, dialogs in place, haptics recorded. */
@Composable
fun Screen(content: @Composable () -> Unit) {
    val life = LocalLifecycleOwner.current
    val back = remember {
        object : OnBackPressedDispatcherOwner {
            override val lifecycle: Lifecycle get() = life.lifecycle
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
        }
    }
    // The words a screen would say are kept, never played.
    val haptics = remember { recording() }
    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides back, LocalDialogInPlace provides true, LocalHaptics provides haptics) {
        Surface(Modifier.fillMaxSize(), ground = Ground.GROUND) { Box(Modifier.fillMaxSize()) { content() } }
    }
}

/** A grey picture of `w` by `h` with a soft gradient and a darker frame line, standing in for a photo or a tile. */
fun placeholder(w: Int, h: Int, grey: Int = 0x80, sky: Boolean = true): ImageBitmap {
    val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    for (y in 0 until h) {
        // A sky to ground gradient, warm at the bottom, so the image reads as a photo and not as a blank.
        val t = y.toFloat() / h
        val r = (grey + (if (sky) 40 * t - 20 else 0f)).toInt().coerceIn(0, 255)
        val g = (grey + (if (sky) 10 * t - 5 else 0f)).toInt().coerceIn(0, 255)
        val bl = (grey + (if (sky) -30 * t + 25 else 0f)).toInt().coerceIn(0, 255)
        val row = IntArray(w) { (0xFF shl 24) or (r shl 16) or (g shl 8) or bl }
        if (sky) {
            // A horizon line and a dark subject in the lower third.
            val horizon = (h * 0.62f).toInt()
            if (y in horizon..horizon + 1) row.fill(0xFF3A3A3A.toInt())
            if (y > horizon && y < h * 0.9f) for (x in (w * 0.35f).toInt() until (w * 0.5f).toInt()) row[x] = 0xFF2B2622.toInt()
        }
        b.setPixels(row, 0, w, 0, y, w, 1)
    }
    return b.asImageBitmap()
}

/** A colour negative as the measure reads it: the scene inverted under the orange mask, a little different per frame. */
fun negative(w: Int, h: Int, seed: Int): ImageBitmap {
    val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    for (y in 0 until h) {
        val t = y.toFloat() / h
        val row = IntArray(w) { x ->
            val subject = y > h * 0.62f && x in (w * (0.25f + 0.05f * seed % 3)).toInt() until (w * 0.5f).toInt()
            val light = if (subject) 0.15f else 0.75f - 0.4f * t + 0.03f * (seed % 4)
            val r = (230 - 90 * light).toInt().coerceIn(0, 255)
            val g = (170 - 110 * light).toInt().coerceIn(0, 255)
            val bl = (120 - 100 * light).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
        b.setPixels(row, 0, w, 0, y, w, 1)
    }
    return b.asImageBitmap()
}

/** The roll on the screens: 24 frames, its flat-field last. */
val frames = (412..434).map { "IMG_0$it.CR3" } + "IMG_0435_flat.CR3"

fun roll() = Roll("2024-11 Portra 400", frames, frames.map { true }, null, Film.COLOUR, "portra400", "Portra 400")

/** The system's words for a card the phone cannot write to. */
const val READ_ONLY = "Read-only file system (os error 30)"

/** A folder of three rolls picked from the key. */
fun slipRolls() = Slip.Rolls("/storage/emulated/0/DCIM/Scans 2024", From.KEY, 3)

/** A folder of documents picked from the key, `found` in it and nothing to develop. */
fun slipNothing(found: Map<String, Int> = mapOf("PDF" to 12, "XMP" to 3)) =
    Slip.Nothing("/storage/emulated/0/Documents/Factures", From.KEY, Look(exportsParent = false, inner = emptyList(), found = found))

/** Three rolls opened before, as folders that exist: the home screen lists only folders still there. */
fun rollFolders(): List<String> {
    // One folder under the build, the same each run: nothing is left behind in the system's temporary folder.
    val root = File("build/shots-rolls")
    return listOf("2024-11 Portra 400", "2024-10 HP5 Plus", "2024-09 Ektar 100").map {
        File(root, it).apply { mkdirs() }.absolutePath
    }
}

fun brands() = listOf(
    Brand("Kodak", listOf(Stock("portra160", "Portra 160"), Stock("portra400", "Portra 400"), Stock("ektar100", "Ektar 100"), Stock("gold200", "Gold 200"))),
    Brand("Fujifilm", listOf(Stock("pro400h", "Pro 400H"), Stock("superia400", "Superia X-TRA 400"))),
    Brand("Cinestill", listOf(Stock("800t", "800T"))),
)

private fun slider(id: String, label: String, position: Float, readout: Readout, keys: List<Key> = listOf(), idle: Boolean = false) =
    Control.Slider(id, label, position, 0.5f, listOf(0.5f), readout, idle, null, keys, lits[id] ?: Lit.Level, null, position != 0.5f)

/** The tracks the engine lights in hues, as `oni_params` names them. */
private val lits = mapOf(
    "temperature" to Lit.Bipolar(Ink.BLUE, Ink.YELLOW),
    "tint" to Lit.Bipolar(Ink.GREEN, Ink.MAGENTA),
    "filtration.red" to Lit.Bipolar(Ink.RED, Ink.CYAN),
    "filtration.green" to Lit.Bipolar(Ink.GREEN, Ink.MAGENTA),
    "filtration.blue" to Lit.Bipolar(Ink.BLUE, Ink.YELLOW),
)

/** The panel as the engine lays it: the roll's tab first, the colour's after it. */
fun blocks(french: Boolean): List<Block> {
    fun t(fr: String, en: String) = if (french) fr else en
    // A readout as the engine sets it in each language: its decimal mark, and a percent spaced in French.
    fun r(value: String, unit: String = "", lean: String? = null): Readout {
        val shown = if (french) value.replace('.', ',') else value
        return Readout(lean, shown, unit, unit.isNotEmpty() && (unit != "%" || french), shown, shown.all { it == '0' || it == '.' || it == ',' })
    }
    val rollTab = t("Pellicule", "Roll")
    val colourTab = t("Couleur", "Colour")
    return listOf(
        Block(
            rollTab,
            t("Filtration", "Filtration"),
            t("FILTRATION", "FILTRATION"),
            listOf(
                slider("filtration.red", t("Rouge ↔ Cyan", "Red ↔ Cyan"), 0.56f, r("+0.06", "EV")),
                slider("filtration.green", t("Vert ↔ Magenta", "Green ↔ Magenta"), 0.47f, r("−0.03", "EV")),
                slider("filtration.blue", t("Bleu ↔ Jaune", "Blue ↔ Yellow"), 0.5f, r("0.00", "EV")),
            ),
        ),
        Block(
            rollTab,
            t("Conversion", "Conversion"),
            t("CONVERSION", "CONVERSION"),
            listOf(
                Control.Switch("camera_matrix", t("Matrice couleur de l'appareil", "Camera colour matrix"), true, false, null, true, false),
                Control.Choice(
                    "profile",
                    t("Profil de sortie", "Output profile"),
                    listOf(Entry("standard", t("Standard", "Standard"), ""), Entry("soft", t("Doux", "Soft"), ""), Entry("punchy", t("Contrasté", "Punchy"), "")),
                    "standard",
                    false,
                    null,
                    true,
                    false,
                ),
            ),
        ),
        Block(
            colourTab,
            t("Couleur", "Colour"),
            t("COULEUR", "COLOUR"),
            listOf(
                Control.Keys(
                    "balance",
                    t("Balance", "Balance"),
                    listOf(
                        Key("original", t("Original", "Original"), false, false),
                        Key("neutral", t("Neutre", "Neutral"), true, false),
                        Key("soft", t("Doux", "Soft"), false, false),
                        Key("warm", t("Chaud", "Warm"), false, false),
                        Key("cool", t("Froid", "Cool"), false, false),
                    ),
                    false,
                ),
                slider("temperature", t("Température", "Temperature"), 0.38f, r("−0.48", lean = t("Froid", "Cool"))),
                slider("tint", t("Teinte", "Tint"), 0.53f, r("+0.06", lean = t("Magenta", "Magenta"))),
                slider("saturation", t("Saturation", "Saturation"), 0.6f, r("+12", "%")),
            ),
        ),
        Block(
            colourTab,
            t("Lumière", "Lighting"),
            t("LUMIÈRE", "LIGHTING"),
            listOf(
                slider("exposure", t("Exposition", "Exposure"), 0.58f, r("+0.35", "EV"), listOf(Key("auto_exposure", t("Auto", "Auto"), true, false))),
                slider("contrast", t("Contraste", "Contrast"), 0.55f, r("+10", "%")),
                slider("highlights", t("Hautes lumières", "Highlights"), 0.32f, r("−36", "%")),
                slider("shadows", t("Ombres", "Shadows"), 0.66f, r("+32", "%")),
            ),
        ),
    )
}

/**
 * A model whose state is laid by hand. Its coroutines go to a main dispatcher no one runs, and the engine, built
 * lazily on the first call, is never asked for: nothing loads the native library.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun model(context: Context, french: Boolean = true, step: Step = Step.EDITOR): RollModel {
    Dispatchers.setMain(StandardTestDispatcher())
    val app = FakeApp(context)
    // What each roll held when it was left, as its cover kept it: the last one still to prepare.
    val kept = app.getSharedPreferences("oni", 0).edit()
    // The last roll was left on its fourteenth photo.
    rollFolders().zip(listOf("24;24;25;13;14", "36;36", "12;0")).forEach { (path, meta) -> kept.putString("meta:$path", meta) }
    return RollModel(app).apply {
        this.step = step
        // Access given long ago: its own shots lay what it was before.
        access = AccessState(Phase.GRANTED)
        rolls = rollFolders()
        folder = rolls.first()
        roll = roll()
        flat = frames.lastIndex
        film = Film.COLOUR
        brands = brands()
        stock = "portra400"
        photo = Photo(3u, frames[3], awaitingBase = false, canUndo = true, canRedo = false)
        blocks = blocks(french)
        // The gestures' hint shows only until they are used: its own shot lays it.
        taught = true
        // The photo is shown as pictures, never on a SurfaceView the engine draws on.
        pictures = true
        picture = placeholder(900, 600)
        frame = placeholder(900, 600)
        // The first frames' tiles are drawn, the rest still loading: their load waits on a frame that never lands.
        for (i in 0 until 9) tiles[i] = placeholder(96, 64, grey = 0x50 + (i * 13) % 0x50, sky = false)
        waiting = -1
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
fun done() = Dispatchers.resetMain()

/** Rolls in every state a cover can promise, twins among them, each folder made so the home screen lists it. */
fun statesModel(context: Context, french: Boolean = true): RollModel {
    val root = File("build/shots-rolls")
    val kept = listOf(
        "2024-11 Portra 400" to ("24;24" to 14), "2024-08 Gold 200" to ("36;12" to 5), "2024-09 Ektar 100" to ("12;0" to 0),
        "2024-10 HP5 Plus" to ("36;36" to 0), "Lab A/Scans/2024-07 Tri-X 400" to ("24;24" to 3), "Lab B/Scans/2024-07 Tri-X 400" to ("36;36" to 36),
        "2024-06 Superia 400" to (null to 0), "2024-05 Portra 160" to ("24;24" to 2), "2024-04 HP5 Plus" to ("36;36" to 30),
        "2024-03 Ektar 100" to ("36;36" to 0), "2024-02 Gold 200" to ("24;6" to 1),
    )
    return model(context, french, Step.HOME).apply {
        val prefs = getApplication<Application>().getSharedPreferences("oni", 0).edit()
        rolls = kept.map { (name, meta) ->
            File(root, name).apply { mkdirs() }.absolutePath.also { path ->
                // Where it was left as the five fields keep it, or the two counts an older version kept.
                val (counts, pos) = meta
                counts?.let { prefs.putString("meta:$path", if (pos > 0) "$it;${it.substringBefore(';').toInt() + 1};${pos - 1};$pos" else it) }
            }
        }
    }
}

/** A roll's cover tiles as its last visit kept them: photos of their own greys, none for a roll never prepared. */
private fun tilesOf(path: String): List<ImageBitmap> {
    val name = File(path).name
    if (name.startsWith("2024-09") || name.startsWith("2024-06")) return emptyList()
    val seed = name.hashCode().and(0x3F)
    return listOf(placeholder(900, 600, grey = 0x70 + seed % 0x30), placeholder(300, 200, grey = 0x60 + seed % 0x20), placeholder(300, 200, grey = 0x90 - seed % 0x20))
}

/** The home screen as the shots lay it: the rolls' covers drawn at once, the grid scrolled to `scrolled`. */
@Composable
fun Home(m: RollModel, scrolled: Int = 0, waits: Waits = remember { Waits() }) {
    HomeScreen(m, {}, { _, _ -> }, rememberLazyGridState(scrolled), covers = { path, _ -> remember(path) { tilesOf(path) } }, waits = waits)
}

/** The export sheet's states. */
fun exportingProgress() = Progress(done = 4u, total = 23u, running = true, begun = true, stage = Stage.RENDERING, at = 4u)

fun exportedRoll() = Exported(
    folder = "/storage/emulated/0/DCIM/2024-11 Portra 400/exports",
    files = frames.dropLast(1).map { it.replace(".CR3", ".jpg") },
    photos = frames.dropLast(1).indices.map { it.toUInt() },
    stopped = false,
    failure = null,
    seconds = listOf(38.2, 61.7, 12.4, 3.1),
    total = 74.9,
)

/** Snapshots kept at the phone's own 1080 by 2400 pixels, not scaled to Paparazzi's 1000 high, each held to the accent budget and kept from rules. */
fun paparazzi(locale: String, device: DeviceConfig = phone(locale)) = Paparazzi(
    deviceConfig = device,
    theme = "android:Theme.Material.NoActionBar",
    maxPercentDifference = 0.0,
    snapshotHandler = RuleGuard(AccentGuard.around(device.density.dpiValue / 160f), device.density.dpiValue / 160f),
    useDeviceResolution = true,
)

/** The cutout a phone on its side shows on its left, as wide as a front camera's notch. */
val CUTOUT = 32.dp

/** `content` on a phone whose cutout, where `on`, lies on its left (on its right, `end`): drawn there and told to the gutters. */
@Composable
fun Cutout(on: Boolean = true, end: Boolean = false, content: @Composable () -> Unit) {
    val inset = if (!on) WindowInsets(0.dp) else if (end) WindowInsets(right = CUTOUT) else WindowInsets(left = CUTOUT)
    CompositionLocalProvider(LocalCutout provides inset) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (on) Box(
                Modifier
                    .align(if (end) Alignment.CenterEnd else Alignment.CenterStart)
                    .width(CUTOUT)
                    .height(CUTOUT * 3)
                    .background(
                        Color.Black,
                        if (end) RoundedCornerShape(topStart = CUTOUT, bottomStart = CUTOUT) else RoundedCornerShape(topEnd = CUTOUT, bottomEnd = CUTOUT),
                    ),
            )
        }
    }
}
