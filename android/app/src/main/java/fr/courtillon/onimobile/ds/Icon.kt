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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

/** The check's stroke on a 24-point grid, drawn whole by `Icons.check` or traced by a lesson as it is learnt. */
const val CHECK = "M21.75 5.25L9.10607 17.8939C9.04749 17.9525 8.95251 17.9525 8.89393 17.8939L2.25 11.25"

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
 * Rotate's glyph, its frame lying `turn` degrees clockwise from the scan: the arrow never turns, the frame pivots on its
 * own centre, its notched corner telling a quarter from three.
 */
@Composable
internal fun RotateGlyph(turn: () -> Float, modifier: Modifier = Modifier, ink: () -> Color = { DS.Colour.ink2 }) {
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
    // One path in `ToggleGlyph.Sliders`'s own order and arcs, so the drawn glyph at rest is these pixels.
    val sliders = oni(
        "M17.5 8H21M17.5 8C17.5 9.38071 16.38071 10.5 15 10.5C13.61929 10.5 12.5 9.38071 12.5 8" +
            "M17.5 8C17.5 6.61929 16.38071 5.5 15 5.5C13.61929 5.5 12.5 6.61929 12.5 8M12.5 8H3" +
            "M11.5 16H21M11.5 16C11.5 17.38071 10.38071 18.5 9 18.5C7.61929 18.5 6.5 17.38071 6.5 16" +
            "M11.5 16C11.5 14.61929 10.38071 13.5 9 13.5C7.61929 13.5 6.5 14.61929 6.5 16M6.5 16H3",
    )

    /** More: three dots in a row, each a small ring. */
    val more = oni("M5 12A1 1 0 1 0 7 12A1 1 0 1 0 5 12ZM11 12A1 1 0 1 0 13 12A1 1 0 1 0 11 12ZM17 12A1 1 0 1 0 19 12A1 1 0 1 0 17 12Z")

    /** Avant, the photo before its edits: a frame split down its middle, its left half filled. */
    val before = oni {
        line("M12 4.5V19.5H6A2 2 0 0 1 4 17.5V6.5A2 2 0 0 1 6 4.5H12Z", filled = true)
        line("M12 4.5H18A2 2 0 0 1 20 6.5V17.5A2 2 0 0 1 18 19.5H12")
    }

    /** Export, on every key that writes files: an arrow down into an open tray, never Share's arrow up out of a box. */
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
    val slideHorizontal = trinil(24f, 1.5f, "M2.25 12H21.75M2.25 12L6.75 7.5M2.25 12L6.75 16.5M21.75 12L17.25 7.5M21.75 12L17.25 16.5")
    /** The docked key's plus, drawn at its 20 dp with a 2 dp stroke to stand beside semibold words. */
    val plusBold = trinil(20f, 2f, "M10 2.5V17.5M2.5 10H17.5")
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

    // The effects' glyphs (`effectIcon`), one per kind of parameter the engine names.
    /** Auto balance: a pair of scales, its beam level. */
    val balance = oni(
        "M12 3.5V20.5M8.5 20.5H15.5M4.5 7H19.5M4.5 7L2.5 13M4.5 7L6.5 13M2.5 13A2 2 0 0 0 6.5 13Z" +
            "M19.5 7L17.5 13M19.5 7L21.5 13M17.5 13A2 2 0 0 0 21.5 13Z",
    )
    /** Temperature: a thermometer, its column half risen. */
    val temperature = oni("M10 14.4V5.5A2 2 0 0 1 14 5.5V14.4A3.5 3.5 0 1 1 10 14.4ZM12 10V17.25")
    /** Tint: a drop, its lower curve shaded. */
    val tint = oni("M12 3.5C12 3.5 5.5 10.5 5.5 14.5A6.5 6.5 0 0 0 18.5 14.5C18.5 10.5 12 3.5 12 3.5ZM9 15A3 3 0 0 0 12 18")
    /** A colour filter: three discs crossing, the three primaries. */
    val filter = oni {
        line(ring(12f, 8.5f, 4.5f))
        line(ring(8.5f, 14.5f, 4.5f))
        line(ring(15.5f, 14.5f, 4.5f))
    }
    /** Saturation: a ring round a full disc. */
    val saturation = oni {
        line(ring(12f, 12f, 8.5f))
        line(ring(12f, 12f, 3.5f), filled = true)
    }
    /** Exposure: plus over minus in a frame cut by its diagonal. */
    val exposure = oni(
        "M5.5 3.5H18.5A2 2 0 0 1 20.5 5.5V18.5A2 2 0 0 1 18.5 20.5H5.5A2 2 0 0 1 3.5 18.5V5.5A2 2 0 0 1 5.5 3.5Z" +
            "M4.1 19.9L19.9 4.1M8.5 6.5V11.5M6 9H11M13 15H18",
    )
    /** Contrast: a disc, its right half full. */
    val contrast = oni {
        line(ring(12f, 12f, 8.5f))
        line("M12 3.5A8.5 8.5 0 0 1 12 20.5Z", filled = true)
    }
    /** Highlights: the sun. */
    val highlights = oni {
        line(ring(12f, 12f, 3.75f))
        line(
            "M12 3V5M12 19V21M3 12H5M19 12H21M5.64 5.64L7.05 7.05M16.95 16.95L18.36 18.36" +
                "M5.64 18.36L7.05 16.95M16.95 7.05L18.36 5.64",
        )
    }
    /** Shadows: a crescent moon. */
    val shadows = oni("M20 14.5A8.5 8.5 0 1 1 9.5 4A6.5 6.5 0 0 0 20 14.5Z")
    /** The white point: a scale from dark to light, a hollow pointer under its light end. */
    val whitePoint = oni {
        line(LEVELS)
        line(LEVELS_DARK, filled = true)
        line("M18 14L21 19.5H15Z")
    }
    /** The black point: the same scale, a full pointer under its dark end. */
    val blackPoint = oni {
        line(LEVELS)
        line(LEVELS_DARK, filled = true)
        line("M6 14L9 19.5H3Z", filled = true)
    }
    /** The shoulder: a curve that rolls off flat at its top, on its axes. */
    val shoulder = oni("M3.5 3.5V20.5H20.5M3.5 20.5L12 10C14.5 7 17 5.75 20.5 5.75")
    /** The paper: a sheet, its corner folded. */
    val paper = oni("M7 3.5H14L19 8.5V18.5A2 2 0 0 1 17 20.5H7A2 2 0 0 1 5 18.5V5.5A2 2 0 0 1 7 3.5ZM14 3.5V8.5H19")
    /** Compression: two arrows pressing on a line. */
    val compression = oni("M12 3.5V9M9 6L12 9L15 6M12 20.5V15M9 18L12 15L15 18M4 12H20")
    /** A lift: an arrow rising off its floor. */
    val lift = oni("M4 20.5H20M12 16.5V4M7.5 8.5L12 4L16.5 8.5")
    /** A vignette: a frame round an oval left clear. */
    val vignette = oni(
        "M5.5 4.5H18.5A2 2 0 0 1 20.5 6.5V17.5A2 2 0 0 1 18.5 19.5H5.5A2 2 0 0 1 3.5 17.5V6.5A2 2 0 0 1 5.5 4.5Z" +
            "M7 12A5 3.5 0 1 0 17 12A5 3.5 0 1 0 7 12Z",
    )
    /** Chrome: a four-pointed glint. */
    val chrome = oni("M12 3.5C12.6 8.5 15.5 11.4 20.5 12C15.5 12.6 12.6 15.5 12 20.5C11.4 15.5 8.5 12.6 3.5 12C8.5 11.4 11.4 8.5 12 3.5Z")
    /** A 35 mm cassette: its body, lips and spool, the film's tongue out of its side. */
    val canister = oni(
        "M5.5 5.5H9.5A2 2 0 0 1 11.5 7.5V18.5A2 2 0 0 1 9.5 20.5H5.5A2 2 0 0 1 3.5 18.5V7.5A2 2 0 0 1 5.5 5.5Z" +
            "M6 5.5V3.5H9V5.5M3.5 8.5H11.5M3.5 17.5H11.5M11.5 9.5H20.5V12.5L17.5 15.5H11.5M14 12.5H14.01M16.5 12.5H16.51",
    )
    /** An aperture: six blades in a ring. */
    val aperture = oni {
        line(ring(12f, 12f, 8.5f))
        line(
            "M13.96 8.6L18.84 17.05M10.04 8.6H19.79M8.07 12L12.95 3.55M10.04 15.4L5.16 6.95M13.96 15.4H4.21" +
                "M15.93 12L11.05 20.45",
        )
    }
    /** Grain: specks scattered unevenly. */
    val grain = oni {
        listOf(5f to 5.5f, 11.5f to 4f, 18.5f to 6f, 8f to 11f, 14.5f to 10f, 20f to 12.5f, 4.5f to 16.5f, 11f to 16f, 17f to 17f, 8.5f to 20.5f, 19f to 20.5f)
            .forEach { (x, y) -> line(ring(x, y, 0.6f), filled = true) }
    }
    /** Halation: a full point of light and the halo it spreads, ring after ring. */
    val halation = oni {
        line(ring(12f, 12f, 2.5f), filled = true)
        line(ring(12f, 12f, 5.5f))
        line(ring(12f, 12f, 8.5f))
    }
    /** Bloom: a light, its glow scattered round it in specks. */
    val bloom = oni {
        line(ring(12f, 12f, 3.5f))
        listOf(12f to 3.75f, 17.83f to 6.17f, 20.25f to 12f, 17.83f to 17.83f, 12f to 20.25f, 6.17f to 17.83f, 3.75f to 12f, 6.17f to 6.17f)
            .forEach { (x, y) -> line(ring(x, y, 0.5f), filled = true) }
    }
    /** The light alone: a bulb. */
    val light = oni("M12 3.5A6 6 0 0 0 8.5 14.4V17.5H15.5V14.4A6 6 0 0 0 12 3.5ZM10 20.5H14")
    /** The lens: a glass on its axis. */
    val lens = oni("M12 3.5C15.5 7 15.5 17 12 20.5C8.5 17 8.5 7 12 3.5ZM3.5 12H20.5")
    /** The camera's matrix: a frame of three by three. */
    val matrix = oni(
        "M5.5 3.5H18.5A2 2 0 0 1 20.5 5.5V18.5A2 2 0 0 1 18.5 20.5H5.5A2 2 0 0 1 3.5 18.5V5.5A2 2 0 0 1 5.5 3.5Z" +
            "M9.17 3.5V20.5M14.83 3.5V20.5M3.5 9.17H20.5M3.5 14.83H20.5",
    )
    /** The scan: a frame's corners and the line that reads it. */
    val scan = oni(
        "M3.5 8V5.5A2 2 0 0 1 5.5 3.5H8M16 3.5H18.5A2 2 0 0 1 20.5 5.5V8M20.5 16V18.5A2 2 0 0 1 18.5 20.5H16" +
            "M8 20.5H5.5A2 2 0 0 1 3.5 18.5V16M3.5 12H20.5",
    )
    /** The ceiling: a curve rising to a line it never crosses. */
    val ceiling = oni("M3.5 4H20.5M3.5 20.5C9 20.5 11 7.5 16 7.5H20.5")

    // The levels' scale the two points share, its dark half full.
    private const val LEVELS = "M5.5 5H18.5A2 2 0 0 1 20.5 7V9A2 2 0 0 1 18.5 11H5.5A2 2 0 0 1 3.5 9V7A2 2 0 0 1 5.5 5Z"
    private const val LEVELS_DARK = "M12 5V11H5.5A2 2 0 0 1 3.5 9V7A2 2 0 0 1 5.5 5Z"

    /** A circle of radius `r` about (`x`, `y`), as two arcs. */
    private fun ring(x: Float, y: Float, r: Float) = "M${x - r} ${y}A$r $r 0 1 0 ${x + r} ${y}A$r $r 0 1 0 ${x - r} ${y}Z"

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

    /** A studio glyph, drawn at a key's glyph size unless told; `mirrors` turns it with a right-to-left layout. */
    internal fun trinil(side: Float, stroke: Float, path: String, mirrors: Boolean = false): ImageVector =
        ImageVector.Builder(
            defaultWidth = DS.ButtonStyle.icon, defaultHeight = DS.ButtonStyle.icon, viewportWidth = side, viewportHeight = side,
            autoMirror = mirrors,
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

/**
 * A glyph whose parts a toggle moves, drawn from its `Icons` twin's geometry so they can travel: at `swap` 0 it is
 * that vector's pixels, at 1 its parts have traded places.
 */
enum class ToggleGlyph {
    /** `Icons.sliders`: two lines, each broken by a knob, the knobs trading ends as the panel opens. */
    Sliders {
        override fun outline(swap: Float, into: Path) {
            into.reset()
            rail(into, TOP, LATE + (EARLY - LATE) * swap)
            rail(into, FOOT, EARLY + (LATE - EARLY) * swap)
        }

        /** A line at `y` broken by its knob at `x`, in the set's order: the right stretch, the knob's halves, the left. */
        private fun rail(p: Path, y: Float, x: Float) {
            p.moveTo(x + KNOB, y)
            p.lineTo(SIDE - END, y)
            half(p, x, y, 1f)
            half(p, x, y, -1f)
            p.moveTo(x - KNOB, y)
            p.lineTo(END, y)
        }

        /** The knob's lower half (`side` 1) or upper (-1), two quarter arcs from its right to its left. */
        private fun half(p: Path, x: Float, y: Float, side: Float) {
            p.moveTo(x + KNOB, y)
            p.cubicTo(x + KNOB, y + side * ARM, x + ARM, y + side * KNOB, x, y + side * KNOB)
            p.cubicTo(x - ARM, y + side * KNOB, x - KNOB, y + side * ARM, x - KNOB, y)
        }
    };

    /** The glyph's outline in its 24-unit square, its parts `swap` of the way to their traded places, laid `into`. */
    abstract fun outline(swap: Float, into: Path)

    /** `outline` stroked in `ink`, filling the scope's square at the vector's scale, so the two rasterise alike. */
    fun DrawScope.draw(outline: Path, ink: Color) {
        val unit = size.minDimension / SIDE
        withTransform({
            translate((size.width - SIDE * unit) / 2, (size.height - SIDE * unit) / 2)
            scale(unit, unit, Offset.Zero)
        }) { drawPath(outline, ink, style = line) }
    }

    private companion object {
        // `Icons.sliders` in its 24-unit viewport: lines at 8 and 16 from 3 to 21, knobs of 2.5 at 15 and 9.
        const val SIDE = 24f
        const val END = 3f
        const val TOP = 8f
        const val FOOT = 16f
        const val KNOB = 2.5f
        /** A quarter arc's control arm, as the set's knob is drawn. */
        const val ARM = 1.38071f
        const val LATE = 15f
        const val EARLY = 9f
        val line = Stroke(IconStyle.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
}
