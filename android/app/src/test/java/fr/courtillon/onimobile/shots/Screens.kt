package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ui.HomeState
import fr.courtillon.onimobile.roll.Space
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.lazy.grid.LazyGridState
import fr.courtillon.onimobile.roll.HeldLook
import fr.courtillon.onimobile.roll.NoticeAction
import fr.courtillon.onimobile.roll.NoticeKind
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.roll.Develop
import fr.courtillon.onimobile.roll.DevelopPhase
import fr.courtillon.onimobile.roll.id
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import fr.courtillon.onimobile.ui.CanisterSource
import fr.courtillon.onimobile.ui.LocalCanisters
import fr.courtillon.onimobile.ui.LocalCovers
import fr.courtillon.onimobile.roll.PileFacts
import fr.courtillon.onimobile.roll.Presence
import fr.courtillon.onimobile.ui.LocalWall
import fr.courtillon.onimobile.roll.ExportSession
import fr.courtillon.onimobile.roll.ExportMemory
import fr.courtillon.onimobile.roll.Estimate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import androidx.compose.foundation.background
import fr.courtillon.onimobile.RollScene
import fr.courtillon.onimobile.ui.HomeScreen
import fr.courtillon.onimobile.ui.PocketStudio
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalInspectionMode
import kotlin.coroutines.ContinuationInterceptor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot as Shot
import app.cash.paparazzi.SnapshotHandler
import java.awt.image.BufferedImage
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
import fr.courtillon.onimobile.ui.EditorScreen
import fr.courtillon.onimobile.roll.Slip
import fr.courtillon.onimobile.roll.Step
import fr.courtillon.onimobile.roll.Whisper
import fr.courtillon.onimobile.ui.Waits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.File
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.Brand
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.CopiedSettings
import uniffi.oni_mobile_ffi.Entry
import uniffi.oni_mobile_ffi.Exported
import uniffi.oni_mobile_ffi.ExportFailure
import fr.courtillon.onimobile.roll.Ending
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.FrameMark
import uniffi.oni_mobile_ffi.Mark
import uniffi.oni_mobile_ffi.Axis
import uniffi.oni_mobile_ffi.Key
import uniffi.oni_mobile_ffi.Place
import uniffi.oni_mobile_ffi.Tick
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

/** Where the shots write their made-up rolls: a folder of its own for each process, since several draw at once. */
val scratch = File("build/shots", System.getProperty("org.gradle.test.worker") ?: "0")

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
internal class Memory : SharedPreferences, SharedPreferences.Editor {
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
            // The covers' cache under the build, the same each run.
            override fun getCacheDir(): File = File(scratch, "cache").apply { mkdirs() }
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
    CompositionLocalProvider(
        LocalOnBackPressedDispatcherOwner provides back,
        LocalDialogInPlace provides true,
        LocalHaptics provides haptics,
        LocalWall provides { evening },
        // Every roll's cover as its last visit kept it, the done sheet's sleeve included.
        LocalCovers provides { path -> tilesOf(path) },
        // The engine's canisters as its example drew them.
        LocalCanisters provides CanisterSource { stock, film, side -> fixtureCanister(stock, film, side) },
    ) {
        Surface(Modifier.fillMaxSize(), ground = Ground.GROUND) { Box(Modifier.fillMaxSize()) { content() } }
    }
}

/** The shots' wall clock, 20:30 on a December evening: a run 70 min from its finish says 21 h 40. */
val evening: Long = java.time.LocalDateTime.of(2026, 12, 17, 20, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

/** A `w` by `h` stand-in for a photo or tile: a made-up photograph seeded by `grey`, so frames differ; not `sky`, an
 *  even plate of that grey. */
fun placeholder(w: Int, h: Int, grey: Int = 0x80, sky: Boolean = true): ImageBitmap {
    if (sky) return scene(w, h, grey)
    val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    b.eraseColor((0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey)
    return b.asImageBitmap()
}

/** A photograph made up from `seed` (dusk, beach, street or portrait, with grain and vignette); `muted`, flatter and
 *  cooler, as it reads before its edits. */
fun scene(w: Int, h: Int, seed: Int, muted: Boolean = false): ImageBitmap {
    val rnd = java.util.Random(seed * 7919L + 17)
    val kind = Math.floorMod(seed * 5 + seed / 7, 4)
    val sun = 0.2f + 0.6f * rnd.nextFloat()
    val horizon = 0.52f + 0.12f * rnd.nextFloat()
    val exposure = 0.88f + 0.24f * rnd.nextFloat()
    val warmth = rnd.nextFloat() - 0.5f
    val tone = rnd.nextInt(3)
    val shift = rnd.nextFloat() * 10f
    val aspect = w.toFloat() / h
    val c = Rgb()
    val px = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val u = (x + 0.5f) / w
        val v = (y + 0.5f) / h
        when (kind) {
            0 -> dusk(c, u, v, aspect, sun, horizon, shift)
            1 -> beach(c, u, v, aspect, sun, horizon, shift, x, y)
            2 -> street(c, u, v, shift, tone, x, y, w, h)
            else -> portrait(c, u, v, aspect, sun, tone, shift)
        }
        // The camera's own: exposure, the hour's warmth, a vignette, grain.
        val edge = (u - 0.5f) * (u - 0.5f) + (v - 0.5f) * (v - 0.5f)
        val k = exposure * (1f - 0.55f * edge)
        val grain = (hash(x, y, seed) - 0.5f) * 0.045f
        var r = c.r * k * (1f + 0.08f * warmth) + grain
        var g = c.g * k + grain
        var b = c.b * k * (1f - 0.08f * warmth) + grain
        if (muted) {
            val l = 0.3f * r + 0.59f * g + 0.11f * b
            r = 0.5f + (r + (l - r) * 0.45f - 0.5f) * 0.7f
            g = 0.5f + (g + (l - g) * 0.45f - 0.5f) * 0.7f
            b = 0.5f + (b + (l - b) * 0.45f - 0.5f) * 0.7f + 0.04f
        }
        px[y * w + x] = offAccent((0xFF shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b))
    }
    val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
    return bitmap.asImageBitmap()
}

/** A photo's blues kept under the accent's saturation, so AccentGuard counts only the interface's own blue. */
private fun offAccent(argb: Int): Int {
    val hsv = FloatArray(3)
    java.awt.Color.RGBtoHSB(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF, hsv)
    val near = kotlin.math.abs(hsv[0] * 360f - AccentGuard.HUE) < AccentGuard.REACH + 4f
    if (!near || hsv[1] < AccentGuard.SATURATION - 0.06f) return argb
    return java.awt.Color.HSBtoRGB(hsv[0], AccentGuard.SATURATION - 0.06f, hsv[2])
}

private class Rgb(var r: Float = 0f, var g: Float = 0f, var b: Float = 0f) {
    fun set(r: Float, g: Float, b: Float) { this.r = r; this.g = g; this.b = b }
    fun mix(r: Float, g: Float, b: Float, t: Float) {
        val k = t.coerceIn(0f, 1f)
        set(this.r + (r - this.r) * k, this.g + (g - this.g) * k, this.b + (b - this.b) * k)
    }
}

private fun byte(f: Float) = (f.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)
private fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}
private fun hash(x: Int, y: Int, s: Int): Float {
    var n = x * 374761393 + y * 668265263 + s * 1442695041
    n = (n xor (n ushr 13)) * 1274126177
    return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
}
private fun near(u: Float, v: Float, cu: Float, cv: Float, aspect: Float): Float {
    val du = (u - cu) * aspect
    val dv = v - cv
    return kotlin.math.sqrt(du * du + dv * dv)
}

