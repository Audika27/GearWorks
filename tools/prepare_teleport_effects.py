"""Rasterize supplied teleport SVGs with Chromium's SVG renderer, preserving alpha."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
from PIL import Image

root = Path(__file__).resolve().parents[1] / "app/src/main/assets/game/object/CHAR/animate/effect"
effects = ["bintang_kaki", "cahaya_kuning_aura", "partikel_cahaya"]
frames = [root / effect / f"{number}.svg" for effect in effects for number in range(1, 9)]
candidates = [shutil.which("google-chrome"), shutil.which("chromium"), shutil.which("msedge"),
              "C:/Program Files/Google/Chrome/Application/chrome.exe",
              "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"]
browser = next((str(path) for path in candidates if path and Path(path).is_file()), None)
if browser is None:
    raise SystemExit("Chrome, Chromium or Edge is required to prepare the SVG frames.")
with tempfile.TemporaryDirectory(prefix="gearworks-teleport-") as temporary:
    temp = Path(temporary)
    page = temp / "frames.html"
    # A fixed grid keeps every supplied 256px viewBox intact, including foot-ring offset.
    page.write_text('<!doctype html><style>html,body{margin:0;padding:0;background:transparent;width:2048px;height:768px;overflow:hidden}body{display:grid;grid-template-columns:repeat(8,256px);grid-template-rows:repeat(3,256px)}svg{display:block;width:256px;height:256px}</style>' +
                    "".join(path.read_text(encoding="utf-8") for path in frames), encoding="utf-8")
    screenshot = temp / "frames.png"
    command = [browser, "--headless=new", "--no-first-run", "--no-default-browser-check", "--disable-extensions",
               "--hide-scrollbars", "--force-device-scale-factor=1", "--default-background-color=00000000",
               "--window-size=2048,768", "--run-all-compositor-stages-before-draw",
               f"--user-data-dir={temp / 'profile'}", f"--screenshot={screenshot}", page.as_uri()]
    result = subprocess.run(command, capture_output=True, timeout=60,
                            creationflags=subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0)
    if not screenshot.exists():
        raise RuntimeError(result.stderr.decode(errors="replace")[-2000:])
    with Image.open(screenshot) as image:
        assert image.size == (2048, 768), image.size
        image = image.convert("RGBA")
        for i, source in enumerate(frames):
            x, y = i % 8 * 256, i // 8 * 256
            frame = image.crop((x, y, x + 256, y + 256))
            assert frame.getbbox() is not None, source
            assert frame.getpixel((0, 0))[3] == 0, source
            frame.save(source.with_suffix(".png"))
print("Prepared 24 transparent teleport effect frames")
