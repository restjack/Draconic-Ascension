# Contributing to Draconic Ascension

Thanks for helping. Draconic Ascension is a one-owner project, so every change goes through the owner's review.

## Bugs and ideas

- Use the issue forms ([new issue](https://github.com/restjack/Draconic-Ascension/issues/new/choose)). They ask for the
  versions you run, which most bugs need.
- Check the [wiki](https://restjack.github.io/Draconic-Ascension/) and the [releases](https://github.com/restjack/Draconic-Ascension/releases)
  first: the answer, or a fix, may already be there.
- A way to break a server or reach another player's things is not a normal bug. Report it privately: see
  [SECURITY.md](SECURITY.md).
- Questions and loose ideas belong in [Discussions](https://github.com/restjack/Draconic-Ascension/discussions).

## Building

- Java 25 and the Gradle wrapper: `bash ./gradlew build`.
- The build compiles against jars that are not in this repo. Put the Draconic Evolution fork, Brandon's Core and
  CodeChicken Lib jars in `libs/` (see [Install](README.md#install)), plus the mods in [ci/mods.txt](ci/mods.txt)
  (`bash ci/fetch-mods.sh libs` fetches them).
- Tests: `bash ./gradlew build runGameTestServer` runs the unit tests and every GameTest on a headless server.
  `bash ./gradlew testCounts` prints the totals. Both must show 0 failed.

## Pull requests

Pull requests are welcome, but talk to the owner in an issue first for anything bigger than a small fix.

- Keep one change per pull request.
- Add or update tests: a unit test for plain logic, a GameTest for anything in the world.
- Add one line to [CHANGELOG.md](CHANGELOG.md) under Unreleased for anything a player can notice.
- A new feature gets its own switch in `Features.java`.
- GameTests must not change the global config; set values on the block or the test instead.
- Never commit jars, zips or the `libs/` folder.
- No coordinates, player names, server names or local paths in the repo: the build's public-repo test fails on them.
- Write commits, comments and docs in plain English. Look at the recent history for the style.
- Art must be your own or made for this mod.

## License

Draconic Ascension is under the "Don't Be a Jerk" license (see [LICENSE.md](LICENSE.md)). By opening a pull request
you agree that your change is shared under the same license.
