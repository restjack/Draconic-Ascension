"""Button map (#86): one HTML page with every DA screen and a hover box on each button.

    python tools/button_map.py            # after: python tools/run_client_export.py
    python tools/button_map.py --out some.html

Reads run/client/screen-export/<shot>.png and <shot>.buttons.json (written by ScreenExport) and writes
run/client/screen-export/button-map.html: pictures embedded as webp, each button outlined in the colour of where it
should go (side column, Settings, Info, its page), its real tooltip on hover, and a table per screen. Hand-drawn
screens (Rift Vault, radial wheels, Light shape) have no widget data: their pictures show without boxes.
"""
import argparse
import base64
import html
import io
import json
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DIR = ROOT / "run" / "client" / "screen-export"

# where a button should go, by its tooltip's first line (owner plan 2026-12-08: side column, Settings, Info)
GROUPS = {
    "done": ("On the side (done)", "#46b35a"),
    "side": ("Move to the side", "#e6952f"),
    "settings": ("Move to Settings", "#3f8fe6"),
    "perm": ("Settings: Permissions", "#9b59ff"),
    "info": ("Move to Info", "#00c8c8"),
    "tab": ("Tab (page)", "#8a8a8a"),
    "page": ("Stays on its page", "#d0d0d0"),
}

SIDE = [r"^Sides\b", r"^Redstone$", r"^Redstone:", r"^Locate\b", r"^Surge$"]
SETTINGS = [r"Theme$", r"^Copy settings", r"^Paste settings", r"^Reset settings", r"^Reset$", r"^Beams?$",
            r"^Show flows", r"^Power arcs", r"^Sound$", r"^Chat notice", r"^Show pictures", r"^Sky beam",
            r"^Show location", r"^Show area$", r"^Show area:", r"^Settings$"]
PERM = [r"^Owner lock", r"^Team lock", r"^Who may", r"^Sharing$", r"^Listed for my team", r"^Access"]
INFO = [r"^Info$", r"^Display additional information", r"^Guide$", r"^Help$",
        # the block's name or what it does as the first line: today's "i" / help buttons
        r"^(Ward Crystal|Field Crystal|Portal Tablet|Crystal Network Monitor|Portal Pedestal)$", r"^(Turns|Opens) "]
TABS = [r"^(Link|Network|Channel|Flow|Device|Creative|Display|Control|Pylons|Stats|Alerts|Power|Points|Portals|"
        r"Spawns|Crystals|Machines|Graph|Input / Output|Range|Zone|Filter|Players)$", r" page$"]


def group(kind, tip):
    first = tip[0]
    if kind == "Button":  # SideButtons' own element
        return "done"
    for name, pats in (("info", INFO), ("perm", PERM), ("settings", SETTINGS), ("side", SIDE), ("tab", TABS)):
        if any(re.search(p, first) for p in pats):
            return name
    return "page"


def screen_of(shot):
    """Shots of one screen share a prefix: rift_crystal_link -> rift_crystal."""
    parts = shot.split("_")
    return "_".join(parts[:2]) if len(parts) > 2 else parts[0]


