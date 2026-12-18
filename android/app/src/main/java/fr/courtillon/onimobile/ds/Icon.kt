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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

/** A glyph tinted by an ink, square at the size it is given; its words are its owner's. */
@Composable
fun Icon(glyph: ImageVector, modifier: Modifier = Modifier, ink: Color = DS.Ink.secondary) {
    Image(rememberVectorPainter(glyph), null, modifier, colorFilter = ColorFilter.tint(ink))
}

/** A glyph at its own size, its ink read as it is drawn, so an ink on its way lays nothing out again. */
@Composable
internal fun Glyph(glyph: ImageVector, modifier: Modifier = Modifier, ink: () -> Color) {
    val painter = rememberVectorPainter(glyph)
    Canvas(modifier.size(glyph.defaultWidth, glyph.defaultHeight)) { with(painter) { draw(size, colorFilter = ColorFilter.tint(ink())) } }
}

/**
 * Rotate's glyph, its frame lying `turn` degrees clockwise from the scan: the arrow never turns, the frame pivots on its
 * own centre, its notched corner telling a quarter from three.
 */
@Composable
internal fun RotateGlyph(turn: () -> Float, modifier: Modifier = Modifier, ink: () -> Color = { DS.Ink.secondary }) {
    Canvas(modifier.size(IconStyle.side)) {
        val stroke = Stroke(IconStyle.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.minDimension / IconStyle.view, Offset.Zero) {
            drawPath(Icons.turnArrow, ink(), style = stroke)
            rotate(turn(), Icons.framePivot) { drawPath(Icons.turnFrame, ink(), style = stroke) }
        }
    }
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
    val sliders = oni {
        line("M3 8H12.5M17.5 8H21M3 16H6.5M11.5 16H21")
        line("M17.5 8A2.5 2.5 0 1 1 12.5 8A2.5 2.5 0 1 1 17.5 8Z")
        line("M11.5 16A2.5 2.5 0 1 1 6.5 16A2.5 2.5 0 1 1 11.5 16Z")
    }

    /** EXPORT writes files: an arrow down into an open tray. */
    val export = oni("M12 3.5V15M7.5 10.5L12 15L16.5 10.5M3.5 15.5V18.5A2 2 0 0 0 5.5 20.5H18.5A2 2 0 0 0 20.5 18.5V15.5")
    /** A Share row's alone: an arrow up out of a box. */
    val share = oni(
        "M12 14.5V3.5M7.5 8L12 3.5L16.5 8M8 11H5.5A2 2 0 0 0 3.5 13V18.5A2 2 0 0 0 5.5 20.5H18.5A2 2 0 0 0 20.5 18.5V13" +
            "A2 2 0 0 0 18.5 11H16",
    )
    /** A done step's check. */
    val check = oni("M4 12.5L9.5 18L20 6.5")
    /** A value sent back to its rest. */
    val reset = oni("M3.5 4.75V10H8.75M5.26 14.44A7.5 7.5 0 1 0 6.75 7.68L3.5 10")
    val cross = oni(IconStyle.close) { line("M4 4L14 14M14 4L4 14") }
    val chevronRight = oni(IconStyle.chevron) { line("M5.75 2.5L11.25 8L5.75 13.5") }
    val chevronLeft = oni(IconStyle.chevron) { line("M10.25 2.5L4.75 8L10.25 13.5") }

    val warning = trinil(
        24f, 1.5f,
        "M12 16.5V17.25M12 13.5V9M10.678 3.94661L2.65935 18.787C2.11934 19.7864 2.84306 21 3.97903 21H19.9887" +
            "C21.1237 21 21.8475 19.7882 21.3094 18.7889L13.3184 3.94852C12.7525 2.89758 11.2455 2.89649 10.678 3.94661Z",
    )
    /** A slider's `−` and `+`. */
    val plus = trinil(24f, 1.5f, "M12 3V12M12 12H3M12 12H21M12 12V21")
    val minus = trinil(24f, 1.5f, "M3 12H21")
    /** A roll whose folder takes no write: a padlock, shown small beside words. */
    val lock = oni(
        "M7 10.5H17C18.1046 10.5 19 11.3954 19 12.5V18.5C19 19.6046 18.1046 20.5 17 20.5H7C5.89543 20.5 5 19.6046 5 18.5" +
            "V12.5C5 11.3954 5.89543 10.5 7 10.5ZM8 10.5V7.5C8 5.29086 9.79086 3.5 12 3.5C14.2091 3.5 16 5.29086 16 7.5V10.5",
    )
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
        ImageVector.Builder(defaultWidth = DS.ButtonStyle.icon, defaultHeight = DS.ButtonStyle.icon, viewportWidth = side, viewportHeight = side)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