/** Hills at dusk: a sky from deep blue to orange, the sun's glow on the horizon, two ridges, a meadow, a tree. */
private fun dusk(c: Rgb, u: Float, v: Float, aspect: Float, sun: Float, horizon: Float, s: Float) {
    val far = horizon - 0.07f + 0.035f * kotlin.math.sin(u * 6f + s) + 0.02f * kotlin.math.sin(u * 17f + 2 * s)
    val front = horizon + 0.04f + 0.03f * kotlin.math.sin(u * 4f + 3 * s)
    if (v < far) {
        val t = (v / far).let { it * it }
        c.set(lerp(0.10f, 0.98f, t), lerp(0.15f, 0.60f, t), lerp(0.36f, 0.34f, t))
        val d = near(u, v, sun, far - 0.02f, aspect)
        val glow = kotlin.math.exp(-d * d * 30f)
        c.set(c.r + 0.9f * glow, c.g + 0.6f * glow, c.b + 0.25f * glow)
        if (d < 0.035f) c.set(1f, 0.96f, 0.86f)
    } else if (v < front) {
        val t = (v - far) / (front - far)
        c.set(lerp(0.42f, 0.18f, t), lerp(0.36f, 0.17f, t), lerp(0.48f, 0.26f, t))
    } else {
        val t = (v - front) / (1f - front)
        c.set(lerp(0.44f, 0.10f, t), lerp(0.36f, 0.12f, t), lerp(0.16f, 0.05f, t))
        // Light grazing the grass in stripes.
        val blade = 0.05f * kotlin.math.sin(u * 90f + v * 40f + s)
        c.set(c.r + blade, c.g + blade, c.b)
    }
    // A tree against the light.
    val tx = (sun + 0.3f) % 0.9f + 0.05f
    val crown = near(u, v, tx, front - 0.2f, aspect)
    if (crown < 0.09f || (kotlin.math.abs((u - tx) * aspect) < 0.012f && v in front - 0.18f..front + 0.02f)) {
        c.mix(0.05f, 0.06f, 0.05f, 1f - smooth(0.075f, 0.09f, crown) * if (crown < 0.09f) 1f else 0f)
    }
}

/** A beach at noon: a blue sky with soft clouds, the sea with its glints, the sand, a figure on a red towel. */
private fun beach(c: Rgb, u: Float, v: Float, aspect: Float, sun: Float, horizon: Float, s: Float, x: Int, y: Int) {
    val shore = horizon + 0.14f + 0.02f * kotlin.math.sin(u * 9f + s)
    if (v < horizon) {
        val t = v / horizon
        c.set(lerp(0.22f, 0.74f, t), lerp(0.46f, 0.84f, t), lerp(0.82f, 0.93f, t))
        for (k in 0 until 3) {
            val cu = (sun + k * 0.31f) % 1f
            val cv = 0.18f + 0.1f * k % 0.3f
            val d = ((u - cu) * aspect * 0.5f).let { it * it } + ((v - cv) * 2.2f).let { it * it }
            c.mix(0.97f, 0.97f, 0.98f, kotlin.math.exp(-d * 60f) * 0.9f)
        }
    } else if (v < shore) {
        val t = (v - horizon) / (shore - horizon)
        c.set(lerp(0.06f, 0.22f, t), lerp(0.30f, 0.58f, t), lerp(0.42f, 0.60f, t))
        if (hash(x, y, 3) > 0.985f - 0.02f * (1f - t)) c.set(0.95f, 0.97f, 0.95f)
        if (v > shore - 0.012f) c.set(0.92f, 0.94f, 0.92f)
    } else {
        val t = (v - shore) / (1f - shore)
        c.set(lerp(0.88f, 0.70f, t), lerp(0.78f, 0.57f, t), lerp(0.60f, 0.40f, t))
        val ripple = 0.03f * kotlin.math.sin(v * 160f + u * 20f)
        c.set(c.r + ripple, c.g + ripple, c.b + ripple)
        // A red towel and someone lying on it, their shadow beside.
        val fu = (1f - sun) * 0.7f + 0.15f
        if (kotlin.math.abs(u - fu) < 0.09f && kotlin.math.abs(v - (shore + 0.16f)) < 0.035f) c.set(0.78f, 0.16f, 0.14f)
        if (near(u, v, fu, shore + 0.15f, aspect * 0.4f) < 0.025f) c.set(0.55f, 0.36f, 0.26f)
    }
}

