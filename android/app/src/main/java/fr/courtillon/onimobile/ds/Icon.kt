package fr.courtillon.onimobile.ds

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

/** A glyph tinted by an ink, square at the size it is given; its words are its owner's. */
@Composable
fun Icon(glyph: ImageVector, modifier: Modifier = Modifier, ink: Color = DS.Ink.secondary) {
    Image(rememberVectorPainter(glyph), null, modifier, colorFilter = ColorFilter.tint(ink))
}

/** The studio's glyphs (`assets/icons`), their strokes and caps as drawn there. */
object Icons {
    val undo = trinil(24f, 1.5f, "M2.25 8.24995V15.75M2.25 15.75H9.75M2.25 15.75L6 12C12.75 5.24999 20.0996 8.3985 21.75 15")
    val redo = trinil(24f, 1.5f, "M21.75 8.24995V15.75M21.75 15.75H14.25M21.75 15.75L18 12C11.25 5.24999 3.90036 8.3985 2.25 15")
    // `chevron-right.svg` draws one unit at any size: its share of a 16-point glyph.
    val chevronRight = trinil(22f, 1.375f, "M6.1487 20.75L15.7926 11.1061C15.8513 11.0475 15.8513 10.9525 15.7926 10.8939L6.1487 1.25")
    /** `chevron-right.svg` mirrored, which the set lacks. */
    val chevronLeft = trinil(22f, 1.375f, "M15.8513 20.75L6.2074 11.1061C6.1487 11.0475 6.1487 10.9525 6.2074 10.8939L15.8513 1.25")
    val rotate = trinil(
        24f, 1.5f,
        "M5.25 7.50006L9.12868 3.62138C9.12868 3.62138 10.448 2.24976 12 2.24976C13.552 2.24976 14.8713 3.62138 14.8713 3.62138" +
            "L18.75 7.50006M18.75 7.50006V3.75006M18.75 7.50006H15M10.9393 21.4394L6.31066 16.8107C5.72487 16.2249 5.72487 15.2752" +
            " 6.31066 14.6894L10.9393 10.0607C11.5251 9.47493 12.4749 9.47494 13.0607 10.0607L17.6893 14.6894C18.2751 15.2752" +
            " 18.2751 16.2249 17.6893 16.8107L13.0607 21.4394C12.4749 22.0252 11.5251 22.0252 10.9393 21.4394Z",
    )
    val mirror = trinil(
        24f, 1.5f,
        "M12 2.25V3.75M12 6.75V8.25M12 21.75V20.25M12 17.25V15.75M12 12.75V11.25M21.75 15.75L15.75 8.25V15.75H21.75Z" +
            "M8.25 8.25V15.75H2.25L8.25 8.25Z",
    )
    val warning = trinil(
        24f, 1.5f,
        "M12 16.5V17.25M12 13.5V9M10.678 3.94661L2.65935 18.787C2.11934 19.7864 2.84306 21 3.97903 21H19.9887" +
            "C21.1237 21 21.8475 19.7882 21.3094 18.7889L13.3184 3.94852C12.7525 2.89758 11.2455 2.89649 10.678 3.94661Z",
    )

    /** The bar's BACK, and EXPORT's glyph. */
    val arrowLeft = trinil(24f, 1.5f, "M2.25 12L9 18.75M2.25 12L9 5.25M2.25 12H21.75")
    val share = trinil(
        24f, 1.5f,
        "M8.25 11.25H5.25C4.42157 11.25 3.75 11.9216 3.75 12.75V20.25C3.75 21.0784 4.42157 21.75 5.25 21.75H18.75" +
            "C19.5784 21.75 20.25 21.0784 20.25 20.25V12.75C20.25 11.9216 19.5784 11.25 18.75 11.25H15.75M12 15.75V2.25" +
            "M12 2.25L7.5 6.75M12 2.25L16.5 6.75",
    )
    /** An export's key: down into the tray, where Share goes up out of it. */
    val exportTo = trinil(
        24f, 1.5f,
        // The tray open above and the arrow free of it: no stroke closes off a piece of the key it sits on.
        "M3.75 15V19.5C3.75 20.3284 4.42157 21 5.25 21H18.75C19.5784 21 20.25 20.3284 20.25 19.5V15" +
            "M12 3V15M12 15L7.5 10.5M12 15L16.5 10.5",
    )
    /** A folder, the exports' chip. */
    val folder = trinil(
        24f, 1.5f,
        "M2.25 6V18C2.25 18.8284 2.92157 19.5 3.75 19.5H20.25C21.0784 19.5 21.75 18.8284 21.75 18V9C21.75 8.17157 21.0784 7.5 20.25 7.5" +
            "H12L9.75 4.5H3.75C2.92157 4.5 2.25 5.17157 2.25 6Z",
    )
    /** A note's information. */
    val info = trinil(
        24f, 1.5f,
        "M12 21.75C17.3848 21.75 21.75 17.3848 21.75 12C21.75 6.61522 17.3848 2.25 12 2.25C6.61522 2.25 2.25 6.61522 2.25 12" +
            "C2.25 17.3848 6.61522 21.75 12 21.75ZM12 11.25V16.5M12 7.5V7.51",
    )
    /** A slider's `−` and `+`, and a done step's check. */
    val plus = trinil(24f, 1.5f, "M12 3V12M12 12H3M12 12H21M12 12V21")
    val minus = trinil(24f, 1.5f, "M3 12H21")
    val sliders = trinil(
        24f,
        1.5f,
        "M17.25 6.75H21.75M17.25 6.75C17.25 7.99264 16.2426 9 15 9C13.7574 9 12.75 7.99264 12.75 6.75M17.25 6.75C17.25 5.50736 16.2426 4.5 15 4.5C13.7574 4.5 12.75 5.50736 12.75 6.75M12.75 6.75H2.25M11.25 17.25H21.75M11.25 17.25C11.25 18.4926 10.2426 19.5 9 19.5C7.75736 19.5 6.75 18.4926 6.75 17.25M11.25 17.25C11.25 16.0074 10.2426 15 9 15C7.75736 15 6.75 16.0074 6.75 17.25M6.75 17.25H2.25",
    )
    val cross = trinil(24f, 1.5f, "M21 3L12 12M12 12L3 21M12 12L3 3M12 12L21 21")
    val check = trinil(24f, 1.5f, "M21.75 5.25L9.10607 17.8939C9.04749 17.9525 8.95251 17.9525 8.89393 17.8939L2.25 11.25")

    private fun trinil(side: Float, stroke: Float, path: String): ImageVector =
        ImageVector.Builder(defaultWidth = side.dp, defaultHeight = side.dp, viewportWidth = side, viewportHeight = side)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
