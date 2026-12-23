package fr.courtillon.onimobile.roll

import androidx.compose.ui.graphics.ImageBitmap
import uniffi.oni_mobile_ffi.Block
import uniffi.oni_mobile_ffi.CopiedSettings

/**
 * A look held to be laid on other photos: its `settings`, the photo it is `from`, that photo's panel `on` as it was
 * copied, its picture then (`face`), and `id`, a count bumped with each copy.
 */
data class HeldLook(val settings: CopiedSettings, val from: String, val on: List<Block>, val face: ImageBitmap?, val id: Int)

/** What the held look's key does: lays it on the open photo, or lets it go. */
enum class LookOffer { PASTE, DROP }