/** A street in low sun: facades of terracotta, ochre, cream and teal, their windows, a long shadow, the road. */
private fun street(c: Rgb, u: Float, v: Float, s: Float, tone: Int, x: Int, y: Int, w: Int, h: Int) {
    val facades = arrayOf(
        floatArrayOf(0.74f, 0.40f, 0.28f), floatArrayOf(0.84f, 0.66f, 0.36f), floatArrayOf(0.90f, 0.86f, 0.76f),
        floatArrayOf(0.22f, 0.43f, 0.46f), floatArrayOf(0.46f, 0.50f, 0.60f), floatArrayOf(0.62f, 0.30f, 0.32f),
    )
    val pos = u * 5f + s
    val i = kotlin.math.floor(pos).toInt()
    val within = pos - i
    val roof = 0.08f + 0.12f * hash(i, 0, 11)
    if (v < roof) {
        c.set(lerp(0.50f, 0.78f, v / roof), lerp(0.66f, 0.85f, v / roof), lerp(0.90f, 0.94f, v / roof))
    } else if (v < 0.80f) {
        val f = facades[Math.floorMod(i + tone, facades.size)]
        c.set(f[0], f[1], f[2])
        // Windows in a grid, a few lit.
        val wx = (within * 4f) % 1f
        val wy = ((v - roof) * 9f) % 1f
        if (within in 0.08f..0.92f && wx in 0.25f..0.75f && wy in 0.3f..0.8f && v < 0.72f) {
            if (hash(i * 31 + (within * 4f).toInt(), ((v - roof) * 9f).toInt(), 5) > 0.8f) c.set(0.98f, 0.82f, 0.48f) else c.set(0.12f, 0.14f, 0.18f)
        }
        if (within < 0.02f) c.set(c.r * 0.6f, c.g * 0.6f, c.b * 0.6f)
    } else {
        val t = (v - 0.8f) / 0.2f
        c.set(lerp(0.34f, 0.18f, t), lerp(0.33f, 0.18f, t), lerp(0.34f, 0.20f, t))
        if (kotlin.math.abs(v - 0.9f) < 0.008f && (u * 8f) % 1f < 0.5f) c.set(0.88f, 0.86f, 0.80f)
    }
    // The low sun's shadow across, cool and deep.
    if (v > roof && v > 0.22f + 0.7f * u) c.set(c.r * 0.45f, c.g * 0.5f, c.b * 0.62f)
}

/** A portrait by lamplight: a warm room out of focus with its lamps, a face lit from one side, dark hair, a shirt. */
private fun portrait(c: Rgb, u: Float, v: Float, aspect: Float, sun: Float, tone: Int, s: Float) {
    c.set(lerp(0.40f, 0.12f, v), lerp(0.26f, 0.08f, v), lerp(0.16f, 0.06f, v))
    for (k in 0 until 6) {
        val bu = (sun * 3f + k * 0.37f + s) % 1f
        val bv = 0.12f + ((k * 0.23f + s * 0.1f) % 0.5f)
        val d = near(u, v, bu, bv, aspect)
        c.mix(0.98f, 0.78f, 0.42f, (1f - smooth(0.035f, 0.05f, d)) * 0.7f)
    }
    val shirts = arrayOf(floatArrayOf(0.12f, 0.20f, 0.42f), floatArrayOf(0.32f, 0.34f, 0.18f), floatArrayOf(0.42f, 0.10f, 0.14f))
    val cx = 0.5f + 0.1f * (sun - 0.5f)
    val du = (u - cx) * aspect
    val shoulders = (du / 0.42f).let { it * it } + ((v - 1.02f) / 0.3f).let { it * it }
    if (shoulders < 1f) {
        val f = shirts[tone]
        c.set(f[0] * (1.1f - 0.5f * v), f[1] * (1.1f - 0.5f * v), f[2] * (1.1f - 0.5f * v))
    }
    val neck = kotlin.math.abs(du) < 0.06f && v in 0.55f..0.78f
    val face = (du / 0.16f).let { it * it } + ((v - 0.44f) / 0.2f).let { it * it }
    if (face < 1f || neck) {
        // Lit from the lamp at the left, falling to shade at the right.
        val lit = smooth(0.14f, -0.12f, du)
        c.set(lerp(0.52f, 0.92f, lit), lerp(0.33f, 0.68f, lit), lerp(0.26f, 0.55f, lit))
        if (neck && face >= 1f) c.set(c.r * 0.8f, c.g * 0.78f, c.b * 0.78f)
    }
    val hair = (du / 0.18f).let { it * it } + ((v - 0.36f) / 0.2f).let { it * it }
    if (hair < 1f && (face >= 1f || v < 0.30f)) c.set(0.11f, 0.07f, 0.05f)
}

/** Every tile of the roll drawn, as Prepare's strip shows them: the flat-field last, light and even. */
fun RollModel.allTiles(): RollModel = apply {
    for (i in 0 until frames.lastIndex) tiles[i] = placeholder(96, 64, grey = 0x50 + (i * 13) % 0x50)
    tiles[frames.lastIndex] = placeholder(96, 64, grey = 0xC8, sky = false)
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

fun roll() = Roll("2024-11 Portra 400", frames, frames.map { true }, null, Film.COLOUR, "kodak-portra400", "Portra 400")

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
    val root = File(scratch, "rolls")
    return listOf("2024-11 Portra 400", "2024-10 HP5 Plus", "2024-09 Ektar 100").map {
        File(root, it).apply { mkdirs() }.absolutePath
    }
}

fun brands() = listOf(
    Brand("Kodak", listOf(Stock("kodak-portra160", "Portra 160"), Stock("kodak-portra400", "Portra 400"), Stock("kodak-ektar100", "Ektar 100"), Stock("kodak-gold200", "Gold 200"))),
    Brand("Fujifilm", listOf(Stock("fujifilm-pro400h", "Pro 400H"), Stock("fujifilm-superia-xtra400", "Superia X-TRA 400"))),
    Brand("Cinestill", listOf(Stock("cinestill-800t", "800T"))),
)

/** A slider resting at its track's middle, `departed` from that rest on this frame as the engine tells it. */
private fun slider(id: String, label: String, position: Float, readout: Readout, keys: List<Key> = listOf(), idle: Boolean = false, departed: Boolean = position != 0.5f) =
    Control.Slider(id, label, position, 0.5f, listOf(0.5f), readout, readout, idle, null, keys, lits[id] ?: Lit.Level, null, !departed, departed)

/** A choice of `options`, `departed` when the one chosen is not the one a fresh frame holds. */
private fun choice(id: String, label: String, options: List<Entry>, chosen: String, departed: Boolean = false) =
    Control.Choice(id, label, options, chosen, false, null, !departed, departed, false)

