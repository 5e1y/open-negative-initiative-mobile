package fr.courtillon.onimobile.roll

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize

/** Where a still lay when it was taken: `at` on a surface of `box` pixels, in the photo's `stage`, fitted or `zoomed`. */
data class Taken(val at: Rect, val stage: Rect, val box: Size, val zoomed: Boolean)

/**
 * The photo's still held over its surface while that surface is made again: taken `from` the screen, or a tile laid
 * where the photo now lies; held `since` then, until the surface of `size` pixels has shown its first frame.
 */
data class Handoff(val bitmap: ImageBitmap, val from: Taken?, val since: Long, val size: IntSize?)
