"""Keys out the magenta of the Codex sheets in art/raw and writes the app's pictures to res/drawable-nodpi.

    python tools/cut.py
"""
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RAW = ROOT / "art" / "raw"
RES = ROOT / "app" / "src" / "main" / "res"
OUT = RES / "drawable-nodpi"

# sheet -> (cols, rows, file prefix, longest side in px)
SHEETS = {
    "tents": (4, 2, "tent", 460),
    "pets": (4, 3, "pet", 400),
    "sweets": (4, 2, "sweet", 200),
    "lanterns": (4, 2, "lantern", 180),
    "balloons": (4, 3, "balloon", 220),
    "mirrors": (4, 2, "mirror", 200),
    "guests": (4, 2, "guest", 380),
    "sweets_b": (4, 2, "sweetb", 200),
    "sweets_c": (4, 2, "sweetc", 200),
    "lanterns_b": (4, 2, "lanternb", 180),
    "lanterns_c": (4, 2, "lanternc", 180),
    "mirrors_b": (2, 2, "hallb", 200),
    "mirrors_c": (2, 2, "hallc", 200),
    "ui_wide": (1, 4, "wide", 1000),
    "ui_round": (2, 2, "round", 260),
    "tiles": (4, 2, "tile", 300),
    "poster": (1, 1, "poster", 1000),
    "towns": (4, 3, "mtown", 260),
    "bulbs": (4, 2, "bulb", 200),
    "cards": (4, 2, "card", 260),
    "fortune_ui": (2, 2, "fort", 300),
    "spools": (4, 2, "spool", 200),
    "pin": (1, 1, "pin", 640),
}
# tiles that must keep their whole square cell (floor, curtain) instead of being trimmed
SQUARE = {f"tile_{k}" for k in range(8)} | {"mirror_0", "mirror_1", "hallb_0", "hallb_1", "hallb_3", "hallc_0", "hallc_1", "hallc_3"}


def key(rgb):
    f = rgb.astype(np.float32)
    r, g, b = f[..., 0], f[..., 1], f[..., 2]
    m = np.minimum(r, b) - g
    a = np.clip((110 - m) / 70, 0, 1)
    spill = np.clip(m, 0, None) * (1 - a) + np.clip(m - 20, 0, None) * a * 0.6
    f[..., 0] -= spill * 0.8
    f[..., 2] -= spill * 0.8
    a8 = cv2.erode((a * 255).astype(np.uint8), np.ones((2, 2), np.uint8))
    return np.dstack([np.clip(f, 0, 255).astype(np.uint8), a8])


def cells(rgba, cols, rows):
    h, w = rgba.shape[:2]
    for i in range(rows):
        for j in range(cols):
            c = rgba[i * h // rows:(i + 1) * h // rows, j * w // cols:(j + 1) * w // cols].copy()
            alpha = c[..., 3]
            n, lab, st, _ = cv2.connectedComponentsWithStats((alpha > 40).astype(np.uint8))
            if n <= 1:
                yield None
                continue
            big = st[1:, cv2.CC_STAT_AREA].max()
            keep = np.zeros_like(alpha, bool)
            for k in range(1, n):
                if st[k, cv2.CC_STAT_AREA] >= big * 0.02:
                    keep |= lab == k
            keep = cv2.dilate(keep.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
            c[..., 3] = np.where(keep, alpha, 0)
            ys, xs = np.nonzero(c[..., 3] > 10)
            p = 2
            y0, y1 = max(ys.min() - p, 0), min(ys.max() + p + 1, c.shape[0])
            x0, x1 = max(xs.min() - p, 0), min(xs.max() + p + 1, c.shape[1])
            yield c[y0:y1, x0:x1]


def save(im, name, side, q=86):
    im.thumbnail((side, side), Image.LANCZOS)
    im.save(OUT / f"{name}.webp", "WEBP", quality=q, method=6)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for sheet, (cols, rows, prefix, side) in SHEETS.items():
        if not (RAW / f"{sheet}.png").exists():
            print("missing", sheet)
            continue
        rgb = np.array(Image.open(RAW / f"{sheet}.png").convert("RGB"))
        for n, c in enumerate(cells(key(rgb), cols, rows)):
            name = f"{prefix}_{n}"
            if c is None:
                print("empty", name)
                continue
            im = Image.fromarray(c)
            if name in SQUARE:
                # crop to the tile's square body (the trimmed box is already square-ish)
                s = min(im.size)
                im = im.crop(((im.width - s) // 2, (im.height - s) // 2, (im.width + s) // 2, (im.height + s) // 2)).convert("RGB")
            save(im, name, side)
    # full pictures with their own names
    lin = Image.open(RAW / "linen.png").convert("RGB")
    lin.thumbnail((400, 400), Image.LANCZOS)
    lin.save(OUT / "linen.webp", "WEBP", quality=84, method=6)
    for raw, name in {"map": "bg_map", "shelves": "bg_shelves"}.items():
        im = Image.open(RAW / f"{raw}.png").convert("RGB")
        im.thumbnail((1024, 1536), Image.LANCZOS)
        im.save(OUT / f"{name}.webp", "WEBP", quality=82, method=6)
    bgs = ["bg_night", "bg_day"] + sorted(p.stem for p in RAW.glob("bg_*.png") if p.stem not in ("bg_night", "bg_day"))
    for bg in bgs:
        im = Image.open(RAW / f"{bg}.png").convert("RGB")
        im.thumbnail((1024, 1536), Image.LANCZOS)
        im.save(OUT / f"{bg}.webp", "WEBP", quality=80, method=6)
    # launcher art: the tent fills ~64% of the adaptive icon
    icon = Image.open(RAW / "icon.png").convert("RGB")
    for d, px in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
        (RES / f"mipmap-{d}").mkdir(parents=True, exist_ok=True)
        s = icon.width
        crop = icon.crop((int(s * 0.12), int(s * 0.14), int(s * 0.88), int(s * 0.90)))
        crop.resize((px, px), Image.LANCZOS).save(RES / f"mipmap-{d}" / "ic_launcher_art.webp", "WEBP", quality=90)
    print("done")


if __name__ == "__main__":
    main()
