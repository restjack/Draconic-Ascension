# Changing the config in game (wiki source)

Source text for the wiki (gh-pages is the wiki session's job). Issue #75. The command table is in
`docs/ui/COMMANDS.md`.

Draconic Ascension keeps its settings in three files in `config/`: `draconicascension-common.toml`,
`draconicascension-server.toml` (a world's own copy in `<world>/serverconfig/` wins for that world) and
`draconicascension-startup.toml`. In single player the Mods list's Config button edits them. On a dedicated server
that screen can't reach the server's files, so ops use `/da config`.

## Commands (ops only)

- `/da config list <file>`: the file's sections. `<file>` is `common`, `server` or `startup`.
- `/da config list <file> <section>`: what is in one section: its smaller sections, then each option with its value.
  An option marked "(needs a restart)" is read only when the world starts.
- `/da config get <file> <path>`: one option: its value, default, what it allows (true or false, a number from ... to
  ..., one of a few words) and its comment from the file.
- `/da config set <file> <path> <value>`: changes the option. The value is checked first; a wrong type or a number out
  of range is refused, and the reply says what the option takes. The new value is saved to the file and loaded at
  once, like an edited file: every feature uses it, and players get the new numbers (tooltips, Jade, screens) without
  rejoining. The reply names the old and the new value. Other ops see the change too.

`<path>` is the option's place in the file, sections joined with dots: `portalPedestal.costs.openingCost`,
`guardianRespawn.cooldownHours`. Tab completes the file and the path, one section at a time.

Examples:

```
/da config list server
/da config list server guardianRespawn
/da config get server guardianRespawn.cooldownHours
/da config set server guardianRespawn.cooldownHours 12
/da config set common portalPedestal.costs.openingCost 250_000
```

Numbers may use `_` or `,` between digits. `true` / `false` also take `on` / `off`.

## Options that need a restart

A few options are read only when a block loads or the game starts (energy buffers of placed blocks, the Ward Crystal's
range, `packInstaller` in the startup file). `/da config set` saves them, and the reply says the value waits for a
world or server restart; placed blocks keep the old value until then. `/da config get` shows the same note.

## Not here

- The client file (`draconicascension-client.toml`) is each player's own: the Mods list's Config button edits it.
- List options are edited in the file.
- Feature switches have their own command, `/da feature <key> on|off` (then `/reload`).
