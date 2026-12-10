# Push / Pull card power from crystal links (#178)

Left over from the Rift Vault review (#130). The question: can the Push / Pull card take power from crystal links,
not only from the Cable port?

## What the code says (checked first)

- The vault's power port is a normal Brandon's Core OP capability (and NeoForge FE), registered for every side in
  `RiftVaults` and answered by `VaultTile.energyPort()`. It is there only while the channel's Push / Pull card is set
  to **Cable** and works at this vault ("Here only" set here, or "Every vault").
- A Draconic Evolution **wireless crystal** (`TileCrystalWirelessIO`) finds its receivers with
  `EnergyUtils.getStorage(tile, side)`, the same OP / FE lookup a cable uses, and fills them with
  `EnergyUtils.insertEnergy`. So a wireless crystal linked to the vault already fills the Cable port.
- A Draconic **I/O crystal** on a vault face and DA's own **Field Crystal** (it pushes into every machine in its box
  through the same lookup) fill it too.
- Crystal Weave moves items, fluids and redstone; it has no energy type on main yet, so there is nothing to add for it.

So no new power source is needed: "Cable" already means "cable or crystal". This job is text, a Jade line, a guide
line, a GameTest that proves it, and an export shot.

## Built in this job

- [x] Vault screen, Push / Pull panel: the Cable choice's tooltip and the hint under it say a crystal works too.
- [x] Card tooltip and chat word for the Cable setting unchanged ("Cable"), so no shown name moves.
- [x] Jade: while the vault takes power from its port, a "Push / Pull power" line with its store; with details, how it
      fills (cable or crystal).
- [x] Guide (`rift_vault.md`): a line on crystals, and the catch below.
- [x] GameTest `vault_crystal_fills_cable_port`: a wireless crystal links with the binder's path only while the card
      is on Cable, fills the vault's store, and drops the link once the card is set to Rift channel.
- [x] Export shot `rift_vault_settings_push_cable` (the panel with the card on Cable).

Old saves: nothing saved changes (no new setting, no new card value), so there is no migration.

## The catch (documented, not changed)

DE drops a wireless link a few seconds after the target stops showing a power port. So the crystal must be linked
after the card is set to Cable, and switching the card to Rift channel, taking it out, or moving "Here only" to
another vault breaks the link; link it again after switching back.

## Picked for the owner

- New power choice or text only: **text only** ("Cable" already takes crystals). Others: a third "Crystal" choice in
  the picker (it would do the same as Cable); a port that is always open.
- Shown name of the Cable choice: **kept "Cable"**, the hint and tooltip say "or crystal". Other: rename it
  "Cable / crystal" (a longer segment).
- The dropped link: **documented** in the guide and tooltip. Others: keep a port that takes nothing open while a
  Push / Pull card works here on Rift power (DE keeps the link); a DE fork change to keep links to blocks with no port.

## Left

- [ ] The owner checks in game: link a wireless crystal to a vault with the card on Cable; the store fills.
- [ ] PC hub: export `rift_vault_settings_push_cable` (theme x font x GUI scale 2 and 3).
- [ ] If Crystal Weave gets an energy type (#81) that uses the OP / FE capability, it fills the same port with no
      vault change; add a guide line then.
