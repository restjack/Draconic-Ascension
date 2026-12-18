# Shared icons: every action button and tab type (#115, #94)

Same action, same icon on every screen; same tab type, same tab icon and the same name. The sheet is
`textures/gui/ui/` (made from DA's own art by `tools/make_ui_icon_sheet.py`; Info is Brandon's Core's "i"). Code:
`ui.UiIcons` (one entry per icon, the old sprites it replaces, the shared name `ui.draconicascension.icon.*`);
on / off look: `UiIcons.Client.toggleLook` (icon buttons), `wordLook` (worded buttons), `offLook` (off only), `paint`
(hand-drawn). `UiIconsTest` fails when a screen names an action or tab sprite itself, or draws the on / off colours by
hand. The old per-block files stay (owner rule 4). Style rules: [STYLE-GUIDE.md](STYLE-GUIDE.md) section 2.

## Actions

| Action | Icon | Screens that have it |
|---|---|---|
| Info | `bc:info_panel` (Brandon's Core "i") | side column of every DA screen with one |
| Settings | `ui/settings` (the Vault's gear) | side column of every DA screen; Rift Vault side tab; Portal Pedestal and Portal Tablet Settings tab; Crystal Weave card pick |
| Guide | `ui/guide` | Rift Crystal Info page |
| Lock | `ui/lock` | Ward Crystal Settings (team lock); Crystal Weave lock |
| Redstone (opens a redstone page) | `ui/redstone` | Core Monitor side column; Portal Pedestal Settings; Celestial Manipulator (its own pulse mode) |
| Control (on / off + redstone, #482, #488) | `ui/control_on`, `_with`, `_without`, `_off`; `ui/redstone_pulse` (Pulse) | Control side tab and the Control panel's mode rows: Compact Generator, Solar, Compact Core, Rift Crystal, Rift Charger, Mob Grinder, Soul Spawner, Repair Station, Enchanter, Fusion Conductor (Pulse), Celestial Manipulator (its own modes show words), Field, Ward, Rift Magnet, Weave I/O and Tap. The first set `ui/redstone_always`, `_high`, `_low`, `_never` is no longer drawn (files kept) |
| Locate | `ui/locate`, rows `ui/locate_small` | side column: Solar, Fusion Conductor, Rift Charger, Network Monitor, Core Monitor; rows: Field Crystal list, Portal Pedestal portals, Core Monitor |
| Power on / off | `ui/power` | Fusion Conductor (power injectors), Compact Core (channel storage), Rift Magnet, Portal Pedestal (hold power) |
| Auto | `ui/auto` | Fusion Conductor (auto craft) |
| Pause | `ui/pause` | Rift charge page |
| Push output | `ui/push` | Fusion Conductor |
| Pull input | `ui/pull` | none yet |
| Copy / paste / reset settings | `ui/copy`, `ui/paste`, `ui/reset` | Rift Crystal and Rift Device (Settings), Ward Crystal (Settings), Rift Charger and Rift Magnet (box area), Rift Charger (reset) |
| Beams (looks only) | `ui/beams` | Solar Crystal (Settings); the Rift Crystal's Beams is a Settings switch since #248 |
| Fit / follow (3D sides view) | `ui/fit`, `ui/follow` | 3D sides view corner bar |
| Show flows | `ui/overlay` | Crystal Network Monitor (Settings) |
| Show area | `ui/area` | none since #248: Field Crystal, Mob Grinder, Rift Charger and Rift Magnet use a Settings switch (art kept) |
| Injector stack mode | `ui/stack` | Fusion Conductor |
| Sides (open picker) | `ui/sides` | side column: Rift Crystal, Solar, Mob Grinder, Compact Generator, Rift Magnet |
| Side state | `ui/side_off`, `_in`, `_out`, `_both` | Sides window (every block with sides) |
| Less / more | `ui/minus`, `ui/plus` | Rift Crystal (rate, priority, alarms) |
| Add / clear | `ui/add`, `ui/clear` | Rift Magnet and Sensor filters, Crystal Weave, Portal Pedestal, Portal Tablet, Ward map |
| Invert | `ui/invert` | Sensor, Crystal Weave card |
| Search / sort | `ui/search`, `ui/sort` | Rift Vault |
| Pin / unpin / favourite | `ui/pin`, `ui/unpin`, `ui/fav` | Rift charge page (unpin); Portal Pedestal and Portal Tablet points (favourite) |
| Back / previous / next | `ui/back`, `ui/prev`, `ui/next` | Portal Pedestal, Portal Tablet and its wheel (back); Crystal Weave pages (previous / next) |
| Refresh | `ui/refresh` | Portal Pedestal add page, Portal Tablet settings (auto sync), Crystal Weave links |
| Channel / no channel | `ui/channel`, `ui/no_channel` | Rift Charger, Mob Grinder (channel button) |
| New / rename / delete / leave / colour (channel) | `ui/new`, `ui/rename`, `ui/delete`, `ui/leave`, `ui/colour` | Rift Crystal Link and Channel pages |
| Scope: Personal / Team / Public | `ui/scope_personal`, `ui/scope_team`, `ui/scope_public` | Rift channel list and Channel page, Ward Crystal scope (Team, Personal) and "warn my team", Portal Pedestal "Listed for my team" |
| Graph | `ui/graph` | none as a button yet (charts are drawn) |
| Chat waypoint, take XP / levels | `ui/waypoint`, `ui/xp`, `ui/xp_level` | none yet (XP panel uses words, #125) |
| Battery / Upgrade slot | `ui/slot_battery`, `ui/slot_upgrade` | Mob Grinder, Solar, Fusion Conductor (empty-slot icons) |
| Weather: clear / rain / storm | `ui/weather_clear`, `_rain`, `_storm` | Celestial Manipulator (#174; were Draconic Evolution's icons) |
| Time: sunrise / noon / sunset / moonrise / midnight / moonset | `ui/time_sunrise`, `_noon`, `_sunset`, `_moonrise`, `_midnight`, `_moonset` | Celestial Manipulator (#174) |
| Skip days | `ui/skip_days` | Celestial Manipulator (#174) |

## Tab types (#94)

The tab tooltip's first line is the type's name, the same on every screen (`UiIconsTest.tabsUseTheSharedNames`).

| Tab type | Name | Icon | Screens |
|---|---|---|---|
| Power | Power | `ui/tab_power` | Ward Crystal, Portal Pedestal, Solar Crystal |
| Channel | Channel | `ui/tab_channel` | Rift Crystal, Rift Device |
| Flow | Flow | `ui/tab_flow` | Rift Crystal (rate, priority) |
| Network | Network | `ui/tab_network` | Rift Crystal, Rift Device, Crystal Network Monitor (was "Graph") |
| Machines | Machines | `ui/tab_machines` | Crystal Network Monitor |
| Alerts | Alerts | `ui/tab_alerts` | Crystal Network Monitor; Core Monitor (word tab) |
| Stats | Stats | `ui/tab_stats` | Ward Crystal; Core Monitor (word tab) |
| Map | Map | `ui/tab_map` | Ward Crystal |
| Rules | Rules | `ui/tab_rules` | Ward Crystal |
| Points | Points | `ui/tab_points` | Portal Pedestal, Portal Tablet |
| Portals | Portals | `ui/tab_portals` | Portal Pedestal, Portal Tablet (was "Portal") |
| Settings | Settings | `ui/settings` | Portal Pedestal, Portal Tablet, Rift Vault |

## Kept as a block's own icon

A page or button only one block has keeps its own sprite until a second block gets the same kind:

- Pages: Rift Link, Device, Creative (`rift/tab_link`, `tab_device`, `tab_void`); Ward Spawns, Wards, Players;
  Network Monitor Crystals (`catalyst/nodes`); Portal Tablet Capture; Portal Pedestal Add points (`ui/add`); Solar
  Links (the Crystal Binder item).
- Buttons: Rift crystal mode, balance, sigils, meters, surge, alarms' sound; Ward paint, fill, presets, teleport and
  JourneyMap options (`ward_crystal/jm`); Field Crystal filter mode and sort; Network Monitor output mode
  (`catalyst/red_0..2`) and Problems; Rift charge page groups, order, skip batteries (`rift_charge/battery`), revoke;
  Portal Tablet home, party, capture, keys; Sensor watch and hand; Vault fill, deposit,
  restock, pin (lights in the tier colour, STYLE-GUIDE "Toggles").
- Old art kept for a different action (`UiIconsTest.OWN_USE`): the Portal Pedestal's "One portal" switch
  (`gadget/push`), the Crystal Weave card's "Toggle" option (`field_crystal/red_1`).
- Hand-drawn word tabs (Core Monitor) stay words.

## HD redraws (#569)

A block's own icons redrawn in the flat HD style (`tools/make_hd_sprites.py`) go into an `hd/` folder beside the old
16 px pixel art; the old files stay in the jar (owner rule 4) and are no longer drawn for those names.

| Block | Redrawn (`<folder>/hd/`) | Code |
|---|---|---|
| Rift Charger, Charging page | `rift_charge/hd/`: g_armor, g_curios, g_offhand, g_hotbar, g_main, battery, below, revoke, page, slot_charge, slot_discharge (+ `_big` empty-slot hints), order_armor, order_curios, order_held, order_main | `riftcharge.client.ChargeIcons` |

Still old pixel art, to redraw later: `ward_crystal/`, `gadget/`, `rift/`, `rift_vault/`, `catalyst/`, `field_crystal/`.

## Unused old art (kept)

Files no screen draws any more. They stay in the jar (owner rule 4: keep old art); listed here so nobody wires them
back by mistake (#171).

- `rift/tab_extras`: the Rift Crystal's old Extras tab (page removed in #86, button removed in #171).
- `rift_vault/icon_copy`, `icon_paste`, `icon_reset`, `icon_ping`: the Vault's own copy / paste / reset / locate
  icons, replaced by `ui/copy`, `ui/paste`, `ui/reset`, `ui/locate` (#115).
