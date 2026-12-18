"""Lists characters in Java string literals that the bundled UI font cannot draw.

Usage: python3 tools/glyphcheck.py <repo root>   (needs fontTools)
"""
import glob, re, sys
from fontTools.ttLib import TTFont
root = sys.argv[1]
cmap = TTFont(glob.glob(root + '/src/client/resources/assets/maximtraining/font/inter_semibold.otf')[0]).getBestCmap()
missing = {}
for f in glob.glob(root + '/src/client/java/**/*.java', recursive=True):
    src = open(f, encoding='utf-8').read()
    for m in re.finditer(r'"((?:[^"\\\n]|\\.)*)"', src):
        s = re.sub(r'\\u([0-9a-fA-F]{4})', lambda x: chr(int(x.group(1), 16)), m.group(1))
        for ch in s:
            if ord(ch) > 126 and ord(ch) not in cmap and ch not in '\u00a7':
                line = src[:m.start()].count('\n') + 1
                missing.setdefault(ch, []).append(f"{f.split('/client/')[-1]}:{line}")
for ch, where in missing.items():
    print(repr(ch), hex(ord(ch)), len(where), where[:4])
print('checked; missing:', len(missing))