/** The tracks the engine lights in hues, as `oni_params` names them. */
private val lits = mapOf(
    "filtration.red" to Lit.Bipolar(Ink.RED, Ink.CYAN),
    "filtration.green" to Lit.Bipolar(Ink.GREEN, Ink.MAGENTA),
    "filtration.blue" to Lit.Bipolar(Ink.BLUE, Ink.YELLOW),
)

/** The square Colour's two values and its balance share, as the engine names it. */
const val FIELD = "colour.field"

/** One side of that square, its ruler's ticks spread as the engine spreads its values: by their root, half a unit apart. */
private fun side(label: String, at: Float, readout: Readout, low: Ink, high: Ink) = Axis(
    label, at, readout, low, high,
    (-8..8).map { i -> Tick(0.5f + 0.5f * kotlin.math.sign(i.toFloat()) * kotlin.math.sqrt(kotlin.math.abs(i) / 8f), i % 2 == 0) },
)

/** Where the square's keys lie on the fixture's photo. */
val fixturePlaces = listOf(
    Place("original", 0.5f, 0.5f, null),
    Place("soft", 0.378f, 0.543f, "original"),
    Place("neutral", 0.327f, 0.561f, "soft"),
    Place("warm", 0.535f, 0.561f, "neutral"),
    Place("cool", 0.253f, 0.561f, "neutral"),
)

/** The panel as the engine lays it: the roll's tab first, marked the roll's own as the engine marks it, the colour's after it. */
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
                slider("filtration.green", t("Vert ↔ Magenta", "Green ↔ Magenta"), 0.5f, r("0.00", "EV")),
                slider("filtration.blue", t("Bleu ↔ Jaune", "Blue ↔ Yellow"), 0.5f, r("0.00", "EV")),
            ),
            roll = true,
        ),
        Block(
            rollTab,
            t("Conversion", "Conversion"),
            t("CONVERSION", "CONVERSION"),
            listOf(
                choice(
                    "profile",
                    t("Profil de sortie", "Output profile"),
                    listOf(Entry("standard", t("Standard", "Standard"), ""), Entry("soft", t("Adouci", "Softened"), ""), Entry("punchy", t("Contrasté", "Punchy"), "")),
                    "standard",
                ),
            ),
            roll = true,
        ),
        Block(
            colourTab,
            t("Couleur", "Colour"),
            t("COULEUR", "COLOUR"),
            listOf(
                Control.Field(
                    FIELD,
                    t("Couleur", "Colour"),
                    side(t("Température", "Temperature"), 0.327f, r("−0.48", lean = t("Froid", "Cool")), Ink.BLUE, Ink.YELLOW),
                    side(t("Teinte", "Tint"), 0.561f, r("+0.06", lean = t("Magenta", "Magenta")), Ink.GREEN, Ink.MAGENTA),
                    listOf(
                        Key("original", t("Tel quel", "Original"), false, false),
                        Key("soft", t("Doux", "Soft"), false, false),
                        Key("neutral", t("Neutre", "Neutral"), true, true),
                        Key("warm", t("Chaud", "Warm"), false, false),
                        Key("cool", t("Froid", "Cool"), false, false),
                    ),
                    false,
                    true,
                ),
                slider("saturation", t("Saturation", "Saturation"), 0.6f, r("+12", "%")),
            ),
        ),
        Block(
            colourTab,
            t("Lumière", "Lighting"),
            t("LUMIÈRE", "LIGHTING"),
            listOf(
                slider("exposure", t("Exposition", "Exposure"), 0.58f, r("+0.35", "EV"), listOf(Key("auto_exposure", t("Auto", "Auto"), true, false))),
                slider("contrast", t("Contraste", "Contrast"), 0.5f, r("0", "%")),
                slider("highlights", t("Hautes lumières", "Highlights"), 0.32f, r("−36", "%")),
                slider("shadows", t("Ombres", "Shadows"), 0.66f, r("+32", "%")),
            ),
        ),
    )
}

/** The roll's film block: its stock, a choice of more than twenty in their makers' groups, laid first. */
fun stockBlock(french: Boolean): Block {
    // Keys as the engine's canisters name them, so each row with a fixture canister draws its own.
    val makers = listOf(
        "Kodak" to listOf("portra160" to "Portra 160", "portra400" to "Portra 400", "portra800" to "Portra 800", "ektar100" to "Ektar 100", "gold200" to "Gold 200", "ultramax400" to "Ultramax 400", "colorplus200" to "ColorPlus 200", "proimage100" to "Pro Image 100"),
        "Fujifilm" to listOf("pro400h" to "Pro 400H", "superia-xtra400" to "Superia 400", "c200" to "C200", "velvia50" to "Velvia 50", "provia100f" to "Provia 100F"),
        "Ilford" to listOf("hp5" to "HP5 Plus", "fp4" to "FP4 Plus", "delta400" to "Delta 400", "xp2" to "XP2 Super"),
        "Cinestill" to listOf("800t" to "800T", "400d" to "400D", "50d" to "50D"),
        "Lomography" to listOf("color100" to "Color 100", "color400" to "Color 400", "color800" to "Color 800"),
    )
    val options = makers.flatMap { (maker, stocks) -> stocks.map { (key, name) -> Entry("${maker.lowercase()}-$key", name, maker) } }
    return Block(
        if (french) "Pellicule" else "Roll",
        if (french) "Film" else "Film",
        "FILM",
        listOf(choice("film.stock", if (french) "Film" else "Film", options, "kodak-portra400")),
        roll = true,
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
    val flat = Idle(t("Disponible avec une photo de la lumière seule", "Available with a flat-field"), PrepareStep.FLAT_FIELD)
    val sheet = Idle(t("Pas sur une planche contact", "Not on a contact sheet"), null)
    val tab = t("Pellicule", "Roll")
    fun idle(id: String, label: String, why: Idle, lit: Lit = Lit.Level) =
        r("0.00").let { Control.Slider(id, label, 0.5f, 0.5f, listOf(0.5f), it, it, true, why, listOf(), lit, null, true, false) }
    return listOf(
        Block(
            tab,
            t("Photo de la lumière seule", "Flat-Field"),
            t("PHOTO DE LA LUMIÈRE SEULE", "FLAT-FIELD"),
            listOf(
                idle("flat.amount", t("Quantité", "Amount"), flat),
                idle("flat.temperature", t("Température", "Temperature"), flat, Lit.Bipolar(Ink.BLUE, Ink.YELLOW)),
                idle("flat.tint", t("Teinte", "Tint"), flat, Lit.Bipolar(Ink.GREEN, Ink.MAGENTA)),
            ),
            roll = true,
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
                idle("grain", t("Grain du film", "Film grain"), sheet),
            ),
        ),
    )
}

