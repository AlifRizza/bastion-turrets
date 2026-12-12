"""Reference images on plain white from `-Pshowcase=refs` screenshots (user 2026-11-21: inputs for a video generator).

    python3 tools/make_refs.py   # run/screenshots/showcase_refs_<angle>.png -> build/video-refs/anti_air_<angle>.png + sheet
"""
from pathlib import Path

from PIL import Image

from make_icon import key

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "build/video-refs"
SIZE, MARGIN = 1600, 110


def on_white(raw):
    """The turret keyed out of the lime, cropped, centred on a SIZE x SIZE white square."""
    turret = Image.fromarray(key(raw), "RGBA")
    turret = turret.crop(turret.getchannel("A").point(lambda a: 255 if a > 40 else 0).getbbox())
    scale = (SIZE - 2 * MARGIN) / max(turret.size)
    turret = turret.resize((round(turret.width * scale), round(turret.height * scale)), Image.LANCZOS)
    page = Image.new("RGBA", (SIZE, SIZE), (255, 255, 255, 255))
    page.alpha_composite(turret, ((SIZE - turret.width) // 2, (SIZE - turret.height) // 2))
    return page.convert("RGB")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    shots = sorted(ROOT.glob("run/screenshots/showcase_refs_*.png"), key=lambda p: int(p.stem.rsplit("_", 1)[1]))
    pages = []
    for shot in shots:
        page = on_white(Image.open(shot))
        page.save(OUT / f"anti_air_{shot.stem.rsplit('_', 1)[1]}.png")
        pages.append(page)
    cell = SIZE // 2
    sheet = Image.new("RGB", (cell * 3, cell * 2), "white")
    for i, page in enumerate(pages[:6]):
        sheet.paste(page.resize((cell, cell), Image.LANCZOS), ((i % 3) * cell, (i // 3) * cell))
    sheet.save(OUT / "anti_air_sheet.png")
    print(len(pages), "views in", OUT.relative_to(ROOT))


if __name__ == "__main__":
    main()
