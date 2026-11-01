"""Convert the supplied rectangle-only pixel-art SVG frames without resampling."""
from pathlib import Path
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "app/src/main/assets/game/object/CHAR/animate/char"
count = 0
for folder in root.glob("VERSI ANIMASI*"):
    for source in folder.rglob("*.svg"):
        svg = ET.parse(source).getroot()
        left, top, width, height = map(int, svg.attrib["viewBox"].split())
        assert left == top == 0
        image = Image.new("RGBA", (width, height))
        draw = ImageDraw.Draw(image)
        for element in list(svg):
            assert element.tag.split("}")[-1] == "rect", source
            assert not (set(element.attrib) - {"x", "y", "width", "height", "fill"}), source
            x, y = int(element.attrib.get("x", 0)), int(element.attrib.get("y", 0))
            w, h = int(element.attrib["width"]), int(element.attrib["height"])
            draw.rectangle((x, y, x + w - 1, y + h - 1), fill=element.attrib["fill"])
        image.save(source.with_suffix(".png"))
        count += 1
print(f"Prepared {count} character frames")

# Pack exact 64px frames once, so equipment swaps do not decode textures during play.
import json
from math import ceil
frames = sorted(root.glob("VERSI ANIMASI*/*/[1-8].png"))
columns = 32
atlas = Image.new("RGBA", (columns * 64, ceil(len(frames) / columns) * 64))
index = {}
for number, path in enumerate(frames):
    with Image.open(path) as frame:
        assert frame.size == (64, 64), path
        x, y = number % columns * 64, number // columns * 64
        atlas.paste(frame, (x, y))
        index[path.relative_to(root).with_suffix("").as_posix()] = [x, y]
atlas.save(root.parent / "character_atlas.png")
(root.parent / "character_atlas.json").write_text(json.dumps(index), encoding="utf-8")
print(f"Packed {len(frames)} animation frames into one LibGDX texture")