/** The glyph names the engine's `glyph()` gives the fixture's controls (no engine runs in the shots). */
val fixtureGlyphs = mapOf(
    FIELD to "FIELD", "filtration.red" to "FILTER", "filtration.green" to "FILTER",
    "filtration.blue" to "FILTER", "saturation" to "SATURATION", "exposure" to "EXPOSURE", "contrast" to "CONTRAST",
    "highlights" to "HIGHLIGHTS", "shadows" to "SHADOWS", "film.stock" to "CANISTER", "grain" to "GRAIN",
)

/** The block glyph names the engine's `blockGlyph()` gives the fixture's categories, by `categoryKey`, in both languages. */
val fixtureBlockGlyphs = mapOf(
    "PelliculeFiltration" to "FILTRATION", "RollFiltration" to "FILTRATION",
    "PelliculeConversion" to "SCAN_PROFILE", "RollConversion" to "SCAN_PROFILE",
    "CouleurCouleur" to "COLOUR", "ColourColour" to "COLOUR", "CouleurLumière" to "LIGHTING", "ColourLighting" to "LIGHTING",
    "PelliculeFilm" to "FILM", "RollFilm" to "FILM",
    "PelliculePhoto de la lumière seule" to "FLAT_FIELD", "RollFlat-Field" to "FLAT_FIELD",
    "PelliculeCorrection" to "LENS", "RollCorrection" to "LENS", "PelliculeDétails" to "EFFECTS", "RollDetails" to "EFFECTS",
)

/**
 * A model whose state is laid by hand. Its coroutines go to a main dispatcher no one runs, and the engine, built
 * lazily on the first call, is never asked for: nothing loads the native library.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun model(
    context: Context, french: Boolean = true, step: Step = Step.EDITOR, exported: List<String?> = emptyList(),
    marksNamed: Boolean = true,
): RollModel {
    Dispatchers.setMain(StandardTestDispatcher())
    val app = FakeApp(context)
    // What each roll held when it was left, as its cover kept it: the last one still to prepare.
    val kept = app.getSharedPreferences("oni", 0).edit()
    // The last roll was left on its fourteenth photo.
    rollFolders().zip(listOf("24;24;25;13;14", "36;36", "12;0")).forEach { (path, meta) -> kept.putString("meta:$path", meta) }
    // Each roll's film, stock and last visit, as Home draws its pile.
    rollFolders().forEach { kept.pile(it) }
    // The strip's marks were named before, so no whisper lands after a first frame: their own shot lays it.
    kept.putBoolean(Whisper.MARKS.key, marksNamed)
    // Each roll's last export, as its last visit kept it.
    rollFolders().zip(exported).forEach { (path, record) -> record?.let { kept.putString("exported:$path", it) } }
    return RollModel(app).held().apply {
        this.step = step
        // Access given long ago: its own shots lay what it was before.
        access = AccessState(Phase.GRANTED)
        rolls = rollFolders()
        folder = rolls.first()
        roll = roll()
        flat = frames.lastIndex
        film = Film.COLOUR
        brands = brands()
        stock = "kodak-portra400"
        photo = Photo(3u, frames[3], awaitingBase = false, canUndo = true, canRedo = false, quarterTurns = 0u, mirrored = false, hasBase = true)
        blocks = blocks(french)
        glyphs.putAll(fixtureGlyphs)
        placed = 3 to fixturePlaces
        blockGlyphs.putAll(fixtureBlockGlyphs)
        // The photo is shown as pictures, never on a SurfaceView the engine draws on.
        pictures = true
        // The open photo's picture is its tile's scene, so the stage and the gated tile show one photo.
        picture = placeholder(900, 600, grey = tileSeed(3))
        frame = placeholder(900, 600, grey = tileSeed(3))
        // The frames' own shapes: wide, upright, square and a panorama the strip holds to its widest tile.
        aspects.addAll(frames.indices.map { shapes[it % shapes.size] })
        // The first frames' tiles are drawn and were shown before; one is still to draw, one failed, the rest loading.
        for (i in 0 until 9) tiles[i] = placeholder((64 * aspects[i]).toInt(), 64, grey = tileSeed(i))
        tiles.remove(STRIP_UNDRAWN)
        tiles.remove(STRIP_FAILED)
        failed[STRIP_FAILED] = Unit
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

/** The scene of frame `i`'s tile, which its picture on the stage shares. */
fun tileSeed(i: Int) = 0x50 + (i * 13) % 0x50

/** The model with its `i`th frame open; at the roll's end, its flat-field set aside so that frame is the strip's last. */
fun RollModel.opened(i: Int) = apply {
    if (i == frames.lastIndex) flat = null
    if (picture != null) picture = placeholder(900, 600, grey = tileSeed(i))
    if (frame != null) frame = placeholder(900, 600, grey = tileSeed(i))
    photo = Photo(i.toUInt(), frames[i], awaitingBase = false, canUndo = true, canRedo = false, quarterTurns = 0u, mirrored = false, hasBase = true)
}

/** The model on a roll of one photo, open. */
fun RollModel.single() = apply {
    roll = Roll("2024-12 Portra 400", frames.take(1), listOf(true), null, Film.COLOUR, "kodak-portra400", "Portra 400")
    flat = null
    opened(0)
}

/** The editor restored from its snapshot on a cold launch: the roll and its tiles, photo 12 waiting, no engine behind. */
fun restored(m: RollModel) = m.apply {
    photo = null
    blocks = emptyList()
    pictures = false
    live = false
    // The strip's tiles were kept with the snapshot; photo 12 stands on its own tile, scaled on the stage, until the
    // engine lays it.
    tiles[11] = placeholder(400, 600, grey = tileSeed(11))
    for (i in 9..16) if (i != 11) tiles[i] = placeholder(96, 64, grey = tileSeed(i))
    revealed.addAll(tiles.keys)
    waiting = 11
    develop = Develop(DevelopPhase.PREVIEW, 11)
}

