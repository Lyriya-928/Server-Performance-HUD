# Architecture (0.4.0)

This document describes the 0.4.0 refactor: native boss bars, the shared/version-specific
module split, data state handling and the config migration path.

## 1. Module layout

```text
Server-Performance-HUD/
├── common/                 Pure Java (no Minecraft imports, Java 21 bytecode)
│   └── src/main/java/dev/saku/serverperformancehud/{config,metrics,parser,hud,prediction,bossbar}
├── fabric-26x/             Shared Minecraft 26.x adapter sources (compiled per version)
│   ├── src/main/java/...   runtime, native boss bar manager, HUD, command/local/prediction providers
│   └── src/main/resources/server-performance-hud.mixins.json
├── fabric-legacy/          Minecraft 1.21.11 adapter (Java 21 GUI API)
├── fabric-26.1/            Minecraft 26.1.2
├── fabric-26.2/            Minecraft 26.2
├── fabric-26.3/            Minecraft 26.3
├── fabric-26.4/            Minecraft 26.4
├── gradle/fabric-module.gradle
├── build.gradle            root: plugin management, buildAll, release copy
└── settings.gradle
```

`fabric-26x` is a *source* directory, not a Gradle project. Every 26.x variant adds it to its
own `main` source set, so the same adapter code is compiled against each variant's real
Minecraft mappings. This matters for remapping: a JAR compiled against 26.1 cannot be assumed
binary compatible with 26.4, even when the Java API looks identical.

Minecraft 26.x variants only differ in a handful of APIs. Those are isolated in one
version-specific class per module:

| Variant | `ClientCompat.setScreen` | `ClientCompat.bossOverlay` | `HudElement` method | GUI pipeline |
|---|---|---|---|---|
| 26.1.2 | `Minecraft#setScreen` | `Gui#getBossOverlay` | `extractRenderState(graphics, delta)` | `RenderPipelines.GUI_TEXTURED` |
| 26.2 / 26.3 | `Gui#setScreen` | `Gui#hud#getBossOverlay` | `extractRenderState(graphics, delta)` | `RenderPipelines.GUI_TEXTURED` |
| 26.4 | `Gui#setScreen` | `Gui#hud#getBossOverlay` | `extractRenderState(graphics)` | `GuiPipeline.TEXTURED` |
| 1.21.11 | `Minecraft#setScreen` | `Gui#getBossOverlay` | `render(graphics, delta)` | `RenderPipelines.GUI_TEXTURED` |

26.4 additionally changed `Screen#extractRenderState` to a single-argument method, so the three
config screens live in two source sets:

* `fabric-26x/src/screens-2613/java` – the 26.1-26.3 screens (shared by those three variants);
* `fabric-26.4/src/main/java/.../config` – the 26.4 screens.

The legacy adapter uses the classic `fabric-loom` plugin with official Mojang mappings and
`modImplementation` for Fabric API, because 1.21.11 is still an obfuscated release. The 26.x
releases are unobfuscated, so those variants use the `net.fabricmc.fabric-loom` plugin and must
not declare mappings. Transitive access wideners are disabled for legacy because the 1.21.11
Fabric API still publishes intermediary-namespace wideners, which this mod does not need.

Each Fabric module compiles with `compileOnly project(':common')` and embeds the common
classes into its own JAR, so the shipped mod remains a single flat JAR without a nested library.


## 2. Native boss bars

`bossbar/BossBarManager` no longer draws the vanilla sprite itself. Instead it registers a
local `LerpingBossEvent` with the game's `BossHealthOverlay` by feeding it the same
`ClientboundBossEventPacket` the client would have received from a server:

```java
overlay.update(ClientboundBossEventPacket.createAddPacket(template));       // first sync
overlay.update(ClientboundBossEventPacket.createUpdateProgressPacket(t));   // changed only
overlay.update(ClientboundBossEventPacket.createUpdateNamePacket(t));       // changed only
overlay.update(ClientboundBossEventPacket.createRemovePacket(id));          // hide/cleanup
```

Consequences:

* Rendering, ordering, screen-position and stacking are fully vanilla.
* No packet is sent to the server and server boss bars are untouched.
* The vanilla HUD draws our bars exactly like network boss bars.

`BossBarDiffer` (in `common`, unit tested) computes the minimal update set. An unchanged tick
produces no packet at all, and a bar is never destroyed/recreated between ticks. Bars have
stable UUIDs (`server-performance-hud:bossbar:<slot>`), one per enabled slot. If the vanilla
overlay is reset (dimension change, disconnect, server reset), the bar is detected as missing and
re-added.

`BossHealthOverlayAccessor` (Mixin accessor on the private `events` map) is used for two things:

1. detecting whether our bar is still attached;
2. counting *server* boss bars for floating HUD collision avoidance (our own bars are
   subtracted).

## 3. Display modes

