package fr.courtillon.onimobile.ds

import android.content.res.Resources
import android.graphics.BlurMaskFilter
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The pockets made, kept for the process by weight: Home's in sight and those a scroll comes back to. */
private val made = object : LruCache<PocketRecipe, PocketArt>(72 * 1024 * 1024) {
    override fun sizeOf(key: PocketRecipe, value: PocketArt) = value.bytes
}

/** The spines made, a name and a colour each: light enough to keep a whole shelf's. */
private val spines = object : LruCache<PocketRecipe, PocketSpine>(24 * 1024 * 1024) {
    override fun sizeOf(key: PocketRecipe, value: PocketSpine) = value.sheet.image.width * value.sheet.image.height * 4
}

/** The grains read last: each is needed only while a pocket is made of it. */
private val grains = LruCache<PocketPaper, ImageBitmap>(3)

/** One pocket at a time: several at once would take the cores a scroll needs. */
private val bench = Dispatchers.Default.limitedParallelism(1)

/** The swatches of paper made, for the look last tried and those before it. */
private val swatches = LruCache<Swatch, ImageBitmap>(4 * PocketPaper.entries.size)

private data class Swatch(val look: PocketLook, val film: PocketColours?, val side: Int)

/**
 * The pocket `recipe` says, made off the main thread; the one before until it is, null when there is none. It `waits` that
 * many milliseconds first, so what matters less is made once what moves has landed; asked another meanwhile, it is never
 * made, nor is one not `asked`.
 */
@Composable
internal fun rememberPocketArt(recipe: PocketRecipe, waits: Int = 0, asked: Boolean = true): PocketArt? {
    val resources = LocalContext.current.resources
    val fonts = LocalFontFamilyResolver.current
    return kept(recipe, made, waits, asked) { pocketArt(recipe, measurer(fonts), { grain(resources, it) }, ::soften) }
}

/** The spine of the pocket `recipe` says, made as it is; none unless `asked`. */
@Composable
internal fun rememberPocketSpine(recipe: PocketRecipe, asked: Boolean = true): PocketSpine? {
    val resources = LocalContext.current.resources
    val fonts = LocalFontFamilyResolver.current
    return kept(recipe, spines, 0, asked) { pocketSpine(recipe, measurer(fonts), { grain(resources, it) }, ::soften) }
}

/** The pocket `recipe` says when it is made already, as Home's own is. */
internal fun pocketKept(recipe: PocketRecipe): PocketArt? = made[recipe]

/** Whether the pocket `recipe` says can be drawn as `tilt` has it: whole, or by its spine alone when it lies down. */
internal fun pocketReady(recipe: PocketRecipe, tilt: Tilt): Boolean = made[recipe] != null || tilt.lies >= SpineStyle.shut && spines[recipe] != null

/** Makes a pocket off the main thread, at once when it is kept: for a screen that shows several in turn. */
@Composable
internal fun rememberPocketMaker(): suspend (PocketRecipe) -> PocketArt {
    val resources = LocalContext.current.resources
    val fonts = LocalFontFamilyResolver.current
    return remember(resources, fonts) {
        { recipe -> made[recipe] ?: withContext(bench) { made[recipe] ?: pocketArt(recipe, measurer(fonts), { grain(resources, it) }, ::soften).also { made.put(recipe, it) } } }
    }
}

/** `look`'s paper as a swatch `side` pixels wide, made as the pockets are. */
@Composable
internal fun rememberSwatch(look: PocketLook, film: PocketColours?, side: Int): ImageBitmap? {
    val resources = LocalContext.current.resources
    val fonts = LocalFontFamilyResolver.current
    val density = LocalDensity.current.density
    // A swatch shows the paper alone: one is made for every shape.
    val key = Swatch(look.copy(shape = PocketLook.PLAIN.shape), film, side)
    return kept(key, swatches, 0) { paperArt(key.look, film, side, density, measurer(fonts), { grain(resources, it) }, ::soften) }
}

/** What `make` gives for `key`, kept in `cache`: made on the bench, or at once in a shot, which takes one frame. */
@Composable
private fun <K : Any, V : Any> kept(key: K, cache: LruCache<K, V>, waits: Int, asked: Boolean = true, make: () -> V): V? {
    fun made() = cache[key] ?: make().also { cache.put(key, it) }
    if (LocalInspectionMode.current) return remember(key, asked) { if (asked) made() else null }
    val value by produceState(cache[key], key, asked) {
        if (!asked || value != null && value === cache[key]) return@produceState
        delay(waits.toLong())
        value = withContext(bench) { made() }
    }
    return value
}

private fun measurer(fonts: FontFamily.Resolver) = TextMeasurer(fonts, Density(1f), LayoutDirection.Ltr, cacheSize = 0)

private fun grain(resources: Resources, paper: PocketPaper): ImageBitmap =
    grains[paper] ?: ImageBitmap.imageResource(resources, paper.grain).also { grains.put(paper, it) }

/** `paint` spread softly by `sigma`; Android counts a blur by its radius. */
private fun soften(paint: Paint, sigma: Float) {
    paint.asFrameworkPaint().maskFilter = BlurMaskFilter(((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.1f), BlurMaskFilter.Blur.NORMAL)
}
