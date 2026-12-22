package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.ds.sticker
import fr.courtillon.onimobile.ds.StickerAt
import fr.courtillon.onimobile.ds.DS
import androidx.compose.ui.geometry.center
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import fr.courtillon.onimobile.ds.PileStyle
import fr.courtillon.onimobile.ds.PocketColours
import fr.courtillon.onimobile.ds.PocketSticker
import fr.courtillon.onimobile.ds.PocketStyle
import fr.courtillon.onimobile.ds.pocketColours
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.oni_mobile_ffi.Film

/** The stickers cut, kept for the process by weight: one a film, whatever its rolls. */
private val cut = object : LruCache<Canister, PocketSticker>(8 * 1024 * 1024) {
    override fun sizeOf(key: Canister, value: PocketSticker) = value.image.width * value.image.height * 4
}

/** `stock`'s canister (else `film`'s generic) as the sticker of a pocket `wide`, cut off the main thread; null until then. */
@Composable
internal fun rememberSticker(stock: String?, film: Film?, wide: Dp): PocketSticker? {
    val side = wide * (PocketStyle.stickerTall / PocketStyle.wide / (PileStyle.artBottom - PileStyle.artTop))
    val can = rememberCanister(stock, film, side) ?: return null
    val source = LocalCanisters.current
    // A shot takes one frame: the sticker is cut at once.
    if (LocalInspectionMode.current) return remember(can) { sticker(can, filmColours(source, stock, film)) }
    val made by produceState(cut[can], can) { value = withContext(Dispatchers.Default) { sticker(can, filmColours(source, stock, film)) } }
    return made
}

/** The colours read, kept for the process. */
private val read = ConcurrentHashMap<String, PocketColours>()

/**
 * The colours `stock`'s canister (else `film`'s generic) gives its pocket, read at one size whatever its sticker's: read
 * at each size, nearly half of the films changed colour from one screen to the next.
 */
internal fun filmColours(source: CanisterSource, stock: String?, film: Film?): PocketColours {
    val key = "${System.identityHashCode(source)}|$stock|$film"
    read[key]?.let { return it }
    val art = source.draw(stock, film, COLOURS_READ_AT) ?: return PocketStyle.plain
    val side = art.width
    val pixels = IntArray(side * side).also { art.getPixels(it, 0, side, 0, 0, side, minOf(side, art.height)) }
    return pocketColours(pixels, side).also { read[key] = it }
}

/** How many pixels wide a canister is drawn for its colours to be read. */
internal const val COLOURS_READ_AT = 256

/** How many ways the white edge is pushed out from the art: enough for a smooth cut at its few pixels. */
private const val WAYS = 24

/** `can` cut out with a white edge over its soft shadow, on a pocket of its film's `colours`. */
private fun sticker(can: Canister, colours: PocketColours): PocketSticker = cut[can] ?: run {
    val art = can.image.asAndroidBitmap()
    val side = art.width
    val unit = side * (PileStyle.artBottom - PileStyle.artTop) / PocketStyle.stickerTall
    val edge = PocketStyle.stickerEdge * unit
    val blur = PocketStyle.stickerBlur * unit
    val pad = ceil(edge + 2 * blur + PocketStyle.stickerDrop * unit)
    val whole = Bitmap.createBitmap(side + 2 * pad.toInt(), art.height + 2 * pad.toInt(), Bitmap.Config.ARGB_8888)
    val shape = Bitmap.createBitmap(whole.width, whole.height, Bitmap.Config.ARGB_8888)
    val white = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = PorterDuffColorFilter(PocketStyle.paper.toArgb(), PorterDuff.Mode.SRC_IN) }
    Canvas(shape).run {
        for (i in 0 until WAYS) {
            val turn = 2 * PI * i / WAYS
            drawBitmap(art, pad + (cos(turn) * edge).toFloat(), pad + (sin(turn) * edge).toFloat(), white)
        }
    }
    Canvas(whole).run {
        val at = IntArray(2)
        val shadow = shape.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(blur.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL) }, at)
        drawBitmap(shadow, at[0].toFloat(), at[1] + PocketStyle.stickerDrop * unit, Paint().apply { color = PocketStyle.stickerShadow.toArgb() })
        drawBitmap(shape, 0f, 0f, null)
        drawBitmap(art, pad, pad, null)
    }
    whole.prepareToDraw()
    val box = Rect(pad + PileStyle.artLeft * side, pad + PileStyle.artTop * side, pad + PileStyle.artRight * side, pad + PileStyle.artBottom * side)
    PocketSticker(whole.asImageBitmap(), box, colours).also { cut.put(can, it) }
}

/** The open roll's canister at the end of its grid's head, the sticker of its pocket: it says nothing of its own. */
@Composable
internal fun HeadSticker(m: RollModel, modifier: Modifier = Modifier) {
    val s = DS.GridStyle
    val sticker = rememberSticker(m.stock, m.film, PileStyle.mostCell)
    Spacer(
        modifier.padding(end = s.stickerEnd).size(s.stickerTall * CAN_ASPECT, s.stickerTall)
            .drawBehind { sticker?.let { sticker(it, StickerAt(size.center, size.height, 0f)) } },
    )
}

/** A canister's width over its height. */
private const val CAN_ASPECT = (PileStyle.artRight - PileStyle.artLeft) / (PileStyle.artBottom - PileStyle.artTop)
