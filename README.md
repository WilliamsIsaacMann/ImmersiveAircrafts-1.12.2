# Immersive Aircraft — Biplane (1.12.2 Forge)

A 1:1 Minecraft 1.12.2 Forge port of **the Biplane** from [Immersive Aircraft 1.7.0](https://github.com/Luke100000/ImmersiveAircraft) (GPL-3.0, by Conczin / Luke100000). Only the biplane and everything it needs is ported — no other aircraft, no terrain/world generation for backported blocks.

## What is ported (1:1)

| subsystem | upstream source | 1.12.2 port |
|---|---|---|
| Biplane definition (physics stats, inventory slots, weapon mounts, passenger seat, 14 bounding boxes, 2 wingtip trails) | `data/immersive_aircraft/aircraft/biplane.json` | upstream fields **byte-for-byte**, plus 3 extra upgrade slots and 1 torch slot (round 31); parsed by `VehicleData` with identical field order/serialization |
| Structure / model | `assets/immersive_aircraft/objects/biplane.bbmodel` | copied **byte-for-byte**; rendered from the same mesh vertices/UVs/normals/bones/keyframe animations via `BBModel` + `BBModelRenderer` |
| Textures | `textures/entity/biplane.png`, `textures/item/biplane.png`, `textures/entity/trail.png`, GUI/item textures | copied **byte-for-byte** |
| Sounds | `sounds/{engine_start,propeller,repair_0..5,...}.ogg`, `sounds.json` | copied **byte-for-byte** (1.12.2 `sounds.json` category metadata added) |
| Physics | `AirplaneEntity`, `AircraftEntity`, `EngineVehicle`, `InventoryVehicleEntity`, `VehicleEntity` | same constants, formulas, gravity (positive-down 0.04 matches 1.21.1 reference), lift, glide, wind, friction, throttle/brake, fuel, damage, collisions, trails, smoke |
| Controls / HUD / camera | `AircraftInput`, `KeyBindings`, `MouseFlight`, `OverlayRenderer`, `client/hud/*` | 1.12.2 `KeyBinding`/`ClientTickEvent`/`RenderGameOverlayEvent`/`EntityViewRenderEvent` |
| Inventory / upgrades / weapons / network | `VehicleScreenHandler`, `VehicleInventoryDescription`, `Weapon*`, `c2s`/`s2c` messages | 1.12.2 `Container`/`GuiContainer`/`SimpleNetworkWrapper` |
| Recipes | 27 `data/.../recipe/*.json` | converted to 1.12.2 recipe JSON with exact patterns; see [CRAFTING_GUIDE.md](CRAFTING_GUIDE.md) for all 40 recipes and the close 1.12.2 ingredient replacements used to craft the backported modern items |

### Modern ingredient backports (no substitutions)

Where an upstream recipe needs a block/item that does not exist in vanilla 1.12.2, the modern block/item is ported into this mod under `immersive_aircraft:` with its real function, GUI, logic and crafting recipe (from `misode/mcmeta` 1.21.1-data). No terrain generation for them. Recipe ID mapping:

| upstream id | ported id | function |
|---|---|---|
| `minecraft:blast_furnace` | `immersive_aircraft:blast_furnace` | full TileEntity + Container + Gui, 2x-speed ore smelting |
| `minecraft:copper_ingot` | `immersive_aircraft:copper_ingot` | copper ore / raw copper / copper block chain + smelting |
| `minecraft:crossbow` | `immersive_aircraft:crossbow` | arrow loading + charged firing |
| `minecraft:spyglass` | `immersive_aircraft:spyglass` | FOV zoom + overlay |
| `minecraft:netherite_ingot` | `immersive_aircraft:netherite_ingot` | ancient debris / scrap / ingot chain |

Other backported supporting blocks: `copper_ore`, `copper_block`, `amethyst_shard`, `amethyst_block`, `amethyst_cluster`, `ancient_debris`, `netherite_scrap`, `netherite_block`.

## Tooltips & crafting guide (round 25)

Every one of the 38 registered mod items shows a gray italic `.description` tooltip in-game.
Upstream weapon and vehicle descriptions are verbatim; base parts, upgrades and backported
ingredients describe their 1.12.2 behaviour. Upgrade items also show the `Aircraft Upgrade`
category and their exact stat deltas loaded from `data/immersive_aircraft/aircraft_upgrades/*.json`
(e.g. Nether Engine: `+30% engine power`, `+30% fuel requirement`).

[CRAFTING_GUIDE.md](CRAFTING_GUIDE.md) lists all 40 recipes with exact grid patterns, smelting
recipes, and the close 1.12.2 replacements used for the ingredients that do not exist in
vanilla 1.12.2.

## Speed, damage degradation, extra slots and torch light (rounds 31–41)

- **Unboosted speed**: engine thrust, top speed and push thrust are multiplied by `0.90` (`DamagePerformance.BASE_SPEED_FACTOR`), 10% calmer than upstream; boost rockets keep their full healthy thrust. Damage reduces speed only slightly (`0.90 -> 0.765`, 85% of healthy at zero health) and the engine still reaches its full power, just more slowly (spool-up up to `4x` slower via `startupDelayFactor`; visible propeller rotation up to `45%` slower via `propellerFactor`).
- **Full tilt range at any damage, just slower (round 40)**: the health-dependent nose-up pitch cap was removed — the full upstream pitch range remains reachable at every health level, but `DamagePerformance.tiltRateFactor(health)` slows the pitch rotation rate from `1.0x` healthy down to `0.20x` on a wreck (yaw control degrades via `controlFactor` to `45%`). `MIN_HEALTH_CLIMB = 0.30` keeps a positive climb floor and the `1/0.85` takeoff lift compensation (`liftFactor = comp / healthSpeed`) still saturates aerodynamic lift at the plane's own full speed at every health, so a broken biplane still lifts off once it reaches max speed, just more slowly.
- **Physical airborne wobble with downward bias (rounds 40–42, takeoff-gated in round 55)**: `AircraftEntity.applyDamageWobble()` perturbs the entity's *actual* pitch, yaw and roll while airborne and damaged, applied as a per-tick delta from the previous wave so it oscillates around the commanded attitude without accumulating drift. Wobble is completely off on the ground and during the takeoff roll: it arms only after `10` consecutive airborne ticks AND `2` blocks of clearance above the takeoff ground (`DamageWobble.TAKEOFF_HOLD_TICKS` / `TAKEOFF_CLEARANCE_BLOCKS`), then eases in from zero over `20` ticks (`WOBBLE_BLEND_TICKS`, 5% per tick) so it never snaps on violently at liftoff. In 1.12.2 positive pitch is nose-down (`VehicleEntity.getVehicleTransform` rotates `Axis.XP` by `rotationPitch`), so `DamageWobble` adds a deterministic nose-down bias `14°*(0.25*d + 0.75*d²)` plus damage-scaled pitch/yaw/roll waves (up to `6° / 2.5° / 6.5°`), and `AirplaneEntity.updateController` adds an airborne downward sink up to `0.90 * GRAVITY * d²`. At high damage the nose never pushes up on its own — the pilot must hold S (pull up) to fight the downward force — while the sink always stays strictly below gravity so a damaged plane can still climb at full speed. Exactly zero on the ground and at full health.
- **First-person-only full-tilt attitude camera (round 42, refining round 41)**: `ClientMain.onCameraSetup` returns immediately unless `gameSettings.thirdPersonView == 0` and `Main.firstPersonGetter.isFirstPerson()` — third-person and front-view cameras keep vanilla orientation and show the plane's real tilt relative to the world. In first person it adds the FULL unclamped `vehicle.getViewXRot(partialTicks)` to the player's look pitch and `+vehicle.getRoll(partialTicks)` to camera roll (matching upstream `RotationalManager.getCamera` ZP(+roll) → XP(vehicle pitch) → XP(operator pitch) → YP(operator yaw + 180)). `MouseFlight.setEnabled` no longer folds vehicle pitch into the player's ±90°-clamped `rotationPitch`, so even very large tilts are matched exactly in the first-person view.
- **Iron-ingot-only repair (round 41)**: right-clicking with a bare hand, empty hand, or any non-ingot item can no longer repair an aircraft. Right-clicking a damaged biplane (`health < 100%`, not as a passenger) with **iron ingots** restores `ironIngotRepairAmount` health (default `0.25` = 25%, 4 ingots for a full repair; configurable in `config/immersive_aircraft.json`), consumes exactly **one** ingot in survival, plays `Sounds.REPAIR`, shows the `immersive_aircraft.repair` health message and spawns client repair particles. Nothing is consumed at full health, and holding iron ingots on a healthy plane will not accidentally mount it. Creative mode does not consume ingots.
- **Pull-up lift at any speed**: pressing S (pull up; upstream `aircraftInput.axis(push, pull)` is negative for pull) supplies a gentle upward acceleration up to 35% of gravity (hard-capped at 50% of gravity) at zero forward speed, fading out as real aerodynamic lift saturates near takeoff speed. It weakens with damage but keeps a small positive floor, and never lets a slow plane climb faster than it falls.
- **Failed starts on damaged engines**: a healthy engine (`>=80%` health) always starts on the first try. A damaged engine has a damage-scaled first-try chance (31% failure at 67% health, 69% at 20%), spools up so the plane briefly flies, then stalls after 40–100 ticks; the second trial has a **95%** success chance and the third **always** succeeds. Stalls log `[immersive_aircraft] engine start failed/stalled` in `latest.log`.
- **Random 20-second engine power cuts on broken planes (round 40)**: every `400` ticks (20 s) a broken plane (`health < 80%`) with a running engine rolls `EngineFailureLogic.failureChance(health)` — **70%** at the onset of structural damage, rising monotonically to **95%** on a wreck; healthy planes never cut out. On a cut the server drops `engineTarget` and `enginePower` to zero, logs `[immersive_aircraft] damaged engine power lost: health=... chance=... pilot must re-enable`, and latches `engineCutAwaitingRelease`: held throttle is ignored until the pilot actually releases the throttle and re-enables the engine manually (then the normal failed-start rules apply). No automatic restart.
- **Real-time cumulative engine soot and wing holes (round 42, refining rounds 36/37)**: `DamageAppearance` + `DamageTextureManager` generate five deterministic 128x128 `biplane.png` variants (pristine, scratched, sooted, broken, wrecked) at health `85% / 65% / 40% / 18%` from ONE fixed ordered list of 160 damage events over 40 canonical anchors (16 body/engine + 24 wing scrap anchors), with monotonically growing prefix lengths `{0, 40, 62, 92, 160}`. Every part of the plane darkens progressively via `GLOBAL_MULTIPLIER` (`1.0 -> 0.54`), the engine darkens much faster (`ENGINE_MULTIPLIER` `1.0 -> 0.18`) and gains eight deterministic fixed-centre soot/smoke stains (`ENGINE_SOOT_CENTRES`, radius `0..7`, strength `0..0.88`), and wing holes grow up to `28%` of opaque wing texels (`MAX_WING_HOLES_FRACTION`). Repairing strips the tail events, so no new marks appear and the exact prior look returns. Pixels only darken (floor 18), transparent pixels never become opaque, and broken-off faces/per-face soot (cap `0.35`) are nested monotonic subsets.
- **Vanilla damage smoke**: all flight damage smoke uses upstream `EnumParticleTypes.SMOKE_NORMAL` (and `FLAME` only in upstream's spin-up chance / below 0.5 health). Both `EngineVehicle.emitSmokeParticle` (no 32-block range gate, `floor((1 - health) * 9)` damage puffs) and `VehicleEntity.tickDamageParticles` (`1 + floor((1 - health) * 6)` puffs) scale puff count with `1 - health`, so a more broken plane smokes more from the engine even with the engine off.
- **Unattended damaged plane noses down and falls (round 42)**: airborne lift is weakened by `DamagePerformance.airborneLiftFactor(health) = 1 - 0.45*(1 - health)^2` (applied to `AirplaneEntity.getGravity()` only while `!onGround`), while ground lift stays `TAKEOFF_LIFT_COMPENSATION / healthSpeed` so a broken plane can still take off at its own full speed. `DamageWobble` raises the deterministic downward nose-down pitch bias to `14°*(0.25*d + 0.75*d²)` with a `±6°` pitch wave and adds downward sink up to `0.90 * GRAVITY * d²`, always below full gravity so sustained pilot pull-up can still climb. Letting go of the controls in a damaged airborne plane therefore makes it pitch nose-down and lose altitude until actively steered; healthy planes are unaffected.
- **Full 1.12.2 Forge Create Big Cannons crash explosion (round 38, defaults revised round 43)**: `immersive_aircraft.cbc` is a self-contained 1:1 port of the user's own `createtnt` 1.12.2 explosion engine (`EnhancedExplosion`, `BlockCollapseHandler`, `EntityEnhancedFallingBlock`, `RenderEnhancedFallingBlock`, `ModConfig`, `ModNetwork`, `SpawnExplosionMessage`, `CameraShakeHandler`, `BlastWaveEffectParticle`, `ShellExplosionCloudParticle`, `ShellExplosionSmokeParticle`, `SmokeRenderHandler`, `ShellExplosionEffects`) with verbatim 10 `explosion_smoke0..9.png` frames and 3 `explosion_boom*.ogg` sounds. Crashing with explosions enabled calls `CbcExplosion.detonateCrash` with the original TNT power roll (`1..3x` on `blockPower = 4.8`, `entityPower = 7.2`, `tntStrength = 12`), giving entity damage/knockback, delayed wavefront boom, camera shake, and the CBC smoke plume. **By default the crash explosion does NOT break nearby blocks and does NOT spawn falling blocks**: `config/immersive_aircraft.json` ships with `enableCrashBlockDestruction=false` (no crater, no fluid scatter/evaporation, no TNT block chain) and `enableCrashFallingBlocks=false` (no structural collapse and no fluid falling-block debris). Set `enableCrashBlockDestruction=true` to restore ray-cast energy-absorption cratering + fluid scattering + TNT chain detonation, and set `enableCrashFallingBlocks=true` to restore BFS structural collapse / falling-block debris (collapse additionally requires `blockCollapse=true` in `config/immersive_aircraft_cbc.txt`). Tuning lives in `config/immersive_aircraft_cbc.txt` (64 original keys/defaults).
- **Slots**: `biplane.json` keeps all 24 upstream slots at their exact indices and adds 3 upgrade slots (indices 24–26) plus a dedicated `torch` slot (index 27) accepting a vanilla `minecraft:torch` (stack up to 64, by item identity or registry name).
- **Torch as a real light source**: with a torch in the dedicated torch slot **or anywhere in the aircraft inventory**, `TorchLightManager` (client-only) writes real block-light values into the loaded chunk nibble arrays around the aircraft via `World.setLightFor(EnumSkyBlock.BLOCK, ...)` in a radius-8 sphere with a smooth 15 → 1 gradient, tracking the plane's interpolated render position every frame. `BBModelRenderer.lightFor` trilinearly interpolates the surrounding light field so the plane's own brightness also changes smoothly. Original light values are saved and restored when the aircraft moves away or the torch is removed. No blocks are placed or changed in the world.

## Building / verification

**Never build locally** (workspace `GITHUB_ONLY_POLICY.md`). Push to GitHub and verify with Actions:

```
gh run list -R WilliamsIsaacMann/ImmersiveAircrafts-1.12.2
gh run view --log-failed <run-id> -R WilliamsIsaacMann/ImmersiveAircrafts-1.12.2
gh run download <run-id> -R WilliamsIsaacMann/ImmersiveAircrafts-1.12.2 -n immersive-aircraft-build-1.12.2-forge -D ImmersiveAircrafts-1.12.2-jars
```

CI runs Gradle 4.10.3 + ForgeGradle 2.3 + JDK 8 + MCP `stable_39`, JUnit 5 parity tests, and verifies every required asset is in the jar.

## Controls

Default controls follow upstream `KeyBindings.java` (registered in-game under Controls → Immersive Aircraft). Keybind polling uses 1.12.2 `KeyBinding` / `ClientTickEvent`; mouse steering and free-look are supported.

## License / attribution

**This project's GitHub page:** <https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2>

This mod's own source code and the Immersive Aircraft-derived parts are distributed under the **GNU General Public License v3.0** (`LICENSE`). The mod is distributed **free of charge**. Full third-party notices are in [`LICENSE-thirdparty.txt`](LICENSE-thirdparty.txt); the complete CC BY-NC-SA 4.0 legal text is in [`LICENSE-CCBYNCSA.md`](LICENSE-CCBYNCSA.md). All three license files are also packaged inside the mod jar.

| Component | Author / credit | Links | License |
|---|---|---|---|
| **Immersive Aircraft 1.7.0** (biplane source, data, `biplane.bbmodel`, textures, original sounds) | Conczin / Luke100000 | [GitHub](https://github.com/Luke100000/ImmersiveAircraft) · [Modrinth](https://modrinth.com/mod/immersive-aircraft) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/immersive-aircraft) | **GPL-3.0** (`LICENSE`) — ported to 1.12.2 with modifications; complete source at the GitHub page above |
| **Create Big Cannons** (explosion engine/particle/shake logic adapted; 10 `explosion_smoke0..9.png` textures and 3 `explosion_boom*.ogg` sounds copied unmodified) | Cannoneers of Create / rbasamoyai | [GitHub](https://github.com/Cannoneers-of-Create/CreateBigCannons) · [Modrinth](https://modrinth.com/mod/create-big-cannons) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-big-cannons) | Code: **MIT** (© 2022- Cannoneers of Create) · Assets: **CC BY-NC-SA 4.0** (attribution, non-commercial, share-alike; unmodified) |
| **Simple Block Physics** (structure-collapse cascade scheduling concept) | FerrinEmber | [Modrinth](https://modrinth.com/mod/simple-block-physics) · [GitHub](https://github.com/FerrinEmber/SimpleBlockPhysics-1.20.1) | **MIT** |
| **Minecraft 1.21.1 vanilla assets** (backported block/item textures byte-identical to 1.21.1; recipe/model/data shapes derived from 1.21.1 data via misode/mcmeta) | Mojang Synergies AB / Mojang AB | [Minecraft EULA](https://www.minecraft.net/eula) · [Usage guidelines](https://www.minecraft.net/usage-guidelines) | © Mojang — used under the Minecraft EULA; not open-source, not covered by GPL/MIT |
| Immersive Aircraft sound sources (`sounds/sources.txt`) | YellowJacketStudios, kyles (freesound.org) | <https://freesound.org/people/YellowJacketStudios/sounds/435656/> · <https://freesound.org/people/kyles/sounds/637202/> | Retained from upstream GPL-3.0 package |

Upstream `biplane.bbmodel`, textures, sounds and data files are copied verbatim from Immersive Aircraft 1.7.0 (GPL-3.0) with full attribution; the 1.12.2 Forge port and gameplay changes are released under the same GPL-3.0. This is a free fan-made mod, not affiliated with or approved by Mojang or Microsoft.
