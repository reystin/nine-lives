# Overhead 3D Badges Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add 8 custom Minecraft-voxel 3D spinning badges with server-synced per-player position and effect customization, dynamic nametag clearance, a 2-tab `ConfigScreen`, and `Showcase` visual verification for Nine Lives (MC 26.3 Fabric).

**Architecture:** Per-player 3D cosmetic preferences live in an immutable `BadgeStyle` value record persisted in `PlayerData` (`src/main/`) and synced to modded clients via `SyncPayload` and `BadgesSyncPayload` (updated via C2S `SetBadgeStylePayload`). On the client (`src/client/`, excluded from `-Pvariant=server`), `AvatarRendererMixin` extracts the target avatar's active badge, style, upright pose validity, and dynamic nametag lift into `AvatarRenderState` via Fabric `RenderStateDataKey`, and `OverheadBadgeRenderLayer` renders the corresponding baked `ModelPart` voxel model (diffuse + optional full-bright emissive pass) plus the configured surrounding 3D effect (`SPARKLES`, `HALO_RING`, `ORBIT_RUNES`, or `NONE`) anchored to the player's head translation without head-pitch tilt.

**Architecture Diagram:**

```mermaid
graph TD
    subgraph "Shared / Server (src/main)"
        BS[BadgeStyle + Position/Effect enums] --> PD[PlayerData CODEC]
        PD --> LM[LivesManager.setBadgeStyle]
        PT[PayloadTypes: SetBadgeStylePayload / SyncPayload / BadgesSyncPayload] --> CE[CommonEvents C2S receiver]
        CE --> LM
        LM --> NET[Net.syncTo & Net.broadcastBadges]
        LM --> SM[ServerMessages.buildSync]
        CFG[NLClientConfig.overheadBadges]
    end

    subgraph "Client Rendering & UI (src/client)"
        NET --> CS[ClientState.tabBadges & tabBadgeStyles]
        SM --> CS
        CS --> BRD[BadgeRenderData + RenderStateDataKey]
        BRD --> ARM[AvatarRendererMixin: extract & nametag lift]
        ARM --> OBRL[OverheadBadgeRenderLayer]
        CFG --> OBRL
        B3D[Badge3DModels + badges_3d.png / emissive] --> OBRL
        LS[LivesScreen '3D' button] --> UI[ConfigScreen: General / 3D Badge tabs]
        UI --> CPB[ClientPlayBridge.setBadgeStyle]
        CPB --> PT
    end
```

**Tech Stack:** Java 25, Fabric Loader 0.20.1, Fabric API 0.165.0+26.3 (`fabric-rendering-v1` `LivingEntityRenderLayerRegistrationCallback` & `RenderStateDataKey`), Minecraft 26.3 (`AvatarRenderer`, `AvatarRenderState`, `ModelPart`, `SubmitNodeCollector`, `RenderTypes`, `LightCoordsUtil`), Mixin, Gson, Pillow/NumPy (`tools/gen_textures.py`), Fabric GameTest (`./gradlew runGametestServer`), Showcase client (`./gradlew runShowcaseClient`).

**Spec:** [2027-01-02-overhead-3d-badges-design.md](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/2027-01-02-overhead-3d-badges-design.md)
**Visual References:** [badge-3d-lineup.jpg](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/assets/badge-3d-lineup.jpg), [badge-3d-styles.jpg](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/assets/badge-3d-styles.jpg)

## Global Constraints

- Minecraft 26.3, Fabric Loader `>=0.20.1`, Java 25, official Mojang names (no obfuscation mappings).
- Strict split-environment isolation: `src/main` MUST have zero client imports so `./gradlew build -Pvariant=server` compiles and packages cleanly (server jar excludes `com/reystin/ninelives/client/**`, `ninelives.client.mixins.json`, and `assets/ninelives/textures/**`).
- Zero external 3D model loader dependencies — pure native Minecraft `ModelPart` (`CubeListBuilder` + `LayerDefinition`) and `SubmitNodeCollector`.
- Zero server-side display entities or armor stands — 3D rendering is strictly client-side on modded clients.
- Depth testing MUST remain enabled on all solid, emissive, and sparkle passes (never visible through walls).
- Full backward compatibility with existing 1.2.0 `PlayerData` saves (`optionalFieldOf`) and existing `ninelives-client.json` configs (`overheadBadges` defaults to `true`).
- Existing working-tree edits outside this feature (e.g., `CompletionChoiceScreen.java`, `icon_check.png`) MUST NOT be reverted or mixed into feature commits — always stage only files touched by each task.
- All user-facing text MUST be localized in both `ru_ru.json` and `en_us.json`, with no `/ninelives` slash-command hints in UI strings.

## Review Focus

1. **Corrupted / hostile `BadgeStyle` values (`NaN`, `±Infinity`, `scale = 999f`, `heightOffset = -50f`, unknown enum IDs):** `BadgeStyle.sanitized()` and codecs must clamp to `heightOffset ∈ [-0.30, +0.60]`, `scale ∈ [0.60, 1.50]`, `spinSpeed ∈ [0.00, 2.50]` and fall back to `ABOVE_HEAD` / `SPARKLES` on invalid/null values (pinned in Task 1 & Task 2).
2. **Legacy 1.2.0 `PlayerData` and `NLClientConfig` migration:** old saves without `badge_style` deserialize to `BadgeStyle.DEFAULT`, and old `ninelives-client.json` without `overheadBadges` deserializes to `overheadBadges == true` (pinned in Task 1).
3. **`OPTED_OUT` isolation in style updates and sync:** `LivesManager.setBadgeStyle` must reject `OPTED_OUT` players, and `Net.buildBadgesSync` must omit `OPTED_OUT` players from `playerBadgeStyles` (pinned in Task 1 & Task 2).
4. **Nametag clearance across extreme scale/height combinations and all 4 positions:** `BadgeRenderData.nametagLift(BadgeStyle)` must return `>= 0.28` and scale monotonically with `scale` and positive `heightOffset` for `ABOVE_HEAD`, return `0` for `SHOULDER_RIGHT` / `BACK_HALO` and low `ORBIT_HEAD`, and never return a negative lift (pinned in Task 4).
5. **Pooled `AvatarRenderState` hygiene and upright-pose gating:** `AvatarRendererMixin` must overwrite `ACTIVE_BADGE` and `BADGE_STYLE` (including setting `null` when hidden/spectator/invisible/horizontal pose) on every `extractRenderState` call so badges never ghost across players or poke forward during swimming/crawling/elytra/riptide (pinned in Task 4).

---

### Task 1: `BadgeStyle` Value Model, `PlayerData` Persistence, `LivesManager` & `NLClientConfig`

**Files:**
- Create: [BadgeStyle.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/BadgeStyle.java)
- Modify: [PlayerData.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/PlayerData.java)
- Modify: [LivesManager.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/LivesManager.java)
- Modify: [NLClientConfig.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/config/NLClientConfig.java)
- Test: [NineLivesGameTests.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java)

