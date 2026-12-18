#!/usr/bin/env python3
"""
Generates the anti-aliased UI textures of Maxim Training.

The mod draws its interface in physical screen pixels (not in coarse GUI pixels),
so every mask here is meant to be drawn 1:1. Run from the repository root:

    python3 tools/gen_ui_assets.py --lucide <path to lucide-static/icons>

Icons: Lucide (ISC license, https://lucide.dev), rendered white so the mod can tint them.
"""
import argparse
import io
import math
import os

import cairosvg
import numpy as np
from PIL import Image, ImageFilter

OUT = "src/client/resources/assets/maximtraining/textures/gui"

# Corner masks: radii 1..MAX_R, packed left to right, one row per kind.
MAX_R = 48
# Circle masks: diameters 1..MAX_D.
MAX_D = 64
# Icon strip sizes in physical pixels (mirrored in UiIcons.java).
ICON_SIZES = [8, 10, 12, 14, 16, 18, 20, 24, 28, 30, 32, 36, 40, 42, 48, 56, 60, 64, 72, 80]
LOGO_SIZES = [16, 20, 24, 32, 40, 48, 64, 72, 96, 128, 144, 192]
SS = 16  # supersampling per axis

ICONS = {
    # sidebar / navigation
    "home": "house", "crosshair": "crosshair", "keyboard": "keyboard", "swords": "swords",
    "sword": "sword", "move": "footprints", "book": "book-open", "play": "circle-play",
    "gauge": "gauge", "chart": "chart-line", "settings": "settings", "trophy": "trophy",
    # sectors
    "axe": "axe", "hammer": "hammer", "gem": "gem", "rail": "train-track", "apple": "apple",
    "flask": "flask-conical", "shield": "shield", "crown": "crown", "skull": "skull",
    # misc
    "target": "target", "zap": "zap", "flame": "flame", "activity": "activity", "timer": "timer",
    "click": "mouse-pointer-click", "medal": "medal", "bot": "bot", "user": "user", "users": "users",
    "monitor": "monitor", "cpu": "cpu", "sparkles": "sparkles", "external": "external-link",
    "flag": "flag", "wind": "wind", "mountain": "mountain", "brain": "brain", "eye": "eye",
    "rocket": "rocket", "trending": "trending-up", "list": "list-checks", "cap": "graduation-cap",
    "bulb": "lightbulb", "sliders": "sliders-horizontal", "calendar": "calendar-check",
    "hourglass": "hourglass", "x": "x", "check": "check", "chev_right": "chevron-right",
    "chev_left": "chevron-left", "chev_down": "chevron-down", "reset": "rotate-ccw", "stop": "square",
    "pause": "pause", "info": "info", "star": "star", "heart": "heart", "bow": "bow-arrow",
    "drop": "arrow-down-to-line", "droplet": "droplet", "undo": "undo-2", "mouse": "mouse",
    "grid": "grid-3x3", "scan": "scan", "strafe": "move-horizontal", "dot": "circle-dot",
    "locate": "locate-fixed", "award": "award", "dumbbell": "dumbbell", "layers": "layers",
    "power": "power", "infinity": "infinity", "volume": "volume-2", "plus": "plus", "minus": "minus",
    "trash": "trash-2", "refresh": "refresh-cw", "lock": "lock",
    # network, music, rating, replay, client
    "wifi": "wifi", "wifi_off": "wifi-off", "server": "server", "signal": "signal", "globe": "globe",
    "router": "router", "download": "download", "music": "music", "next": "skip-forward",
    "prev": "skip-back", "radar": "radar", "film": "clapperboard", "tag": "tag", "shirt": "shirt",
    "pen": "pen-line", "history": "history", "food": "drumstick", "bomb": "bomb", "sun": "sun",
    "palette": "palette", "text": "type",
    # client mods
    "zoom": "zoom-in", "cloud": "cloud-rain", "cloud_off": "cloud-off", "box": "box",
    "totem": "shield-plus", "map": "map", "clock": "clock", "vibrate": "vibrate",
    "freelook": "scan-eye", "scoreboard": "list-ordered", "fog": "cloud-fog",
    "view": "view", "heading": "heading", "panel_bottom": "panel-bottom", "log_out": "log-out",
    "height": "arrow-up-to-line",
    "mask": "venetian-mask", "send": "send", "id_card": "id-card", "scan_eye": "scan-eye",
}


