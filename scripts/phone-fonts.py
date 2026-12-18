#!/usr/bin/env python3
"""Writes the phone's faces from the desktop's: plain proportional digits by default, and under tnum the same plain
digits each centred in one advance, so a value keeps its width without a slashed zero, a footed one or a wide space."""

import os
import sys
from pathlib import Path

from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

HERE = Path(__file__).resolve().parent.parent
RS = Path(os.environ.get("ONI_RS", HERE.parent / "open-negative-initiative-rs"))
SOURCE = RS / "assets" / "fonts"
TARGET = HERE / "android" / "app" / "src" / "main" / "res" / "font"
DIGITS = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"]
FACES = {
    "ONISans-Regular.ttf": "oni_sans_regular.ttf",
    "ONISans-Medium.ttf": "oni_sans_medium.ttf",
    "ONISans-SemiBold.ttf": "oni_sans_semibold.ttf",
    "ONISans-Bold.ttf": "oni_sans_bold.ttf",
    "ZalandoSans_Expanded-Black.ttf": "oni_sans_expanded_black.ttf",
}
# A modified Zalando Sans may not carry its reserved name (OFL 1.1); its copyright and licence stay as they are.
DISPLAY = {1: "ONI Sans Expanded Black", 3: "1.800;ONI;ONISansExpanded-Black", 4: "ONI Sans Expanded Black",
           6: "ONISansExpanded-Black", 16: "ONI Sans Expanded", 17: "Black", 25: "ONISansExpanded"}
KEPT = {0, 13}


def tabular(font: TTFont) -> int:
    """Adds zero.tp to nine.tp, each plain digit centred in the widest one's advance, and returns that advance."""
    glyf, hmtx = font["glyf"], font["hmtx"]
    width = max(hmtx[d][0] for d in DIGITS)
    order = font.getGlyphOrder()
    for d in DIGITS:
        name = f"{d}.tp"
        if name in glyf:
            raise SystemExit(f"{name} is already in the face")
        advance, lsb = hmtx[d]
        dx = round((width - advance) / 2)
        pen = TTGlyphPen(font.getGlyphSet())
        pen.addComponent(d, (1, 0, 0, 1, dx, 0))
        glyph = pen.glyph()
        order.append(name)
        glyf[name] = glyph
        glyph.recalcBounds(glyf)
        hmtx[name] = (width, glyph.xMin if glyph.numberOfContours else lsb + dx)
        if "vmtx" in font:
            font["vmtx"][name] = font["vmtx"][d]
    font.setGlyphOrder(order)
    font["maxp"].recalc(font)
    return width


def plain(font: TTFont) -> None:
    """Points every map's digits at the plain proportional glyphs."""
    for table in font["cmap"].tables:
        for code, digit in zip(range(0x30, 0x3A), DIGITS):
            if code in table.cmap:
                table.cmap[code] = digit


def features(font: TTFont) -> None:
    """tnum lays plain and .tf digits as .tp and leaves the space a word's; pnum lays .tp and .tf as plain digits."""
    gsub = font["GSUB"].table
    lookups = {r.FeatureTag: r.Feature.LookupListIndex for r in gsub.FeatureList.FeatureRecord}
    for tag, mapping in (
        ("tnum", {**{d: f"{d}.tp" for d in DIGITS}, **{f"{d}.tf": f"{d}.tp" for d in DIGITS}}),
        ("pnum", {**{f"{d}.tf": d for d in DIGITS}, **{f"{d}.tp": d for d in DIGITS}}),
    ):
        if len(lookups.get(tag, [])) != 1:
            raise SystemExit(f"{tag}: one lookup expected, found {lookups.get(tag)}")
        lookup = gsub.LookupList.Lookup[lookups[tag][0]]
        if lookup.LookupType != 1 or len(lookup.SubTable) != 1:
            raise SystemExit(f"{tag}: a single substitution expected")
        lookup.SubTable[0].mapping = mapping


def rename(font: TTFont, display: bool) -> None:
    """Names a display face ONI Sans Expanded and clears the reserved name from the faces' other records."""
    for record in font["name"].names:
        if display and record.nameID in DISPLAY:
            record.string = DISPLAY[record.nameID]
        elif record.nameID not in KEPT:
            text = record.toUnicode()
            if "Zalando" in text:
                record.string = text.replace("Zalando Sans", "ONI Sans").replace("ZalandoSans", "ONISans")


def whole(path: Path) -> None:
    """Every table of the face written reads back whole, each glyph with its metrics, or the build stops."""
    font = TTFont(path)
    for tag in font.keys():
        if tag != "GlyphOrder":
            font[tag]
    glyphs = len(font.getGlyphOrder())
    for table in ("hmtx", "vmtx"):
        if table in font and len(font[table].metrics) != glyphs:
            raise SystemExit(f"{path.name}: {table} holds {len(font[table].metrics)} glyphs of {glyphs}")
    widths = {font["hmtx"][f"{d}.tp"][0] for d in DIGITS}
    if len(widths) != 1 or font.getBestCmap()[0x30] != "zero":
        raise SystemExit(f"{path.name}: its figures did not land")


def main() -> None:
    if not SOURCE.is_dir():
        sys.exit(f"no fonts at {SOURCE}: set ONI_RS to the Rust repository")
    for name, out in FACES.items():
        font = TTFont(SOURCE / name)
        width = tabular(font)
        plain(font)
        features(font)
        rename(font, display=name.startswith("Zalando"))
        target = TARGET / out
        font.save(target)
        whole(target)
        print(f"{out}: tabular figures {width} units wide")
    stale = TARGET / "zalando_sans_expanded_black.ttf"
    if stale.exists():
        stale.unlink()


if __name__ == "__main__":
    main()