**Interfaces:**
- Consumes: `PlayerData`, `Attachments.PLAYER_DATA`, `CompletionState`, `Net.syncTo`, `Net.broadcastBadges`.
- Produces:
  - `BadgeStyle` record `(Position position, Effect effect, float heightOffset, float scale, float spinSpeed, boolean glow)`
  - `BadgeStyle.Position` enum (`ABOVE_HEAD("above_head", 0)`, `ORBIT_HEAD("orbit_head", 1)`, `SHOULDER_RIGHT("shoulder_right", 2)`, `BACK_HALO("back_halo", 3)`) with `id`, `wireId`, `translationKey()`, `next()`, `byId(String)`, `byWireId(int)`
  - `BadgeStyle.Effect` enum (`SPARKLES("sparkles", 0)`, `HALO_RING("halo_ring", 1)`, `ORBIT_RUNES("orbit_runes", 2)`, `NONE("none", 3)`) with `id`, `wireId`, `translationKey()`, `next()`, `byId(String)`, `byWireId(int)`
  - Constants: `BadgeStyle.DEFAULT`, `MIN_HEIGHT = -0.30f`, `MAX_HEIGHT = 0.60f`, `MIN_SCALE = 0.60f`, `MAX_SCALE = 1.50f`, `MIN_SPIN = 0.0f`, `MAX_SPIN = 2.50f`, `BadgeStyle.CODEC`, `BadgeStyle.STREAM_CODEC`
  - Methods: `BadgeStyle.sanitized()`, `PlayerData.badgeStyle()`, `PlayerData.withBadgeStyle(BadgeStyle)`, `LivesManager.setBadgeStyle(ServerPlayer, BadgeStyle) -> boolean`, `NLClientConfig.overheadBadges` (`boolean`, default `true`), `NLClientConfig.fromJson(String) -> NLClientConfig`

- [ ] **Step 1: Write failing tests in `NineLivesGameTests.java`**

Add these `@GameTest` methods to [NineLivesGameTests.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java) and extend `legacyPlayerDataCodecMigration` to assert `eq(helper, BadgeStyle.DEFAULT, parsed.badgeStyle(), "defaults badgeStyle")`:

```java
@GameTest
public void badgeStyleSanitizationClampsHostileValues(GameTestHelper helper) {
    BadgeStyle bad = new BadgeStyle(null, null, Float.NaN, 999.0f, Float.NEGATIVE_INFINITY, false).sanitized();
    eq(helper, BadgeStyle.Position.ABOVE_HEAD, bad.position(), "null position defaults");
    eq(helper, BadgeStyle.Effect.SPARKLES, bad.effect(), "null effect defaults");
    eq(helper, 0.0f, bad.heightOffset(), "NaN height defaults to 0");
    eq(helper, BadgeStyle.MAX_SCALE, bad.scale(), "huge scale clamped to 1.50");
    eq(helper, 1.0f, bad.spinSpeed(), "infinite spin defaults to 1.0");
    isFalse(helper, bad.glow(), "glow flag preserved");

    BadgeStyle low = new BadgeStyle(BadgeStyle.Position.BACK_HALO, BadgeStyle.Effect.NONE, -50f, -2f, -3f, true).sanitized();
    eq(helper, BadgeStyle.MIN_HEIGHT, low.heightOffset(), "low height clamped to -0.30");
    eq(helper, BadgeStyle.MIN_SCALE, low.scale(), "low scale clamped to 0.60");
    eq(helper, BadgeStyle.MIN_SPIN, low.spinSpeed(), "negative spin clamped to 0.0");

    eq(helper, BadgeStyle.Position.ABOVE_HEAD, BadgeStyle.Position.byId("bogus"), "unknown pos falls back");
    eq(helper, BadgeStyle.Effect.SPARKLES, BadgeStyle.Effect.byWireId(99), "unknown wireId falls back");
    helper.succeed();
}

@GameTest
public void badgeStylePersistenceAndOptedOutGuard(GameTestHelper helper) {
    ServerPlayer p = player(helper);
    LivesManager.setLives(p, 9, false);
    BadgeStyle custom = new BadgeStyle(BadgeStyle.Position.SHOULDER_RIGHT, BadgeStyle.Effect.HALO_RING, 0.25f, 1.25f, 1.75f, false);
    isTrue(helper, LivesManager.setBadgeStyle(p, custom), "active player can set badge style");
    eq(helper, custom, LivesManager.data(p).badgeStyle(), "style saved on PlayerData");

    // Codec roundtrip
    var encoded = PlayerData.CODEC.encodeStart(JsonOps.INSTANCE, LivesManager.data(p)).getOrThrow();
    var decoded = PlayerData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
    eq(helper, custom, decoded.badgeStyle(), "PlayerData codec preserves badgeStyle");

    LivesManager.setCompletionState(p, CompletionState.OPTED_OUT);
    isFalse(helper, LivesManager.setBadgeStyle(p, BadgeStyle.DEFAULT), "opted-out player cannot mutate badgeStyle");
    helper.succeed();
}

@GameTest
public void legacyClientConfigDefaultsOverheadBadgesTrue(GameTestHelper helper) {
    NLClientConfig parsed = NLClientConfig.fromJson("{\"hudEnabled\":true,\"animations\":false}");
    isTrue(helper, parsed.overheadBadges, "legacy client config missing overheadBadges defaults to true");
    isFalse(helper, parsed.animations, "existing fields still respected");
    helper.succeed();
}
```

- [ ] **Step 2: Run gametest build to verify tests fail (classes/fields do not exist yet)**

Run: `.\gradlew.bat compileJava`
Expected: FAIL with cannot find symbol `BadgeStyle` / `setBadgeStyle` / `overheadBadges`.

- [ ] **Step 3: Create `BadgeStyle.java`**

Implement [BadgeStyle.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/BadgeStyle.java):
- Immutable record `(Position position, Effect effect, float heightOffset, float scale, float spinSpeed, boolean glow)` in `com.reystin.ninelives.core`.
- Constants `MIN_HEIGHT = -0.30f`, `MAX_HEIGHT = 0.60f`, `MIN_SCALE = 0.60f`, `MAX_SCALE = 1.50f`, `MIN_SPIN = 0.0f`, `MAX_SPIN = 2.50f`, `DEFAULT = new BadgeStyle(Position.ABOVE_HEAD, Effect.SPARKLES, 0.0f, 1.0f, 1.0f, true)`.
- `Position` enum (`ABOVE_HEAD`, `ORBIT_HEAD`, `SHOULDER_RIGHT`, `BACK_HALO`) with `id`, `wireId`, `translationKey()` (`"ninelives.badge_pos." + id`), `next()`, `byId(String)`, `byWireId(int)`.
- `Effect` enum (`SPARKLES`, `HALO_RING`, `ORBIT_RUNES`, `NONE`) with `id`, `wireId`, `translationKey()` (`"ninelives.badge_fx." + id`), `next()`, `byId(String)`, `byWireId(int)`.
- `sanitized()`: if a float is `!Float.isFinite(v)`, replace with its default (`0.0f` / `1.0f` / `1.0f`); otherwise clamp to `[MIN, MAX]`; replace null enums with defaults.
- `CODEC`: `RecordCodecBuilder` with `optionalFieldOf` for every field (`position`, `effect`, `height_offset`, `scale`, `spin_speed`, `glow`) returning `new BadgeStyle(...).sanitized()`.
- `STREAM_CODEC`: `StreamCodec.of(encode, decode)` writing/reading `VAR_INT` wire IDs for `position`/`effect`, `FLOAT` for the 3 floats, `BOOL` for `glow`, always sanitizing on decode.

