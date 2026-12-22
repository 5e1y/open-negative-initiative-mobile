#!/usr/bin/env python3
"""The unit tests a change reaches, nearest first, one `Class.method` a line, for `scripts/gradle touched` (stdlib only).

  tests-touched.py [BASE] [--drawn N]

A change is every line that differs from BASE (else where the branch left claude/mobile-editor), work not committed
included. A declaration is reached when its body names one already reached; the tests that draw a screen cost a second
each, so the N nearest alone are kept (60), and what is left out is counted on the error output.
"""
import argparse
import re
import subprocess
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = "android/app/src/main/java"
DEBUG = "android/app/src/debug/java"
TEST = "android/app/src/test/java"
RES = "android/app/src/main/res"
TRUNK = "origin/claude/mobile-editor"

DECLARES = re.compile(
    r"^( {4})?(?:@[\w.:]+(?:\([^)]*\))?\s+)*"
    r"((?:(?:public|private|internal|protected|override|open|abstract|final|sealed|data|enum|value|inline|annotation|"
    r"suspend|operator|infix|tailrec|const|lateinit|external|companion|expect|actual)\s+)*)"
    r"(fun\s+interface|fun|val|var|class|object|interface|typealias)\b\s*(?:<[^>]*>\s*)?(?:[\w<>?,* ]+\.)?(\w+)?")
WORD = re.compile(r"[A-Za-z_]\w*")
QUIET = re.compile(r'"""(?:.|\n)*?"""|/\*(?:.|\n)*?\*/|//[^\n]*|"(?:\\.|[^"\\\n])*"')
HUNK = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@")
NAMED = re.compile(r'name="(\w+)"')
# A name this many declarations share says nothing alone: whoever writes it must name its owner too.
SHARED = 3
# A test that draws nothing, this many names away from the change, is about something else.
NEAR = 3


class Node:
    def __init__(self, file, name, owner, first, words):
        self.file, self.name, self.owner, self.first, self.words = file, name, owner, first, words
        self.last = first
        self.test = self.override = self.type = self.private = False


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], check=True, capture_output=True, text=True).stdout


def quiet(text):
    """The code without its comments and with the names a string lays in alone, line for line."""
    def keep(m):
        s = m.group(0)
        inside = " ".join(re.findall(r"\$\{?([^}\"]+)", s)) if s.startswith('"') else ""
        return inside.replace("\n", " ") + "\n" * s.count("\n")
    return QUIET.sub(keep, text)


def parse(path):
    """The file's declarations: those at its margin and those one step inside, each with the words of its lines."""
    lines = quiet(path.read_text(encoding="utf-8")).split("\n")
    file, nodes, top, node, marks = str(path.relative_to(ROOT)), [], None, None, []
    for at, line in enumerate(lines, 1):
        if line.startswith(("import ", "package ")):
            continue
        found = DECLARES.match(line)
        inside = bool(found and found.group(1))
        if found and (not inside or (top and top.type)):
            node = Node(file, found.group(4) or "Companion", top if inside else None, at - len(marks), set())
            node.type = found.group(3) in ("class", "object", "interface", "fun interface")
            node.override = "override" in found.group(2)
            node.private = "private" in found.group(2)
            node.test = any("@Test" in m for m in marks) or "@Test" in line
            for m in marks:
                node.words.update(WORD.findall(m))
            nodes.append(node)
            if not inside:
                top = node
        elif re.match(r"^\S", line) and not line.startswith(("@", ")", "}", "{")):
            node = None
        marks = marks + [line] if re.match(r"^\s*@", line) and not found else []
        # A class's own lines after a member are the class's.
        if node and node.owner and re.match(r"^ {4}(init|constructor)\b", line):
            node = node.owner
        if node:
            node.words.update(WORD.findall(line))
            node.last = at
    return nodes


