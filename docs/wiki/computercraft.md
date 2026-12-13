# ComputerCraft (wiki source)

Source text for the wiki (gh-pages is the wiki session's job). With CC: Tweaked installed, a computer next to a DA
block, or on a wired modem attached to it, can read it and change some of its settings. Method names come from the
code (`*Peripheral*` classes and `compat/DAComputers.java`); the type is the name CC shows for the peripheral.

## Rules

- A computer acts as the block's owner, and only does what the block's own screen lets the owner do.
- A block with no owner (placed by a machine or a command, or from an old save) can be read but not changed.
  The Monitor, the Fusion Conductor and the Portal Pedestal are the exceptions: a computer changes them whoever
  owns them.
- Most machines add their methods next to CC's own item, fluid and energy methods on the same peripheral, so scripts
  that use those keep working.
- Redstone control words: `always_on`, `with_signal`, `without_signal`, `always_off`.
- Energy is in OP (the same as RF / FE).

## Blocks and methods

| Block | Type | Methods |
|---|---|---|
| Monitor | `draconic_monitor` | `getWatch`, `getChannel`, `getReactor`, `isLinked`, `isLoaded`, `getStored`, `getCapacity`, `getPercent`, `getInput`, `getOutput`, `getNet`, `getTier`, `isActive`, `stabilizersValid`, `getEta`, `getLimits`, `setActive` |
| Compact Energy Core | `compact_energy_core` | `getEnergy`, `getEnergyCapacity`, `getInputRate`, `getOutputRate`, `getMaxRate`, `getTier`, `getSides`, `setSide(face, "input" or "output" or "off")` |
| Rift Magnet | `rift_magnet` | `getState`, `isEnabled`, `setEnabled`, `getRange`, `getMaxRange`, `setRange`, `getBox`, `setBox`, `getEnergy`, `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getBuffer`, `getStats`, `getFilterMode`, `setFilterMode`, `getFilter`, `addFilter`, `removeFilter`, `getChannel`, `listChannels`, `getChannelInfo`, `setChannel` |
| Rift Charger | `rift_charger` | `getState`, `getTier`, `getName`, `getEnergy`, `getEnergyCapacity`, `getSent`, `getCardCount`, `getItems`, `getRedstoneMode`, `setRedstoneMode` |
| Solar Crystal | `solar_crystal` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getRate`, `getFlow`, `getRedstoneMode`, `setRedstoneMode` |
| Compact Generator | `compact_generator` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getRate`, `getMode`, `getFuel`, `getItems`, `getRedstoneMode`, `setRedstoneMode` |
| Ward Crystal | `ward_crystal` | `getState`, `isActive`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getUpkeep`, `getChunks`, `getFood`, `getRedstoneMode` |
| Fusion Conductor | `fusion_conductor` | `getStatus`, `isCrafting`, `start`, `getLock`, `setLock`, `getBatch`, `setBatch`, `setAutoCraft`, `setPowerInjectors`, `getStats` |
| Portal Pedestal | `dislocator_pedestal` | `getPoints`, `getSpots`, `open`, `openSpot`, `close`, `getEnergy`, `getMaxEnergy`, `status` |
| Sensor | `draconic_sensor` | `getSignal`, `getValue`, `getWatch`, `getStatus`, `getTier`, `getSeen` (read only) |
| Vault | `rift_vault` | `getState`, `getTier`, `getName`, `getChannelName`, `getEnergy`, `getEnergyCapacity`, `getFill`, `getItems`, `getItemCount` (read only) |
| Rift Tank | `rift_tank` | `getState`, `getTier`, `getChannelName`, `getEnergy`, `getEnergyCapacity`, `getFluids`, `getFill` (read only) |
| Mob Grinder tiers | `mob_grinder` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getKills`, `getItems`, `getRedstoneMode`, `setRedstoneMode` |
| Repair Station | `repair_station` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getItems`, `getProgress`, `getRedstoneMode`, `setRedstoneMode` |
| Disenchanter | `disenchanter` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getItems`, `getEnchantments`, `getMode`, `getTarget`, `getAuto`, `getCost`, `getFilter`, `getRedstoneMode`, `setMode("pull" or "split" or "drop")`, `setTarget(id or nil for All)`, `setAuto`, `setFilter(skipCurses, {ids})`, `setRedstoneMode` |
| Enchanter | `enchanter` | `getState`, `getTier`, `getEnergy`, `getEnergyCapacity`, `getJob`, `getLearned`, `getDone`, `getItems`, `getAuto`, `getJobList` (read only) |
| Weave Relay, Weave I/O | `weave_crystal` | `getChannels`, `getChannel(colour)`, `getNames`, `getNetworkName`, `getTier`, `getRedstoneMode`, `setRedstoneMode` (an I/O only) |
