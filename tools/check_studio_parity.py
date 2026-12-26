#!/usr/bin/env python3
# =============================================================================
# SYNWAVE - tools/check_studio_parity.py
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
# GPL-3.0-or-later - see LICENSE
# =============================================================================
"""Parity of the phone application with SYNWAVE-STUDIO: every area, route and reading of Studio is in the application or
is listed with a reason (tools/studio_parity.json), and every route of the application that Studio does not use has a
reason too.

    python3 tools/check_studio_parity.py PATH_TO_SYNWAVE_STUDIO

The list tells apart what does not belong on a phone ("left_out") from what does and is not done yet ("pending").
It reads the sources, builds nothing and needs no package. Something new in Studio makes it fail until the application
has it or the list says why not."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "tools" / "studio_parity.json"
SOURCES = "app/src/main/java"
PAGES = SOURCES + "/es/electrohobby3d/synwave/MoreScreens.kt"
ABSENT = ("left_out", "pending")


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8").replace("\r\n", "\n")


def without_comments(text: str) -> str:
    """The text without // and /* */ comments; what is inside quotes stays."""
    pattern = re.compile(r'"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'|`(?:\\.|[^`\\])*`|//[^\n]*|/\*.*?\*/', re.S)
    return pattern.sub(lambda m: " " if m.group(0).startswith("/") else m.group(0), text)


def studio_route(literal: str) -> str:
    """A path of the API with every variable part as {} and without its query."""
    return re.sub(r"\$\{[^{}]*\}", "{}", literal).split("?")[0]


def studio_routes(studio: Path) -> set:
    found = set()
    for source in sorted((studio / "src" / "api").glob("*.ts")):
        if ".test." in source.name:
            continue
        text = without_comments(read(source))
        for literal in re.findall(r'"(/api/[^"\n]*)"|`(?:\$\{this\.base\}|\$\{base\})?(/api/[^`]*)`', text):
            path = studio_route(literal[0] or literal[1])
            if not path.endswith("/"):
                found.add(path)
        if "/ws`" in text:
            found.add("/ws")
    return found


def app_routes(code: str) -> set:
    """The paths written in Kotlin strings, with their constants put in and every variable part as {}."""
    constants = dict(re.findall(r'const val (\w+) = "(/api/[^"$]*)"', code))
    code = re.sub(r"\$\{[^{}]*\}", "{}", code)
    found = set()
    for literal in re.findall(r'"((?:/api/|\$[A-Z])[^"\n]*)"', code):
        path = re.sub(r"\$([A-Z][A-Z0-9_]*)", lambda m: constants.get(m.group(1), m.group(0)), literal)
        path = re.sub(r"\$\w+", "{}", path).split("?")[0]
        if path.startswith("/api/") and not path.endswith("/"):
            found.add(path)
    return found


def app_code(files=None) -> str:
    base = ROOT / SOURCES
    paths = sorted(base.rglob("*.kt")) if files is None else [base / "es" / "electrohobby3d" / "synwave" / name for name in files]
    return "\n".join(without_comments(read(p)) for p in paths)


def studio_types(text: str) -> dict:
    """The object types of src/api/types.ts, each with the paths of its fields: {"Name": ["a", "a.b", ...]}."""
    text = without_comments(text)
    types = {}
    for start in re.finditer(r"export (?:interface (\w+)(?:<\w+>)?(?:\s+extends [\w, <>]+)?|type (\w+)\s*=)\s*\{", text):
        name = start.group(1) or start.group(2)
        fields, stack, pending, depth, at = [], [], None, 1, start.end()
        token = re.compile(r'"(?:\\.|[^"\\])*"|(\w+)\??\s*:|\{|\}')
        while depth > 0:
            match = token.search(text, at)
            if match is None:
                raise ValueError(f"unclosed type {name}")
            at = match.end()
            if match.group(1):
                pending = match.group(1)
                fields.append(".".join([s for s in stack if s] + [pending]))
            elif match.group(0) == "{":
                stack.append(pending)
                pending = None
                depth += 1
            elif match.group(0) == "}":
                depth -= 1
                pending = None
                if stack and depth > 0:
                    stack.pop()
        types[name] = list(dict.fromkeys(fields))
    return types


def list_of(text: str, name: str) -> list:
    """The words of `export const NAME = [...]`."""
    found = re.search(r"export const %s\b[^=]*=\s*\[(.*?)\]" % name, without_comments(text), re.S)
    return re.findall(r'"([^"]*)"', found.group(1)) if found else []


def reason_missing(entry) -> bool:
    return not isinstance(entry, str) or len(entry.strip()) < 10


def absent(manifest: dict, section: str, problems: list) -> dict:
    """What `section` lists as left out or as pending, with the reasons."""
    listed = {}
    for kind in ABSENT:
        for key, why in manifest.get(f"{section}_{kind}", {}).items():
            if reason_missing(why):
                problems.append(f"{section}_{kind}: {key} has no reason")
            if key in listed:
                problems.append(f"{section}: {key} is both left out and pending")
            listed[key] = why
    return listed


def check_areas(studio: Path, manifest: dict, problems: list, notes: list) -> int:
    areas = list_of(read(studio / "src" / "i18n.ts"), "AREAS")
    if not areas:
        problems.append("AREAS not found in src/i18n.ts of Studio")
    pages = re.search(r"enum class Page \{([^}]*)\}", read(ROOT / PAGES))
    pages = {p.strip() for p in pages.group(1).split(",") if p.strip()} if pages else set()
    shown, left = manifest.get("areas", {}), absent(manifest, "areas", problems)
    for area in areas:
        if area in shown:
            if shown[area] not in pages:
                problems.append(f"area {area}: the application has no page {shown[area]}")
        elif area not in left:
            problems.append(f"area {area} of Studio: neither a page of the application nor listed with a reason")
    notes += [f"area {a} is not in Studio" for a in list(shown) + list(left) if a not in areas]
    return len(areas)


def check_routes(studio: Path, manifest: dict, problems: list, notes: list) -> int:
    code = app_code()
    theirs, ours = studio_routes(studio), app_routes(code)
    if not theirs:
        problems.append("no route found in src/api of Studio")
    # A route the application puts together: it counts only while the piece it is built from is still in the code.
    for path, piece in manifest.get("routes_built", {}).items():
        if piece in code:
            ours.add(path)
        else:
            problems.append(f"routes_built: {path} is no longer built from {piece}")
    left = absent(manifest, "routes", problems)
    for path in sorted(theirs):
        if path in ours:
            if path in left:
                problems.append(f"route {path}: the application uses it, take it out of the list")
        elif path not in left:
            problems.append(f"route {path} of Studio: neither used by the application nor listed with a reason")
    notes += [f"route {p} is not in Studio" for p in left if p not in theirs]
    alone = manifest.get("app_routes_alone", {})
    for path in sorted(ours - theirs):
        if reason_missing(alone.get(path)):
            problems.append(f"route {path} of the application: Studio does not use it and there is no reason")
    notes += [f"route {p} is now used by Studio too" for p in alone if p in theirs]
    return len(theirs)


def check_types(studio: Path, manifest: dict, problems: list, notes: list) -> int:
    types_text = read(studio / "src" / "api" / "types.ts")
    types = studio_types(types_text)
    read_by_app, whole = manifest.get("types", {}), absent(manifest, "types", problems)
    total = 0
    for name, fields in sorted(types.items()):
        if name in whole:
            continue
        rule = read_by_app.get(name)
        if rule is None:
            problems.append(f"type {name} of Studio: neither read by the application nor listed with a reason")
            continue
        code = app_code(rule.get("in", []))
        out = absent(rule, "fields", problems)
        for field in fields:
            total += 1
            parts = field.split(".")
            if any(".".join(parts[:i]) in out for i in range(1, len(parts) + 1)):
                continue
            if f'"{parts[-1]}"' not in code:
                problems.append(f"{name}.{field} of Studio: the application does not read it and it is not listed")
        notes += [f"{name}.{k} is not in Studio" for k in out if k not in fields]
    notes += [f"type {n} is not in Studio" for n in list(read_by_app) + list(whole) if n not in types]
    # lists of words: the application says each one
    for name, files in manifest.get("words", {}).items():
        words = list_of(types_text, name)
        if not words:
            notes.append(f"list {name} is not in Studio")
        code = app_code(files)
        problems += [f"{name}: the application does not know {w}" for w in words if f'"{w}"' not in code]
    return total


def check(studio: Path, manifest: dict) -> tuple:
    """(problems, notes, counts). A problem fails; a note is something of the list that Studio does not have."""
    problems, notes = [], []
    counts = {
        "areas": check_areas(studio, manifest, problems, notes),
        "routes": check_routes(studio, manifest, problems, notes),
        "fields": check_types(studio, manifest, problems, notes),
    }
    pending = len(manifest.get("areas_pending", {})) + len(manifest.get("routes_pending", {})) + len(manifest.get("types_pending", {}))
    pending += sum(len(rule.get("fields_pending", {})) for rule in manifest.get("types", {}).values())
    counts["pending"] = pending
    return problems, notes, counts


def main(argv: list) -> int:
    if len(argv) != 2:
        sys.exit(__doc__)
    problems, notes, counts = check(Path(argv[1]), json.loads(read(MANIFEST)))
    for note in notes:
        print("note:", note)
    for problem in problems:
        print("PARITY:", problem)
    print(f"PARITY={'FAIL' if problems else 'PASS'} " + " ".join(f"{k}={v}" for k, v in counts.items()))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
