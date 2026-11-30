# Cloud build test

**Verdict: Builds with setup.** The cloud can build and unit-test DA once it uses the `Draconic-Ascension` cloud environment (extra network hosts) and runs the setup script below. The current tip of `drake-rename-kit-soulbound` (2b62a99) has one compile error in DA code, see step 5. The commit before the Soulbound module (7ec1cc1) builds clean and passes all 97 unit tests.

Tested 2026-11-30 on branch `cloud-build-test` (made from `drake-rename-kit-soulbound` at 2b62a99). No mod code was changed and no jars were committed.

## Results

| Step | Result | Time | Detail |
|---|---|---|---|
| 1. Java | Pass, after install | 14 s | Only JDK 21 was present (`/usr/lib/jvm/java-21-openjdk-amd64`). No sdkman. `apt-get install -y openjdk-25-jdk-headless` worked first try (Ubuntu 24.04 package, 25.0.5.1). |
| 2. Network, Default environment | Fail | under 1 min | Only `services.gradle.org`, `plugins.gradle.org`, `repo1.maven.org` and `github.com` got through. Everything else was refused by the proxy: `403 Forbidden (agent proxy: no rule or network setting allows this host)`. |
| 2. Network, `Draconic-Ascension` environment | Pass | under 1 min | All hosts reachable after the new environment was created (see Network). |
| 3. DE fork build, Default environment | Fail | 0 s | `urllib.error.URLError: <urlopen error Tunnel connection failed: 403 Forbidden (agent proxy: no rule or network setting allows this host)>`, while `build-port.py` fetched from `maven.neoforged.net`. |
| 3. DE fork build, new environment | Pass | 6 min 38 s | `git clone` 2 s. `python3 gradle/build-port.py assemble` built CCL, Brandon's Core and DE (three `BUILD SUCCESSFUL`, 100 deprecation warnings, no errors). Jars at the paths the README gives. |
| 4. Compile-only jars | Pass | under 1 min | See the jar list below. The README's list is incomplete: DA also needs CC: Tweaked core-api and common-api, FTB Teams and FTB Chunks. Curios isn't imported, so it isn't needed. |
| 5a. `./gradlew build`, Default environment | Fail | 12 s | `./gradlew` isn't executable in the checkout (`Permission denied`), so use `bash ./gradlew`. Then: `Could not GET 'https://maven.neoforged.net/releases/net/neoforged/neoform-runtime/2.0.18/neoform-runtime-2.0.18.pom'. Received status code 403 from server: Forbidden (agent proxy: ...)` |
| 5b. Build, only the README's jars in `libs/` | Fail (missing jar) | 2 min 57 s | 100 `cannot find symbol` errors in the four `Peripheral*.java` classes: `dan200.computercraft.api.lua.LuaException`, `LuaFunction`, `peripheral.IPeripheral`. Those live in CC: Tweaked's core-api jar, not the forge-api jar. Fixed by adding core-api and common-api. |
| 5c. Build at tip 2b62a99, all jars | Fail (DA code) | 14 s | One compile error, listed below. Not fixed, as instructed. Unit tests didn't run because compileJava failed. |
| 5d. Build at 7ec1cc1 (before Soulbound) | Pass | 33 s | `BUILD SUCCESSFUL`, `DraconicAscension-26.1.2-1.5.0.jar` built, 97 tests, 0 failures, 0 errors, 0 skipped. Built in a throwaway worktree. |

**Total wall time:** about 15 minutes, including the failed runs. A fresh session with the new environment should need about 8 minutes of setup (JDK install, DE fork build, jar downloads), then about 3 minutes for the first DA build and under a minute for later builds.

## The compile error at the tip

```
src/main/java/dev/restjack/draconicascension/soulbound/Soulbound.java:110: error: no suitable method found for serialize(Codec<List<Kept>>)
            () -> AttachmentType.<List<Kept>>builder(() -> List.of()).serialize(Kept.CODEC.listOf()).copyOnDeath().build());
    method Builder.serialize(IAttachmentSerializer<List<Kept>>) is not applicable
      (argument mismatch; Codec<List<Kept>> cannot be converted to IAttachmentSerializer<List<Kept>>)
    method Builder.serialize(MapCodec<List<Kept>>) is not applicable
      (argument mismatch; Codec<List<Kept>> cannot be converted to MapCodec<List<Kept>>)
```

On NeoForge 26.1.2.126, `AttachmentType.Builder.serialize` takes a `MapCodec` or an `IAttachmentSerializer`, not a plain `Codec`. That was the only error in the whole compile.

## Network

The Default cloud environment only allows package registries. I created a personal cloud environment called `Draconic-Ascension` (linked to this repo) with these extra hosts, and future DA sessions should start on it:

