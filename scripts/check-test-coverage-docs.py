#!/usr/bin/env python3
"""
Test coverage docs gate.

Every JUnit test method under the test source root must be listed in a markdown file under
test-coverage/ as `ClassName#methodName` (nested classes: `Outer.Inner#methodName`), and every
id listed there must match an existing test. Exits 1 on any mismatch.

Usage: scripts/check-test-coverage-docs.py [--tests DIR] [--docs DIR]
"""

import argparse
import pathlib
import re
import sys

TEST_ANNOTATIONS = ("Test", "ParameterizedTest", "RepeatedTest", "TestFactory", "TestTemplate")
ANNOTATION_RE = re.compile(r"@(?:org\.junit\.jupiter\.api\.|org\.junit\.jupiter\.params\.)?(" + "|".join(TEST_ANNOTATIONS) + r")\b")
CLASS_RE = re.compile(r"\b(?:class|record|interface|enum)\s+([A-Za-z_][A-Za-z0-9_]*)")
METHOD_RE = re.compile(r"([A-Za-z_][A-Za-z0-9_]*)\s*\(")
DOC_ID_RE = re.compile(r"`([A-Za-z_][A-Za-z0-9_.]*#[A-Za-z_][A-Za-z0-9_]*)`")
STRING_RE = re.compile(r'"""(?:.|\n)*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])\'')
BLOCK_COMMENT_RE = re.compile(r"/\*(?:.|\n)*?\*/")
LINE_COMMENT_RE = re.compile(r"//[^\n]*")
MODIFIERS = {"public", "protected", "private", "static", "final", "void", "synchronized", "default", "abstract"}


def strip_noise(source: str) -> str:
    """Blank out comments and string literals but keep newlines, so braces inside them are ignored."""
    def blank(match: re.Match) -> str:
        return re.sub(r"[^\n]", " ", match.group(0))

    source = BLOCK_COMMENT_RE.sub(blank, source)
    source = STRING_RE.sub(blank, source)
    source = LINE_COMMENT_RE.sub(blank, source)
    return source


def tests_in_file(path: pathlib.Path) -> set[str]:
    code = strip_noise(path.read_text(encoding="utf-8"))
    found: set[str] = set()
    class_stack: list[tuple[str, int]] = []  # (class name, brace depth of its body)
    depth = 0
    pending_class: str | None = None
    pending_test = False

    for line in code.splitlines():
        if ANNOTATION_RE.search(line):
            pending_test = True
        class_match = CLASS_RE.search(line)
        if class_match:
            pending_class = class_match.group(1)

        if pending_test and not ANNOTATION_RE.search(line):
            # Find the method name on the first non-annotation line after the annotation.
            stripped = re.sub(r"@[A-Za-z_][A-Za-z0-9_.]*(\([^)]*\))?", " ", line)
            for name in METHOD_RE.findall(stripped):
                if name not in MODIFIERS and class_stack:
                    owner = ".".join(c for c, _ in class_stack)
                    found.add(f"{owner}#{name}")
                    pending_test = False
                    break
        elif pending_test:
            # Annotation and method on the same line.
            rest = ANNOTATION_RE.split(line)[-1]
            rest = re.sub(r"@[A-Za-z_][A-Za-z0-9_.]*(\([^)]*\))?", " ", rest)
            for name in METHOD_RE.findall(rest):
                if name not in MODIFIERS and class_stack:
                    owner = ".".join(c for c, _ in class_stack)
                    found.add(f"{owner}#{name}")
                    pending_test = False
                    break

        for ch in line:
            if ch == "{":
                depth += 1
                if pending_class is not None:
                    class_stack.append((pending_class, depth))
                    pending_class = None
            elif ch == "}":
                if class_stack and class_stack[-1][1] == depth:
                    class_stack.pop()
                depth -= 1
    return found


def collect_tests(test_root: pathlib.Path) -> set[str]:
    tests: set[str] = set()
    for path in sorted(test_root.rglob("*.java")):
        tests |= tests_in_file(path)
    return tests


def collect_doc_ids(docs_root: pathlib.Path) -> dict[str, list[str]]:
    ids: dict[str, list[str]] = {}
    for path in sorted(docs_root.glob("*.md")):
        if path.name == "README.md":
            continue
        for test_id in DOC_ID_RE.findall(path.read_text(encoding="utf-8")):
            ids.setdefault(test_id, []).append(path.name)
    return ids


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--tests", default="backend/src/test/java")
    parser.add_argument("--docs", default="test-coverage")
    args = parser.parse_args()

    tests = collect_tests(pathlib.Path(args.tests))
    documented = collect_doc_ids(pathlib.Path(args.docs))

    missing = sorted(tests - documented.keys())
    stale = sorted(documented.keys() - tests)
    duplicated = sorted(t for t, files in documented.items() if len(files) > 1)

    for test_id in missing:
        print(f"MISSING  {test_id} is a test but is not described in {args.docs}/")
    for test_id in stale:
        print(f"STALE    {test_id} is described in {', '.join(documented[test_id])} but no such test exists")
    for test_id in duplicated:
        print(f"DUPLICATE {test_id} is described in more than one file: {', '.join(documented[test_id])}")

    if missing or stale or duplicated:
        print(f"test-coverage docs: {len(missing)} missing, {len(stale)} stale, {len(duplicated)} duplicated")
        return 1
    print(f"test-coverage docs: OK ({len(tests)} tests described)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