def webp(png):
    im = Image.open(png).convert("RGB")
    buf = io.BytesIO()
    im.save(buf, "WEBP", quality=82)
    return base64.b64encode(buf.getvalue()).decode(), im.size


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=str(DIR / "button-map.html"))
    args = ap.parse_args()

    shots = sorted(p.stem.removesuffix(".buttons") for p in DIR.glob("*.buttons.json"))
    if not shots:
        sys.exit("no *.buttons.json: run tools/run_client_export.py first")
    screens, counts = {}, {g: 0 for g in GROUPS}
    for s in shots:
        screens.setdefault(screen_of(s), []).append(s)

    body = []
    for scr, names in screens.items():
        body.append(f'<section><h2 id="{scr}">{html.escape(scr.replace("_", " "))}</h2>')
        for n in names:
            png = DIR / f"{n}.png"
            if not png.exists():
                continue
            buttons = json.loads((DIR / f"{n}.buttons.json").read_text(encoding="utf-8"))
            data, (w, h) = webp(png)
            boxes, rows = [], []
            for i, b in enumerate(buttons):
                g = group(b["kind"], b["tip"])
                counts[g] += 1
                tip = "".join(f'<div class="{"t1" if k == 0 else "t2"}">{html.escape(t)}</div>' for k, t in enumerate(b["tip"]))
                tip += f'<div class="tg" style="color:{GROUPS[g][1]}">{GROUPS[g][0]}</div>'
                boxes.append(f'<div class="bx g-{g}" style="left:{b["x"]}px;top:{b["y"]}px;width:{b["w"]}px;height:{b["h"]}px;'
                             f'border-color:{GROUPS[g][1]}"><div class="tip">{tip}</div></div>')
                rows.append(f'<tr class="g-{g}"><td><span class="dot" style="background:{GROUPS[g][1]}"></span>{GROUPS[g][0]}</td>'
                            f'<td><b>{html.escape(b["tip"][0])}</b></td><td>{html.escape(" / ".join(b["tip"][1:]))}</td></tr>')
            note = "" if buttons else '<p class="none">Drawn by hand: no widget data (see the picture).</p>'
            body.append(f'<div class="shot"><h3>{html.escape(n)}</h3><div class="pic" style="width:{w}px;height:{h}px">'
                        f'<img src="data:image/webp;base64,{data}" width="{w}" height="{h}">{"".join(boxes)}</div>{note}'
                        f'<details><summary>{len(buttons)} buttons</summary><table><tr><th>Where</th><th>Button</th><th>Tooltip</th></tr>'
                        f'{"".join(rows)}</table></details></div>')
        body.append("</section>")

    legend = "".join(f'<label><input type="checkbox" checked data-g="{g}"><span class="dot" style="background:{c}"></span>{t} ({counts[g]})</label>'
                     for g, (t, c) in GROUPS.items())
    nav = " · ".join(f'<a href="#{s}">{html.escape(s.replace("_", " "))}</a>' for s in screens)
    page = f"""<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>DA button map</title>
<style>
body{{font:14px system-ui,sans-serif;background:#1e1e22;color:#ddd;margin:0;padding:16px 24px}}
h1{{margin:0 0 4px}} h2{{border-bottom:1px solid #444;padding-top:12px;text-transform:capitalize}} h3{{font-weight:500;color:#aaa;margin:14px 0 6px}}
.top{{position:sticky;top:0;background:#1e1e22ee;padding:8px 0;z-index:50;border-bottom:1px solid #333}}
.top label{{margin-right:14px;white-space:nowrap;cursor:pointer}} nav{{margin-top:6px;font-size:12px;line-height:1.8}} a{{color:#8cf}}
.dot{{display:inline-block;width:10px;height:10px;border-radius:2px;margin:0 5px 0 3px;vertical-align:middle}}
.pic{{position:relative}} .pic img{{image-rendering:pixelated;display:block}}
.bx{{position:absolute;border:2px solid;box-sizing:border-box;border-radius:2px}}
.bx:hover{{background:#ffffff30;z-index:20}}
.tip{{display:none;position:absolute;left:100%;top:0;margin-left:6px;background:#100010f0;border:2px solid #25005b;outline:1px solid #100010;
 padding:5px 8px;min-width:180px;max-width:360px;font:13px/1.35 monospace;z-index:30;pointer-events:none}}
.bx:hover .tip{{display:block}} .t1{{color:#fff}} .t2{{color:#aaa}} .tg{{margin-top:4px;font-weight:bold}}
table{{border-collapse:collapse;margin:6px 0 10px;font-size:13px}} td,th{{border:1px solid #3a3a3a;padding:3px 8px;text-align:left;vertical-align:top}}
th{{background:#2a2a30}} summary{{cursor:pointer;color:#aaa;margin-top:6px}} .none{{color:#c90}}
body.hide-done .g-done, body.hide-side .g-side, body.hide-settings .g-settings, body.hide-perm .g-perm,
body.hide-info .g-info, body.hide-tab .g-tab, body.hide-page .g-page{{display:none}}
</style></head><body>
<div class="top"><h1>DA button map</h1><div>Hover a box for the button's tooltip and where it should go. Tick to show / hide a group.</div>
<div style="margin-top:6px">{legend}</div><nav>{nav}</nav></div>
{"".join(body)}
<script>
document.querySelectorAll('.top input').forEach(c=>c.addEventListener('change',()=>document.body.classList.toggle('hide-'+c.dataset.g,!c.checked)));
</script></body></html>"""
    Path(args.out).write_text(page, encoding="utf-8")
    print(f"{len(shots)} shots, {sum(counts.values())} buttons -> {args.out}")
    for g, n in counts.items():
        print(f"  {GROUPS[g][0]}: {n}")


if __name__ == "__main__":
    main()
