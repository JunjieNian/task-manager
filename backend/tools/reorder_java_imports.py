#!/usr/bin/env python3
"""
G.FMT.03: import 分组顺序（组间空行）：
  com.example → com.fasterxml → io → jakarta → lombok → org → net → java/javax
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

IMPORT_LINE = re.compile(r"^import\s+(static\s+)?(.+?);\s*$")


def group_key(line: str) -> tuple[int, str]:
    line = line.strip()
    m = IMPORT_LINE.match(line)
    if not m:
        return (999, line)
    is_static = bool(m.group(1))
    qual = m.group(2).strip()
    # static import: keep order by full string after grouping static first
    if is_static:
        return (0, line)

    if qual.startswith("com.example.lab1"):
        return (1, line)
    if qual.startswith("com.fasterxml."):
        return (2, line)
    if qual.startswith("io."):
        return (3, line)
    if qual.startswith("jakarta."):
        return (4, line)
    if qual.startswith("lombok."):
        return (5, line)
    if qual.startswith("org."):
        return (6, line)
    if qual.startswith("net."):
        return (7, line)
    if qual.startswith("java.") or qual.startswith("javax."):
        return (8, line)
    # 其余 com.*（若出现）排在 com.example 之后、com.fasterxml 之前单独一组
    if qual.startswith("com."):
        return (1, line)
    return (99, line)


def reorder_imports_block(lines: list[str]) -> list[str]:
    static_lines: list[str] = []
    normal_lines: list[str] = []
    for ln in lines:
        s = ln.strip()
        if s.startswith("import static "):
            static_lines.append(ln.rstrip())
        else:
            normal_lines.append(ln.rstrip())

    static_lines.sort(key=lambda x: x.strip())
    normal_lines.sort(key=lambda x: (group_key(x)[0], x.strip()))
    # 去重：同名 import 只保留一条（保留排序后的首次出现）
    seen: set[str] = set()
    deduped: list[str] = []
    for nl in normal_lines:
        key = nl.strip()
        if key in seen:
            continue
        seen.add(key)
        deduped.append(nl)
    normal_lines = deduped

    out: list[str] = []
    if static_lines:
        out.extend(static_lines)
        out.append("")

    current_g: int | None = None
    for nl in normal_lines:
        g = group_key(nl)[0]
        if current_g is not None and g != current_g and g != 99 and current_g != 99:
            out.append("")
        out.append(nl)
        current_g = g
    return out


def process_file(path: Path) -> bool:
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines(keepends=True)
    pkg_idx = None
    for i, ln in enumerate(lines):
        if ln.startswith("package "):
            pkg_idx = i
            break
    if pkg_idx is None:
        return False

    imp_start = None
    last_import = None
    i = pkg_idx + 1
    while i < len(lines):
        s = lines[i].strip()
        if not s:
            i += 1
            continue
        if s.startswith("import "):
            if imp_start is None:
                imp_start = i
            last_import = i
            i += 1
            continue
        break

    if imp_start is None or last_import is None:
        return False

    import_lines = [lines[j].rstrip("\n").rstrip("\r") for j in range(imp_start, last_import + 1)]
    import_lines = [ln for ln in import_lines if ln.strip()]

    new_imports = reorder_imports_block(import_lines)
    new_block = "\n".join(new_imports) + "\n"

    new_lines = lines[:imp_start] + [new_block] + lines[last_import + 1 :]
    new_text = "".join(new_lines)
    if new_text != text:
        path.write_text(new_text, encoding="utf-8", newline="\n")
        return True
    return False


def main() -> int:
    root = Path(__file__).resolve().parents[1] / "src"
    changed = 0
    for path in sorted(root.rglob("*.java")):
        if process_file(path):
            print(f"updated: {path.relative_to(root.parent)}")
            changed += 1
    print(f"done, {changed} files changed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
