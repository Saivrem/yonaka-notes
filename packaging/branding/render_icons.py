"""Regenerate the committed application icons with Python 3 and rsvg-convert."""

import struct
import subprocess
from pathlib import Path

directory = Path(__file__).resolve().parent
master = directory / "yonaka-notes.svg"
resources = directory.parents[1] / "src/main/resources/org/dustyroom/notes/branding"
windows_sizes = (16, 24, 32, 48, 64, 128, 256)
mac_sizes = {
    b"icp4": 16, b"icp5": 32, b"icp6": 64,
    b"ic07": 128, b"ic08": 256, b"ic09": 512, b"ic10": 1024,
    b"ic11": 32, b"ic12": 64, b"ic13": 256, b"ic14": 512,
}

images = {
    size: subprocess.check_output(["rsvg-convert", "-w", str(size), str(master)])
    for size in sorted(set(windows_sizes).union(mac_sizes.values()))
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

# Each ICNS chunk has a four-byte type and a length that includes its own header.
chunks = bytearray()
for kind, size in mac_sizes.items():
    image = images[size]
    chunks.extend(kind + struct.pack(">I", 8 + len(image)) + image)
master.with_suffix(".icns").write_bytes(b"icns" + struct.pack(">I", 8 + len(chunks)) + chunks)