/** The models a test made: one left collecting would throw into a later test's frames once Main is gone. */
private val made = mutableListOf<RollModel>()

/** This model, its coroutines stopped by `done()`. */
fun RollModel.held(): RollModel = also { made += it }
@OptIn(ExperimentalCoroutinesApi::class)
fun done() {
    made.forEach { it.viewModelScope.cancel() }
    made.clear()
    Dispatchers.resetMain()
    // The process's export is laid by a shot for itself alone.
    exportShot(null)
    unstall()
}

/**
 * The UI dispatcher freed of a dispatch it believes scheduled: a session that renders nothing (KeepDebounceTest) leaves
 * it waiting on a choreographer no later session drives, holding every later test's frames and effects.
 */
private fun unstall() {
    val ui = AndroidUiDispatcher.CurrentThread[ContinuationInterceptor] as AndroidUiDispatcher
    for (flag in listOf("scheduledFrameDispatch", "scheduledTrampolineDispatch")) {
        val f = AndroidUiDispatcher::class.java.getDeclaredField(flag).apply { isAccessible = true }
        f.setBoolean(ui, false)
    }
}

/** A bare readout as the engine sends it, its box as wide as itself. */
fun figure(value: String, atRest: Boolean = false) = Readout(null, value, "", false, value, atRest)

/**
 * `body` in a snapshot of its own, dropped once it ends: a test that renders no frame writes its states there, or they
 * would post their news to the UI dispatcher of a session that renders none, and stall a later test's effects.
 */
fun alone(body: () -> Unit) {
    val own = Snapshot.takeMutableSnapshot()
    try {
        own.enter(body)
    } finally {
        own.dispose()
    }
}

/**
 * Rolls in every state a pile can show, twins among them, each folder made so the home screen lists it: prepared in
 * colour and in black and white, to prepare, partly, exported, changed since, read-only, out of reach, one photo.
 */
fun statesModel(context: Context, french: Boolean = true): RollModel {
    val root = File(scratch, "rolls")
    val kept = listOf(
        "2024-11 Portra 400" to ("24;24" to 14), "2024-10 HP5 Plus" to ("36;36" to 0), "2024-09 Ektar 100" to ("12;0" to 0),
        "2024-08 Gold 200" to ("36;12" to 5), "2024-05 Portra 160" to ("24;24" to 2), "2024-03 Ektar 100" to ("36;36" to 0),
        "Lab A/Scans/2024-07 Tri-X 400" to ("24;24" to 3), "Lab B/Scans/2024-07 Tri-X 400" to ("36;36" to 36),
        "2024-04 HP5 Plus" to ("36;36" to 30), "2024-06 Superia 400" to (null to 0), "2024-01 CineStill 800T" to ("1;1" to 0),
        "2024-02 Gold 200" to ("24;6" to 1),
    )
    return model(context, french, Step.HOME).apply {
        val prefs = getApplication<Application>().getSharedPreferences("roll", 0).edit()
        rolls = kept.map { (name, meta) ->
            File(root, name).apply { mkdirs() }.absolutePath.also { path ->
                // Where it was left as the five fields keep it, or the two counts an older version kept.
                val (counts, pos) = meta
                counts?.let { prefs.putString("meta:$path", if (pos > 0) "$it;${it.substringBefore(';').toInt() + 1};${pos - 1};$pos" else it) }
                prefs.pile(path)
            }
        }
        val at = { name: String -> rolls.first { it.endsWith(name) } }
        prefs.putString("exported:${at("2024-05 Portra 160")}", "${evening - 2 * DAY};0")
        prefs.putString("exported:${at("2024-03 Ektar 100")}", "${evening - 9 * DAY};3")
        prefs.putBoolean("readonly:${at("Lab A/Scans/2024-07 Tri-X 400")}", true)
        prefs.apply()
        presence = rolls.associateWith { Presence.LIVE } + mapOf(at("2024-04 HP5 Plus") to Presence.CARD_OUT, at("2024-06 Superia 400") to Presence.MOVED)
    }
}

private const val DAY = 86_400_000L

/** A shot roll's pocket: its stock and film, which tiles are negatives, its last visit days before the shots' evening. */
private class ShotPile(val stock: String?, val film: Film?, val name: String?, val negatives: String, val daysAgo: Int?, val portrait: Boolean = false)

/** A roll on a C200, whose colours change with the size its canister is read at. */
internal const val C200 = "fujifilm-c200"
private const val LISBONNE = "Lisbonne"

/** The model on that roll, in a flapped pocket, the last one opened. */
internal fun lisbonne(context: Context, step: Step): RollModel = model(context, step = step).apply {
    val path = File(scratch, "rolls/$LISBONNE").apply { mkdirs() }.absolutePath
    getApplication<Application>().getSharedPreferences("roll", 0).edit().apply {
        putString("meta:$path", "23;23;24;3;4")
        pile(path, "ENVELOPE;LAID")
    }.apply()
    rolls = listOf(path) + rolls.drop(1)
    folder = path
    roll = roll().copy(name = LISBONNE, stock = C200, stockName = "Fujicolor C200")
    brands = listOf(Brand("Fujifilm", listOf(Stock(C200, "C200")))) + brands
    stock = C200
    flat = frames.lastIndex
    allTiles()
}

/** Each shot roll's pocket by its folder's name; a roll never seen has none. */
private val piles = mapOf(
    "2024-11 Portra 400" to ShotPile("kodak-portra400", Film.COLOUR, "Kodak Portra 400", "00000", 0),
    "2024-10 HP5 Plus" to ShotPile("ilford-hp5", Film.MONOCHROME, "Ilford HP5 Plus", "00000", 1),
    "2024-09 Ektar 100" to ShotPile("kodak-ektar100", Film.COLOUR, "Kodak Ektar 100", "11111", 16),
    "2024-08 Gold 200" to ShotPile("kodak-gold200", Film.COLOUR, "Kodak Gold 200", "00111", 15),
    "2024-05 Portra 160" to ShotPile("kodak-portra160", Film.COLOUR, "Kodak Portra 160", "00000", 30, portrait = true),
    "2024-03 Ektar 100" to ShotPile("kodak-ektar100", Film.COLOUR, "Kodak Ektar 100", "00000", 60),
    "2024-07 Tri-X 400" to ShotPile("kodak-400tx", Film.MONOCHROME, "Kodak Tri-X 400", "00000", 20),
    "2024-04 HP5 Plus" to ShotPile("ilford-hp5", Film.MONOCHROME, "Ilford HP5 Plus", "00000", 40),
    "2024-01 CineStill 800T" to ShotPile("cinestill-800t", Film.COLOUR, "CineStill 800T", "0", 400),
    "2024-02 Gold 200" to ShotPile("kodak-gold200", Film.COLOUR, "Kodak Gold 200", "01111", 3),
    LISBONNE to ShotPile(C200, Film.COLOUR, "Fujicolor C200", "00000", 0),
)

