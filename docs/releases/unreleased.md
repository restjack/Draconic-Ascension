<!--
Notes for the next release, gathered as changes are merged. At release time copy into docs/releases/<version>.md
following TEMPLATE.md, and delete this file.
-->
## Changes

- **Guide is GuideME only (#82):** Draconic Ascension's guide pages now ship for GuideME only; the Patchouli copies
  are gone. The "?" button on Rift screens opens the GuideME page, or says in chat that GuideME is not installed.

## Removed / changed

### For players

| What | What happens in your world | What to use now |
|---|---|---|
| Wireless redstone on the Rift Crystal (Send / Give, "Signal N" in the Control row) (#90) | Crystals that were set to Send or Give load as Off; their channel, sides, rates and every other setting are kept. A crystal no longer gives out redstone. Items carrying saved crystal settings load the same way. | Nothing yet: redstone over distance comes back with the Crystal Weave redstone card. |

### For server owners

- **Rift Crystal wireless redstone removed (#90):** old crystals and items with Send / Give load as Off; nothing else
  in their saved data changes. No config or command changes. Mods or scripts listening to the Rift channel signal event
  now only see the Chaotic Draconic Sensor's signal.

- **GuideME is now recommended:** without GuideME a pack has no in-game Draconic Ascension guide. Nothing else
  changes: no blocks, items, saved data or config keys.
