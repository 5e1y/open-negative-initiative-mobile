#!/usr/bin/env python3
"""Generates android/.../ds/OniPaths.kt from assets/icons, ONI's own glyphs on Trinil's grid, and holds them to its rules:
inside the live area, and two strokes at least two cells of the 16 grid apart from axis to axis (stdlib only)."""
import argparse
import math
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SVGS = ROOT / "assets/icons"
KT = ROOT / "android/app/src/main/java/fr/courtillon/onimobile/ds/OniPaths.kt"
# Drawn for a tool the app does not hold yet.
AHEAD = {"pick-white"}

CELL = 1.5
APART = 2 * CELL
LIVE = (1.5 * CELL, 14.5 * CELL)
SLACK = 0.05

SVG = re.compile(r'<path d="([^"]+)" stroke="black" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>')
TOKEN = re.compile(r"([A-Za-z])|(-?(?:\d+\.?\d*|\.\d+))")
TAKES = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "A": 7, "Z": 0}


def arc(p, r, turn, large, sweep, q):
    """Points along an SVG arc from p to q (the specification's F.6.5); no glyph turns its ellipse."""
    if turn:
        sys.exit("oni-icons.py: an arc's axes are turned")
    rx, ry = r
    dx, dy = (p[0] - q[0]) / 2, (p[1] - q[1]) / 2
    over = max(1.0, math.sqrt((dx / rx) ** 2 + (dy / ry) ** 2))
    rx, ry = rx * over, ry * over
    low = (rx * dy) ** 2 + (ry * dx) ** 2
    k = math.sqrt(max(0.0, ((rx * ry) ** 2 - low) / low)) * (-1 if large == sweep else 1)
    cx, cy = k * rx * dy / ry, -k * ry * dx / rx
    a = math.atan2((dy - cy) / ry, (dx - cx) / rx)
    span = math.atan2((-dy - cy) / ry, (-dx - cx) / rx) - a
    if sweep and span < 0:
        span += 2 * math.pi
    if not sweep and span > 0:
        span -= 2 * math.pi
    ox, oy = cx + (p[0] + q[0]) / 2, cy + (p[1] + q[1]) / 2
    return [(ox + rx * math.cos(a + span * i / 24), oy + ry * math.sin(a + span * i / 24)) for i in range(1, 25)]


def cubic(p, a, b, q):
    out = []
    for i in range(1, 17):
        t, u = i / 16, 1 - i / 16
        out.append(tuple(u**3 * p[k] + 3 * u * u * t * a[k] + 3 * u * t * t * b[k] + t**3 * q[k] for k in (0, 1)))
    return out


def strokes(d):
    """Each stroke of path data `d` as a polyline, and its straight lines."""
    tokens = [c or float(n) for c, n in TOKEN.findall(d)]
    lines, straight, i, cmd = [], [], 0, None
    x = y = 0.0
    bend = None
    while i < len(tokens):
        if isinstance(tokens[i], str):
            cmd, i = tokens[i], i + 1
        up, n = cmd.upper(), TAKES[cmd.upper()]
        v, i = tokens[i : i + n], i + n
        ox, oy = (x, y) if cmd.islower() else (0.0, 0.0)
        was, held = (x, y), None
        if up == "M":
            x, y = ox + v[0], oy + v[1]
            lines.append([(x, y)])
            cmd = "l" if cmd == "m" else "L"
        elif up in "LHVZ":
            x, y = lines[-1][0] if up == "Z" else (ox + v[0], oy + v[1]) if up == "L" else (ox + v[0], y) if up == "H" else (x, oy + v[0])
            lines[-1].append((x, y))
            straight.append((was, (x, y)))
        elif up == "A":
            x, y = ox + v[5], oy + v[6]
            lines[-1] += arc(was, v[:2], v[2], v[3], v[4], (x, y))
        else:
            first = (ox + v[0], oy + v[1]) if up == "C" else (2 * x - bend[0], 2 * y - bend[1]) if bend else was
            held = (ox + v[-4], oy + v[-3])
            x, y = ox + v[-2], oy + v[-1]
            lines[-1] += cubic(was, first, held, (x, y))
        bend = held
    return lines, straight


