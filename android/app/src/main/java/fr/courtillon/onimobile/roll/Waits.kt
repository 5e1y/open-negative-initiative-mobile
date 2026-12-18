package fr.courtillon.onimobile.roll

import android.content.Context
import kotlin.math.max

/** A glimpse read for frame `asked` while `shown` is the frame on show, with its index; none once the step walked on. */
fun <T> glimpseFor(asked: Int, shown: Int, read: T?): Pair<Int, T>? = if (asked == shown) read?.let { asked to it } else null

/** The screen's long side in pixels: no preview is read larger. */
fun longSide(context: Context): Int = context.resources.displayMetrics.let { max(it.widthPixels, it.heightPixels) }