```
maven.neoforged.net
piston-meta.mojang.com
piston-data.mojang.com
libraries.minecraft.net
launchermeta.mojang.com
resources.download.minecraft.net
maven.squiddev.cc
maven.theillusivec4.top
maven.blamejared.com
maven.covers1624.net
maven.ftb.dev
api.modrinth.com
cdn.modrinth.com
cursemaven.com
edge.forgecdn.net
mediafilez.forgecdn.net
```

`github.com` cloning of the public DE fork and its dependency repos worked in both environments.

## Jars in `libs/` (gitignored, never committed)

| Jar | Source |
|---|---|
| `Draconic-Evolution-26.1.2-3.1.4-unofficial-1.40.jar` | built from the fork |
| `BrandonsCore-3.2.1+26.1.2-port.5.jar` | built from the fork |
| `codechickenlib-4.7.0+26.1.2-port.2.jar` | built from the fork |
| `Quack-0.4.10.130.jar` | maven.covers1624.net (same version the fork's CCL compiles against) |
| `jei-26.1.2-neoforge-29.54.0.123.jar` | Modrinth version `dptdI3yM` (same as the DE fork) |
| `Jade-mc26.1-NeoForge-26.1.12.jar` | Modrinth version `Pr1h4azo` (same as the DE fork) |
| `cc-tweaked-26.1.2-forge-api-1.120.0.jar` | maven.squiddev.cc |
| `cc-tweaked-26.1.2-core-api-1.120.0.jar` | maven.squiddev.cc, **needed, not in README** |
| `cc-tweaked-26.1.2-common-api-1.120.0.jar` | maven.squiddev.cc, not in README |
| `ftb-teams-neoforge-26.1.2.5.jar` | maven.ftb.dev, **needed** (`WardFtb`, `RiftTeams` import it), not in README |
| `ftb-chunks-neoforge-26.1.2.11.jar` | maven.ftb.dev, **needed**, not in README |

## What a future cloud session must repeat

1. Start the session on the `Draconic-Ascension` cloud environment, not Default.
2. Run this script from the folder that holds the checkout (the parent of the repo folder). It installs JDK 25, builds the DE fork in `/tmp`, and fills `libs/`. Tested here, it exits 0.
3. Build with `bash ./gradlew build --no-daemon`, using JDK 25 via `JAVA_HOME`.

```bash
#!/bin/bash
set -e
apt-get install -y openjdk-25-jdk-headless || (apt-get update && apt-get install -y openjdk-25-jdk-headless)
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH
DA="$PWD/Draconic-Ascension"; [ -d "$DA" ] || DA="$PWD/draconic-ascension"
[ -d "$DA" ] || exit 0
DE=/tmp/Draconic-Evolution
[ -d "$DE" ] || git clone -b eli/upstream-fixes https://github.com/restjack/Draconic-Evolution.git "$DE"
(cd "$DE" && python3 gradle/build-port.py assemble)
mkdir -p "$DA/libs"; P="$DE/.gradle/port-work"
cp "$P"/Draconic-Evolution/build/libs/Draconic-Evolution-*.jar "$P"/deps/*.jar "$DA/libs/"
cd "$DA/libs"
get() { [ -f "$(basename "$1")" ] || curl -sfLO "$1"; }
get https://cdn.modrinth.com/data/u6dRKJwZ/versions/dptdI3yM/jei-26.1.2-neoforge-29.54.0.123.jar
get https://cdn.modrinth.com/data/nvQzSEkH/versions/Pr1h4azo/Jade-mc26.1-NeoForge-26.1.12.jar
get https://maven.covers1624.net/net/covers1624/Quack/0.4.10.130/Quack-0.4.10.130.jar
C=https://maven.squiddev.cc/cc/tweaked
for a in forge-api core-api common-api; do get $C/cc-tweaked-26.1.2-$a/1.120.0/cc-tweaked-26.1.2-$a-1.120.0.jar; done
F=https://maven.ftb.dev/releases/dev/ftb/mods
get $F/ftb-teams-neoforge/26.1.2.5/ftb-teams-neoforge-26.1.2.5.jar
get $F/ftb-chunks-neoforge/26.1.2.11/ftb-chunks-neoforge-26.1.2.11.jar
```

```bash
cd Draconic-Ascension && JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 bash ./gradlew build --no-daemon
```

The built DE and Brandon's Core jars stay inside the container. Don't upload them anywhere.

## Follow-ups (not done here)

- Fix the `Soulbound.java:110` serializer (it needs a `MapCodec`, or an `IAttachmentSerializer`).
- Add CC: Tweaked core-api and FTB Teams / FTB Chunks to the README's list of `libs/` jars.
- Optional: mark `gradlew` executable in git (`git update-index --chmod=+x gradlew`).