/** Roll `path`'s pile facts kept as the model writes them. */
/** The pockets the screens' rolls wear, one of each shape, on every paper. */
private val pockets = listOf(
    "STRING;KRAFT", "NOTCH;WOVE", "ENVELOPE;LAID", "CASE;CANVAS", "WINDOW;SATIN", "CUFF;CRUMPLED", "TUCK;COTTON",
    "TEAR;TYVEK", "TAB;GREYBOARD", "BIAS;WOVE", "STAMP;COTTON", "GUSSET;RECYCLED", "CLEAR;GLASSINE",
)

private fun SharedPreferences.Editor.pile(path: String) = pile(path, pockets[Math.floorMod(File(path).name.hashCode(), pockets.size)])

private fun SharedPreferences.Editor.pile(path: String, pocket: String) {
    // A roll draws its pocket at random the first time it is seen: here one is given, the same each run.
    putString("pocket:$path", pocket)
    val pile = piles[File(path).name] ?: return
    putString("pile:$path", PileFacts(pile.film, pile.stock, pile.name, pile.negatives.map { it == '1' }, null).text())
    pile.daysAgo?.let { putLong("seen:$path", evening - it * DAY) }
}

/**
 * A roll's tiles as its last visit kept them, top first: made-up photographs of its own, grey for a black-and-white
 * film, its negatives orange; none for a roll never seen, one for a roll of one photo.
 */
private fun tilesOf(path: String): List<ImageBitmap> {
    val name = File(path).name
    val pile = piles[name] ?: return emptyList()
    val seed = name.hashCode().and(0x3F)
    val shapes = listOf(if (pile.portrait) 600 to 900 else 900 to 600, 300 to 200, 200 to 300, 300 to 200, 300 to 200)
    return pile.negatives.indices.map { k ->
        val (w, h) = shapes[k]
        toned(scene(w, h, seed + k * 11), pile.film == Film.MONOCHROME, pile.negatives[k] == '1')
    }
}

/** `image` in grey for a black-and-white film, or as its negative in the orange mask. */
internal fun toned(image: ImageBitmap, mono: Boolean, negative: Boolean): ImageBitmap {
    if (!mono && !negative) return image
    val b = image.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, true)
    val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    for (i in px.indices) {
        val c = px[i]
        var (r, g, bl) = Triple(c shr 16 and 0xFF, c shr 8 and 0xFF, c and 0xFF)
        if (mono) {
            val y = (r * 77 + g * 150 + bl * 29) shr 8
            r = y; g = y; bl = y
        }
        if (negative) {
            r = 0x40 + (0xFF - r) * 0xB0 / 0xFF
            g = 0x20 + (0xFF - g) * 0x70 / 0xFF
            bl = 0x10 + (0xFF - bl) * 0x40 / 0xFF
        }
        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
    b.setPixels(px, 0, b.width, 0, 0, b.width, b.height)
    return b.asImageBitmap()
}

/**
 * The home screen as the shots lay it: the rolls' covers drawn at once, the space the model stands on scrolled to
 * `scrolled`, what the hand has `begun` there.
 */
@Composable
internal fun Home(m: RollModel, scrolled: Int = 0, waits: Waits = remember { Waits() }, offset: Int = 0, begun: HomeState.() -> Unit = {}) {
    val home = remember { HomeState(PagerState(m.space.ordinal) { Space.entries.size }, LazyGridState(scrolled, offset), LazyGridState(scrolled, offset)).apply(begun) }
    CompositionLocalProvider(LocalInspectionMode provides true) {
        HomeScreen(m, {}, { _, _ -> }, home, covers = { path, _ -> remember(path) { tilesOf(path) } }, waits = waits)
    }
}

/** Roll `path`'s pocket on the screen it is dressed on. */
@Composable
internal fun Dressed(m: RollModel, path: String) = CompositionLocalProvider(LocalInspectionMode provides true) {
    PocketStudio(m, path, covers = { p, _ -> remember(p) { tilesOf(p) } }) {}
}

/** `n` single photos listed, their space in sight, the tiles of all but those of `blank` drawn: colour, grey and a few upright. */
internal fun RollModel.singles(n: Int, blank: Set<Int> = emptySet()): List<String> {
    val paths = List(n) { "/storage/emulated/0/Pictures/Scans/DSC_%04d.NEF".format(4210 - it) }
    singles.list(paths)
    singlesForget = {}
    paths.forEachIndexed { i, path ->
        if (i in blank) return@forEachIndexed
        val (w, h) = if (i % 4 == 1) 240 to 360 else 360 to 240
        singles.tiles[path] = toned(scene(w, h, 5 + i * 3), mono = i % 7 == 3, negative = false)
    }
    space = Space.PHOTOS
    return paths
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
    val dir = File(scratch, "exports").apply { mkdirs() }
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
        i == frames.lastIndex || i in unwritten -> FrameMark(false, Mark.NONE, null, 1uL)
        i in stale -> FrameMark(true, Mark.STALE, true, 1uL)
        else -> FrameMark(false, Mark.CURRENT, true, 1uL)
    }
}

/** A map standing in for the app's preferences. */
class Kept(vararg pairs: Pair<String, String>) : ExportMemory {
    private val map = mutableMapOf(*pairs)
    override fun read(key: String) = map[key]
    override fun write(key: String, value: String) {
        map[key] = value
    }
}