* `BOSSBAR` (default, existing configs): native boss bars only. One native bar per enabled slot,
  title composed from the slot's fields, progress from the existing performance calculation,
  color from the existing bar config.
* `FLOATING`: the custom HUD renderer draws styled text rows (and the optional custom sprite bar
  for `PERFORMANCE_BARS` slots). Placement math lives in `common/hud/HudLayout`.

The config key names are unchanged, so existing user configs keep working; the only semantic
change is that `BOSSBAR` now means the real vanilla boss bar.

## 4. Data lifecycle

`common/metrics/MetricsState` unifies the previous statuses into five states:

| State | Meaning | HUD behavior |
|---|---|---|
| `CONNECTED` | fresh data | values are graded normally |
| `WAITING` | connected, no sample yet | values render as `--`, status line |
| `STALE` | data older than `staleTimeoutMillis` | values are still shown, but never graded as fresh |
| `ERROR` | command/parse failure | cached values remain, status line (`error`) |
| `DISCONNECTED` | not connected | every value renders as `--` |

`MetricsStore` also exposes a monotonic `revision`. The HUD rebuilds formatted content only when
the revision, lifecycle state, ping or config generation changes; the render path performs no
string formatting and no hex parsing.

`HudContentBuilder` enforces the data rules:

* missing values are `--`, never `0`;
* prediction data is always labelled as estimated through the `SOURCE` field;
* prediction publishes TPS, the client's online player count and client-loaded chunk/entity
  counts;
* prediction `MSPT` uses the unclamped tick cadence (`1000/rawTps`), rendered with a `~` prefix
  so it hovers around `~49.x-50.x` at full speed and becomes the real average tick time when
  lagging. It is graded with TPS thresholds, never with the real MSPT thresholds, so a healthy
  server does not turn red;
* prediction utilization is the derived share of the 50ms tick budget that is exceeded:
  `clamp((mspt - 50) / 50 * 100)`, so 0% at healthy 20 TPS and 100% at 10 TPS. It is an
  estimate, clearly marked by the `SOURCE` field, not real server CPU utilization.

### Command request correlation

`common/parser/CommandResponseCorrelator` replaces "timestamp only" attribution:

* every request gets a `CommandSession` with an id and an explicit deadline;
* lines received inside the window are `CURRENT`;
* a late answer inside a short grace period is `LATE` — hidden and never published;
* everything else is `MANUAL`, so a user's own `/tps` output is never cancelled.

`CommandMetricsProvider` uses this class and keeps timed-out partial data explicit: if a partly
parsed response exists at timeout, it is published and the state is set to `ERROR` instead of
silently presenting it as a complete sample.

## 5. Parser

`FoliaTpsRegionParser` keeps the order-independent design and now also handles:

* missing counters (success once all five periods are present);
* missing periods (success once all counters are present);
* comma decimals (`19,9%`), thousands separators (`1,449`);
* unit variants (`ms/t`, `ticks/s`, `util:` / `% util`);
* unknown fields and incomplete output (`partialMetrics()` for timeout publication);
* invalid values → explicit `INVALID_DATA` instead of clamping.

Parsing never throws; any malformed line can at worst end as a timeout.

## 6. Config

`common/config/HudConfigCodec` is the single JSON codec. `HudConfigRepository` adds:

* atomic writes (temp file + move);
* a `.broken-<timestamp>` copy when parsing fails, **before** any replacement file is written;
* a `.migrated-<timestamp>` backup when a legacy config is upgraded;
* migration of 0.3.0 configs (no `configVersion`): `serverMode` is derived from the old
  `dataSource` exactly like the 0.3.0 runtime did;
* normalization (ranges, enums, colors, thresholds, slot fields) at load/save time instead of
  render time.

All existing 0.3.0 field names are preserved. New fields (`configVersion`) have defaults.

## 7. HUD layout

`common/hud/HudLayout` computes placements from pure inputs and is unit tested:

* independent stacks per anchor (left / center / right, top / bottom);
* top rows offset by the measured number of server boss bars (`12 + 19 * count`);
* scaled width/height used for anchoring and stacking;
* empty slots never reach the layout (the renderer filters them), so they consume no space.

## 8. Verification

* `common` ships JUnit 5 tests (53 cases) for parser, config codec/repository, metrics state,
  content builder, layout, status calculation, prediction estimator, request correlator and boss
  bar diffing. All pass.
* Every Fabric variant runs `MixinTargetSelfTest` during `check`, which reflectively verifies
  that each Mixin target method/field exists in that exact Minecraft version. All five pass.
* `./gradlew clean buildAll --no-build-cache` builds all five variants and writes the release
  JARs (verified: 56/56 tasks executed).
* Built bytecode targets were inspected: 1.21.11 adapter/common = Java 21 (major 65);
  26.x adapter = Java 25 (major 69); embedded common classes stay at Java 21 (major 65).
* Game startup, rendering and multiplayer behavior were **not** tested in a running client
  (see `README.md` for the verification matrix).
