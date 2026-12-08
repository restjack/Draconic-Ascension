"""Ward Crystal data files (DA 1.2.0): block / item models, blockstates, loot tables, fusion recipes, pickaxe tag, lang.

Usage: python -I tools/make_ward_assets.py
The block model is the Field Crystal slab with the same per-tier textures (the spec mockup uses exactly those); the
renderer adds the rose crystal, rings and dome. Lang text is the spec mockup's wording (Ward Crystal mockup v3).
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
A = os.path.join(RES, "assets", "draconicascension")
D = os.path.join(RES, "data", "draconicascension")
TIERS = ["drake", "wyvern", "draconic", "chaotic"]
COND = [{"type": "neoforge:mod_loaded", "modid": "draconicevolution"}]


def save(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


for i, t in enumerate(TIERS):
    name = f"{t}_ward_crystal"
    save(os.path.join(A, "models", "block", name + ".json"), {
        "parent": "draconicascension:block/field_crystal",
        "textures": {"side": f"draconicascension:block/field_crystal_side_{t}", "top": f"draconicascension:block/field_crystal_top_{t}"}})
    save(os.path.join(A, "blockstates", name + ".json"), {"variants": {"": {"model": f"draconicascension:block/{name}"}}})
    save(os.path.join(A, "items", name + ".json"), {"model": {"type": "minecraft:composite", "models": [
        {"type": "minecraft:model", "model": f"draconicascension:block/{name}"},
        {"type": "minecraft:special", "base": f"draconicascension:block/{name}", "model": {"type": "draconicascension:ward_crystal"}}]}})
    save(os.path.join(D, "loot_table", "blocks", name + ".json"), {
        "neoforge:conditions": COND, "type": "minecraft:block",
        "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": f"draconicascension:{name}"}], "rolls": 1.0}],
        "random_sequence": f"draconicascension:blocks/{name}"})

# Fusion recipes from the spec (every tier; the tier below is the catalyst, Drake starts from a Drake Relay Crystal)
FUSION = [
    ("drake", "draconicevolution:basic_relay_crystal", "draconium", 1_000_000,
     [("draconicevolution:draconium_core", 2), ("minecraft:ender_eye", 2), ("minecraft:crying_obsidian", 2)]),
    ("wyvern", "draconicascension:drake_ward_crystal", "wyvern", 16_000_000,
     [("draconicevolution:wyvern_core", 2), ("draconicevolution:wyvern_energy_core", 2), ("minecraft:shulker_shell", 2)]),
    ("draconic", "draconicascension:wyvern_ward_crystal", "draconic", 128_000_000,
     [("draconicevolution:awakened_core", 2), ("draconicevolution:draconic_energy_core", 2), ("minecraft:nether_star", 2)]),
    ("chaotic", "draconicascension:draconic_ward_crystal", "chaotic", 1_000_000_000,
     [("draconicevolution:chaotic_core", 2), ("draconicevolution:chaos_shard", 2), ("draconicevolution:draconic_energy_core", 2),
      ("draconicevolution:dragon_heart", 1)]),
]
for t, cat, tech, energy, inj in FUSION:
    ingredients = []
    # alternate the kinds round the core, like DE's own recipes
    pool = [x for x, n in inj for _ in range(n)]
    order = sorted(range(len(pool)), key=lambda k: (k % 2, k))
    for k in order:
        ingredients.append({"consume": True, "ingredient": pool[k]})
    save(os.path.join(D, "recipe", "ward_crystal", f"{t}_ward_crystal.json"), {
        "neoforge:conditions": COND, "type": "draconicevolution:fusion_crafting", "catalyst": cat, "ingredients": ingredients,
        "result": {"count": 1, "id": f"draconicascension:{t}_ward_crystal"}, "techLevel": tech, "totalEnergy": energy})

# pickaxe tag
tag_path = os.path.join(RES, "data", "minecraft", "tags", "block", "mineable", "pickaxe.json")
tag = json.load(open(tag_path, encoding="utf-8"))
ids = {v["id"] for v in tag["values"]}
for t in TIERS:
    i = f"draconicascension:{t}_ward_crystal"
    if i not in ids:
        tag["values"].append({"id": i, "required": False})
save(tag_path, tag)

# ---------------------------------------------------------------------------------------------- lang (spec wording)
S = "screen.draconicascension.ward_crystal."
L = {
    "block.draconicascension.drake_ward_crystal": "Drake Ward Crystal",
    "block.draconicascension.wyvern_ward_crystal": "Wyvern Ward Crystal",
    "block.draconicascension.draconic_ward_crystal": "Draconic Ward Crystal",
    "block.draconicascension.chaotic_ward_crystal": "Chaotic Ward Crystal",
    "tooltip.draconicascension.ward_crystal.what": "Link to a relay with the Crystal Binder; keeps the chunks you pick safe from spawns, teleports and griefing. Right-click to set it up.",
    "tooltip.draconicascension.ward_crystal.stats": "Reach %sx%s chunks, up to %s chunks, %s extra loaded, %s OP/t per chunk",
    "hud.draconicascension.ward_crystal.run": "Warding %s chunks · %s OP/t",
    "hud.draconicascension.ward_crystal.low": "Low power · %s chunks · %s OP/t",
    "hud.draconicascension.ward_crystal.down": "Ward down: no power (%s chunks kept)",
    "hud.draconicascension.ward_crystal.off": "Off (redstone) · %s chunks",
    "msg.draconicascension.ward_crystal.alert_at": "Ward at %s %s %s",
    "msg.draconicascension.ward_crystal.alert_low": "Low power, the ward drops in %s",
    "screen.draconicascension.ward_crystal": "Ward Crystal",
    S + "tier.0": "Drake", S + "tier.1": "Wyvern", S + "tier.2": "Draconic", S + "tier.3": "Chaotic",
    S + "on": "On", S + "off": "Off", S + "on_lower": "on", S + "off_lower": "off",
    S + "loading": "Reading the crystal...",
    S + "map_loading": "Reading the map...",
    # top row
    S + "tab.map": "Map", S + "tab.spawns": "Spawns", S + "tab.rules": "Rules", S + "tab.stats": "Stats", S + "tab.power": "Power",
    S + "tab.map.tip": "Map page", S + "tab.spawns.tip": "Spawns page", S + "tab.rules.tip": "Rules page", S + "tab.stats.tip": "Stats page", S + "tab.power.tip": "Power page",
    S + "tab.map.info": "Pick chunks to ward and to keep loaded",
    S + "tab.spawns.info": "Hostile / passive / mob list",
    S + "tab.rules.info": "Teleport lock, griefing guard, extras",
    S + "tab.stats.info": "Blocked spawns by mob and by chunk",
    S + "tab.power.info": "What each option costs, buffer, network",
    S + "preset": "Preset: %s", S + "preset.base": "Base", S + "preset.farm": "Farm", S + "preset.peace": "Peaceful",
    S + "preset.base.info": "No hostiles, no griefing",
    S + "preset.farm.info": "Spawners allowed, endermen locked in, no griefing",
    S + "preset.peace.info": "Nothing spawns (hostile + passive + ambient + water)",
    S + "preset.click": "Click to apply. Changes only filters and rules, not the map.",
    S + "red": "Redstone", S + "red.0": "Ignored", S + "red.1": "On with signal", S + "red.2": "On without signal",
    S + "red.0.short": "ignored", S + "red.1.short": "on with signal", S + "red.2.short": "on without signal",
    S + "red.comparator": "Comparator: buffer fill, 0-15",
    S + "cycle.info": "Click next, right-click back",
    S + "share": "Sharing (FTB Teams)", S + "share.0": "Private", S + "share.1": "Team edits", S + "share.2": "Team views",
    S + "share.info1": "Team edits: members change map and filters",
    S + "share.info2": "Team views: members only look",
    S + "share.info3": "Others outside the team can always view",
    S + "share.owner": "Owner: %s",
    S + "lock": "Owner lock", S + "lock.info1": "Only you can change settings or the map", S + "lock.info2": "Overrides team edit",
    S + "draw": "Current draw", S + "draw.info": "%s OP/t (%s OP/s)", S + "draw.more": "Full breakdown on the Power page",
    S + "bar": "Grace buffer", S + "bar.info1": "%s / %s OP", S + "bar.info2": "%s s of the current draw (%s OP/t)",
    S + "bar.info3": "Filled from the crystal network first",
    S + "info.1": "Link it to the crystal network with the Crystal Binder.",
    S + "info.2": "Reach %s chunks (%sx%s), up to %s chunks, %s extra loaded.",
    S + "info.3": "Bosses, spawners, spawn eggs, breeding, commands, tamed and named mobs are never touched unless you choose.",
    S + "info.4": "Runs %s s on its own buffer when power runs low.",
    S + "status": "Status", S + "status.info1": "Last action, or a summary when idle", S + "status.info2": "Second line: what is switched on",
    # map page
    S + "limits": "Tier limits", S + "limits.reach": "Reach %s chunks around the crystal (%sx%s)",
    S + "limits.max": "Up to %s warded chunks, %s extra loaded", S + "limits.server": "Server cap: %s loaded chunks in total, %s used now",
    S + "chunks": "Chunks %s / %s", S + "reach": "Reach %s (%s×%s)", S + "loaded": "Loaded own + %s / %s", S + "loading_off": "Chunk loading off",
    S + "server": "Server %s / %s",
    S + "tool.ward": "Paint ward", S + "tool.load": "Paint loaded", S + "tool.erase": "Erase",
    S + "tool.ward.info": "Click or drag to add chunks; start on a warded chunk to remove",
    S + "tool.load.info": "Drag over warded chunks to keep them loaded (20,000 OP/t each)",
    S + "tool.erase.info": "Drag to remove ward and loading (right-click does this with any tool)",
    S + "tool.load.needs": "Needs Chunk loading on (anchor toggle)",
    S + "fill": "Fill reach", S + "fill.info1": "Ward every free chunk in reach, nearest first, until the budget runs out",
    S + "fill.info2": "Skips other teams' claims",
    S + "clear": "Clear map", S + "clear.info1": "Remove every chunk except the crystal's own", S + "clear.info2": "Right-click: same",
    S + "opt.ov_claims": "FTB Chunks claims", S + "opt.ov_claims.info1": "Green: your team · Blue: other teams",
    S + "opt.ov_heat": "Spawn heat", S + "opt.ov_heat.info1": "Red tint: blocked spawns per minute in each warded chunk",
    S + "opt.loading": "Chunk loading", S + "opt.loading.info1": "Off by default. On: own chunk always loaded (2,000 OP/t)",
    S + "opt.loading.info2": "and you may paint extra loaded chunks (20,000 OP/t each)", S + "opt.loading.info3": "Off releases every loaded chunk",
    S + "legend.warded": "Warded", S + "legend.loaded": "Kept loaded (stripes)", S + "legend.team": "Your team claim",
    S + "legend.other": "Other team claim", S + "legend.heat": "Blocked spawns",
    S + "hover.1": "Hover or tap a chunk", S + "hover.2": "Drag to paint many", S + "hover.3": "Right-click erases",
    S + "chunk": "Chunk %s, %s", S + "biome.unknown": "Not loaded", S + "out_of_range": "Out of range",
    S + "warded_rate": "Warded · %s blocked / min", S + "warded_down": "Warded, but the ward is down", S + "not_warded": "Not warded",
    S + "crystal_here": "Crystal here", S + "crystal_here_loaded": "Crystal here · own chunk loaded",
    S + "kept_loaded": "Kept loaded (%s OP/t)",
    S + "claim_yours": "Claim: %s (yours)", S + "claim_other": "Claim: %s (can't ward)",
    S + "other_ward": "Another ward covers this too (overlap combines, cost split)",
    # spawns page
    S + "opt.hostile": "Block hostile spawns", S + "opt.hostile.info1": "Zombies, creepers, skeletons, spiders...", S + "opt.hostile.info2": "Bosses never blocked",
    S + "opt.passive": "Block passive spawns", S + "opt.passive.info1": "Animals, water mobs, bats", S + "opt.passive.info2": "Breeding and eggs still work",
    S + "opt.spawners": "Block spawners too", S + "opt.spawners.info1": "Off by default: mob spawners and trial spawners keep working",
    S + "opt.spawners.info2": "Spawn eggs, breeding, commands are never blocked",
    S + "cost_line": "Cost: %s on every warded chunk",
    S + "list": "Mob list", S + "list.0.long": "Off", S + "list.1.long": "Deny: also block ticked mobs", S + "list.2.long": "Allow: block everything except ticked mobs",
    S + "list.0.short": "off", S + "list.1.short": "deny ticked mobs", S + "list.2.short": "allow only ticked mobs",
    S + "sum.allow": "Allow list: only %s ticked mob%s may spawn",
    S + "sum.h_blocked": "Hostile blocked", S + "sum.h_allowed": "Hostile allowed", S + "sum.p_blocked": "passive blocked", S + "sum.p_allowed": "passive allowed",
    S + "sum.denied": "+ %s denied", S + "sum.list_off": "list off",
    S + "search": "Search mobs", S + "search.tip": "Search", S + "search.info1": "Type part of a mob name", S + "search.info2": "Modded mobs show here too",
    S + "egg": "Drop a spawn egg here", S + "egg.label": "Drop a spawn egg",
    S + "egg.info1": "Adds that mob to the list (%s)", S + "egg.info2": "The egg is given back",
    S + "egg.info3": "Hold a spawn egg in your main hand, then click here",
    S + "allow": "allow", S + "deny": "deny",
    S + "col.mob": "Mob", S + "col.allow": "Allow", S + "col.type": "Type", S + "col.blocked": "Blocked/min",
    S + "group.0": "Hostile", S + "group.1": "Ambient", S + "group.2": "Water", S + "group.3": "Passive", S + "group.9": "Other",
    S + "no_match": "No mob matches \"%s\"",
    S + "blocked_here": "Blocked here", S + "allowed_here": "Allowed here",
    S + "list_off_tip": "List is off: tick to use it (turns Deny on)", S + "tick": "Click to tick", S + "untick": "Click to untick",
    # rules page
    S + "h.teleport": "Teleport lock", S + "h.grief": "Griefing guard", S + "h.extras": "Extras",
    S + "opt.tp_leave": "Endermen and shulkers can't leave", S + "opt.tp_leave.info1": "Their teleports out of the ward fail",
    S + "opt.tp_leave.info2": "Keeps an enderman farm's endermen in place",
    S + "opt.tp_enter": "Endermen and shulkers can't come in", S + "opt.tp_enter.info1": "Teleports into the ward from outside fail",
    S + "opt.tp_player": "Players: lock pearls and chorus fruit", S + "opt.tp_player.info1": "Opt-in. Server config can disable it",
    S + "opt.tp_player.info2": "Ender pearls and chorus fruit can't cross the edge",
    S + "opt.grief_pick": "Endermen can't pick up blocks", S + "opt.grief_pick.info1": "Also other mob griefing (ravagers, silverfish...)",
    S + "opt.grief_blast": "Creeper, ghast, wither blasts don't break blocks", S + "opt.grief_blast.info1": "Players and mobs still take damage",
    S + "opt.grief_blast.info2": "Player TNT is not changed",
    S + "opt.journeymap": "Show warded chunks on JourneyMap", S + "opt.journeymap.info1": "Only when JourneyMap is installed",
    S + "opt.journeymap.info2": "Team members see it too",
    S + "opt.clear": "Clear hostiles when the ward starts", S + "opt.clear.info1": "Off by default. Tamed, named and bosses are spared",
    S + "opt.clear.info2": "One-time 250k OP per chunk",
    S + "opt.warn": "Low-power warning to team", S + "opt.warn.info1": "Action-bar message within 64 blocks + Network Monitor alert",
    S + "free": "free", S + "one_off": "one-off", S + "cfg_off": "Disabled in the server config",
    # stats page
    S + "big": "Blocked spawns per minute", S + "big.info1": "All warded chunks together",
    S + "big.info2": "Only counts while someone is near (spawns need a player within 128 blocks)",
    S + "big.label": "Blocked / min", S + "since": "since start %s",
    S + "graph": "Last 30 minutes", S + "graph.info1": "Blocked spawns per minute", S + "graph.info2": "Dips: nobody near, or the ward was down",
    S + "graph.30": "30 min",
    S + "by_mob": "By mob", S + "by_chunk": "By chunk (click to show)",
    S + "nothing_yet": "Nothing blocked yet", S + "not_running": "Ward is not running",
    S + "rate": "%s blocked / min", S + "share_of": "%s%% of all blocked spawns", S + "per_min": "%s / min",
    S + "chunk_click": "Click to open the Map with this chunk marked",
    # power page
    S + "ptable": "Power breakdown", S + "ptable.info1": "Per tick, at the current settings",
    S + "ptable.info2": "Numbers come from the server config (costMultiplier etc.)",
    S + "col.item": "Item", S + "col.rate": "Rate", S + "total": "Total", S + "flat": "flat",
    S + "row.chunks": "Warded chunks", S + "row.passive": "Passive, water, ambient", S + "row.tp_leave": "Teleport lock: leave",
    S + "row.tp_enter": "Teleport lock: enter", S + "row.tp_player": "Player pearls / chorus", S + "row.grief_pick": "No enderman pickup",
    S + "row.grief_blast": "No blast block damage", S + "row.own_load": "Chunk loading: own chunk", S + "row.extra_load": "Extra loaded chunks",
    S + "buffer": "Grace buffer", S + "buffer.info1": "Holds %s s of the current draw",
    S + "buffer.info2": "Low-power warning as soon as the network falls short", S + "buffer.info3": "Restarts at %s%% after a drop",
    S + "buffer.s": "Buffer %s s of %s s", S + "comparator": "Comparator: %s",
    S + "net": "Crystal network", S + "net.info1": "Linked with the Crystal Binder, like the Field Crystal",
    S + "net.info2": "Shows up as a node in the Crystal Network Monitor",
    S + "linked": "Linked: %s relay crystal%s", S + "net_in": "Network in: %s OP/t",
    S + "state.0": "State: Running", S + "state.1": "State: Low power", S + "state.2": "State: Down: no power", S + "state.3": "State: Off (redstone)",
    S + "integrations": "Monitor, HUD, JourneyMap",
    # status line
    S + "sum.low": "Low power: ward drops in %s s. Add power to the crystal network.",
    S + "sum.down": "Ward down: no power. Chunks kept, filters off.",
    S + "sum.off": "Off: redstone mode wants a signal and there is none.",
    S + "sum.off2": "Off: redstone mode wants no signal and there is one.",
    S + "sum.cap": "%s chunk(s) not loaded: the server cap of %s loaded chunks is reached.",
    S + "sum.run": "Running. %s / %s chunks warded, %s spawns blocked / min.",
    S + "w.allow_only": "Allow list only", S + "w.hostile": "Hostile", S + "w.passive": "Passive", S + "w.deny": "Deny list",
    S + "w.tp": "TP lock", S + "w.grief": "No griefing", S + "w.loaded_n": "Loaded %s", S + "w.locked": "(locked)",
    S + "w.warded": "Warded", S + "w.removed": "Removed", S + "w.loaded": "Loaded", S + "w.unloaded": "Unloaded",
    # flashes
    S + "msg.info": "Info: hover any button for what it does. Power and range on the Power page.",
    S + "msg.page": "%s page.",
    S + "msg.preset": "Preset %s applied: %s.",
    S + "msg.red": "Redstone: %s.",
    S + "msg.share": "Sharing: %s.",
    S + "msg.toggle": "%s: %s.",
    S + "msg.toggle_cost": "%s: %s. Cost %s per chunk.",
    S + "msg.tool": "Tool: %s.",
    S + "msg.filled": "Filled %s chunk%s, nearest first. %s / %s used.",
    S + "msg.fill_none": "Nothing to add: %s / %s used.",
    S + "msg.cleared": "Map cleared: only the crystal's chunk is warded.",
    S + "msg.out_of_range": "Out of range: %s reaches %s chunk%s (%s×%s).",
    S + "msg.other_claim": "%s claims this chunk. Wards can't cover another team's claim.",
    S + "msg.no_budget": "No chunks left: %s / %s. Erase some or use a higher tier.",
    S + "msg.own_chunk": "The crystal's own chunk always stays warded.",
    S + "msg.own_load": "Own chunk: use the anchor toggle (%s OP/t).",
    S + "msg.ward_first": "Ward the chunk first, then paint it loaded.",
    S + "msg.no_load_tier": "%s tier only loads its own chunk.",
    S + "msg.load_cap": "Loaded cap reached: %s / %s for %s.",
    S + "msg.server_cap": "Server cap reached: %s loaded chunks.",
    S + "msg.loading_off_tool": "Chunk loading is off. Turn on the anchor toggle first.",
    S + "msg.painted": "%s %s chunk%s. %s / %s warded, %s / %s extra loaded. Draw %s OP/t.",
    S + "msg.list": "Mob list: %s.",
    S + "msg.mob_added": "%s added to the %s list.",
    S + "msg.mob_removed": "%s removed from the %s list.",
    S + "msg.egg": "%s spawn egg: added to the %s list. Egg returned.",
    S + "msg.no_egg": "Hold a spawn egg in your main hand, then click here.",
    S + "msg.filter": "Filter: \"%s\"",
    S + "msg.filter_clear": "Filter cleared.",
    S + "msg.chunk_marked": "Chunk %s, %s: %s blocked / min. Marked on the map.",
    S + "msg.no_edit": "Only the owner can change this ward (sharing: %s).",
    S + "msg.owner_only": "Only the owner can change sharing and the lock.",
    S + "msg.plock_off": "Player teleport lock is disabled in the server config.",
    S + "msg.load_off_cfg": "Chunk loading is disabled in the server config.",
    # Crystal Network Monitor (id crystal_catalyst)
    "screen.draconicascension.crystal_catalyst.node.ward": "Ward: %s chunks, %s OP/t",
    "screen.draconicascension.crystal_catalyst.alert.ward_low": "Ward Crystal low on power: drops in %s s",
    "screen.draconicascension.crystal_catalyst.alert.ward_down": "Ward Crystal is down: no power",
}
lang_path = os.path.join(A, "lang", "en_us.json")
lang = json.load(open(lang_path, encoding="utf-8"))
lang.update(L)
save(lang_path, lang)
print(f"ward assets written; {len(L)} lang keys")
