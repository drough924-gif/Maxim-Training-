"""Sorts the import block of Java files (normal imports A-Z, then static imports).

Usage: python3 tools/sort_imports.py <file.java> [...]   prints the files it changed
"""
import sys, re, pathlib
changed = []
for path in sys.argv[1:]:
    p = pathlib.Path(path)
    lines = p.read_text().split('\n')
    out, i = [], 0
    while i < len(lines):
        if lines[i].startswith('import '):
            j = i
            block = []
            while j < len(lines) and (lines[j].startswith('import ') or lines[j] == ''):
                block.append(lines[j]); j += 1
            # trailing blank lines belong after the block
            while block and block[-1] == '':
                block.pop(); j -= 1
            imps = [l for l in block if l]
            static = sorted(set(l for l in imps if l.startswith('import static ')))
            normal = sorted(set(l for l in imps if not l.startswith('import static ')), key=lambda l: l[len('import '):].rstrip(';'))
            new = normal + ([''] + static if static and normal else static)
            out.extend(new)
            i = j
        else:
            out.append(lines[i]); i += 1
    text = '\n'.join(out)
    if text != p.read_text():
        p.write_text(text); changed.append(path)
print('\n'.join(changed))
