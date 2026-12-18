#!/bin/bash
# Takes a screenshot of the virtual screen :77 (needs ImageMagick).
# Usage: tools/devtest/shot.sh <name>   -> build/devtest/shots/<name>.png
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
mkdir -p "$ROOT/build/devtest/shots"
import -display :77 -window root "$ROOT/build/devtest/shots/$1.png" && echo "$ROOT/build/devtest/shots/$1.png"
