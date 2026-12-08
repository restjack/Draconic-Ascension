<!--
Notes for the next release, gathered as changes are merged. At release time copy into docs/releases/<version>.md
following TEMPLATE.md, and delete this file.
-->
## Changes

- **Guide is GuideME only (#82):** Draconic Ascension's guide pages now ship for GuideME only; the Patchouli copies
  are gone. The "?" button on Rift screens opens the GuideME page, or says in chat that GuideME is not installed.
- **Jade says what the screens say (#105):** every Draconic Ascension Jade line uses the screen's words and short
  numbers: "Stored: 1.23M / 4M OP (31%)", "In · Out" for flow, "Redstone: With signal" (now also on Rift Crystals and
  Rift devices), the Rift screen's flow, surge and Void limit lines, and times like "5 min".

## Removed / changed

### For players

| What | What happens in your world | What to use now |
|---|---|---|
| Wireless redstone on the Rift Crystal (Send / Give, "Signal N" in the Control row) (#90) | Crystals that were set to Send or Give load as Off; their channel, sides, rates and every other setting are kept. A crystal no longer gives out redstone. Items carrying saved crystal settings load the same way. | Nothing yet: redstone over distance comes back with the Crystal Weave redstone card. |
| Rift Charger failover priority (charger screen and the K page) tried lower numbers first (#149) | It now tries **higher numbers first**, like the Rift Crystal. Saved numbers (0 to 9) are kept as they are, so if you set several chargers' priorities, the order they are tried in flips. Primaries still come before Backups, and pads / areas before card Backups. | Check your chargers on the K page and swap the numbers if you want the old order. |

### For server owners

- **Rift Crystal wireless redstone removed (#90):** old crystals and items with Send / Give load as Off; nothing else
  in their saved data changes. No config or command changes. Mods or scripts listening to the Rift channel signal event
  now only see the Chaotic Draconic Sensor's signal.

- **Rift Charger failover now tries higher numbers first (#149):** same direction as the Rift Crystal's priority. Saved
  priorities (0 to 9) are not changed, so players with several chargers may find them tried in the opposite order.
  No config, command or saved-data changes.

- **GuideME is now recommended:** without GuideME a pack has no in-game Draconic Ascension guide. Nothing else
  changes: no blocks, items, saved data or config keys.
