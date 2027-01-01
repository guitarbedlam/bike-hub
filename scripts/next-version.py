#!/usr/bin/env python3
"""Write the next release version into AndroidManifest.xml and print it.

Takes the latest release's update.json. The patch number goes up by one, unless the
manifest already names a higher version (raise versionName there for a bigger step).
versionCode always goes up by one, which is what Android and the updater compare.
"""
from pathlib import Path
import json
import re
import sys

MANIFEST = Path(__file__).resolve().parents[1] / "AndroidManifest.xml"


def next_version(latest, latest_code, source):
    parse = lambda v: tuple(map(int, re.fullmatch(r"(\d+)\.(\d+)\.(\d+)", v).groups()))
    major, minor, patch = parse(latest)
    return ".".join(map(str, max((major, minor, patch + 1), parse(source)))), latest_code + 1


if __name__ == "__main__":
    latest = json.loads(Path(sys.argv[1]).read_text())
    text = MANIFEST.read_text()
    source = re.search(r'android:versionName="([^"]+)"', text).group(1)
    name, code = next_version(latest["versionName"], int(latest["versionCode"]), source)
    text = re.sub(r'android:versionName="[^"]+"', f'android:versionName="{name}"', text, count=1)
    text = re.sub(r'android:versionCode="[^"]+"', f'android:versionCode="{code}"', text, count=1)
    MANIFEST.write_text(text)
    print(name)