- [ ] **Step 4: Update `PlayerData.java`, `LivesManager.java`, and `NLClientConfig.java`**

- In [PlayerData.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/PlayerData.java):
  - Add 15th record component `BadgeStyle badgeStyle`.
  - Keep existing `DEFAULT` (with `BadgeStyle.DEFAULT`), 7-arg constructor, and update all `with*` helpers to forward `badgeStyle`.
  - Add `public PlayerData withBadgeStyle(BadgeStyle style)` calling `style == null ? BadgeStyle.DEFAULT : style.sanitized()`.
  - Add `BadgeStyle.CODEC.optionalFieldOf("badge_style", BadgeStyle.DEFAULT).forGetter(PlayerData::badgeStyle)` to `PlayerData.CODEC`.
- In [LivesManager.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/LivesManager.java):
  - Add `public static boolean setBadgeStyle(ServerPlayer player, BadgeStyle style)`: returns `false` if `data(player).completion() == CompletionState.OPTED_OUT`; sanitizes `style`, updates `Attachments.PLAYER_DATA` via `withBadgeStyle`, calls `Net.syncTo(player)` and `Net.broadcastBadges(NineLives.serverOf(player))`, returns `true`.
- In [NLClientConfig.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/config/NLClientConfig.java):
  - Add `public boolean overheadBadges = true;`.
  - Add package-public/public helper `public static NLClientConfig fromJson(String json)` using `GSON.fromJson(json, NLClientConfig.class)` + `sanitize()` (reuse it in `load()`).

- [ ] **Step 5: Run GameTests to verify Task 1 passes**

Run: `.\gradlew.bat runGametestServer`
Expected: PASS (all existing + 3 new GameTests pass, exit code 0).

- [ ] **Step 6: Commit Task 1**

```bash
git add src/main/java/com/reystin/ninelives/core/BadgeStyle.java src/main/java/com/reystin/ninelives/core/PlayerData.java src/main/java/com/reystin/ninelives/core/LivesManager.java src/main/java/com/reystin/ninelives/config/NLClientConfig.java src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java
git commit -m "feat: add BadgeStyle persistence, sanitization, and overheadBadges client config"
```

---

### Task 2: Network Sync (`SetBadgeStylePayload`, `SyncPayload`, `BadgesSyncPayload`) & Client State

**Files:**
- Modify: [PayloadTypes.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/net/PayloadTypes.java)
- Modify: [Net.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/Net.java)
- Modify: [ServerMessages.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/ServerMessages.java)
- Modify: [CommonEvents.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/CommonEvents.java)
- Modify: [ClientState.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ClientState.java)
- Modify: [ClientPlayBridge.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/ClientPlayBridge.java)
- Test: [NineLivesGameTests.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java)

**Interfaces:**
- Consumes: `BadgeStyle`, `BadgeStyle.STREAM_CODEC`, `LivesManager.setBadgeStyle`, `PlayerData.badgeStyle()`.
- Produces:
  - `PayloadTypes.SetBadgeStylePayload(BadgeStyle style)` (C2S, `ninelives:set_badge_style`)
  - `PayloadTypes.SyncPayload.badgeStyle()` (`BadgeStyle`)
  - `PayloadTypes.BadgesSyncPayload.playerBadgeStyles()` (`Map<UUID, BadgeStyle>`)
  - `ClientState.tabBadgeStyles` (`Map<UUID, BadgeStyle>`)
  - `ClientState.ownBadgeStyle() -> BadgeStyle`
  - `ClientState.applyOptimisticBadgeStyle(UUID selfUuid, BadgeStyle style)`
  - `ClientPlayBridge.setBadgeStyle(BadgeStyle style)`

- [ ] **Step 1: Write failing test in `NineLivesGameTests.java`**

Add `@GameTest public void badgeStyleSyncPayloadsAndOptedOutExclusion(GameTestHelper helper)`:
- Unlock `TIER_100` for player `a` and `DRAGON_SLAYER` for player `b`.
- Set custom `BadgeStyle` on `a` (`ORBIT_HEAD`, `ORBIT_RUNES`, `0.35f`, `1.30f`, `2.0f`, `false`) and switch `b` to `OPTED_OUT`.
- Assert `ServerMessages.buildSync(a).badgeStyle()` equals `a`'s custom style.
- Assert `Net.buildBadgesSync(server).playerBadgeStyles().get(a.getUUID())` equals `a`'s custom style, and `playerBadgeStyles().containsKey(b.getUUID())` is `false`.
- Roundtrip `SetBadgeStylePayload`, `SyncPayload`, and `BadgesSyncPayload` through a `RegistryFriendlyByteBuf` (`Unpooled.buffer()`, `server.registryAccess()`) and assert decoded `BadgeStyle` matches exactly (and hostile `SetBadgeStylePayload` floats sanitize on decode).

- [ ] **Step 2: Run compile check to verify test fails**

Run: `.\gradlew.bat compileJava`
Expected: FAIL with missing `SetBadgeStylePayload` / `badgeStyle()` / `playerBadgeStyles()`.

- [ ] **Step 3: Implement C2S/S2C payloads and server handlers**

- In [PayloadTypes.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/net/PayloadTypes.java):
  - Add C2S `SetBadgeStylePayload(BadgeStyle style)` with `TYPE = id("set_badge_style")` and `CODEC = StreamCodec.composite(BadgeStyle.STREAM_CODEC, SetBadgeStylePayload::style, SetBadgeStylePayload::new)`.
  - Add `BadgeStyle badgeStyle` to `SyncPayload` and encode/decode via `BadgeStyle.STREAM_CODEC` at the end of `SyncPayload.encode`/`decode`.
  - Add `Map<UUID, BadgeStyle> playerBadgeStyles` to `BadgesSyncPayload` and encode/decode `(VAR_INT count, UUID, BadgeStyle)` at the end of `BadgesSyncPayload.encode`/`decode`.
- In [Net.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/Net.java):
  - Register `PayloadTypes.SetBadgeStylePayload.TYPE` / `CODEC` in `registerTypes()`.
  - In `buildBadgesSync(MinecraftServer)`: collect `Map<UUID, BadgeStyle> styles = new HashMap<>()` for every online player whose `data.completion() != CompletionState.OPTED_OUT` and who has a non-empty `activeBadge` (using `data.badgeStyle().sanitized()`). Pass `styles` to `BadgesSyncPayload`.
- In [ServerMessages.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/ServerMessages.java):
  - Pass `data.badgeStyle()` in `buildSync(ServerPlayer)`.