def changes(base):
    """Each changed file and its changed lines as they now stand; a file git does not hold yet is changed whole."""
    out, file = defaultdict(set), None
    for line in git("diff", "-U0", "--no-ext-diff", "--no-renames", base, "--", "android").splitlines():
        if line.startswith("+++ "):
            file = line[6:] if line != "+++ /dev/null" else None
            if file:
                out[file]
        elif file and (m := HUNK.match(line)):
            first, count = int(m.group(1)), int(m.group(2) or 1)
            out[file].update(range(first, first + max(count, 1)))
    for file in git("ls-files", "--others", "--exclude-standard", "--", "android").splitlines():
        out[file].update(range(1, 100_000))
    return out


def seeds(changed, nodes):
    by_file = defaultdict(list)
    for n in nodes:
        by_file[n.file].append(n)
    reached, words = set(), set()
    for file, lines in changed.items():
        for n in by_file.get(file, ()):
            if any(n.first <= at <= n.last for at in lines):
                reached.add(n)
        if file.startswith(RES + "/values") and (ROOT / file).exists():
            text = (ROOT / file).read_text(encoding="utf-8").split("\n")
            words.update(w for at in lines if at <= len(text) for w in NAMED.findall(text[at - 1]))
        elif file.startswith(RES):
            words.add(Path(file).stem)
    # A word or a picture of the resources reaches whoever names it.
    return reached | {n for n in nodes if n.words & words}


def spread(reached, nodes):
    """Every declaration reached and how many steps from the change it stands."""
    users, count = defaultdict(set), defaultdict(int)
    for n in nodes:
        count[n.name] += 1
        for w in n.words:
            users[w].add(n)
    steps, front = dict.fromkeys(reached, 0), list(reached)
    while front:
        n, after = front.pop(0), []
        for user in users[n.name]:
            within = user.file == n.file
            if n.private and not within:
                continue
            if n.owner and not within and count[n.name] > SHARED and n.owner.name not in user.words | (user.owner.words if user.owner else set()):
                continue
            after.append(user)
        # What a system or a parent calls is reached through its class.
        if n.owner and (n.override or n.name == "Companion"):
            after.append(n.owner)
        for user in after:
            if user not in steps:
                steps[user] = steps[n] + 1
                front.append(user)
    return steps


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("base", nargs="?")
    args.add_argument("--drawn", type=int, default=60)
    a = args.parse_args()
    base = a.base or git("merge-base", TRUNK, "HEAD").strip()
    files = [p for d in (MAIN, DEBUG, TEST) for p in sorted((ROOT / d).rglob("*.kt"))]
    texts = {str(p.relative_to(ROOT)): p.read_text(encoding="utf-8") for p in files}
    nodes = [n for p in files for n in parse(p)]
    changed = changes(base)
    steps = spread(seeds(changed, nodes), nodes)

    drawn_files = {f for f, t in texts.items() if f.startswith(TEST) and "aparazzi" in t}
    code = any(f.startswith((MAIN, DEBUG, TEST)) for f in changed)
    drawn, plain = [], []
    for n in nodes:
        if not n.test or not n.owner:
            continue
        # A test that reads the sources themselves guards every file.
        guards = code and 'File("src/main' in texts[n.file]
        if n not in steps and not guards:
            continue
        package = re.search(r"^package ([\w.]+)", texts[n.file], re.M).group(1)
        test = (steps.get(n, 0), f"{package}.{n.owner.name}.{n.name}")
        if n.file in drawn_files:
            drawn.append(test)
        elif test[0] <= NEAR or guards:
            plain.append(test)
    drawn.sort()
    kept = drawn[:a.drawn]
    print("\n".join(name for _, name in sorted(plain) + kept))
    left = f", {len(drawn) - len(kept)} farther screens left to the whole run" if len(drawn) > len(kept) else ""
    print(f"{len(changed)} files changed: {len(plain)} tests and {len(kept)} drawn screens{left}", file=sys.stderr)


if __name__ == "__main__":
    main()
