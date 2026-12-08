"""Draw the Ward Crystal screen's 16 px icons from the spec mockup's pixel maps (Ward Crystal mockup v3, 2026-11-27).

Usage: python -I tools/make_ward_icons.py [out dir]
Default out dir: src/main/resources/assets/draconicascension/textures/gui/ward_crystal

Same method as the mockup page and make_field_icons.py: each 12x12 map is placed at (2, 2) on a 16x16 canvas, overlays
(list deny / allow marks, the clear-map X) are merged on top, then every empty pixel touching a coloured one (4-neighbour)
gets the dark outline. The maps below are copied verbatim from the mockup; do not edit one without the other.
"""
import os
import sys
from PIL import Image

PAL = {"A": "#a8dcff", "a": "#3a7ab8", "M": "#b8b8c6", "g": "#60606c", "W": "#f2f2f6", "R": "#e82a2a", "r": "#6a1010", "G": "#4cd05a", "k": "#1e7a2a", "O": "#ff9a1f", "Y": "#ffe066", "P": "#a850ff", "p": "#5a2a9a", "B": "#8a5a2a", "S": "#f0a5b0", "q": "#db635f", "K": "#26262c", "T": "#4ff0e0"}
MAPS = {
    "tab_map": """
MMMMMMMMMMMM
M...M...M..M
M...M...M..M
M...M...M..M
MMMMMMMMMMMM
M...MAAAM..M
M...MAaAM..M
M...MAAAM..M
MMMMMMMMMMMM
M...M...M..M
M...M...M..M
MMMMMMMMMMMM""",
    "tab_spawns": """
....aaaa....
...aAAAAa...
..aAAkAAAa..
..aAAAAAka..
.aAkAAAAAAa.
.aAAAAkAAAa.
.aAAAAAAAka.
.aAkAAAAAAa.
.aAAAAkAAAa.
..aAAAAAAa..
...aAAAAa...
....aaaa....""",
    "tab_rules": """
.aaaaaaaaaa.
.aAAAAAAAAa.
.aAAAAWAAAa.
.aAAAWWWAAa.
.aAAAAWAAAa.
.aAAAAAAAAa.
.aAAAAAAAAa.
..aAAAAAAa..
..aAAAAAAa..
...aAAAAa...
....aAAa....
.....aa.....""",
    "tab_stats": """
............
.........AA.
.........AA.
......AA.AA.
......AA.AA.
......AA.AA.
...AA.AA.AA.
...AA.AA.AA.
...AA.AA.AA.
AA.AA.AA.AA.
AA.AA.AA.AA.
MMMMMMMMMMMM""",
    "tab_power": """
.......OOOO.
......OYYO..
.....OYYO...
....OYYO....
...OYYOOOOO.
..OYYYYYYYO.
..OOOOOYYO..
.....OYYO...
....OYYO....
...OYYO.....
..OYO.......
..OO........""",
    "pre_base": """
.....RR.....
....RRRR....
...RRRRRR...
..RRRRRRRR..
.RRRRRRRRRR.
..MMMMMMMM..
..MBBMMAAM..
..MBBMMAAM..
..MBBMMMMM..
..MBBMMMMM..
..MBBMMMMM..
GGGGGGGGGGGG""",
    "pre_farm": """
gggggggggggg
g..g..g..g.g
g..g.Og..g.g
g..gOYOg.g.g
g..gOYYO.g.g
g..OYYYO.g.g
g..OYYOg.g.g
g..gOOg..g.g
g..g..g..g.g
g..g..g..g.g
g..g..g..g.g
gggggggggggg""",
    "pre_peace": """
....SS......
...SWWS.....
..SWYYWS....
...SWWS.....
....SS......
.....k......
.....k..kk..
.kk..k.kGk..
.kGk.kkGk...
..kkGk......
.....k......
GGGGGGGGGGGG""",
    "hostile": """
GGGGGGGGGGGG
GkGGGGGGGGkG
GGKKGGGGKKGG
GGKKGGGGKKGG
GGGGGGGGGGGG
GGGGKKKKGGGG
GGGKKKKKKGGG
GGGKKKKKKGGG
GGGKKGGKKGGG
GGGGGGGGGGGk
GkGGGGGGkGGG
GGGGGGGGGGGG""",
    "passive": """
SSSSSSSSSSSS
SSSSSSSSSSSS
SWKSSSSSSKWS
SWKSSSSSSKWS
SSSSSSSSSSSS
SSSqqqqqqSSS
SSSqKqqKqSSS
SSSqqqqqqSSS
SSSSSSSSSSSS
SSSSSSSSSSSS
SSSSSSSSSSSS
SSSSSSSSSSSS""",
    "list_0": """
MMMMMMMMMMMM
M..........M
M.WW.WWWWW.M
M..........M
M.WW.WWWW..M
M..........M
M.WW.WWWWW.M
M..........M
M.WW.WWW...M
M..........M
M..........M
MMMMMMMMMMMM""",
    "x_over": """
............
............
............
............
............
............
............
.......R...R
........R.R.
.........R..
........R.R.
.......R...R""",
    "v_over": """
............
............
............
............
............
............
............
...........G
..........G.
.......G.G..
........G...
............""",
    "bigx": """
R..........R
.R........R.
..R......R..
...R....R...
....R..R....
.....RR.....
.....RR.....
....R..R....
...R....R...
..R......R..
.R........R.
R..........R""",
    "sword": """
..........WW
.........WMW
........WMW.
.......WMW..
......WMW...
.....WMW....
..g.WMW.....
...gMW......
....gg......
...gBgg.....
..BB..g.....
..B.........""",
    "tp_leave": """
............
............
aaaaaaa.....
a.....a.....
a.PPP.a..W..
a.PTP.a..WW.
a.PPP.WWWWWW
a.....a..WW.
a.....a..W..
aaaaaaa.....
............
............""",
    "tp_enter": """
............
............
aaaaaaa.....
a.....a.....
a.PPP.a.W...
a.PTP.aWW...
a.PPPWWWWWWW
a.....aWW...
a.....a.W...
aaaaaaa.....
............
............""",
    "tp_player": """
....pppp....
..ppPPPPpp..
.pPPTTTTPPp.
.pPTTKKTTPp.
pPPTKKKKTPPp
pPPTKKKKTPPp
pPPTTKKTTPPp
.pPPTTTTPPp.
.pPPPPPPPPp.
..ppPPPPpp..
....pppp....
............""",
    "g_pick": """
....gggg....
....gPgP....
....gggg....
.....gg.....
.GGG.gg.....
.BBBggggg...
.BBB.gg..g..
.....gg.....
.....g.g....
.....g.g....
....g...g...
....g...g...""",
    "g_blast": """
.....Y......
..Y..O...Y..
...OOYOO....
..OYYWYYO.Y.
Y.OYWWWYO...
..OYWWWYOO..
.OOYYWYYO...
...OOYOO.Y..
.Y..OOO.....
......Y.....
..BBBBBBBB..
..BGBGBBGB..""",
    "paint_ward": """
AAAAA.......
AaaaA.......
AaaaA.......
AaaaA.....MM
AAAAA....MWM
........MWM.
.......MWM..
......BMM...
.....BBB....
....BBB.....
...BBB......
...BB.......""",
    "erase": """
............
......SSSS..
.....SSSSSS.
....SSSSSSS.
...WSSSSSS..
..WWWSSSS...
.WWWWWSS....
.WWWWWW.....
..WWWW......
...WW.......
............
MMMMMMMMMMMM""",
    "fill": """
AA.AA.AA.AAA
A..........A
..aaaaaaaa..
A.aAAaaAAa.A
A.aAAaaAAa.A
..aaaaaaaa..
..aaaaaaaa..
A.aAAaaAAa.A
A.aAAaaAAa.A
..aaaaaaaa..
A..........A
AAA.AA.AA.AA""",
    "claims": """
.MGGGGGG....
.MGGGGGGG...
.MGGkGGGGG..
.MGGGGGGG...
.MGGGGGG....
.M..........
.M..........
.M..........
.M..........
.M..........
.M..........
MMM.........""",
    "heat": """
.....R......
....RR......
....ROR.....
...ROOR..R..
...ROYOR.RR.
..ROOYORROR.
..ROYYYOOOR.
.ROYYWYYOOR.
.ROYWWWYYOR.
.ROYYWWYYOR.
..ROYYYYOR..
...RRRRRR...""",
    "anchor": """
....YYYY....
....Y..Y....
....YYYY....
.....YY.....
..YYYYYYYY..
.....YY.....
.....YY.....
.Y...YY...Y.
.YY..YY..YY.
..YY.YY.YY..
...YYYYYY...
.....YY.....""",
    "jm": """
....AAAA....
...AaaaaA...
..AaaWWaaA..
..AaWWWWaA..
..AaWWWWaA..
..AaaWWaaA..
...AaaaaA...
...AaaaaA...
....AaaA....
.....AA.....
.GGGGGGGGGG.
GGkGGGkGGGkG""",
    "warn": """
.....YY.....
.....YY.....
....YYYY....
....YKKY....
...YYKKYY...
...YYKKYY...
..YYYKKYYY..
..YYYKKYYY..
.YYYYYYYYYY.
.YYYYKKYYYY.
YYYYYYYYYYYY
............""",
    "red_0": """
...MMMMMM...
..M......M..
.M........M.
M...rRRr...M
M..rRRRRr..M
M..RRRRRR..M
M..RRRRRR..M
M..rRRRRr..M
M...rRRr...M
.M........M.
..M......M..
...MMMMMM...""",
    "red_1": """
.....YY.....
....YRRY....
....RRRR....
.....RR.....
.....BB.....
.....BB.....
.....BB.....
.....BB.....
.....BB.....
.....BB.....
.....BB.....
....BBBB....""",
    "share_2": """
...AA.......
..AAAA......
..AAAA..TT..
...AA..TTTT.
.......TTTT.
.AAAAAA.TT..
AAAAAAAA....
AAAAAAA.TTTT
AAAAAA.TTTTT
.......TTTTT
............
............""",
    "lock": """
...MMMMMM...
..M......M..
..M......M..
..M......M..
.YYYYYYYYYY.
.YOOOOOOOOY.
.YOOOKKOOOY.
.YOOOKKOOOY.
.YOOOOKOOOY.
.YOOOOKOOOY.
.YOOOOOOOOY.
.YYYYYYYYYY.""",
    "theme": """
....WWWW....
..WWWWKKKK..
.WWWWWKKKKK.
.WWWWWKKKKK.
WWWWWWKKKKKK
WWWWWWKKKKKK
WWWWWWKKKKKK
WWWWWWKKKKKK
.WWWWWKKKKK.
.WWWWWKKKKK.
..WWWWKKKK..
....WWWW....""",
    "info": """
....AAAA....
..AAAAAAAA..
.AAAAWWAAAA.
.AAAAWWAAAA.
AAAAAAAAAAAA
AAAAWWWAAAAA
AAAAAWWAAAAA
AAAAAWWAAAAA
.AAAAWWAAAA.
.AAAWWWWAAA.
..AAAAAAAA..
....AAAA....""",
    # ---- DA 1.3.0: Wards page, zoom, locate, copy / paste
    "tab_wards": """
............
.S..AAAAAAA.
SqS.........
.S..AAAAA...
............
.S..AAAAAAA.
SqS.........
.S..AAAA....
............
.S..AAAAAAA.
SqS.........
.S..AAAAAA..""",
    # ---- #110: Players page (Oxygen and Food, moved from the Field Crystal); a player with an air bubble. Not in the v3 mockup.
    "tab_players": """
....aaaa..A.
...aAAAAa.aA
...aAAAAa..A
...aAAAAa...
....aaaa....
..aaaaaaaa..
.aAAAAAAAAa.
.aAAAAAAAAa.
.aAaAAAAaAa.
.aAaAAAAaAa.
...aAAAAa...
...aAaaAa...""",
    "zoom_reset": """
..aaaaa.....
.aAAAAAa....
aAAAWAAAa...
aAAWWAAAa...
aAAAWAAAa...
aAAAWAAAa...
aAAWWWAAa...
.aAAAAAa....
..aaaaaMM...
.......MMM..
........MMM.
.........MM.""",
    "locate": """
............
............
....pppp....
..ppWWWWpp..
.pWWWPPWWWp.
pWWWPKKPWWWp
pWWWPKKPWWWp
.pWWWPPWWWp.
..ppWWWWpp..
....pppp....
............
............""",
    "copy": """
MMMMMMM.....
MWWWWWM.....
MWKKKWM.....
MWWWAAAAAAA.
MWKKAWWWWWA.
MWWWAWKKKWA.
MMMMAWWWWWA.
....AWKKKWA.
....AWWWWWA.
....AWKKWWA.
....AWWWWWA.
....AAAAAAA.""",
    "paste": """
...MMMMM....
.BBMKKKMBB..
.BWWWWWWWB..
.BWKKKKKWB..
.BWWWWWWWB..
.BWKKKKWWB..
.BWWWWWWWB..
.BWKKKKKWB..
.BWWWWWWWB..
.BWKKKWWWB..
.BWWWWWWWB..
.BBBBBBBBB..""",
    "pattern": """
MMMMMMMMMMMM
MSSSMSSSM..M
MSSSMSSSM..M
MSSSMSSSM..M
MMMMMMMMMMMM
M...MSSSMSSM
M...MSSSMSSM
M...MSSSMSSM
MMMMMMMMMMMM
MSSSM...MSSM
MSSSM...MSSM
MMMMMMMMMMMM""",
    "reset_all": """
...RRRRR....
..R.....R.R.
.R.......RR.
R.......RRR.
R...........
R...........
R...........
R..........R
.R........R.
..R......R..
...RRRRRR...
............""",
}