def near(p, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    long = dx * dx + dy * dy
    t = max(0.0, min(1.0, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / long)) if long else 0.0
    return math.hypot(p[0] - a[0] - t * dx, p[1] - a[1] - t * dy)


def crosses(a, b, c, d):
    side = lambda p, q, r: (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])
    return side(a, b, c) * side(a, b, d) < 0 and side(c, d, a) * side(c, d, b) < 0


def between(one, two):
    best = math.inf
    for a, b in zip(one, one[1:]):
        for c, d in zip(two, two[1:]):
            if crosses(a, b, c, d):
                return 0.0
            best = min(best, near(a, c, d), near(b, c, d), near(c, a, b), near(d, a, b))
    return best


def beside(one, two):
    """How far apart two straight lines run, where they are parallel and face each other; infinite otherwise."""
    (a, b), (c, d) = one, two
    long, other = math.dist(a, b), math.dist(c, d)
    if min(long, other) < 0.5:
        return math.inf
    ux, uy = (b[0] - a[0]) / long, (b[1] - a[1]) / long
    if abs(ux * (d[1] - c[1]) - uy * (d[0] - c[0])) > 0.05 * other:
        return math.inf
    along = sorted((p[0] - a[0]) * ux + (p[1] - a[1]) * uy for p in (c, d))
    off = abs((c[1] - a[1]) * ux - (c[0] - a[0]) * uy)
    return off if off > SLACK and min(long, along[1]) - max(0.0, along[0]) > 0.5 else math.inf


def faults(d):
    lines, straight = strokes(d)
    out = [f"leaves the live area at {x:.2f} {y:.2f}" for line in lines for x, y in line
           if not all(LIVE[0] - SLACK <= v <= LIVE[1] + SLACK for v in (x, y))][:1]
    # Strokes that touch are one shape, so only separate shapes, and lines running side by side, keep their distance.
    shapes = joined(lines)
    tight = [g for i, one in enumerate(shapes) for two in shapes[:i] for a in one for b in two if (g := between(a, b)) < APART - SLACK]
    tight += [g for i, a in enumerate(straight) for b in straight[:i] if (g := beside(a, b)) < APART - SLACK]
    return out + ([f"two strokes {min(tight):.2f} apart, under {APART:g}"] if tight else [])


def joined(lines):
    groups = []
    for line in lines:
        touching = [g for g in groups if any(between(line, other) <= SLACK for other in g)]
        groups = [g for g in groups if g not in touching] + [[line] + [s for g in touching for s in g]]
    return groups


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--check", action="store_true", help="exit 1 if OniPaths.kt differs from the drawings")
    args = ap.parse_args()
    # Twin: a drawing whose two lines stand one cell apart is refused.
    assert faults("M3 3H21M3 4.5H21") and not faults("M3 3H21M3 6H21")
    out, wrong = [], []
    for svg in sorted(SVGS.glob("*.svg")):
        found = SVG.findall(svg.read_text())
        if len(found) != 1:
            sys.exit(f"oni-icons.py: {svg.name} is not one stroked path")
        wrong += [f"{svg.name} {fault}" for fault in faults(found[0])]
        if svg.stem not in AHEAD:
            out.append(f'    const val {svg.stem.replace("-", "_").upper()} = "{found[0]}"')
    if wrong:
        sys.exit("oni-icons.py: " + "\noni-icons.py: ".join(wrong))
    text = "\n".join([
        "// Generated by scripts/oni-icons.py from assets/icons. Do not edit.",
        "package fr.courtillon.onimobile.ds",
        "",
        "/** ONI's own glyphs, drawn to Trinil's grid and stroke for the settings Trinil holds no icon of (`trinilAt`). */",
        "internal object OniPaths {",
        *out,
        "}",
        "",
    ])
    if args.check:
        if not KT.exists() or KT.read_text() != text:
            print(f"oni-icons.py: {KT.relative_to(ROOT)} is stale", file=sys.stderr)
            return 1
        return 0
    KT.write_text(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
