import os
import shutil
import sys
import zipfile
from pathlib import Path
from PIL import Image

BASE_DIR = Path(__file__).resolve().parent
SRC_DIR = Path(sys.argv[1]) if len(sys.argv) > 1 else BASE_DIR / "lottie_bootanim_src"
OUT_DIR = Path(sys.argv[2]) if len(sys.argv) > 2 else BASE_DIR / "lottie_bootanim_60fps"
ZIP_PATH = Path(sys.argv[3]) if len(sys.argv) > 3 else BASE_DIR / "bootanimation_60fps.zip"

TW, TH = 720, 414

def save_quantized(im, path):
    if im.size != (TW, TH):
        im = im.resize((TW, TH), Image.Resampling.LANCZOS)
    pal = im.convert("RGB").quantize(colors=128, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    pal.save(path, optimize=True)

def interpolate_part(part_name, wrap_loop=False):
    src_part = os.path.join(SRC_DIR, part_name)
    dst_part = os.path.join(OUT_DIR, part_name)
    os.makedirs(dst_part, exist_ok=True)
    files = sorted(f for f in os.listdir(src_part) if f.endswith(".png"))
    imgs = [Image.open(os.path.join(src_part, f)).convert("RGB") for f in files]
    idx = 0
    for i in range(len(imgs)):
        a = imgs[i]
        save_quantized(a, os.path.join(dst_part, f"{idx:05d}.png"))
        idx += 1
        if i + 1 < len(imgs):
            b = imgs[i + 1]
            mid = Image.blend(a, b, 0.5)
            save_quantized(mid, os.path.join(dst_part, f"{idx:05d}.png"))
            idx += 1
        elif wrap_loop and len(imgs) > 1:
            b = imgs[0]
            mid = Image.blend(a, b, 0.5)
            save_quantized(mid, os.path.join(dst_part, f"{idx:05d}.png"))
            idx += 1
    return idx

if os.path.exists(OUT_DIR):
    shutil.rmtree(OUT_DIR)
os.makedirs(OUT_DIR, exist_ok=True)

c0 = interpolate_part("part0", wrap_loop=True)
c1 = interpolate_part("part1", wrap_loop=False)
c2 = interpolate_part("part2", wrap_loop=False)

desc = f"{TW} {TH} 60\nc 0 0 part0\nc 1 36 part1\nc 1 0 part2\n"
with open(os.path.join(OUT_DIR, "desc.txt"), "w", newline="\n") as fp:
    fp.write(desc)

with zipfile.ZipFile(ZIP_PATH, "w", compression=zipfile.ZIP_STORED) as zf:
    zf.write(os.path.join(OUT_DIR, "desc.txt"), "desc.txt")
    for part in ["part0", "part1", "part2"]:
        pdir = os.path.join(OUT_DIR, part)
        for fn in sorted(os.listdir(pdir)):
            zf.write(os.path.join(pdir, fn), f"{part}/{fn}")

print(f"Built 60fps bootanimation: part0={c0}, part1={c1}, part2={c2}, bytes={os.path.getsize(ZIP_PATH)}")