def coverage(fn, w, h):
    """Supersampled coverage of the region where fn(x, y) is true; returns float array [h, w]."""
    ys, xs = np.mgrid[0:h * SS, 0:w * SS]
    px = (xs + 0.5) / SS
    py = (ys + 0.5) / SS
    inside = fn(px, py).astype(np.float32)
    return inside.reshape(h, SS, w, SS).mean(axis=(1, 3))


def to_rgba(alpha):
    a = np.clip(alpha * 255.0 + 0.5, 0, 255).astype(np.uint8)
    rgba = np.zeros((a.shape[0], a.shape[1], 4), dtype=np.uint8)
    rgba[..., 0:3] = 255
    rgba[..., 3] = a
    return Image.fromarray(rgba, "RGBA")


def gen_corners(out):
    # rows: 0-3 fill TL TR BL BR, 4-7 ring 1px, 8-11 ring 2px
    width = MAX_R * (MAX_R + 1) // 2
    sheet = np.zeros((MAX_R * 12, width), dtype=np.float32)
    centers = [lambda r: (r, r), lambda r: (0, r), lambda r: (r, 0), lambda r: (0, 0)]
    for r in range(1, MAX_R + 1):
        off = r * (r - 1) // 2
        for k, center in enumerate(centers):
            cx, cy = center(r)
            fill = coverage(lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r, r, r)
            sheet[k * MAX_R:k * MAX_R + r, off:off + r] = fill
            for t_idx, t in enumerate((1, 2)):
                inner = max(r - t, 0)
                ring = coverage(lambda x, y: ((x - cx) ** 2 + (y - cy) ** 2 <= r * r)
                                & ((x - cx) ** 2 + (y - cy) ** 2 > inner * inner), r, r)
                row = (4 + t_idx * 4 + k) * MAX_R
                sheet[row:row + r, off:off + r] = ring
    to_rgba(sheet).save(os.path.join(out, "ui/corners.png"))


def gen_circles(out):
    # row 0 filled, row 1 ring 1px, row 2 ring 2px, row 3 ring 3px
    width = MAX_D * (MAX_D + 1) // 2
    sheet = np.zeros((MAX_D * 4, width), dtype=np.float32)
    for d in range(1, MAX_D + 1):
        off = d * (d - 1) // 2
        r = d / 2.0
        sheet[0:d, off:off + d] = coverage(lambda x, y: (x - r) ** 2 + (y - r) ** 2 <= r * r, d, d)
        for k, t in enumerate((1, 2, 3)):
            inner = max(r - t, 0)
            ring = coverage(lambda x, y: ((x - r) ** 2 + (y - r) ** 2 <= r * r)
                            & ((x - r) ** 2 + (y - r) ** 2 > inner * inner), d, d)
            sheet[(k + 1) * MAX_D:(k + 1) * MAX_D + d, off:off + d] = ring
    to_rgba(sheet).save(os.path.join(out, "ui/circles.png"))


def gen_shadows(out):
    # Three soft shadows as 9-slice sources; each is (4B x 4B) with the box inset by B.
    for name, b in (("shadow_s", 8), ("shadow_m", 16), ("shadow_l", 32)):
        size = b * 4
        img = Image.new("L", (size * 4, size * 4), 0)
        arr = np.zeros((size * 4, size * 4), dtype=np.float32)
        arr[b * 4:size * 4 - b * 4, b * 4:size * 4 - b * 4] = 1.0
        img = Image.fromarray((arr * 255).astype(np.uint8), "L")
        img = img.filter(ImageFilter.GaussianBlur(radius=b * 4 / 2.2))
        img = img.resize((size, size), Image.LANCZOS)
        alpha = np.asarray(img).astype(np.float32) / 255.0
        to_rgba(alpha).save(os.path.join(out, f"ui/{name}.png"))


def gen_ramps(out):
    # horizontal and vertical alpha ramps (smoothstep) for gradients and fades
    n = 256
    t = np.linspace(0.0, 1.0, n, dtype=np.float32)
    smooth = t * t * (3 - 2 * t)
    to_rgba(np.tile(smooth, (4, 1))).save(os.path.join(out, "ui/ramp_h.png"))
    # radial glow
    g = 128
    ys, xs = np.mgrid[0:g, 0:g]
    d = np.sqrt((xs + 0.5 - g / 2) ** 2 + (ys + 0.5 - g / 2) ** 2) / (g / 2)
    glow = np.clip(1.0 - d, 0, 1) ** 2.2
    to_rgba(glow).save(os.path.join(out, "ui/glow.png"))


