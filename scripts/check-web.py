#!/usr/bin/env python3
"""Check web/tiles.json against what the start page accepts."""
from pathlib import Path
import json
import re
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[1]
config = json.loads((ROOT / "web" / "tiles.json").read_text())
PKG = re.compile(r"^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$")
COLOR = re.compile(r"^#[0-9a-fA-F]{6}$")
for group, limit in (("tiles", 8), ("extras", 4)):
    items = config.get(group, [])
    assert isinstance(items, list) and len(items) <= limit, f"{group}: at most {limit}"
    for t in items:
        where = f"{group}: {t.get('name')!r}"
        assert isinstance(t.get("name"), str) and 0 < len(t["name"]) <= 40, where
        assert COLOR.match(t.get("color", "")), f"{where}: color must be #rrggbb"
        kind = t.get("kind")
        if kind == "app":
            assert PKG.match(t.get("package", "")), f"{where}: bad package"
        elif kind in ("web", "embed"):
            assert t.get("url", "").startswith("https://"), f"{where}: url must be https"
            assert isinstance(t.get("tabs", False), bool), f"{where}: tabs must be true or false"
        elif kind == "native":
            assert t.get("action") in ("apps", "controls", "settings", "updates"), where
        else:
            assert kind == "reload", f"{where}: unknown kind {kind!r}"
# The deploy replaces this stamp so open pages can tell that a newer one is live.
assert (ROOT / "web" / "index.html").read_text().count('<meta name="build" content="dev">') == 1
# A syntax error here would reach the bike on merge.
if shutil.which("node"):
    for script in ("app.js", "sw.js"):
        subprocess.run(["node", "--check", str(ROOT / "web" / script)], check=True)
print("Start page tiles.json passed.")
