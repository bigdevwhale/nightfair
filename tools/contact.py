"""Preview sheets of the Codex art in art/check (for looking it over, not shipped)."""
import glob
from pathlib import Path
from PIL import Image

A = Path(__file__).resolve().parent.parent / "art"
for n in ["sweets_b", "sweets_c", "lanterns_b", "lanterns_c", "mirrors_b", "mirrors_c"]:
    im = Image.open(A / "raw" / f"{n}.png"); im.thumbnail((800, 800)); im.convert("RGB").save(A / "check" / f"{n}.jpg", quality=80)
bgs = sorted(glob.glob(str(A / "raw" / "bg_*_*.png")))
th = [Image.open(b).convert("RGB").resize((160, 240)) for b in bgs]
cols = 7
sheet = Image.new("RGB", (cols * 160, ((len(th) + cols - 1) // cols) * 240))
for i, t in enumerate(th):
    sheet.paste(t, ((i % cols) * 160, (i // cols) * 240))
sheet.save(A / "check" / "bgs.jpg", quality=82)
print(len(bgs), [Path(b).stem for b in bgs])
