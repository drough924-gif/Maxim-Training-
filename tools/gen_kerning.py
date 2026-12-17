#!/usr/bin/env python3
"""
Extracts the pair kerning of the bundled Inter subsets into a small binary table.

FreeType only reads the legacy 'kern' table, but Inter keeps its kerning in GPOS, so the mod
ships the pairs it needs. Run from the repository root (needs uharfbuzz and fontTools):

    python3 tools/gen_kerning.py

Format (big endian): int count, then count entries of (char left, char right, short value),
values in font units.
"""
import struct

import uharfbuzz as hb
from fontTools.ttLib import TTFont

FONT_DIR = "src/client/resources/assets/maximtraining/font"
WEIGHTS = ["inter_semibold", "inter_bold", "inter_extrabold"]
FEATURES = {"kern": True, "liga": False, "calt": False}


def shape(font, text):
    buf = hb.Buffer()
    buf.add_str(text)
    buf.guess_segment_properties()
    hb.shape(font, buf, FEATURES)
    return [p.x_advance for p in buf.glyph_positions]


def main():
    for weight in WEIGHTS:
        path = f"{FONT_DIR}/{weight}.otf"
        font = hb.Font(hb.Face(hb.Blob.from_file_path(path)))
        chars = sorted(c for c in TTFont(path).getBestCmap() if 0x20 <= c < 0x10000)
        base = {c: sum(shape(font, chr(c))) for c in chars}
        pairs = []
        for a in chars:
            for b in chars:
                adv = shape(font, chr(a) + chr(b))
                if len(adv) != 2:
                    continue
                k = adv[0] - base[a]
                if k != 0:
                    pairs.append((a, b, k))
        with open(f"{FONT_DIR}/{weight}.kern", "wb") as out:
            out.write(struct.pack(">i", len(pairs)))
            for a, b, k in pairs:
                out.write(struct.pack(">HHh", a, b, k))
        print(f"{weight}: {len(chars)} chars, {len(pairs)} kerning pairs")


if __name__ == "__main__":
    main()
