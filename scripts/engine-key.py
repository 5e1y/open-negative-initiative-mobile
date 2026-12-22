#!/usr/bin/env python3
"""The name of the engine the Rust repository would build for the phone: the same as long as nothing it is made of moved, so
a workflow takes back the one already built. Usage: engine-key.py PROFILE; ONI_RS names the Rust repository, else a sibling."""
import hashlib
import os
import re
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
RS = Path(os.environ.get("ONI_RS") or HERE.parent / "open-negative-initiative-rs")
# What every crate is built with; the vendored crates stand in for some of the lock's.
ALWAYS = ["Cargo.toml", "Cargo.lock", ".cargo", "vendor", "tools/uniffi-bindgen"]
# A crate's own manifest names its neighbours by path; the workspace's names the others.
PATH = re.compile(r'^([\w-]+) *= *\{[^}]*path *= *"([^"]+)"', re.M)
SHARED = re.compile(r"^([\w-]+)(?:\.workspace *= *true| *= *\{[^}]*workspace *= *true)", re.M)


def crates():
    """The folders of oni-mobile-ffi and of every crate of the workspace it is built on, its tests' own aside."""
    shared = {n: (RS / p).resolve() for n, p in PATH.findall((RS / "Cargo.toml").read_text(encoding="utf-8"))}
    found, front = set(), [(RS / "crates/oni-mobile-ffi").resolve()]
    while front:
        folder = front.pop()
        if folder in found:
            continue
        found.add(folder)
        manifest = re.sub(r"^\[(?:target\..*)?dev-dependencies.*?(?=^\[|\Z)", "", (folder / "Cargo.toml").read_text(encoding="utf-8"), flags=re.M | re.S)
        front += [(folder / p).resolve() for _, p in PATH.findall(manifest)]
        front += [shared[n] for n in SHARED.findall(manifest) if n in shared]
    return sorted(str(f.relative_to(RS.resolve())) for f in found)


def main():
    paths = ALWAYS + crates()
    if "--crates" in sys.argv:
        print("\n".join(paths))
        return
    tree = subprocess.run(["git", "-C", str(RS), "ls-tree", "HEAD", "--", *paths], check=True, capture_output=True, text=True).stdout
    if len(tree.splitlines()) != len(paths):
        sys.exit(f"engine-key.py: {RS} does not hold every one of {' '.join(paths)}")
    recipe = (HERE / "scripts/build-android-rust.sh").read_text(encoding="utf-8")
    print(hashlib.sha256((sys.argv[1] + tree + recipe).encode()).hexdigest()[:16])


if __name__ == "__main__":
    main()