def render_svg(svg_text, size):
    png = cairosvg.svg2png(bytestring=svg_text.encode("utf-8"), output_width=size * 4, output_height=size * 4)
    img = Image.open(io.BytesIO(png)).convert("RGBA")
    img = img.resize((size, size), Image.LANCZOS)
    return img


def white_icon_svg(raw, stroke):
    svg = raw.replace('stroke="currentColor"', 'stroke="#ffffff"')
    svg = svg.replace('stroke-width="2"', f'stroke-width="{stroke}"')
    return svg


def gen_icons(out, lucide_dir, only=None):
    os.makedirs(os.path.join(out, "icons"), exist_ok=True)
    total = sum(ICON_SIZES)
    height = max(ICON_SIZES)
    for key, name in ICONS.items():
        if only and key not in only:
            continue
        with open(os.path.join(lucide_dir, name + ".svg"), encoding="utf-8") as f:
            raw = f.read()
        strip = Image.new("RGBA", (total, height), (255, 255, 255, 0))
        x = 0
        for size in ICON_SIZES:
            # thicker strokes on tiny sizes keep them readable
            stroke = 2.6 if size <= 12 else 2.25 if size <= 20 else 2.0
            icon = render_svg(white_icon_svg(raw, stroke), size)
            # force pure white colour, keep alpha
            a = np.asarray(icon)[..., 3]
            strip.paste(to_rgba(a.astype(np.float32) / 255.0), (x, 0))
            x += size
        strip.save(os.path.join(out, "icons", key + ".png"))


LOGO_SVG = """
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
  <defs>
    <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#8b5cf6"/>
      <stop offset="0.55" stop-color="#6366f1"/>
      <stop offset="1" stop-color="#06b6d4"/>
    </linearGradient>
    <linearGradient id="shine" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#ffffff" stop-opacity="0.35"/>
      <stop offset="0.5" stop-color="#ffffff" stop-opacity="0"/>
    </linearGradient>
  </defs>
  <path d="M32 3 L56 12 V30 C56 45 46 55 32 61 C18 55 8 45 8 30 V12 Z" fill="url(#g)"/>
  <path d="M32 3 L56 12 V30 C56 45 46 55 32 61 C18 55 8 45 8 30 V12 Z" fill="url(#shine)"/>
  <path d="M32 3 L56 12 V30 C56 45 46 55 32 61 C18 55 8 45 8 30 V12 Z" fill="none" stroke="#ffffff" stroke-opacity="0.35" stroke-width="1.5"/>
  <g transform="translate(14 14) scale(1.5)" fill="none" stroke="#ffffff" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
    <polyline points="14.5 17.5 3 6 3 3 6 3 17.5 14.5"/>
    <line x1="13" x2="19" y1="19" y2="13"/>
    <line x1="16" x2="20" y1="16" y2="20"/>
    <line x1="19" x2="21" y1="21" y2="19"/>
    <polyline points="14.5 6.5 18 3 21 3 21 6 17.5 9.5"/>
    <line x1="5" x2="9" y1="14" y2="18"/>
    <line x1="7" x2="4" y1="17" y2="20"/>
    <line x1="3" x2="5" y1="19" y2="21"/>
  </g>
</svg>
"""


def gen_logo(out):
    total = sum(LOGO_SIZES)
    height = max(LOGO_SIZES)
    strip = Image.new("RGBA", (total, height), (0, 0, 0, 0))
    x = 0
    for size in LOGO_SIZES:
        strip.paste(render_svg(LOGO_SVG, size), (x, 0))
        x += size
    strip.save(os.path.join(out, "logo.png"))
    # mod icon for the mod list
    icon = render_svg(LOGO_SVG, 128)
    os.makedirs("src/main/resources/assets/maximtraining", exist_ok=True)
    icon.save("src/main/resources/assets/maximtraining/icon.png")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--lucide", required=True, help="path to the lucide-static icons folder")
    parser.add_argument("--only", help="comma-separated icon keys: render just these icons, nothing else")
    args = parser.parse_args()
    if args.only:
        gen_icons(OUT, args.lucide, set(args.only.split(",")))
        print("Icons written to", OUT)
        return
    os.makedirs(os.path.join(OUT, "ui"), exist_ok=True)
    gen_corners(OUT)
    gen_circles(OUT)
    gen_shadows(OUT)
    gen_ramps(OUT)
    gen_icons(OUT, args.lucide)
    gen_logo(OUT)
    print("UI assets written to", OUT)


if __name__ == "__main__":
    main()
