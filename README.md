# Server Performance HUD

A client-side Fabric mod that displays server and Folia region performance information in the
Minecraft HUD. In 0.4.0 the performance bar is a real vanilla boss bar, and one Gradle build
produces a separate JAR for every supported Minecraft version.

## Features

* **Native boss bars** – performance data is rendered by Minecraft's own `BossHealthOverlay`,
  so position, stacking and ordering are fully vanilla. No packet is sent to the server.
* **Floating HUD** – the custom renderer is still available for free-form layouts.
* TPS / MSPT / Ping / Folia region metrics.
* Works without installing anything on the server:
  * TPS estimation from server time packets (clearly marked as estimated),
  * estimated MSPT (`~49.x-50.x`, derived from the raw tick cadence and moving with it) and
    derived over-budget utilization, plus client-visible player count and client-loaded
    chunk/entity counts,
  * `/tps region` command parsing when the server supports it,
  * direct integrated-server sampling in single-player.
* Automatic provider detection (command vs. prediction) with `/sph test` diagnostics.
* Per-field colors, thresholds, multiple HUD slots and Mod Menu integration.
* Values that are estimated are always labelled through the `SOURCE` field; unavailable values
  render as `--` only while a real data source has not delivered them yet.
* Existing 0.3.0 configuration files are migrated automatically; broken configs are backed up
  before anything is rewritten.

## Supported versions

| Minecraft | Loader | Fabric API | Java | JAR |
|---|---|---|---|---|
| 1.21.11 | >= 0.17.3 | 0.141.7+1.21.11 | 21 | `…-mc1.21.x.jar` |
| 26.1.2 | >= 0.18.4 | 0.155.4+26.1.2 | 25 | `…-mc26.1.jar` |
| 26.2 | >= 0.18.4 | 0.161.1+26.2 | 25 | `…-mc26.2.jar` |
| 26.3 | >= 0.19.3 | 0.169.0+26.3 | 25 | `…-mc26.3.jar` |
| 26.4 | >= 0.20.0 | 0.169.3+26.4 | 25 | `…-mc26.4.jar` |

Minecraft 26.x releases are unobfuscated; 1.21.11 still requires official Mojang mappings.
Each variant is compiled against its own Minecraft version, its own mappings and its own
Fabric API version.

## Build

Building needs **JDK 25 or newer** (JDK 26 was used for the 0.4.0 release builds). The wrapper
pins Gradle 9.8.2 and Fabric Loom 1.19.7.

```bash
./gradlew buildAll
```

The release JARs are written to `build/releases/`:

```text
build/releases/
├── server-performance-hud-0.4.0-mc1.21.x.jar
├── server-performance-hud-0.4.0-mc26.1.jar
├── server-performance-hud-0.4.0-mc26.2.jar
├── server-performance-hud-0.4.0-mc26.3.jar
└── server-performance-hud-0.4.0-mc26.4.jar
```

Individual variants can still be built separately:

```bash
./gradlew :fabric-26.3:build
./gradlew :fabric-26.1:build
./gradlew :fabric-legacy:build
```

`buildAll` never edits `gradle.properties`; every module declares its own Minecraft, Fabric API,
Mod Menu and Java target in its `build.gradle`.

### Tests

```bash
./gradlew :common:test          # parser, config, state, layout, prediction, correlation
./gradlew :fabric-26.3:check    # unit tests + Mixin target verification for that version
```

Every variant's `check` task runs `MixinTargetSelfTest`, which reflectively verifies that the
Mixin target classes, methods and fields exist in that exact Minecraft version.

## Configuration

The config file is `config/server-performance-hud.json` in the Minecraft instance directory.
It can be edited with Mod Menu or directly.

* Unknown/old fields are ignored, known fields keep their 0.3.0 names.
* A file that cannot be parsed is preserved as `server-performance-hud.json.broken-<timestamp>`
  before a fresh default file is written.
* A migrated file is preserved as `server-performance-hud.json.migrated-<timestamp>`.
* Config writes are atomic.

Display modes:

* `BOSSBAR` (default): native vanilla boss bars, one per enabled slot. Positions and offsets do
  not apply because the game owns the layout.
* `FLOATING`: custom HUD text (and the optional sprite bar) at the configured positions.

## Commands

* `/sph test` — send one test request to the configured server command and log/display the result.

## Verification status

| Item | Result |
|---|---|
| `common` unit tests | **PASS** – 53 tests, 0 failures |
| All five variants compile from clean | **PASS** – `./gradlew clean buildAll --no-build-cache` (56/56 tasks) |
| Mixin targets exist per version | **PASS** – `MixinTargetSelfTest` for 1.21.11 / 26.1.2 / 26.2 / 26.3 / 26.4 |
| JAR metadata and embeds | **PASS** – `fabric.mod.json` version/deps/mixins, common classes, lang, icon |
| Java bytecode targets | **PASS** – legacy & common Java 21 (65); 26.x adapter Java 25 (69) |
| Actual game launch / HUD rendering / multiplayer | **NOT TESTED** (out of scope) |

`buildAll` was verified with Gradle 9.8.2 and Loom 1.19.7. The `build.gradle` files do not
depend on any developer-specific property: every version, dependency and Java target lives in
the variant's own `build.gradle`.

The 0.4.0 acceptance criteria are static: source completeness, compilation, correct build
artifacts and code review. Runtime behavior in a live client was not exercised; compatibility
statements above are limited to what the builds and static checks prove.

## Links

* Modrinth: https://modrinth.com/mod/server-performance-hud
* GitHub: https://github.com/Lyriya-928/Server-Performance-HUD

## Author

[樱落逢尾春 (@Lyriya-928)](https://github.com/Lyriya-928)

## License

[MIT License](LICENSE) © 2026 Lili璃花