- In [CommonEvents.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/CommonEvents.java):
  - Register `ServerPlayNetworking.registerGlobalReceiver(PayloadTypes.SetBadgeStylePayload.TYPE, ...)` calling `LivesManager.setBadgeStyle(context.player(), payload.style())`.

- [ ] **Step 4: Implement client state & bridge updates**

- In [ClientState.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ClientState.java):
  - Add `public static final Map<UUID, BadgeStyle> tabBadgeStyles = new ConcurrentHashMap<>();`.
  - Update `onBadgesSync` to clear and populate `tabBadgeStyles.putAll(payload.playerBadgeStyles())`.
  - Update `reset` to clear `tabBadgeStyles`.
  - Add `private static volatile BadgeStyle optimisticOwnStyle;` (cleared to `null` inside `onSync` and `reset`), `public static BadgeStyle ownBadgeStyle()` returning `optimisticOwnStyle` if non-null else `sync != null && sync.badgeStyle() != null ? sync.badgeStyle() : BadgeStyle.DEFAULT`, and `public static synchronized void applyOptimisticBadgeStyle(UUID selfUuid, BadgeStyle style)` sanitizing `style`, setting `optimisticOwnStyle = clean`, and updating `tabBadgeStyles.put(selfUuid, clean)` (when `selfUuid != null`) so UI sliders feel instant before the server echo arrives.
- In [ClientPlayBridge.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/ClientPlayBridge.java):
  - Add `public static void setBadgeStyle(BadgeStyle style)`: sanitizes `style`, calls `ClientState.applyOptimisticBadgeStyle(...)`, and sends `SetBadgeStylePayload(clean)` when `ClientPlayNetworking.canSend(PayloadTypes.SetBadgeStylePayload.TYPE)` is true.

- [ ] **Step 5: Verify GameTests AND `-Pvariant=server` build**

Run: `.\gradlew.bat runGametestServer; .\gradlew.bat build -Pvariant=server`
Expected: Both exit 0 (all GameTests pass; server-only jar compiles cleanly with zero client dependencies).

- [ ] **Step 6: Commit Task 2**

```bash
git add src/main/java/com/reystin/ninelives/net/PayloadTypes.java src/main/java/com/reystin/ninelives/core/Net.java src/main/java/com/reystin/ninelives/core/ServerMessages.java src/main/java/com/reystin/ninelives/core/CommonEvents.java src/client/java/com/reystin/ninelives/client/ClientState.java src/client/java/com/reystin/ninelives/client/ui/ClientPlayBridge.java src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java
git commit -m "feat: sync per-player BadgeStyle across server and modded clients"
```

---

### Task 3: 3D Badge Texture Atlases (`badges_3d.png` + `badges_3d_emissive.png`) & 8 Voxel `ModelPart` Models

