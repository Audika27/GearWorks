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

# Build material-specific armor frames from the existing pixel-art poses.
# Sword armor has its own supplied silhouette. Tools keep their supplied poses,
# replacing the shirt palette only. Comparing weapon tiers protects tool pixels.
from PIL import ImageColor
armor_palettes = {
    "WOOD": ["#281b0e", "#422a1e", "#5a3621", "#764e35", "#8e623a", "#aa7a4d"],
    "STONE": ["#272831", "#393b46", "#4c505d", "#626775", "#7d8492", "#a0a8b3"],
    "IRON": ["#25343d", "#3c515e", "#587180", "#7c98a5", "#a6bdc6", "#dae6e9"],
    "GOLD": ["#604015", "#855719", "#aa7620", "#d49a2b", "#efbf48", "#ffe28a"],
}
rgba = lambda c: ImageColor.getrgb(c) + (255,)
wood_colors = list(map(rgba, armor_palettes["WOOD"]))
shirt_colors = {
    "KAPAK": ["#9f8d6e", "#cfc19f", "#e3d9bd"],
    "PICKAXE": ["#96866a", "#cebe9e", "#d9cebb"],
}
generated = root / "EQUIPPED"
sources = list(root.glob("VERSI ANIMASI*/*/[1-8].png")) + list(root.glob("VERSI KOSONGAN/*/[1-8].png")) + list(root.glob("VERSI ARMOR KAYU/*/[1-8].png"))
for path in sources:
    relative = path.relative_to(root)
    directory = relative.parts[0]
    # Armored sword frames replace the unarmored sword source in the resolver.
    if directory.startswith("VERSI ANIMASI PEDANG"): continue
    if directory == "VERSI KOSONGAN": continue
    role = "KAPAK" if "KAPAK" in directory else "PICKAXE" if "PICKAXE" in directory else "PEDANG"
    image = Image.open(path).convert("RGBA")
    pixels = list(image.getdata())
    # Supplied weapon variants have matching poses; changed pixels belong to the tool.
    counterpart = root / directory.rsplit(" ", 1)[0] / relative.parts[1] / relative.parts[2]
    if directory.startswith("VERSI ANIMASI"):
        other_tier = "GOLD" if directory.endswith("KAYU") else "KAYU"
        counterpart = root / (directory.rsplit(" ", 1)[0] + " " + other_tier) / relative.parts[1] / relative.parts[2]
    other = list(Image.open(counterpart).convert("RGBA").getdata()) if counterpart.exists() else pixels
    protected = [a != b for a, b in zip(pixels, other)]
    for tier, colors in armor_palettes.items():
        palette = list(map(rgba, colors))
        if role == "PEDANG":
            replace = dict(zip(wood_colors, palette))
        else:
            replace = dict(zip(map(rgba, shirt_colors[role]), [palette[2], palette[4], palette[5]]))
        result = image.copy()
        result.putdata([replace.get(pixel, pixel) if not protected[i] else pixel for i, pixel in enumerate(pixels)])
        destination = generated / ("ARMOR_" + tier) / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        result.save(destination)

# Pack exact 64px frames once, so equipment swaps do not decode textures during play.
import json
from math import ceil
frames = sorted(sources + list(generated.glob("ARMOR_*/*/*/[1-8].png")))
columns = 64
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
