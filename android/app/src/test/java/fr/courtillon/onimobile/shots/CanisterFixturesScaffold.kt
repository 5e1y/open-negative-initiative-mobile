// SCAFFOLD (r11/home): E's shots/CanisterFixtures.kt (home.md §11.3 S4); the integrator deletes this file.
package fr.courtillon.onimobile.shots

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import uniffi.oni_mobile_ffi.Film

/** The engine's canister for `stock` (else `film`'s generic), as the example drew it, scaled to `side`; for the shots. */
fun fixtureCanister(stock: String?, film: Film?, side: Int): Bitmap? {
    fun read(key: String) = Film::class.java.classLoader?.getResourceAsStream("canisters/$key.png")?.use { BitmapFactory.decodeStream(it) }
    val generic = if (film == Film.MONOCHROME) "generic-black-and-white" else "generic-color-negative"
    val found = stock?.let { read(it) } ?: read(generic) ?: read("generic-color-negative") ?: return null
    return Bitmap.createScaledBitmap(found, side, side, true)
}
