package fr.courtillon.onimobile.shots

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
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
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.Step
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
import uniffi.oni_mobile_ffi.ExportFailure
import fr.courtillon.onimobile.roll.Ending
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Ink
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.Photo
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.PrepareStep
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

/**
 * What the loupe shows at 4 times: the frame's corner, its sky above a dark rebate, and the bare film's grain, with
 * specks of dust on it when `dusty`; `side` pixels square.
 */
fun magnified(side: Int, dusty: Boolean): ImageBitmap {
    val b = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
    val random = java.util.Random(7)
    // The frame's edge crosses a little up and left of the centre: the finger sits on the rebate beyond it.
    val (edgeX, edgeY) = (side * 0.38f).toInt() to (side * 0.36f).toInt()
    for (y in 0 until side) {
        val row = IntArray(side) { x ->
            val image = x < edgeX && y < edgeY
            val v = if (image) (150 + 40 * y / edgeY + random.nextInt(9)).coerceIn(0, 255) else 16 + random.nextInt(7)
            val (r, g, bl) = if (image) Triple(v - 6, v, v + 12) else Triple(v, v, v + 1)
            (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or bl.coerceIn(0, 255)
        }
        b.setPixels(row, 0, side, 0, y, side, 1)
    }
    if (dusty) for ((cx, cy, rad) in listOf(Triple(0.5f, 0.52f, 7f), Triple(0.58f, 0.47f, 3f), Triple(0.71f, 0.66f, 4f))) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCFCAC2.toInt() }
        android.graphics.Canvas(b).drawCircle(cx * side, cy * side, rad, paint)
    }
    return b.asImageBitmap()
}

/** The roll on the screens: 24 frames, its flat-field last. */
val frames = (412..434).map { "IMG_0$it.CR3" } + "IMG_0435_flat.CR3"

fun roll() = Roll("2024-11 Portra 400", frames, frames.map { true }, null, Film.COLOUR, "portra400", "Portra 400")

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
    Control.Slider(id, label, position, 0.5f, listOf(0.5f), readout, readout, idle, null, keys, lits[id] ?: Lit.Level, null, position == 0.5f, position != 0.5f)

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
                    true,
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
 * Blocks whose controls stand idle on the photo, each with the engine's reason: the flat-field's three for one same
 * reason, an idle slider Prepare can bring in beside a live one, an idle switch no Prepare changes.
 */
fun idleBlocks(french: Boolean): List<Block> {
    fun t(fr: String, en: String) = if (french) fr else en
    fun r(value: String, unit: String = ""): Readout {
        val shown = if (french) value.replace('.', ',') else value
        return Readout(null, shown, unit, unit.isNotEmpty() && (unit != "%" || french), shown, shown.all { it == '0' || it == '.' || it == ',' })
    }
    val flat = Idle(t("Disponible avec un flat-field", "Available with a flat-field"), PrepareStep.FLAT_FIELD)
    val sheet = Idle(t("Pas sur une planche contact", "Not on a contact sheet"), null)
    val tab = t("Pellicule", "Roll")
    fun idle(id: String, label: String, why: Idle, lit: Lit = Lit.Level) =
        r("0.00").let { Control.Slider(id, label, 0.5f, 0.5f, listOf(0.5f), it, it, true, why, listOf(), lit, null, true, false) }
    return listOf(
        Block(
            tab,
            t("Flat-field", "Flat-field"),
            t("FLAT-FIELD", "FLAT-FIELD"),
            listOf(
                idle("flat.amount", t("Quantité", "Amount"), flat),
                idle("flat.temperature", t("Température", "Temperature"), flat, Lit.Bipolar(Ink.BLUE, Ink.YELLOW)),
                idle("flat.tint", t("Teinte", "Tint"), flat, Lit.Bipolar(Ink.GREEN, Ink.MAGENTA)),
            ),
        ),
        Block(
            tab,
            t("Correction", "Correction"),
            t("CORRECTION", "CORRECTION"),
            listOf(
                slider("density", t("Densité", "Density"), 0.58f, r("+0.12", "EV")),
                idle("flat.falloff", t("Vignetage", "Falloff"), flat),
            ),
        ),
        Block(
            tab,
            t("Détails", "Details"),
            t("DÉTAILS", "DETAILS"),
            listOf(
                slider("sharpness", t("Netteté", "Sharpness"), 0.62f, r("+24", "%")),
                Control.Switch("grain", t("Grain du film", "Film grain"), false, true, sheet, true, false),
            ),
        ),
    )
}

