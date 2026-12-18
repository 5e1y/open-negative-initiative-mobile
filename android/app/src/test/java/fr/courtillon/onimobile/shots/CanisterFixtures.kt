package fr.courtillon.onimobile.shots

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import uniffi.oni_mobile_ffi.Film

/** The engine's canister for `stock` (else `film`'s generic), as the example drew it, scaled to `side`; for the shots. */
fun fixtureCanister(stock: String?, film: Film?, side: Int): Bitmap? {
    val generic = if (film == Film.MONOCHROME) "generic-black-and-white" else "generic-color-negative"
    val drawn = stock?.let(::canisterPng) ?: canisterPng(generic) ?: return null
    return Bitmap.createScaledBitmap(drawn, side, side, true)
}

/** The 256 px canister `examples/canisters.rs` wrote for `key`, from the test resources; null for a key it left out. */
private fun canisterPng(key: String): Bitmap? =
    Thread.currentThread().contextClassLoader?.getResourceAsStream("canisters/$key.png")?.use { BitmapFactory.decodeStream(it) }
