package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

/** A glyph tinted by an ink, square at the size it is given; its words are its owner's. */
@Composable
fun Icon(glyph: ImageVector, modifier: Modifier = Modifier, ink: Color = DS.Colour.ink2) {
    Image(rememberVectorPainter(glyph), null, modifier, colorFilter = ColorFilter.tint(ink))
}

/** A glyph at its own size, its ink read as it is drawn, so an ink on its way lays nothing out again. */
@Composable
internal fun Glyph(glyph: ImageVector, modifier: Modifier = Modifier, ink: () -> Color) {
    val painter = rememberVectorPainter(glyph)
    Canvas(modifier.size(glyph.defaultWidth, glyph.defaultHeight)) { with(painter) { draw(size, colorFilter = ColorFilter.tint(ink())) } }
}

/**
 * The phone's glyphs, one family: a 24-unit box whose strokes keep to its middle 20, one weight, round caps and joins,
 * every corner 2. `warning`, `plus` and `minus` are the studio's (`assets/icons`), as drawn there.
 */
object Icons {
    /** The bar's BACK. */
    val arrowLeft = oni("M3.5 12H20.5M3.5 12L9.5 6M3.5 12L9.5 18")
    val undo = oni("M4.25 9H14.75A5 5 0 0 1 14.75 19H9.25M8.25 5L4.25 9L8.25 13")
    val redo = oni("M19.75 9H9.25A5 5 0 0 0 9.25 19H14.75M15.75 5L19.75 9L15.75 13")

    // Rotate in two parts: a clockwise arrow that never turns, and the frame, clear of it upright and on its side.
    private const val TURN_ARROW = "M8.32 4.12A8.5 8.5 0 0 1 19.2 8.41M20.41 5.55L19.2 8.41L16.49 6.9"
    private const val TURN_FRAME = "M6 8H11.5L14 10.5V20A2 2 0 0 1 12 22H6A2 2 0 0 1 4 20V10A2 2 0 0 1 6 8Z"
    /** The frame's centre, which it pivots on. */
    internal val framePivot = Offset(9f, 15f)
    internal val turnArrow by lazy { PathParser().parsePathString(TURN_ARROW).toPath() }
    internal val turnFrame by lazy { PathParser().parsePathString(TURN_FRAME).toPath() }
    /** Rotate as scanned; `RotateGlyph` lays the frame as a photo lies. */
    val rotate = oni {
        line(TURN_ARROW)
        line(TURN_FRAME)
    }

    /** Two halves of a frame facing a solid axis, the left one filled: flipped, the filled half changes sides. */
    val mirror = oni {
        line("M12 2.875V21.125", IconStyle.axis)
        line("M5 5.5H7A2 2 0 0 1 9 7.5V16.5A2 2 0 0 1 7 18.5H5A2 2 0 0 1 3 16.5V7.5A2 2 0 0 1 5 5.5Z", filled = true)
        line("M17 5.5H19A2 2 0 0 1 21 7.5V16.5A2 2 0 0 1 19 18.5H17A2 2 0 0 1 15 16.5V7.5A2 2 0 0 1 17 5.5Z")
    }

    /** Settings: two rails, each knob a path of its own. */
    // One path in `ToggleGlyph.Sliders`'s own order and arcs, so the drawn glyph at rest is these pixels.
    val sliders = oni(
        "M17.5 8H21M17.5 8C17.5 9.38071 16.38071 10.5 15 10.5C13.61929 10.5 12.5 9.38071 12.5 8" +
            "M17.5 8C17.5 6.61929 16.38071 5.5 15 5.5C13.61929 5.5 12.5 6.61929 12.5 8M12.5 8H3" +
            "M11.5 16H21M11.5 16C11.5 17.38071 10.38071 18.5 9 18.5C7.61929 18.5 6.5 17.38071 6.5 16" +
            "M11.5 16C11.5 14.61929 10.38071 13.5 9 13.5C7.61929 13.5 6.5 14.61929 6.5 16M6.5 16H3",
    )

    /** More: three dots in a row, each a small ring. */
    val more = oni("M5 12A1 1 0 1 0 7 12A1 1 0 1 0 5 12ZM11 12A1 1 0 1 0 13 12A1 1 0 1 0 11 12ZM17 12A1 1 0 1 0 19 12A1 1 0 1 0 17 12Z")