/**
 * A model whose state is laid by hand. Its coroutines go to a main dispatcher no one runs, and the engine, built
 * lazily on the first call, is never asked for: nothing loads the native library.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun model(context: Context, french: Boolean = true, step: Step = Step.EDITOR, exported: List<String?> = emptyList()): RollModel {
    Dispatchers.setMain(StandardTestDispatcher())
    val app = FakeApp(context)
    // What each roll held when it was left, as its cover kept it: the last one still to prepare.
    val kept = app.getSharedPreferences("oni", 0).edit()
    rollFolders().zip(listOf("24;24", "36;36", "12;0")).forEach { (path, meta) -> kept.putString("meta:$path", meta) }
    // Each roll's last export, as its last visit kept it.
    rollFolders().zip(exported).forEach { (path, record) -> record?.let { kept.putString("exported:$path", it) } }
    return RollModel(app).apply {
        this.step = step
        rolls = rollFolders()
        folder = rolls.first()
        roll = roll()
        flat = frames.lastIndex
        film = Film.COLOUR
        brands = brands()
        stock = "portra400"
        photo = Photo(3u, frames[3], awaitingBase = false, canUndo = true, canRedo = false, quarterTurns = 0u, mirrored = false)
        blocks = blocks(french)
        // The gestures' hint shows only until they are used: its own shot lays it.
        taught = true
        // The photo is shown as pictures, never on a SurfaceView the engine draws on.
        pictures = true
        picture = placeholder(900, 600)
        frame = placeholder(900, 600)
        // The frames' own shapes: wide, upright, square and a panorama the strip holds to its widest tile.
        aspects.addAll(frames.indices.map { shapes[it % shapes.size] })
        // The first frames' tiles are drawn and were shown before; one is still to draw, one failed, the rest loading.
        for (i in 0 until 9) tiles[i] = placeholder((64 * aspects[i]).toInt(), 64, grey = 0x50 + (i * 13) % 0x50, sky = false)
        tiles.remove(STRIP_UNDRAWN)
        tiles.remove(STRIP_FAILED)
        failed.add(STRIP_FAILED)
        revealed.addAll(tiles.keys)
        // One frame the roll has not measured.
        roll = roll().let { it.copy(prepared = it.prepared.mapIndexed { i, p -> p && i != STRIP_UNMEASURED }) }
        waiting = -1
    }
}

/** The shapes the roll's frames take in turn: 3:2, 2:3, 1:1, and a 2.7 the strip holds to its widest tile. */
private val shapes = listOf(1.5f, 2f / 3f, 1f, 1.5f, 2.7f)

/** The frames of the screens' roll that failed to draw, that the roll has not measured, and whose tile is still to draw. */
internal const val STRIP_FAILED = 1
internal const val STRIP_UNMEASURED = 2
internal const val STRIP_UNDRAWN = 5

/** The model with its `i`th frame open; at the roll's end, its flat-field set aside so that frame is the strip's last. */
fun RollModel.opened(i: Int) = apply {
    if (i == frames.lastIndex) flat = null
    photo = Photo(i.toUInt(), frames[i], awaitingBase = false, canUndo = true, canRedo = false, quarterTurns = 0u, mirrored = false)
}

/** The model on a roll of one photo, open. */
fun RollModel.single() = apply {
    roll = Roll("2024-12 Portra 400", frames.take(1), listOf(true), null, Film.COLOUR, "portra400", "Portra 400")
    flat = null
    opened(0)
}

@OptIn(ExperimentalCoroutinesApi::class)
fun done() {
    Dispatchers.resetMain()
    // The process's export is laid by a shot for itself alone.
    exportShot(null)
}

/** The export sheet's states. */
fun exportingProgress() = Progress(done = 4u, total = 23u, running = true, begun = true, stage = Stage.RENDERING, at = 4u)

/** The roll's photos an export of the whole roll asks, its flat-field left out. */
val asked = frames.indices.toList().dropLast(1)

/** The roll's exports folder, inside the roll's own, as the engine writes it. */
fun exportsFolder() = File(rollFolders().first(), "exports").path

