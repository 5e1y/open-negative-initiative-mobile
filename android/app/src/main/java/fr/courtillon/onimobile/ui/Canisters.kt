package fr.courtillon.onimobile.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.catchOn
import fr.courtillon.onimobile.ds.reducedMotion
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import fr.courtillon.onimobile.ds.Pile
import fr.courtillon.onimobile.ds.PileLayout
import fr.courtillon.onimobile.ds.PilePrint
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.pileCanisterSide
import fr.courtillon.onimobile.ds.fade
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import uniffi.oni_mobile_ffi.Film
import uniffi.oni_mobile_ffi.canister

/** Where canisters come from: the engine in the app, PNG fixtures in the shots (home.md §7.3). */
fun interface CanisterSource {
    fun draw(stock: String?, film: Film?, side: Int): Bitmap?
}

/** The engine's own canister, the desktop's art drawn on `side` pixels, premultiplied as Android reads it. */
object EngineCanisters : CanisterSource {
    /** Where the cans drawn wait for the next launch; none outside the app. */
    @Volatile var kept: KeptCanisters? = null

    override fun draw(stock: String?, film: Film?, side: Int): Bitmap? =
        kept.let { k -> if (k == null) drawn(stock, film, side) else k.of(stock, film?.name, side) { drawn(stock, film, side) } }

    private fun drawn(stock: String?, film: Film?, side: Int): Bitmap? =
        runCatching { canister(stock, film, side.toUInt()) }.getOrNull()?.let { p ->
            Bitmap.createBitmap(p.width.toInt(), p.height.toInt(), Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(ByteBuffer.wrap(p.rgba)) }
        }
}

val LocalCanisters = staticCompositionLocalOf<CanisterSource> { EngineCanisters }

/** A canister and its shadow, drawn once per (stock, film, pixels) off the main thread; null until made. */
class Canister(val image: ImageBitmap, val shadow: ImageBitmap, val shadowOffset: IntOffset) {
    /** Its pixels' weight: the colour image's four bytes a pixel, the shadow's one. */
    internal val bytes = image.width * image.height * 4 + shadow.width * shadow.height
}

/** The canisters made, kept for the process by weight, so a stock list's small cans and the piles' large ones fit. */
private val made = object : LruCache<String, Canister>(PileStyle.canistersKept) {
    override fun sizeOf(key: String, value: Canister) = value.bytes
}

/** The canisters being made, so twenty piles of one film share one drawing; each leaves as it ends. */
private val making = ConcurrentHashMap<String, Deferred<Canister?>>()
private val drawing = CoroutineScope(SupervisorJob() + Dispatchers.Default)

private suspend fun shared(key: String, make: () -> Canister?): Canister? {
    made[key]?.let { return it }
    val job = making.computeIfAbsent(key) { drawing.async(start = CoroutineStart.LAZY) { make()?.also { made.put(key, it) } } }
    job.invokeOnCompletion { making.remove(key, job) }
    return job.await()
}

/** `stock`'s canister (else `film`'s generic) on a square `side` wide, read on the screen's own pixels. */
@Composable
fun rememberCanister(stock: String?, film: Film?, side: Dp): Canister? {
    val source = LocalCanisters.current
    val density = LocalDensity.current
    val key = keyOf(source, stock, film, side, density)
    // A shot, or fixtures drawn by hand, take one frame: the can is drawn at once.
    if (LocalInspectionMode.current || source !== EngineCanisters) return remember(key) { made[key] ?: make(source, stock, film, side, density)?.also { made.put(key, it) } }
    val can by produceState(made[key], key) { value = canisterMade(source, stock, film, side, density) }
    return can
}

/** The canister `rememberCanister` asks for, drawn once off the main thread and kept. */
internal suspend fun canisterMade(source: CanisterSource, stock: String?, film: Film?, side: Dp, density: Density): Canister? =
    shared(keyOf(source, stock, film, side, density)) { make(source, stock, film, side, density) }

private fun keyOf(source: CanisterSource, stock: String?, film: Film?, side: Dp, density: Density) =
    "${System.identityHashCode(source)}|$stock|$film|${with(density) { side.roundToPx() }}"

/** The canister drawn, and its alpha blurred once into its shadow. */
private fun make(source: CanisterSource, stock: String?, film: Film?, side: Dp, density: Density): Canister? {
    val art = source.draw(stock, film, with(density) { side.roundToPx() }) ?: return null
    val blur = with(density) { PileStyle.canisterShadowBlur.toPx() }
    val drop = with(density) { PileStyle.canisterShadowY.roundToPx() }
    val at = IntArray(2)
    val alpha = art.extractAlpha(Paint().apply { if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }, at)
    art.prepareToDraw()
    alpha.prepareToDraw()
    return Canister(art.asImageBitmap(), alpha.asImageBitmap(), IntOffset(at[0], at[1] + drop))
}

/** A film not developed yet: its can without colour, a shade darker. */
private val undeveloped = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(0f)
        val v = PileStyle.undeveloped
        timesAssign(ColorMatrix().apply { setToScale(v, v, v, 1f) })
    },
)

private val shade = ColorFilter.tint(PileStyle.canisterShadow)

/** `can` filling its square over its shadow, grey while its film is not `developed`; it fades in when it arrives. */
@Composable
fun CanisterArt(can: Canister?, developed: Boolean, modifier: Modifier = Modifier) {
    val shown by fade(can != null)
    // The can set down on its pile as it first comes, from a hair smaller, settling with the release's give; once.
    val reduced = reducedMotion()
    var seat by remember { mutableFloatStateOf(if (can != null || reduced) 1f else DS.HomeStyle.canFrom) }
    LaunchedEffect(can != null) { if (can != null && seat < 1f) catchOn(seat, 1f, 0f) { seat = it } }
    Spacer(
        modifier.fillMaxSize().graphicsLayer {
            scaleX = seat
            scaleY = seat
            transformOrigin = TransformOrigin(0.5f, 1f)
        }.drawBehind {
            can ?: return@drawBehind
            val scale = size.width / can.image.width.coerceAtLeast(1)
            drawImage(
                can.shadow, dstOffset = IntOffset((can.shadowOffset.x * scale).roundToInt(), (can.shadowOffset.y * scale).roundToInt()),
                dstSize = IntSize((can.shadow.width * scale).roundToInt(), (can.shadow.height * scale).roundToInt()), alpha = shown, colorFilter = shade,
            )
            drawImage(can.image, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = shown, colorFilter = if (developed) null else undeveloped)
        },
    )
}

/**
 * A roll's pile under its film's canister: `stock`'s can (else `film`'s generic) drawn to the pile's width, grey while
 * not `developed`; `over` hooks the can once it is made.
 */
@Composable
internal fun RollPile(
    prints: List<PilePrint>,
    seed: Int,
    stock: String?,
    film: Film?,
    developed: Boolean,
    modifier: Modifier = Modifier,
    top: Modifier = Modifier,
    over: @Composable (Canister) -> Modifier = { Modifier },
    under: (k: Int, lean: Float) -> Modifier = { _, _ -> Modifier },
    after: @Composable BoxScope.(PileLayout) -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val can = rememberCanister(stock, film, pileCanisterSide(maxWidth))
        val hooked = can?.let { over(it) } ?: Modifier
        Pile(prints, seed, top = top, over = hooked, under = under, after = after) { CanisterArt(can, developed) }
    }
}
