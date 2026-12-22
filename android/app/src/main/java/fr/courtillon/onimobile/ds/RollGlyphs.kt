package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.vector.ImageVector

/** A card with its cut corner and contacts: a roll whose card was taken out. */
private val cardOutGlyph = Icons.trinil(
    24f, 1.5f,
    "M6.75 2.25H14.25L18.75 6.75V20.25C18.75 21.0784 18.0784 21.75 17.25 21.75H6.75C5.92157 21.75 5.25 21.0784 5.25 20.25" +
        "V3.75C5.25 2.92157 5.92157 2.25 6.75 2.25ZM9 5.25V8.25M12 5.25V8.25",
)

private const val FOLDER =
    "M2.25 18.75V5.25C2.25 4.42157 2.92157 3.75 3.75 3.75H8.37868C8.7765 3.75 9.15804 3.90804 9.43934 4.18934L11.25 6" +
        "H20.25C21.0784 6 21.75 6.67157 21.75 7.5V18.75C21.75 19.5784 21.0784 20.25 20.25 20.25H3.75" +
        "C2.92157 20.25 2.25 19.5784 2.25 18.75Z"

private val folderGlyph = Icons.trinil(24f, 1.5f, FOLDER)

/** A folder asking where it is: a roll whose folder was moved. */
private val folderLostGlyph = Icons.trinil(
    24f, 1.5f,
    FOLDER + "M10.125 11.25C10.125 10.2145 10.9645 9.375 12 9.375C13.0355 9.375 13.875 10.2145 13.875 11.25" +
        "C13.875 12.5 12 12.5 12 14.25M12 16.5V17.25",
)

private val findGlyph = Icons.trinil(
    24f, 1.5f,
    "M17.25 10.5C17.25 14.2279 14.2279 17.25 10.5 17.25C6.77208 17.25 3.75 14.2279 3.75 10.5C3.75 6.77208 6.77208 3.75 10.5 3.75" +
        "C14.2279 3.75 17.25 6.77208 17.25 10.5ZM15.375 15.375L21 21",
)

private val againGlyph = Icons.trinil(24f, 1.5f, "M20.25 12A8.25 8.25 0 1 1 18.75 7.5M18.75 3.75V7.5H15")

private val takeOffGlyph = Icons.trinil(24f, 1.5f, "M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12ZM8.25 12H15.75")

/** Swatches fanned out: a pocket's own colours and paper. */
private val paletteGlyph = Icons.trinil(24f, 1.5f, TrinilPaths.COLOR_PALETTE)

/** A photo: its frame, the sun and the hills. */
private val galleryGlyph = Icons.trinil(
    24f, 1.5f,
    "M3.75 3.75H20.25C21.0784 3.75 21.75 4.42157 21.75 5.25V18.75C21.75 19.5784 21.0784 20.25 20.25 20.25H3.75C2.92157 20.25 2.25 19.5784 2.25 18.75" +
        "V5.25C2.25 4.42157 2.92157 3.75 3.75 3.75ZM2.25 16.5L8.25 10.5L15 17.25M13.125 15.375L16.5 12L21.75 17.25M14.25 7.875V7.866",
)

/** The home screen's glyphs for a roll: why it is out of reach, its own actions, and where photos come from; drawn in the studio's stroke. */
val Icons.cardOut: ImageVector get() = cardOutGlyph
val Icons.folderLost: ImageVector get() = folderLostGlyph
val Icons.folder: ImageVector get() = folderGlyph
val Icons.find: ImageVector get() = findGlyph
val Icons.again: ImageVector get() = againGlyph
val Icons.takeOff: ImageVector get() = takeOffGlyph
val Icons.palette: ImageVector get() = paletteGlyph
val Icons.gallery: ImageVector get() = galleryGlyph