fun exportedRoll() = Exported(
    folder = exportsFolder(),
    files = frames.dropLast(1).map { it.replace(".CR3", ".jpg") },
    photos = asked.map { it.toUInt() },
    stopped = false,
    failure = null,
    seconds = listOf(38.2, 61.7, 12.4, 3.1),
    total = 74.9,
)

/** The whole roll developed. */
fun doneRoll() = Ending.of(asked, true, exportedRoll())

/** The open photo alone developed. */
fun donePhoto() = Ending.of(listOf(3), true, exportedRoll().copy(files = listOf(frames[3].replace(".CR3", ".jpg")), photos = listOf(3u), seconds = listOf(1.9, 2.8, 0.6, 0.1), total = 3.4))

/** The engine's words for a photo that could not be written: long enough to fold and scroll under Details. */
const val FAULT = "Could not write IMG_0424.jpg into the exports folder: No space left on device (os error 28). " +
    "The phone's storage filled while the file was compressed; 12 of the roll's photos were written before it and are kept. " +
    "The encoder had reached the last band of the photo, 5 984 by 3 989 pixels at full definition, when the write was refused. " +
    "Free some space on the phone, then resume the export: the files already written are not written again."

/** The roll's export ended after its first `written` photos, stopped or failing on the next, its files kept under the build. */
private fun ended(written: Int, failure: ExportFailure? = null): Exported {
    val dir = File("build/shots-exports").apply { mkdirs() }
    val files = frames.take(written).map { File(dir, it.replace(".CR3", ".jpg")).apply { if (!isFile) writeText("") }.absolutePath }
    return exportedRoll().copy(files = files, photos = (0 until written).map { it.toUInt() }, stopped = failure == null, failure = failure)
}

/** An export of the roll stopped after its first `written` photos. */
fun stoppedRoll(written: Int) = Ending.of(asked, true, ended(written))

/** An export of the roll that wrote `written` photos, then could not write the next. */
fun failedRoll(written: Int) = Ending.of(asked, true, ended(written, ExportFailure(written.toUInt(), writing = true, reason = FAULT)))

/** A read-only roll's export: its folder refused before any photo. */
fun readOnlyRoll() = Ending.of(
    asked,
    true,
    exportedRoll().copy(files = emptyList(), photos = emptyList(), failure = ExportFailure(null, writing = true, reason = "Read-only file system (os error 30)"), total = 0.2),
)

/** The roll developed into Pictures/ONI, its own folder read-only. */
fun elsewhereRoll() = doneRoll().copy(folder = "/storage/emulated/0/Pictures/ONI/2024-11 Portra 400")

/** The roll developed but its 13th photo, which failed twice and was passed. */
fun skippedRoll(): Ending {
    val twice = failedRoll(12).let { it.then(ended(0, ExportFailure(12u, writing = true, reason = FAULT))) }
    val rest = asked.drop(13)
    return twice.copy(skipped = setOf(12)).then(exportedRoll().copy(files = rest.map { frames[it].replace(".CR3", ".jpg") }, photos = rest.map { it.toUInt() }))
}

/** 17 December 2026 at noon, in UTC: the day the shots' exports were written. */
const val EXPORTED_AT = 1_797_508_800_000L

/** The roll exported whole in JPEG, then the photos in `stale` retouched since; its flat-field never exported. */
fun exportedMarks(stale: Set<Int> = emptySet(), unwritten: Set<Int> = emptySet()): List<FrameMark> = frames.indices.map { i ->
    when {
        i == frames.lastIndex || i in unwritten -> FrameMark(false, Mark.NONE, null)
        i in stale -> FrameMark(true, Mark.STALE, true)
        else -> FrameMark(false, Mark.CURRENT, true)
    }
}

/** Snapshots kept at the phone's own 1080 by 2400 pixels, not scaled to Paparazzi's 1000 high, each held to the accent budget. */
fun paparazzi(locale: String, device: DeviceConfig = phone(locale)) = Paparazzi(
    deviceConfig = device,
    theme = "android:Theme.Material.NoActionBar",
    maxPercentDifference = 0.0,
    snapshotHandler = AccentGuard.around(device.density.dpiValue / 160f),
    useDeviceResolution = true,
)
