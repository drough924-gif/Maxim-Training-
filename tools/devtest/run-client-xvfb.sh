#!/bin/bash
# Starts a virtual screen (Xvfb :77, 1280x720) if needed and runs the dev client in it.
# Usage: tools/devtest/run-client-xvfb.sh   (needs JDK 25 on PATH or JAVA_HOME, Xvfb, Mesa)
# Log: build/devtest/client.log
set -u
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/build/devtest"
mkdir -p "$OUT"
export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-$OUT/xdg}"
mkdir -p "$XDG_RUNTIME_DIR" && chmod 700 "$XDG_RUNTIME_DIR"
if ! pgrep -f "Xvfb :77" > /dev/null; then
	Xvfb :77 -screen 0 1280x720x24 +extension GLX +render -noreset > "$OUT/xvfb.log" 2>&1 &
	sleep 2
fi
export DISPLAY=:77
# SDL3 (used by 26.4) needs EGL under Xvfb
export SDL_VIDEO_X11_FORCE_EGL=1
export SDL_VIDEO_FORCE_EGL=1
cd "$ROOT"
./gradlew --no-daemon runClient "$@" > "$OUT/client.log" 2>&1
echo "EXIT $?" >> "$OUT/client.log"
