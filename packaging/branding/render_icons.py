"""Regenerate the committed application icons with Python 3 and rsvg-convert."""

import struct
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

directory = Path(__file__).resolve().parent
master = directory / "yonaka-notes.svg"
resources = directory.parents[1] / "src/main/resources/org/dustyroom/notes/branding"
windows_sizes = (16, 24, 32, 48, 64, 128, 256)
images = {
    size: subprocess.check_output(["rsvg-convert", "-w", str(size), str(master)])
    for size in (*windows_sizes, 1024)
}
(resources / "yonaka-notes.png").write_bytes(images[1024])

# ICO stores one 16-byte directory entry per image. A zero dimension means 256.
entries = bytearray()
offset = 6 + 16 * len(windows_sizes)
for size in windows_sizes:
    length = len(images[size])
    entries.extend(struct.pack("<BBBBHHII", size % 256, size % 256, 0, 0, 1, 32, length, offset))
    offset += length
header = struct.pack("<HHH", 0, 1, len(windows_sizes))
master.with_suffix(".ico").write_bytes(header + entries + b"".join(images[size] for size in windows_sizes))

# The rounder macOS artwork sits inside the system-provided appearance tile.
if sys.platform == "darwin":
    drawing = ET.parse(master)
    tile = drawing.find(".//*[@id='night-tile']")
    tile.set("rx", "400")
    with tempfile.TemporaryDirectory(dir=directory) as work:
        source = Path(work) / "mac.png"
        subprocess.run(["rsvg-convert", "-o", source], input=ET.tostring(drawing.getroot()), check=True)
        iconset = Path(work) / "Yonaka.iconset"
        iconset.mkdir()
        for size in (16, 32, 128, 256, 512):
            for density in (1, 2):
                pixels = str(size * density)
                suffix = "@2x" if density == 2 else ""
                output = iconset / f"icon_{size}x{size}{suffix}.png"
                subprocess.run(["sips", "-z", pixels, pixels, source, "--out", output],
                               check=True, stdout=subprocess.DEVNULL)
        subprocess.run(["iconutil", "-c", "icns", iconset, "-o", master.with_suffix(".icns")], check=True)
else:
    print("Run on macOS to regenerate the ICNS with sips and iconutil.")
