#!/usr/bin/env python3
"""Writes res/drawable/splash_mark.xml, the app's opening, from the desktop's own logo (stdlib only).

The Rust repository is read at $ONI_RS, else beside this one; --check fails once the two differ.
"""
import math
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RS = Path(os.environ.get("ONI_RS", ROOT.parent / "open-negative-initiative-rs"))
LOGO = RS / "assets/icons/oni-logo.svg"
OUT = ROOT / "android/app/src/main/res/drawable/splash_mark.xml"

# The system lays the icon on 288 dp and keeps the middle 192: the mark is drawn `MARK` across, its middle on theirs.
CANVAS, MARK = 288, 128
SIDE = 64
CENTRE = (35.3327, 32.9)
# Milliseconds: a dash after the last, a dash landing, the ring's wind, the disc's turn and when it begins.
STEP, LAND, WIND, TURN, TURN_AT = 26, 220, 600, 340, 240
WOUND = -90


def middle(path):
    n = [float(x) for x in re.findall(r"-?\d*\.?\d+", path)]
    xs, ys = n[0::2], n[1::2]
    return (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2


def clockwise(path):
    x, y = middle(path)
    return round(math.degrees(math.atan2(y - CENTRE[1], x - CENTRE[0])) + 90) % 360


def animator(name, start, end, ms, at, ease):
    return (
        f'                <objectAnimator android:propertyName="{name}" android:valueFrom="{start}" android:valueTo="{end}" android:valueType="floatType"\n'
        f'                    android:duration="{ms}" android:startOffset="{at}" android:interpolator="@android:interpolator/{ease}" />'
    )


def target(name, *animators):
    body = "\n".join(animators)
    return (
        f'    <target android:name="{name}">\n        <aapt:attr name="android:animation">\n            <set>\n{body}\n'
        "            </set>\n        </aapt:attr>\n    </target>"
    )


def drawn():
    ring, disc = re.findall(r'd="([^"]*)"', LOGO.read_text())[:2]
    dashes = sorted((p.strip() + "Z" for p in ring.split("Z") if p.strip()), key=clockwise)
    if len(dashes) != 12:
        sys.exit(f"the logo's ring holds {len(dashes)} dashes, not 12")
    k = MARK / SIDE
    left, top = CANVAS / 2 - CENTRE[0] * k, CANVAS / 2 - CENTRE[1] * k
    parts = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- The app's opening, written by scripts/splash-mark.py from the desktop's logo: its perforations wound on one after the",
        "     other, then its half disc turned up. The system plays it while the process starts, so it costs no wait. -->",
        '<animated-vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt">',
        '    <aapt:attr name="android:drawable">',
        f'        <vector android:width="{CANVAS}dp" android:height="{CANVAS}dp" android:viewportWidth="{CANVAS}" android:viewportHeight="{CANVAS}">',
        f'            <group android:translateX="{left:.4f}" android:translateY="{top:.4f}" android:scaleX="{k:g}" android:scaleY="{k:g}">',
        f'                <group android:name="ring" android:pivotX="{CENTRE[0]}" android:pivotY="{CENTRE[1]}" android:rotation="{WOUND}">',
    ]
    for i, d in enumerate(dashes):
        x, y = middle(d)
        parts += [
            f'                    <group android:name="dash{i}" android:pivotX="{x:.3f}" android:pivotY="{y:.3f}" android:scaleX="0" android:scaleY="0">',
            f'                        <path android:fillColor="#FFFFFFFF" android:pathData="{d}" />',
            "                    </group>",
        ]
    parts += [
        "                </group>",
        f'                <group android:name="disc" android:pivotX="{CENTRE[0]}" android:pivotY="{CENTRE[1]}" android:scaleX="0">',
        f'                    <path android:fillColor="#FFFFFFFF" android:pathData="{disc}" />',
        "                </group>",
        "            </group>",
        "        </vector>",
        "    </aapt:attr>",
        target("ring", animator("rotation", WOUND, 0, WIND, 0, "decelerate_cubic")),
    ]
    for i in range(12):
        parts.append(target(f"dash{i}", *(animator(a, 0, 1, LAND, i * STEP, "overshoot") for a in ("scaleX", "scaleY"))))
    parts += [target("disc", animator("scaleX", 0, 1, TURN, TURN_AT, "decelerate_cubic")), "</animated-vector>", ""]
    return "\n".join(parts)


if __name__ == "__main__":
    text = drawn()
    if "--check" in sys.argv:
        if OUT.read_text() != text:
            sys.exit(f"{OUT.relative_to(ROOT)} is not what the logo gives: run scripts/splash-mark.py")
    else:
        OUT.write_text(text)
