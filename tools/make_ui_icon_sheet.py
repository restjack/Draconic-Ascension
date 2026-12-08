"""Fill the shared icon sheet (#115, tab icons #94) from DA's own per-block sprites.

Usage: python -I tools/make_ui_icon_sheet.py
Copies each source png below to src/main/resources/assets/draconicascension/textures/gui/ui/<name>.png when that file
is missing (a shared icon drawn by another tool, e.g. ui/power from make_ui_action_icons.py, is never overwritten).
The old files stay (owner rule 4). Names: ui.UiIcons and docs/ui/ICONS.md. Only DA's own art; nothing downloaded.
"""
import os
import shutil

GUI = os.path.join("src", "main", "resources", "assets", "draconicascension", "textures", "gui")

# shared name -> DA sprite it starts from (STYLE-GUIDE section 2: the first one listed under "Today")
SOURCES = {
    "guide": "rift/help",
    "settings": "rift_vault/icon_settings",
    "permissions": "rift/key",
    "lock": "ward_crystal/lock",
    "redstone": "gadget/redstone",
    "redstone_output": "rift/alarm_redstone",
    "pause": "rift_charge/pause",
    "push": "gadget/push",
    "pull": "rift/face_pull",
    "copy": "ward_crystal/copy",
    "paste": "ward_crystal/paste",
    "reset": "rift_charge/reset",
    "beams": "rift/meter_flow",
    "overlay": "catalyst/overlay",
    "area": "gadget/area",
    "minus": "rift/minus",
    "plus": "rift/plus",
    "add": "gadget/add",
    "clear": "gadget/clear",
    "invert": "gadget/invert",
    "search": "rift_vault/icon_search",
    "sort": "rift_vault/icon_sort",
    "pin": "rift_charge/pin",
    "unpin": "rift_charge/unpin",
    "fav": "gadget/fav",
    "back": "gadget/back",
    "prev": "rift_charge/prev",
    "next": "rift_charge/next",
    "refresh": "gadget/sync",
    "channel": "rift_charge/channel",
    "no_channel": "rift_charge/no_channel",
    "new": "rift/ch_new",
    "rename": "rift/ch_rename",
    "delete": "rift/ch_delete",
    "leave": "rift/ch_leave",
    "colour": "rift/ch_colour",
    "waypoint": "ward_crystal/jm",
    "xp": "gadget/take_xp",
    "xp_level": "gadget/take_level",
    "graph": "rift/graph",
    "scope_personal": "rift/vis_private",
    "scope_team": "rift/vis_team",
    "scope_public": "rift/vis_public",
    "tab_power": "ward_crystal/tab_power",
    "tab_channel": "rift/tab_channel",
    "tab_flow": "rift/cmp_flow",
    "tab_network": "rift/tab_network",
    "tab_machines": "catalyst/machines",
    "tab_alerts": "catalyst/alerts",
    "tab_stats": "ward_crystal/tab_stats",
    "tab_map": "ward_crystal/tab_map",
    "tab_rules": "ward_crystal/tab_rules",
    "tab_points": "gadget/points",
    "tab_portals": "gadget/portals",
}


def main():
    out = os.path.join(GUI, "ui")
    os.makedirs(out, exist_ok=True)
    for name, src in SOURCES.items():
        dst = os.path.join(out, name + ".png")
        if not os.path.exists(dst):
            shutil.copyfile(os.path.join(GUI, src + ".png"), dst)
            print("ui/" + name, "<-", src)


if __name__ == "__main__":
    main()