OUTLINE = "#14141a"


def sub(m, table):
    return "".join(table.get(c, c) for c in m)


# Derived icons, exactly as the mockup builds them
MAPS["paint_load"] = sub(MAPS["paint_ward"], {"A": "Y", "a": "O"})
MAPS["red_2"] = sub(MAPS["red_1"], {"R": "r", "Y": "."})
MAPS["list_1"] = MAPS["list_0"]
MAPS["list_2"] = MAPS["list_0"]
MAPS["share_0"] = "\n".join(r[:8].replace("T", ".") + "...." for r in MAPS["share_2"].strip("\n").split("\n"))
MAPS["share_1"] = sub(MAPS["share_2"], {"T": "g"})
MAPS["clear"] = MAPS["tab_map"]
MAPS["spawner"] = MAPS["pre_farm"]
OVER = {"list_1": "x_over", "list_2": "v_over", "clear": "bigx"}
SKIP = {"x_over", "v_over", "bigx", "theme", "info"}  # overlays only; theme / info come from Brandon's Core


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def draw(name):
    rows = MAPS[name].strip("\n").split("\n")
    over = MAPS[OVER[name]].strip("\n").split("\n") if name in OVER else None
    grid = [[None] * 16 for _ in range(16)]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = PAL.get(ch)
            if over and PAL.get(over[y][x]):
                c = PAL[over[y][x]]
            if c:
                grid[y + 2][x + 2] = c
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = grid[y][x]
            if not c and any(0 <= y + dy < 16 and 0 <= x + dx < 16 and grid[y + dy][x + dx]
                             for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                c = OUTLINE
            if c:
                px[x, y] = rgb(c)
    return img


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "..", "src", "main", "resources", "assets", "draconicascension", "textures", "gui", "ward_crystal")
    os.makedirs(out, exist_ok=True)
    n = 0
    for name in MAPS:
        if name in SKIP:
            continue
        rows = MAPS[name].strip("\n").split("\n")
        assert len(rows) == 12 and all(len(r) == 12 for r in rows), name
        draw(name).save(os.path.join(out, name + ".png"))
        n += 1
    print(f"wrote {n} icons to {out}")


if __name__ == "__main__":
    main()
