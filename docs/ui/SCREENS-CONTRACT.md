# Screen rebuild modules: contract

One page (`screens.html`, built by `python build.py`) shows every Draconic Ascension screen rebuilt on a canvas, working on sample data.
Each screen is one file `screens/<id>.js`. Reference module: `screens/compact_core.js` (read it first). Kit: `kit.js` (read it all).

## Rules

- Source is READ ONLY: `E:\Modding\Draconic-Ascension\src\main\` (and Brandon's Core `E:\Modding\bc-pr\src\main\`, Draconic Evolution `E:\Modding\Draconic-Evolution\src\main\`). Never edit, build or commit there. Never start Minecraft.
- Only write your own `screens/<id>.js`. Do not edit `kit.js`, `shell.html`, `build.py`, `test.js` or other modules. If the kit lacks something, write the helper inside your module (a local function); list it in your report as "kit candidate".
- Port from the Java, do not invent: positions, sizes, colours, strings, tooltips, click behaviour, status/flash messages, chat/action-bar replies. Use the real lang keys through `UI.L(key, ...args)` (the files are loaded: DA, DE, Brandon's Core). Use `§` colour codes for ChatFormatting styles (`§7` GRAY, `§6` GOLD, `§a` GREEN, `§c` RED, `§b` AQUA, `§8` DARK_GRAY, `§e` YELLOW, `§d` LIGHT_PURPLE, `§r` reset).
- What the server would do (state changes, replies): simulate it on the sample state, as in the Java server code (tile `receive` / packet handlers). Replies the server sends: `UI.out.overlay(text)` (action bar), `UI.out.chat(text)`, `UI.out.toast(title, text)`.
- Items have no textures here: draw them with `UI.item(x, y, name, colour, count)`.
- Every control must do something visible or say why not (as the game does). Tooltips exactly as the Java builds them (line order, colours).

## Module shape

```js
(() => {
  UI.screen({
    id: "rift_crystal",            // also the URL #hash
    name: "Rift Crystal",          // picker label
    w: 320, h: 240,                // GUI pixels, from the Java
    pages: ["Channel", "Sides"],   // optional: names of the screen's tabs/pages; s.page is the open one (0-based). Keep s.page in sync when the in-canvas tabs are clicked.
    blurb: "One or two sentences: how you open it in game, which Java file(s) it comes from, what works.",
    init() {},                     // after lang is loaded
    draw() {},                     // paint the whole window for this frame with UI helpers; register hits via the helpers
    tick() {},                     // 20 times a second (sample data movement, flash timeouts)
    key(k) { return false; },      // optional: keys not eaten by a focused text field
    knobs(el, h) {},               // optional sample-data controls (h.seg, h.check, h.range, h.number, h.note) beside the screen
    shots: [{ file: "rift_crystal_channel.png", page: 0, label: "Channel page", verdict: "" }], // one per page: ingame/<file>
    notes: { exact: [...], approx: [...], diff: [...] },  // HTML strings; be honest
  });
})();
```

Screenshot file names: `<id>_<page name lowercase, spaces to _>.png`, or `<id>.png` for a one-page screen. They appear later in `ui/ingame/`; the page shows "not taken yet" until then. If a file with another name for your screen already exists in `ui/ingame/`, use that name.

## Kit cheat sheet (see kit.js for the rest)

- Text: `UI.text(s, x, y, colour, shadow)`, `UI.textC`, `UI.textR`, `UI.label(s, x, y, w, h, colour, {align, shadow, trim})` (GuiText in a box), `UI.width(s)`, `UI.trim(s, w)`, `UI.wrap(s, w)` -> lines.
- Shapes: `UI.fill(x,y,w,h,argb)`, `UI.borderRect(x,y,w,h,bw,fill,border)`, `UI.shaded(x,y,w,h,bw,tl,br,corner,fill)`, `UI.gradV`, `UI.line`.
- Textures: `UI.tex(path,x,y,w,h,u,v,uw,vh)`, `UI.dyn(path,x,y,w,h,border)`; paths: `UI.da("rift/tab_channel")` (DA textures/gui), `UI.gicon(name)` (gadget icons), `UI.themed(name)`, `UI.bc(name)` (Brandon's Core gui).
- Palette (Brandon's Core GuiToolkit.Palette, theme-aware): `UI.P.BG.text()`, `UI.P.Slot.fill()`, `UI.P.SubItem.*`, `UI.P.Ctrl.*`.
- Widgets: `UI.background`, `UI.heading`, `UI.flat3d(x,y,w,h,{label,icon,toggled,disabled,onPress,onRight,tip})`, `UI.button` (createButton), `UI.iconButton`, `UI.themeButton`, `UI.infoButton`, `UI.textField(x,y,w,h,field)` (field = {value,max,filter,onChange,onEnter,colour}), `UI.slider(x,y,w,h,model,{vertical})`, `UI.list(x,y,w,h,count,rowH,state,drawRow)`, `UI.slot`, `UI.slotTex`, `UI.subItem`, `UI.shadedBorder`, `UI.energyBar`, `UI.item`.
- Input: `UI.hit(x,y,w,h,{onPress,onRight,tip,wheel,drag,release})`, `UI.tipIf(x,y,w,h,lines)`, `UI.over(...)`, `UI.mouse`, `UI.shift`, `UI.ticks`, `UI.dark`.
- GadgetView screens: `const v = UI.view("screen.draconicascension.<name>")` gives `v.t`, `v.say`, `v.frame`, `v.toggle`, `v.cycle`, `v.icon`, `v.statusBox`, `v.good`, `v.value`, `v.onOff`.
- Formats: `UI.num` (%,d), `UI.shortNumber` (EnergyCoreGui). Port mod-specific formats (FieldLogic.shortNumber etc.) locally.

## Test

- `node test.js <id>` presses every control on every page (left, right, Shift), types into fields, scrolls, drags, and prints errors and lang keys that were not found. It must print `0 error(s)`.
- `python build.py <id>` writes `test-<id>.html` (open it only if you have a browser tool; the lead checks visually).

## Restyle pass (2026-11-28 23:xx)

The DA screens were reworked to the style rule. What changed: `STYLE-CHECK.md` (before/after table) and `ingame/DONE-FIXES.txt` (which Java files changed). New screenshots are in `ingame/` (old ones in `ingame/old/`; look at both with the Read tool to see the difference). Lang is re-synced (75 keys changed, 144 added).

- Re-read the changed Java for your screen and update your module to the NEW layout: sizes, positions, strings, tooltips, status messages, toggles.
- Kit additions (already in kit.js): `UI.themeButton(x, y, status)` and `UI.infoButton(x, y, lines, onPress, status)` take a `status(text)` callback for ScreenKit's "Light theme / Dark theme / Info panel opened / closed" messages; `UI.loadingMsg()` is ScreenKit.loading(); GadgetView screens get it through `v.frame` and `v.sayText(text)`. Wire the callbacks to your screen's own status line.
- Update every `shots` entry's verdict against the NEW screenshot (what still differs and why).
- `node test.js <id>` must print `0 error(s)` and no missing lang keys.
- Report: time taken, what still differs from the new screenshots, kit candidates.
