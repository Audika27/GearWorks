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