    /** Export, on every key that writes files: an arrow down into an open tray, never Share's arrow up out of a box. */
    val export = oni("M12 3.5V15M7.5 10.5L12 15L16.5 10.5M3.5 15.5V18.5A2 2 0 0 0 5.5 20.5H18.5A2 2 0 0 0 20.5 18.5V15.5")
    /** A Share row's alone: an arrow up out of a box. */
    val share = oni(
        "M12 14.5V3.5M7.5 8L12 3.5L16.5 8M8 11H5.5A2 2 0 0 0 3.5 13V18.5A2 2 0 0 0 5.5 20.5H18.5A2 2 0 0 0 20.5 18.5V13" +
            "A2 2 0 0 0 18.5 11H16",
    )
    /** A done step's check. */
    val check = oni("M4 12.5L9.5 18L20 6.5")
    /** A look copied: two leaves, the copy over its source. */
    val copy = oni("M10.5 8.5H18.5A2 2 0 0 1 20.5 10.5V18.5A2 2 0 0 1 18.5 20.5H10.5A2 2 0 0 1 8.5 18.5V10.5A2 2 0 0 1 10.5 8.5ZM15.5 8.5V5.5A2 2 0 0 0 13.5 3.5H5.5A2 2 0 0 0 3.5 5.5V13.5A2 2 0 0 0 5.5 15.5H8.5")
    /** A look laid down: the clipboard. */
    val paste = oni("M8.5 4.5H6.5A2 2 0 0 0 4.5 6.5V18.5A2 2 0 0 0 6.5 20.5H17.5A2 2 0 0 0 19.5 18.5V6.5A2 2 0 0 0 17.5 4.5H15.5M9.5 3H14.5A1 1 0 0 1 15.5 4V5A1 1 0 0 1 14.5 6H9.5A1 1 0 0 1 8.5 5V4A1 1 0 0 1 9.5 3Z")
    /** Prepare again: the scan. */
    val scan = trinil(24f, 1.5f, TrinilPaths.SCAN)
    /** A scan parted into its photos: a strip, and two cuts across it. */
    val split = oni("M4.5 6.5H19.5A1.5 1.5 0 0 1 21 8V16A1.5 1.5 0 0 1 19.5 17.5H4.5A1.5 1.5 0 0 1 3 16V8A1.5 1.5 0 0 1 4.5 6.5ZM9 3.5V20.5M15 3.5V20.5")
    /** A paste on the whole roll. */
    val roll = trinil(24f, 1.5f, TrinilPaths.FILM_ROLL)
    /** A value sent back to its rest. */
    val reset = oni("M3.5 4.75V10H8.75M5.26 14.44A7.5 7.5 0 1 0 6.75 7.68L3.5 10")
    /** A search: a lens and its handle. */
    val search = oni("M17 10.5A6.5 6.5 0 1 1 4 10.5A6.5 6.5 0 1 1 17 10.5ZM15.1 15.1L20.5 20.5")
    val cross = oni(IconStyle.close) { line("M4 4L14 14M14 4L4 14") }
    val chevronRight = oni(IconStyle.chevron) { line("M5.75 2.5L11.25 8L5.75 13.5") }
    val chevronLeft = oni(IconStyle.chevron) { line("M10.25 2.5L4.75 8L10.25 13.5") }

    val warning = trinil(
        24f, 1.5f,
        "M12 16.5V17.25M12 13.5V9M10.678 3.94661L2.65935 18.787C2.11934 19.7864 2.84306 21 3.97903 21H19.9887" +
            "C21.1237 21 21.8475 19.7882 21.3094 18.7889L13.3184 3.94852C12.7525 2.89758 11.2455 2.89649 10.678 3.94661Z",
    )
    /** Everything back as it was: a ring turning back on itself, its head at the left pointing down. */
    val restore = trinil(24f, 1.5f, "M3.75 12A8.25 8.25 0 1 1 7.875 19.145M3.75 12L1.5 9.75M3.75 12L6 9.75")
    /** A slashed circle: no photo taken, the flat-field left out. */
    val none = trinil(
        24f, 1.5f,
        "M21 12C21 16.9706 16.9706 21 12 21C7.02944 21 3 16.9706 3 12C3 7.02944 7.02944 3 12 3C16.9706 3 21 7.02944 21 12Z" +
            "M5.63604 5.63604L18.364 18.364",
    )
    /** A fact told: a ring, its stem and its dot. */
    val info = trinil(
        24f,
        1.5f,
        "M12 21.75C17.3848 21.75 21.75 17.3848 21.75 12C21.75 6.61522 17.3848 2.25 12 2.25C6.61522 2.25 2.25 6.61522 2.25 12C2.25 17.3848 6.61522 21.75 12 21.75Z" +
            "M12 16.5V11.25M12 7.51V7.5",
    )
    /** The two ways a finger slides on the photo: along the carousel, and across a value. */
    val slideVertical = trinil(24f, 1.5f, "M12 2.25V21.75M12 2.25L7.5 6.75M12 2.25L16.5 6.75M12 21.75L7.5 17.25M12 21.75L16.5 17.25")
    /** The docked key's plus, drawn at its 20 dp with a 2 dp stroke to stand beside semibold words. */
    val plusBold = trinil(20f, 2f, "M10 2.5V17.5M2.5 10H17.5")
    /** A slider's `−` and `+`. */
    val plus = trinil(24f, 1.5f, "M12 3V12M12 12H3M12 12H21M12 12V21")
    val minus = trinil(24f, 1.5f, "M3 12H21")
    /** A roll whose folder takes no write: a padlock, shown small beside words. */
    val lock = trinil(24f, 1.5f, TrinilPaths.LOCK_LOCKED)
    /** The export's folder chip. */
    val folder = trinil(
        24f, 1.5f,
        "M2.25 18.75V5.25C2.25 4.42157 2.92157 3.75 3.75 3.75H8.50736C9.30301 3.75 10.0661 4.06607 10.6287 4.62868L11.8713" +
            " 5.87132C12.4339 6.43393 13.197 6.75 13.9926 6.75H20.25C21.0784 6.75 21.75 7.42157 21.75 8.25V18.75C21.75 19.5784" +
            " 21.0784 20.25 20.25 20.25H3.75C2.92157 20.25 2.25 19.5784 2.25 18.75Z",
    )

    /** A glyph of the family in a box `side` units and dp wide, so its stroke is one weight at any size. */
    private fun oni(side: Float = IconStyle.view, parts: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(defaultWidth = side.dp, defaultHeight = side.dp, viewportWidth = side, viewportHeight = side).apply(parts).build()

    private fun oni(path: String): ImageVector = oni { line(path) }

    private fun ImageVector.Builder.line(path: String, width: Float = IconStyle.stroke, filled: Boolean = false) {
        addPath(
            pathData = addPathNodes(path),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    /** A studio glyph, drawn at a key's glyph size unless told. */
    internal fun trinil(side: Float, stroke: Float, path: String): ImageVector =
        ImageVector.Builder(
            defaultWidth = DS.ButtonStyle.icon, defaultHeight = DS.ButtonStyle.icon, viewportWidth = side, viewportHeight = side,
        )
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
