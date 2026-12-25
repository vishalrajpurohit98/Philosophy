"""Draws the story pictures for the Android app from the drawings in site/index.html. Needs Playwright, Pillow and Chrome."""
import io, json, pathlib, subprocess
from PIL import Image
from playwright.sync_api import sync_playwright

root = pathlib.Path(__file__).resolve().parent.parent
pics = json.loads(subprocess.check_output(['node', root / 'scripts/export.mjs', '--scenes']))
out = root / 'android/app/src/main/assets/scenes'
with sync_playwright() as p:
    page = p.chromium.launch(channel='chrome').new_page(viewport={'width': 400, 'height': 250}, device_scale_factor=2.7)
    for name, svg in pics.items():
        page.set_content(f'<style>body{{margin:0}}svg{{display:block}}</style><svg viewBox="0 0 400 250" width="400" height="250">{svg}</svg>')
        Image.open(io.BytesIO(page.screenshot())).convert('RGB').save(out / f'{name}.webp', quality=82, method=6)
print(len(pics), 'pictures')