**Files:**
- Modify: [gen_textures.py](file:///d:/Desktop_Archive/nine%20lives/tools/gen_textures.py)
- Create (generated): `src/client/resources/assets/ninelives/textures/entity/badges_3d.png`
- Create (generated): `src/client/resources/assets/ninelives/textures/entity/badges_3d_emissive.png`
- Create: [Badge3DModels.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java)

**Interfaces:**
- Consumes: `Badge` enum IDs (`tier_20`, `tier_40`, `tier_60`, `tier_80`, `tier_100`, `heartkeeper`, `dragon_slayer`, `cheated_death`), MC 26.3 `MeshDefinition`, `PartDefinition`, `CubeListBuilder`, `LayerDefinition`, `PartPose`, `ModelPart`, `Identifier`.
- Produces:
  - `Badge3DModels.TEXTURE` (`ninelives:textures/entity/badges_3d.png`)
  - `Badge3DModels.EMISSIVE_TEXTURE` (`ninelives:textures/entity/badges_3d_emissive.png`)
  - `Badge3DModels.BadgeRig` record/class containing `ModelPart root`, `ModelPart emissiveRoot` (may be empty, never null), `Palette palette`, and `applyAnimation(float timeTicks, boolean animate)` updating animated child parts (Heartkeeper wings, Blaze rods, Dragon jaw, Crown floating halo)
  - `Badge3DModels.Palette(int primaryArgb, int secondaryArgb)` (opaque `0xFFRRGGBB`)
  - `Badge3DModels.rig(Badge badge) -> BadgeRig`
  - `Badge3DModels.sparkleCube() -> ModelPart` (white UV-mapped `1×1×1` voxel cube for tinting)
  - `Badge3DModels.haloRing() -> ModelPart` (8 beveled thin voxel segments forming a crisp circular/octagonal halo ring, white UV-mapped for tinting)
  - `Badge3DModels.orbitRune() -> ModelPart` (faceted miniature 3D voxel diamond crystal, white UV-mapped for tinting)

- [ ] **Step 1: Extend `tools/gen_textures.py` to generate 128×128 entity diffuse & emissive atlases**

In [gen_textures.py](file:///d:/Desktop_Archive/nine%20lives/tools/gen_textures.py):
- Add `ENTITY_OUT = ROOT / "src/client/resources/assets/ninelives/textures/entity"` (`mkdir(parents=True, exist_ok=True)`).
- Author `badges_3d_atlases() -> tuple[Image.Image, Image.Image]` producing two aligned `128×128` RGBA pixel-art atlases using clean 16×16 / 8×8 swatch/UV blocks with crisp Minecraft voxel shading & beveled borders matching [badge-3d-lineup.jpg](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/assets/badge-3d-lineup.jpg):
  - Swatch regions for: Bronze gold/copper & bright cream core (`tier_20`); Emerald dark/mid/bright faceted crystal & mint gleam (`tier_40`); Amethyst deep/mid/lavender crystal & bright lilac tips (`tier_60`); Blaze dark-red/orange/gold flame & cream core + blaze rod gold bands (`tier_80`); Master Crown royal gold, burgundy velvet, glowing ruby red, emerald green, golden halo (`tier_100`); Heartkeeper crimson-pink heart bevels & golden feathers (`heartkeeper`); Ender Dragon obsidian-charcoal scales, snout/jaw shading, purple-tipped horns & neon magenta emissive eyes (`dragon_slayer`); Totem sculpted gold body/wings/brow & glowing emerald emissive eyes (`cheated_death`); plus a `16×16` pure white shaded voxel tile at `(112, 112)` (solid white in both diffuse and emissive) for tinted sparkles, halo segments, and diamond runes.
  - Emissive atlas (`badges_3d_emissive.png`) uses pure black `(0, 0, 0, 255)` for non-glowing regions (invisible under `RenderTypes.eyes`) and saturated luminous pixels ONLY for glowing accents (star core, emerald gleam, amethyst tips, flame core, crown jewels + floating halo, dragon eyes, totem eyes, and the white effect tile).
- Save both files in `main()` and include them in `build/texture_preview.png`.

- [ ] **Step 2: Run texture generator and visually inspect generated atlases**

Run: `python tools\gen_textures.py`
Expected: Outputs `badges_3d.png` and `badges_3d_emissive.png` under `src/client/resources/assets/ninelives/textures/entity/`. Inspect both images with `read_file` to confirm crisp pixel regions and black-background emissive mask.

- [ ] **Step 3: Implement `Badge3DModels.java`**

Create [Badge3DModels.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java):
- Lazily build and cache one `BadgeRig` per `Badge` (using `LayerDefinition.create(mesh, 128, 128).bakeRoot()`) matching the exact silhouettes in [badge-3d-lineup.jpg](file:///d:/Desktop_Archive/nine%20lives/docs/superpowers/specs/assets/badge-3d-lineup.jpg), centered cleanly at `(0, 0, 0)` within roughly `[-5..+5]` model pixels (`~0.50` blocks at default model scale):
  1. `TIER_20`: 4-pointed compass star (vertical tapered core + horizontal tapered arms + beveled Z center + slightly inflated emissive core cube `CubeDeformation(0.03f)`). Palette: `0xFFFFE6A3`, `0xFFE89B4C`.
  2. `TIER_40`: Stepped 3D faceted emerald gem (5 stepped layers tapering top & bottom + beveled side facets + emissive inner gleam facets). Palette: `0xFF50F290`, `0xFFB8FFD0`.
  3. `TIER_60`: Amethyst cluster (dark crystalline base + tall central shard + 3 angled flanking shards via `PartPose.offsetAndRotation` + emissive lilac crystal tips). Palette: `0xFFC98BFF`, `0xFFF0D4FF`.
  4. `TIER_80`: Blaze flame core (layered voxel flame tongues + emissive white-gold core + `rods` child group containing 3 tilted miniature golden blaze rods orbiting in `applyAnimation`). Palette: `0xFFFF8C2A`, `0xFFFFE066`.
  5. `TIER_100`: Hollow 4-sided golden royal crown (lower gold band, deep crimson velvet inner block, 4 walls with 3 crenelated points per side, raised emissive ruby front/back and emerald side gems + `halo` child group forming a thin 4-bar golden pixel halo ring hovering `~3.5px` above the spires, bobbing/counter-rotating slightly in `applyAnimation`). Palette: `0xFFFFD980`, `0xFFFFF4C8`.
  6. `HEARTKEEPER`: Stepped 3D crimson-pink heart (multi-box chunky pixel-heart silhouette with beveled Z front/back + `leftWing` and `rightWing` multi-feather golden voxel children flapping gently via `sin` in `applyAnimation`). Palette: `0xFFFF7CA8`, `0xFFFFE09A`.
  7. `DRAGON_SLAYER`: Miniature Ender Dragon head (cranium, upper snout, twin horns/ears, hinged `jaw` child opening/closing gently in `applyAnimation`, emissive magenta eye cubes on left/right brows). Palette: `0xFFE864FF`, `0xFF9B3CE8`.
  8. `CHEATED_DEATH`: Miniature Totem of Undying (sculpted head, brow ridge, torso, lower base, stepped outstretched wings/arms, emissive emerald eye cubes). Palette: `0xFFFFE27A`, `0xFF4DF08C`.
- Build and cache shared white-textured effect parts (using the `(112, 112)` swatch):
  - `sparkleCube()`: `1.1×1.1×1.1` centered voxel cube.
  - `haloRing()`: 8 beveled thin voxel arc bars (`3.2×0.9×1.1` arranged around radius `7.2px` at `45°` increments) forming a crisp octagonal/circular Minecraft halo ring.
  - `orbitRune()`: miniature 3D faceted diamond crystal (3 stacked boxes `1.0` / `2.0` / `1.0` height `2.8px`).

- [ ] **Step 4: Verify client compilation**

Run: `.\gradlew.bat compileClientJava`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit Task 3**

```bash
git add tools/gen_textures.py src/client/resources/assets/ninelives/textures/entity/badges_3d.png src/client/resources/assets/ninelives/textures/entity/badges_3d_emissive.png src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java
git commit -m "feat: add 3D voxel badge models, texture atlases, and emissive layer"
```

---

### Task 4: `BadgeRenderData`, `AvatarRendererMixin`, `OverheadBadgeRenderLayer` & Client Registration

**Files:**
- Create: [BadgeRenderData.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/BadgeRenderData.java)
- Create: [OverheadBadgeRenderLayer.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java)
- Create: [AvatarRendererMixin.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/mixin/AvatarRendererMixin.java)
- Modify: [ninelives.client.mixins.json](file:///d:/Desktop_Archive/nine%20lives/src/client/resources/ninelives.client.mixins.json)
- Modify: [NineLivesClient.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/NineLivesClient.java)
- Modify: [BadgeStyle.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/BadgeStyle.java) (add pure `nametagLift()` math so it is GameTest-verifiable in `src/main`!)
- Test: [NineLivesGameTests.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java)

**Interfaces:**
- Consumes: `Badge`, `BadgeStyle`, `NLClientConfig`, `ClientState.tabBadges`, `ClientState.tabStates`, `ClientState.tabBadgeStyles`, `ClientState.isModDisabled()`, `Badge3DModels`, Fabric `LivingEntityRenderLayerRegistrationCallback`, Fabric `RenderStateDataKey`, MC 26.3 `AvatarRenderer`, `AvatarRenderState`, `PlayerModel`, `SubmitNodeCollector`, `RenderTypes`, `LightCoordsUtil.FULL_BRIGHT`, `OverlayTexture.NO_OVERLAY`.
- Produces:
  - `BadgeStyle.nametagLift() -> double` (pure math shared with `AvatarRendererMixin` & tested in GameTests)
  - `BadgeRenderData.ACTIVE_BADGE` (`RenderStateDataKey<String>`)
  - `BadgeRenderData.BADGE_STYLE` (`RenderStateDataKey<BadgeStyle>`)
  - `BadgeRenderData.extract(Avatar, AvatarRenderState)` (populates/clears keys & applies `nameTagAttachment` lift)
  - `OverheadBadgeRenderLayer` registered on all `AvatarRenderer` instances (both wide & slim skins)

- [ ] **Step 1: Write failing GameTest for `BadgeStyle.nametagLift()`**

Add `@GameTest public void badgeStyleNametagLiftRespectsPositionScaleAndHeight(GameTestHelper helper)` in [NineLivesGameTests.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java):
- Default `ABOVE_HEAD` (`scale=1.0, height=0.0`): `lift >= 0.50 && lift <= 0.56`.
- `ABOVE_HEAD` at `scale=1.50, height=0.60`: `lift > 1.30` (strictly greater than default).
- `ABOVE_HEAD` at `scale=0.60, height=-0.30`: `lift >= 0.28` (never negative or colliding with crown).
- `SHOULDER_RIGHT` and `BACK_HALO` at any `height`/`scale`: `lift == 0.0`.
- `ORBIT_HEAD` at `height=0.0`: `lift == 0.0`; at `height=0.60`: `lift > 0.35`.

- [ ] **Step 2: Run compile check to verify test fails**

Run: `.\gradlew.bat compileJava`
Expected: FAIL with cannot find method `nametagLift()`.

- [ ] **Step 3: Implement `BadgeStyle.nametagLift()` in `BadgeStyle.java`**

Add `public double nametagLift()` to [BadgeStyle.java](file:///d:/Desktop_Archive/nine%20lives/src/main/java/com/reystin/ninelives/core/BadgeStyle.java):
- `ABOVE_HEAD`: `Math.max(0.28, 0.52 * scale + Math.max(0.0, heightOffset))`
- `ORBIT_HEAD`: `heightOffset > 0.15f ? (heightOffset - 0.15) : 0.0`
- `SHOULDER_RIGHT`, `BACK_HALO`: `0.0`

- [ ] **Step 4: Implement `BadgeRenderData.java`, `AvatarRendererMixin.java`, `OverheadBadgeRenderLayer.java`, and register in `NineLivesClient.java`**

- Create [BadgeRenderData.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/BadgeRenderData.java):
  - `ACTIVE_BADGE = RenderStateDataKey.create(() -> "ninelives:active_badge")`
  - `BADGE_STYLE = RenderStateDataKey.create(() -> "ninelives:badge_style")`
  - `MAX_RENDER_DIST_SQ = 48.0 * 48.0`
  - `isUprightPose(Avatar avatar)`: `(pose == Pose.STANDING || pose == Pose.CROUCHING) && !avatar.isSleeping() && !avatar.isVisuallySwimming() && !avatar.isFallFlying() && !avatar.isAutoSpinAttack()`.
  - `extract(Avatar avatar, AvatarRenderState state)`:
    - Always clears `state.setData(ACTIVE_BADGE, null)` and `state.setData(BADGE_STYLE, null)` first so pooled states never leak!
    - Returns early if `ClientState.isModDisabled()`, `!NLClientConfig.get().overheadBadges`, `avatar.isSpectator()`, `state.isInvisible`, `state.isInvisibleToPlayer`, `!isUprightPose(avatar)`, or target's `ClientState.tabStates.get(uuid)` is `OPTED_OUT`.
    - Resolves `badgeId` from `ClientState.tabBadges.get(uuid)` (falling back to `ClientState.sync.activeBadge()` only when `avatar == Minecraft.getInstance().player` and `tabBadges` has no entry for `uuid`), validates `Badge.byId(badgeId) != null`.
    - Resolves `BadgeStyle` from `ClientState.tabBadgeStyles.get(uuid)` (falling back to `ClientState.ownBadgeStyle()` for local player, else `BadgeStyle.DEFAULT`), sanitized.
    - Sets both `RenderStateDataKey` values on `state`.
    - If `state.nameTagAttachment != null`, adds `style.nametagLift()` to `state.nameTagAttachment.y` (when `lift > 0`).
- Create [AvatarRendererMixin.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/mixin/AvatarRendererMixin.java):
  - `@Mixin(AvatarRenderer.class)` injecting `@At("TAIL")` on `extractRenderState(Avatar, AvatarRenderState, float)` to call `BadgeRenderData.extract(avatar, state)`.
  - Add `"AvatarRendererMixin"` to [ninelives.client.mixins.json](file:///d:/Desktop_Archive/nine%20lives/src/client/resources/ninelives.client.mixins.json).
- Create [OverheadBadgeRenderLayer.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java):
  - Extends `RenderLayer<AvatarRenderState, PlayerModel>`.
  - In `submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState state, float yRot, float xRot)`:
    - Checks `state.getData(BadgeRenderData.ACTIVE_BADGE)`, `Badge.byId`, `state.distanceToCameraSq <= BadgeRenderData.MAX_RENDER_DIST_SQ`, `NLClientConfig.get().overheadBadges`, `!ClientState.isModDisabled()`.
    - Anchors to `PlayerModel.head` translation only: `poseStack.translate(head.x / 16f, head.y / 16f, head.z / 16f)` (NO `head.xRot`/`head.zRot` pitch tilt!).
    - Computes animation time: `boolean anim = NLClientConfig.get().animations`, `float t = anim ? state.ageInTicks : 0f`, `float effectiveSpin = anim ? style.spinSpeed() : 0f`, vertical bob `anim ? Mth.sin(t * 0.11f) * 0.032f : 0f`.
    - Applies `BadgeStyle.Position` offset:
      - `ABOVE_HEAD`: `translate(0f, -(0.50f + 0.30f + style.heightOffset()) + bob, 0f)`
      - `ORBIT_HEAD`: `orbitAngle = (anim && effectiveSpin > 0f) ? t * 0.055f * effectiveSpin : 0.7f`, radius `0.54f + 0.08f * (style.scale() - 1f)`, `12°` tilt, `translate(cos(a) * r, -(0.30f + style.heightOffset()) + sin(a) * 0.09f + bob, sin(a) * r)`
      - `SHOULDER_RIGHT`: `translate(-0.46f, -(0.14f + style.heightOffset()) + bob, 0.06f)` (verify right-side X sign during Showcase!)
      - `BACK_HALO`: `translate(0f, -(0.20f + style.heightOffset()) + bob, 0.46f)`
    - Applies uniform scale `float s = 0.72f * style.scale(); poseStack.scale(s, s, s);` (keeping default `1.0×` balanced against the 8px-wide player head; tuned in Task 6 `Showcase`).
    - Submits main model rotated by `Axis.YP.rotationDegrees(effectiveSpin > 0f ? (t * 2.4f * effectiveSpin) : 28f)`:
      - Calls `rig.applyAnimation(t, anim)`
      - Solid pass: `collector.submitModelPart(rig.root(), poseStack, RenderTypes.entityCutout(Badge3DModels.TEXTURE), packedLight, OverlayTexture.NO_OVERLAY, null)`
      - Emissive pass (when `style.glow()` and `!rig.emissiveRoot().isEmpty()`): `collector.order(1).submitModelPart(rig.emissiveRoot(), poseStack, RenderTypes.eyes(Badge3DModels.EMISSIVE_TEXTURE), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null)`
    - Submits surrounding effect (when `NLClientConfig.get().particles && style.effect() != BadgeStyle.Effect.NONE`):
      - Lighting & RenderType for effects: when `style.glow()` use `RenderTypes.entityTranslucentEmissive(Badge3DModels.EMISSIVE_TEXTURE)` + `LightCoordsUtil.FULL_BRIGHT`; when `!style.glow()` use `RenderTypes.entityCutout(Badge3DModels.TEXTURE)` + `packedLight`.
      - `SPARKLES`: 5 orbiting `sparkleCube` instances with staggered radii, Y offsets, pulsing scale (`0.55..1.05`), alternating `palette.primaryArgb()` / `palette.secondaryArgb()`.
      - `HALO_RING`: tilted `14°` counter-rotating `haloRing` tinted with `palette.primaryArgb()` + 3 subtle orbiting `sparkleCube`s tinted with `palette.secondaryArgb()`.
      - `ORBIT_RUNES`: 3 `orbitRune` faceted diamonds orbiting at `120°` intervals on an inclined ring, each self-spinning, tinted with primary/secondary palette colors.
- Register in [NineLivesClient.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/NineLivesClient.java):
  - `LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> { if (renderer instanceof AvatarRenderer<?> avatarRenderer) { helper.register(new OverheadBadgeRenderLayer(avatarRenderer)); } });`

- [ ] **Step 5: Run GameTests AND both builds (`full` + `server`)**

Run: `.\gradlew.bat runGametestServer; .\gradlew.bat build; .\gradlew.bat build -Pvariant=server`
Expected: All exit 0.

- [ ] **Step 6: Commit Task 4**

```bash
git add src/main/java/com/reystin/ninelives/core/BadgeStyle.java src/main/java/com/reystin/ninelives/gametest/NineLivesGameTests.java src/client/java/com/reystin/ninelives/client/render/BadgeRenderData.java src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java src/client/java/com/reystin/ninelives/client/mixin/AvatarRendererMixin.java src/client/resources/ninelives.client.mixins.json src/client/java/com/reystin/ninelives/client/NineLivesClient.java
git commit -m "feat: add 3D overhead badge RenderLayer, AvatarRendererMixin, and nametag lift"
```

---

### Task 5: 2-Tab `ConfigScreen` («Общие» / «3D-бейдж»), `LivesScreen` Quick `3D` Button & Localization

**Files:**
- Modify: [ru_ru.json](file:///d:/Desktop_Archive/nine%20lives/src/main/resources/assets/ninelives/lang/ru_ru.json)
- Modify: [en_us.json](file:///d:/Desktop_Archive/nine%20lives/src/main/resources/assets/ninelives/lang/en_us.json)
- Modify: [ConfigScreen.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/ConfigScreen.java)
- Modify: [LivesScreen.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/LivesScreen.java)

**Interfaces:**
- Consumes: `BadgeStyle`, `NLClientConfig.overheadBadges`, `ClientState.ownBadgeStyle()`, `ClientState.sync`, `ClientState.isModDisabled()`, `ClientPlayBridge.setBadgeStyle`, `Textures.tab`, `Textures.hudPill`, `Textures.button`, `Textures.progressFill`.
- Produces:
  - `ConfigScreen.Tab` (`GENERAL`, `BADGE_3D`)
  - `new ConfigScreen(Screen parent)` (backward-compatible for `ModMenuCompat` and `LivesScreen` gear button, opens `Tab.GENERAL`)
  - `new ConfigScreen(Screen parent, ConfigScreen.Tab initialTab)` (used by `LivesScreen`'s quick `3D` button and `Showcase`)

- [ ] **Step 1: Add localization keys in `ru_ru.json` and `en_us.json`**

Add the following keys to both [ru_ru.json](file:///d:/Desktop_Archive/nine%20lives/src/main/resources/assets/ninelives/lang/ru_ru.json) and [en_us.json](file:///d:/Desktop_Archive/nine%20lives/src/main/resources/assets/ninelives/lang/en_us.json) (and update `ninelives.screen.badge_section` and `ninelives.msg.badge_unlocked`):

- `ninelives.screen.badge_section`: `"Бейдж (Tab и 3D)"` / `"Badge (Tab & 3D)"`
- `ninelives.msg.badge_unlocked`: `"Открыт новый бейдж: %s"` / `"New badge unlocked: %s"`
- `ninelives.screen.badge_3d_btn`: `"3D"` / `"3D"`
- `ninelives.screen.badge_3d_tooltip`: `"Настроить 3D-эффект и положение бейджа"` / `"Customize 3D badge effect & position"`
- `ninelives.config.tab.general`: `"Общие"` / `"General"`
- `ninelives.config.tab.badge_3d`: `"3D-бейдж"` / `"3D Badge"`
- `ninelives.config.overhead_badges`: `"Показывать 3D-бейджи"` / `"Show 3D badges"`
- `ninelives.config.badge_profile_header`: `"Свой стиль (видят все игроки)"` / `"Your style (visible to everyone)"`
- `ninelives.config.badge_offline_hint`: `"Войдите в мир, чтобы настроить свой стиль"` / `"Join a world to customize your style"`
- `ninelives.config.badge_position`: `"Положение"` / `"Position"`
- `ninelives.config.badge_effect`: `"Эффект"` / `"Effect"`
- `ninelives.config.badge_glow`: `"Свечение в темноте"` / `"Glow in the dark"`
- `ninelives.config.badge_height`: `"Высота"` / `"Height"`
- `ninelives.config.badge_scale`: `"Размер"` / `"Size"`
- `ninelives.config.badge_spin`: `"Скорость вращения"` / `"Spin speed"`
- `ninelives.config.reset`: `"Сбросить"` / `"Reset"`
- `ninelives.badge_pos.above_head`: `"Над головой"` / `"Above head"`
- `ninelives.badge_pos.orbit_head`: `"Орбита"` / `"Orbit head"`
- `ninelives.badge_pos.shoulder_right`: `"Плечо"` / `"Shoulder"`
- `ninelives.badge_pos.back_halo`: `"За спиной"` / `"Behind back"`
- `ninelives.badge_fx.sparkles`: `"Искры"` / `"Sparkles"`
- `ninelives.badge_fx.halo_ring`: `"Нимб + искры"` / `"Halo + sparkles"`
- `ninelives.badge_fx.orbit_runes`: `"Кристаллы"` / `"Orbiting crystals"`
- `ninelives.badge_fx.none`: `"Нет"` / `"None"`

- [ ] **Step 2: Upgrade `ConfigScreen.java` to 2 tabs (`Общие` / `3D-бейдж`)**

Update [ConfigScreen.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/ConfigScreen.java):
- Increase `PANEL_W = 284`, `PANEL_H = 256` (fits comfortably at GUI Scale 4 on 1080p).
- Add `public enum Tab { GENERAL, BADGE_3D }`, constructors `ConfigScreen(Screen parent)` and `ConfigScreen(Screen parent, Tab initialTab)`, plus `public static Tab debugTab` (null in normal play, for `Showcase`).
- Render 2 centered `Textures.tab(...)` buttons (`width = 124`, `height = 20`, gap `6`) below the title divider.
- **Tab 1 (`GENERAL`):** renders the existing 5 toggles (`hudEnabled`, `animations`, `particles`, `colorVignette`, `sounds`) + `uiScale` slider + centered «Готово» button.
- **Tab 2 (`BADGE_3D`):**
  - Row 1 (`20px`): local toggle `overheadBadges` (`Показывать 3D-бейджи`).
  - Divider + caption `ninelives.config.badge_profile_header` (`0xFFB89E78`).
  - Check `boolean canEditProfile = this.minecraft != null && this.minecraft.player != null && ClientState.sync != null && !ClientState.isModDisabled();`.
  - If `!canEditProfile`, show centered muted hint `ninelives.config.badge_offline_hint`.
  - If `canEditProfile`, render synced controls reading `BadgeStyle style = ClientState.ownBadgeStyle()`:
    - Row 2 (`19px`): `Положение` + wide cycle pill (`96px`) showing `Component.translatable(style.position().translationKey())` → click cycles `position.next()` and calls `ClientPlayBridge.setBadgeStyle(...)`.
    - Row 3 (`19px`): `Эффект` + wide cycle pill (`96px`) showing `Component.translatable(style.effect().translationKey())` → click cycles `effect.next()` and calls `ClientPlayBridge.setBadgeStyle(...)`.
    - Row 4 (`19px`): `Свечение в темноте` + `ВКЛ / ВЫКЛ` pill → toggles `glow` and calls `ClientPlayBridge.setBadgeStyle(...)`.
    - 3 compact sliders (`heightOffset` `[-0.30..+0.60]` step `0.05` formatted `+0.00` / `−0.15`, `scale` `[0.60..1.50]` step `0.05` formatted `1.00×`, `spinSpeed` `[0.00..2.50]` step `0.25` formatted `1.00×`), supporting drag & mouse-wheel; dragging updates optimistic local `ClientState` smoothly and mouse-release / scroll sends `ClientPlayBridge.setBadgeStyle(...)`.
  - Footer on Tab 2: when `canEditProfile`, show two side-by-side buttons: **«Сбросить»** (`92px`, resets to `BadgeStyle.DEFAULT` via `ClientPlayBridge.setBadgeStyle`) + **«Готово»** (`112px`).

- [ ] **Step 3: Add quick `3D` customize button to `LivesScreen.java`**

In [LivesScreen.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/LivesScreen.java):
- In `drawBadgePicker`: place a compact `22×11` gold-trimmed button labeled `ninelives.screen.badge_3d_btn` (`3D`) at the right edge of the badge tray header (`trayX + trayW - 28, topY + 2`), shift `activeLabel` left of it with `clipText` so long badge titles never collide with the button, and show tooltip `ninelives.screen.badge_3d_tooltip` on hover.
- Store hit bounds `badge3dBtnX, badge3dBtnY, badge3dBtnW, badge3dBtnH`; in `mouseClicked` on `Tab.OVERVIEW`, clicking it opens `this.minecraft.gui.setScreen(new ConfigScreen(this, ConfigScreen.Tab.BADGE_3D))`.

- [ ] **Step 4: Run GameTests AND both builds**

Run: `.\gradlew.bat runGametestServer; .\gradlew.bat build; .\gradlew.bat build -Pvariant=server`
Expected: All exit 0 (including `userFacingHintsContainNoSlashCommandText`).

- [ ] **Step 5: Commit Task 5**

```bash
git add src/main/resources/assets/ninelives/lang/ru_ru.json src/main/resources/assets/ninelives/lang/en_us.json src/client/java/com/reystin/ninelives/client/ui/ConfigScreen.java src/client/java/com/reystin/ninelives/client/ui/LivesScreen.java
git commit -m "feat: add 2-tab ConfigScreen for 3D badge settings and LivesScreen quick button"
```

---

### Task 6: Live Visual Verification in `Showcase` & Final Polish

**Files:**
- Modify: [Showcase.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/Showcase.java) (add temporary or dedicated 3D-badge verification captures — keep clean or gated cleanly!)
- Modify (if visual inspection reveals spacing/UV/scale/inventory tweaks): [Badge3DModels.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/Badge3DModels.java), [OverheadBadgeRenderLayer.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/render/OverheadBadgeRenderLayer.java), [ConfigScreen.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/ui/ConfigScreen.java)

**Interfaces:**
- Consumes: `Showcase`, `ConfigScreen.Tab.BADGE_3D`, `ClientPlayBridge.setBadgeStyle`, `Minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)`.
- Produces: Visually verified live Minecraft 26.3 screenshots covering:
  1. `ConfigScreen` «3D-бейдж» tab layout (no clipped sliders/labels)
  2. `InventoryScreen` player portrait with active 3D badge (verify zero ugly frame clipping; adjust or guard GUI portrait if needed)
  3. 3rd-person front (`CameraType.THIRD_PERSON_FRONT`) in-world shots of multiple badges (`tier_100` Master Crown with `HALO_RING`, `dragon_slayer` with `SPARKLES` on `SHOULDER_RIGHT`, `heartkeeper` with `ORBIT_RUNES` `ABOVE_HEAD`) to confirm true 3D depth, glowing emissives, sparkles/halo/runes, right-shoulder X direction, and crisp silhouettes!

- [ ] **Step 1: Add 3D badge + ConfigScreen 3D-tab showcase captures in `Showcase.java`**

Add phases at the end of [Showcase.java](file:///d:/Desktop_Archive/nine%20lives/src/client/java/com/reystin/ninelives/client/Showcase.java):
- Capture `ninelives_config_3d` (`ConfigScreen` on `Tab.BADGE_3D`).
- Close screen, switch camera to `CameraType.THIRD_PERSON_FRONT`, grant badges (`tier_100`, `dragon_slayer`, `heartkeeper`), and capture:
  - `ninelives_badge3d_crown_halo`: `tier_100` + `ABOVE_HEAD` + `HALO_RING`
  - `ninelives_badge3d_dragon_shoulder`: `dragon_slayer` + `SHOULDER_RIGHT` + `SPARKLES`
  - `ninelives_badge3d_heart_runes`: `heartkeeper` + `ABOVE_HEAD` + `ORBIT_RUNES`
- Restore `CameraType.FIRST_PERSON` before stopping.

- [ ] **Step 2: Run live Showcase client and inspect every screenshot**

Run: `.\gradlew.bat runShowcaseClient`
Expected: Client launches, completes all phases including `CompletionChoiceScreen` click test and new 3D badge phases, writes screenshots to `run/screenshots/` (or `run/`), and exits cleanly with code 0.
Inspect `ninelives_inventory_button.png`, `ninelives_screen_overview.png`, `ninelives_config.png`, `ninelives_config_3d.png`, and the three `ninelives_badge3d_*.png` images via `read_file`.

- [ ] **Step 3: Tune any visual imperfections found during live inspection**

Check specifically:
- Right shoulder X-axis sign (is `SHOULDER_RIGHT` actually on the player's right shoulder, not left?).
- Scale, vertical clearance above head/helmet, and voxel proportions of the rendered 3D models.
- Emissive glow visibility and sparkle/halo/rune spacing.
- `InventoryScreen` portrait framing (if badge clips against top edge of portrait box, tune or suppress in GUI portrait).
- `ConfigScreen` «3D-бейдж» tab spacing and `LivesScreen` `3D` button alignment (no overlapping Russian text!).
Re-run `.\gradlew.bat runShowcaseClient` and re-inspect if any tweaks were made.

- [ ] **Step 4: Run complete final verification suite**

Run: `.\gradlew.bat runGametestServer; .\gradlew.bat build; .\gradlew.bat build -Pvariant=server`
Expected: All GameTests PASS, both `full` and `server` jars build cleanly with exit code 0.

- [ ] **Step 5: Commit Task 6**

```bash
git add src/client/java/com/reystin/ninelives/client/Showcase.java
# plus any tuned rendering/UI files from Step 3
git commit -m "test: verify 3D overhead badges and settings tab in Showcase"
```
