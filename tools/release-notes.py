#!/usr/bin/env python3
"""Prints the release notes for one build: the News item's title and summary from ui/News.kt.

Usage: tools/release-notes.py <versionCode> [News.kt]. Exits 1 when the build has no News item.
"""
import re
import sys

STR = r'"((?:[^"\\]|\\.)*)"'
ITEM = re.compile(r'NewsItem\(\s*(\d+)\s*,\s*' + STR + r'\s*,\s*' + STR + r'\s*,\s*' + STR)


def unescape(s: str) -> str:
    return re.sub(r'\\(.)', lambda m: {'n': '\n', 't': '\t'}.get(m.group(1), m.group(1)), s)


def main() -> int:
    code = sys.argv[1]
    path = sys.argv[2] if len(sys.argv) > 2 else 'app/src/main/kotlin/com/xenoorigin/xenion/ui/News.kt'
    with open(path, encoding='utf-8') as f:
        text = f.read()
    for m in ITEM.finditer(text):
        if m.group(1) == code:
            print(f"## {unescape(m.group(3))}\n\n{unescape(m.group(4))}")
            return 0
    print(f"No News item for build {code} in {path}", file=sys.stderr)
    return 1


if __name__ == '__main__':
    sys.exit(main())
