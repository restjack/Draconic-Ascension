---
navigation:
  title: "Energy Transport: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:draconic_rift_crystal
  position: 3
---

# Energy Transport: what DA adds

What Draconic Ascension adds to Draconic's **Energy Transport** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Rift Crystal](../energy_network/rift_crystal.md) | Drake to Chaotic, Creative | Wireless power over channels, across dimensions at Chaotic | `rift` (on) |
| [Rift Meter](../energy_network/rift_devices.md), Rift Dimensional Upgrade | - | A channel's flow, store and alarm; lets a lower tier cross dimensions | `rift` (on) |
| [Rift Charger](../energy_network/rift_charger.md), Rift Link Card | Drake to Chaotic | Charges players' armour, tools and Curios | `riftCharging` (on) |
| [Rift Magnet](../energy_network/rift_magnet.md) | Wyvern, Draconic, Chaotic | Pulls items and XP into a buffer | `gadgets` (on) |
| [Field Crystal](../energy_network/field_crystal.md) | Drake to Chaotic | Powers every machine in a box from a crystal network | `fieldCrystal` (on) |
| [Ward Crystal](../energy_network/ward_crystal.md) | Drake to Chaotic | Protects the chunks you paint on its map | `wardCrystal` (on) |
| [Crystal Catalyst](../energy_network/crystal_catalyst.md) | - | Shows where a crystal network's power goes | `machines` (on) |
| [Solar Crystal](../energy_network/solar_crystal.md) | Drake to Chaotic | Power from sunlight | `solarCrystal` (on) |
| [Compact Generator](../energy_network/compact_generator.md) | Drake to Chaotic | A fuel generator well above Draconic's own | `compactGenerator` (on) |
| [Creative Rift Void Crystal](../energy_network/rift_void_crystal.md) | - | Destroys power, for testing; no recipe | - |

Channels and roles: [Rift Channels](../energy_network/rift_channels.md). The member list: [Rift Network Page](../energy_network/rift_network.md).

## Changes to Draconic

None. Draconic's crystals, relays and the Crystal Binder work as before. DA blocks link to Draconic's relay, wireless and I/O crystals with the same **Crystal Binder** and take power from them.

## Off by default

No feature on this page is off. A Ward Crystal's own chunk loading starts off on each ward until you turn it on.
