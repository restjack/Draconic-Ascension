<!--
Release note template. Copy to docs/releases/<version>.md, fill it in, delete the parts that do not apply and this
comment. Same shape as 1.9.x. "Removed / changed" is for releases that take something away or change saved data
(#65 phase 2: removals ship together in one release, e.g. 1.10). Plain short English; no coordinates or
player, world or server names.
-->
Draconic Ascension X.Y.Z for Minecraft 26.1.2 (NeoForge 26.1.2.126 or newer, below 26.2; Java 25). Builds on
[X.Y.W](https://github.com/restjack/Draconic-Ascension/releases/tag/vX.Y.W). <Same / new> Draconic Evolution fork
build, Brandon's Core and CodeChicken Lib as X.Y.W (see "Built and tested with"). <Say whether server and
players must update together: "New blocks / removed blocks: the server and every player update together.">

**Back up your world before updating.** This release removes or changes blocks; see "Removed / changed".

## Changes

- **<What is new or better>:** <one or two lines>.

## Removed / changed

What went away and what happens to it in an existing world. Nothing is lost: placed blocks load as their new form,
items in removed slots move or drop.

### For players

| What | What happens in your world | What to use now |
|---|---|---|
| <Removed block / slot / option> | <e.g. "Placed ones turn into the plain Rift Lamp set to Off with signal; items in chests too."> | <e.g. "The light's mode row (Always on / On with signal / Off with signal)"> |
| <Removed slot> | <e.g. "Items in it move to the fuel slots, or drop on the block if they are full."> | <e.g. "Rift Charger or Energy Transfuser"> |
| <Changed setting> | <e.g. "Sensors set to Energy level now watch Weather; other settings kept."> | <e.g. "Core Monitor"> |

### For server owners

- **Config:** <removed or renamed keys, e.g. "`fieldOxygen` and `fieldFood` in `draconicascension-server.toml` are no
  longer read; the Ward Crystal has its own keys">. Old keys left in the file are ignored. <Or: "No config changes.">
- **Commands:** <e.g. "`/rift alerts` removed"> <Or: "No command changes.">
- **Recipes and quests:** <e.g. "recipes for the removed blocks are gone; quests that asked for them now ask for ...">.
- **Server log:** a line with `[migrations]` for each chunk where old blocks were converted, and one for each item
  dropped from a removed slot.
- **Mods or scripts** that use the removed ids (KubeJS, datapacks, ComputerCraft): <what changed>.

The full list is in the [changelog](https://github.com/restjack/Draconic-Ascension#changelog).

## Requirements

### Built and tested with

Exact versions, from `gradle.properties`. DA refuses older DE, Brandon's Core and CodeChicken Lib builds at start
with a clear message (#455); newer builds of the same line load.

| Mod | Version |
|---|---|
| Minecraft | `26.1.2` |
| NeoForge | `26.1.2.126` (up to below 26.2) |
| Draconic Evolution (fork) | `3.1.4-unofficial-1.48` |
| Brandon's Core | `3.2.1+26.1.2-port.7` |
| CodeChicken Lib | `4.7.0+26.1.2-port.3` |

<Copy the Requirements and "Building Draconic Evolution for 26.1.2" sections from the last release and change the
version numbers.>

Build the release jar with `gradlew build -Prelease` (plain X.Y.Z; any other build is X.Y.Z-dev+<commit>, #464).

SHA-256 of `DraconicAscension-26.1.2-X.Y.Z.jar`: `<hash>`