/** The open roll's exports with no engine behind them, its choices as `kept` remembers them for the roll. */
fun exports(m: RollModel, kept: String? = null): ExportSession = ExportSession(
    path = m.folder.orEmpty(),
    photos = m.roll?.photos?.size ?: 0,
    flat = m.flat,
    engine = { null },
    memory = Kept(*listOfNotNull(kept?.let { "export:${m.folder}" to it }).toTypedArray()),
    // A scope already over: no clock runs behind a still, which shows the finish it is given.
    scope = CoroutineScope(Job().apply { cancel() }),
    work = Dispatchers.Unconfined,
).also { m.export = it }

/** The roll being written: four photos landed, the fifth rendering, four minutes left. */
fun exportRunning(m: RollModel) = exports(m, "roll;jpeg").apply {
    begin(exportable())
    for (i in 0 until 4) landed(i)
    progressed(exportingProgress())
    val now = android.os.SystemClock.elapsedRealtime()
    readies.value = Estimate.Ready(now + 4 * 60_000L, 4 * 60_000L)
}

/** The whole roll written. */
fun exportDoneRoll(m: RollModel, folder: String = exportsFolder()) = exports(m, "roll;jpeg").apply {
    begin(exportable())
    exportable().forEach(::landed)
    finish(exportedRoll().copy(folder = folder), 186_000_000L)
}

/** The roll's contact sheet being printed: its first two rows laid, the third in hand. */
fun sheetRunning(m: RollModel) = exports(m, "sheet;jpeg").apply {
    begin(exportable())
    for (i in 0 until 10) landed(i)
    progressed(exportingProgress().copy(done = 10u, at = 10u))
}

/** The roll's contact sheet written. */
fun sheetDone(m: RollModel) = exports(m, "sheet;jpeg").apply {
    begin(exportable())
    exportable().forEach(::landed)
    finish(exportedRoll().copy(files = listOf("${exportsFolder()}/Planche-contact.jpg")), 9_000_000L)
}

/** One photo written. */
fun exportDoneSingle(m: RollModel) = exports(m, "photo;jpeg").apply {
    begin(listOf(3))
    landed(3)
    finish(exportedRoll().let { e -> e.copy(files = e.files.subList(3, 4), photos = listOf(3u), seconds = listOf(1.6, 2.4, 0.5, 0.1), total = 4.6) }, 4_200_000L)
}

/** The roll stopped by the hand after seven photos. */
fun exportStopped(m: RollModel) = exports(m, "roll;jpeg").apply {
    begin(exportable())
    for (i in 0 until 7) landed(i)
    finish(exportedRoll().let { e -> e.copy(files = e.files.take(7), photos = e.photos.take(7), stopped = true) }, 54_000_000L)
}

/** Snapshots kept at the phone's own 1080 by 2400 pixels, not scaled to Paparazzi's 1000 high, each held to the accent budget and kept from rules. */
fun paparazzi(locale: String, device: DeviceConfig = phone(locale)) = Paparazzi(
    deviceConfig = device,
    theme = "android:Theme.Material.NoActionBar",
    maxPercentDifference = 0.0,
    snapshotHandler = LastFrame(RuleGuard(AccentGuard.around(device.density.dpiValue / 160f), device.density.dpiValue / 160f)),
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

/** The whisper said over the photo, as the model says it once. */
fun whispering(m: RollModel, w: Whisper = Whisper.BEFORE) = m.apply {
    waiting = null
    whisper(w)
}

/** Home leaving the open roll as the hero is tapped, held half faded; `m`'s step is back on the editor. */
@Composable
fun Leaving(m: RollModel) {
    Screen { RollScene(m, { 0.5f }, { 1f }) { Home(m) } }
}

/** The tools open on effect `dial`. */
fun litOn(m: RollModel, dial: String) = m.apply { pick(dial) }

/** Just reset, from the panel's end: every parameter on its rest, said a moment at the photo's head. */
fun reset(m: RollModel) = litOn(m, "profile").apply {
    rested = true
    did("Réglages au repos", NoticeAction.Undo {}, NoticeKind.RESET)
}

/** The look of photo `from` held, to be laid on the open one or let go on its own. */
fun held(m: RollModel, from: Int) = m.apply {
    copied = HeldLook(CopiedSettings(""), "$folder/${roll!!.photos[from]}", blocks, tiles[from], 1)
}

/** A step just taken back: the model told of it, as an undo or a redo leaves it. */
internal fun told(m: RollModel, t: Told) {
    m.told = t
    m.toldSerial++
    if (t is Told.Moved) m.pick(t.dial)
}

/** An undo or a redo on control `id`, a slider standing a third further before it, `more` others moved with it. */
internal fun undone(m: RollModel, id: String, redo: Boolean = false, more: Int = 0) {
    val now = m.blocks.flatMap { it.controls }.first { it.id() == id }
    val before = if (now is Control.Slider) now.copy(position = (now.position + 0.3f).coerceAtMost(1f), readout = now.readout.copy(value = "30")) else now
    told(m, Told.Moved(id, keys = false, before = before, redo = redo, more = more))
}

/** A handler that passes on the last frame of a run alone, as one picture: a screen as its timers left it. */
class LastFrame(private val inner: SnapshotHandler) : SnapshotHandler {
    override fun newFrameHandler(snapshot: Shot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
        val frame = inner.newFrameHandler(snapshot, 1, -1)
        var left = frameCount
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) {
                if (--left == 0) frame.handle(image)
            }

            override fun close() = frame.close()
        }
    }

    override fun close() = inner.close()
}

/** `content` run for `ms` on the screen's clock and pictured as it stands then, as `name`. */
fun Paparazzi.settled(name: String, ms: Long, content: @Composable () -> Unit) {
    val view = androidx.compose.ui.platform.ComposeView(context).apply { setContent { Screen(content) } }
    gif(view, name, 0, ms, SETTLE_FPS)
}

/** How often a settled run is drawn: enough to step its timers, few enough to stay quick. */
private const val SETTLE_FPS = 4

/** `content` as a preview lays it: a wait's loop caught mid-pass, as one frame shows it. */
@Composable
fun Inspected(content: @Composable () -> Unit) = CompositionLocalProvider(LocalInspectionMode provides true, content = content)

/** The export wholly open over the editor: its way in takes a second, a shot one frame. The roll has its session. */
@Composable
fun ExportOpen(m: RollModel) {
    remember(m) { if (m.export.photos == 0) exports(m) }
    Inspected { EditorScreen(m, export = true) }
}
