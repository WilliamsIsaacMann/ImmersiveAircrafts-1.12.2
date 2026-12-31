# Immersive Aircraft — Biplane (1.12.2 Forge)

A 1:1 Minecraft 1.12.2 Forge port of **the Biplane** from [Immersive Aircraft 1.7.0](https://github.com/Luke100000/ImmersiveAircraft) (GPL-3.0, by Conczin / Luke100000). Only the biplane and everything it needs is ported — no other aircraft, no terrain/world generation for backported blocks.

## What is ported (1:1)

| subsystem | upstream source | 1.12.2 port |
|---|---|---|
| Biplane definition (physics stats, inventory slots, weapon mounts, passenger seat, 14 bounding boxes, 2 wingtip trails) | `data/immersive_aircraft/aircraft/biplane.json` | copied **byte-for-byte**; parsed by `VehicleData` with identical field order/serialization |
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

## Runway acceleration, aerodynamics & engine smoke (round 26)

The biplane now uses a pure-Java aerodynamic model (`immersive_aircraft.entity.misc.Aerodynamics`)
shared by the entity physics and the JUnit runway simulator:

| Configuration | Ground roll to rotation | Rotation speed | Max airspeed |
|---|---|---|---|
| Full throttle, no booster | ~197 blocks (~7.4 s) | ~2.27 blocks/tick (45 blocks/s) | ~2.95 blocks/tick (59 blocks/s) |
| Full throttle + fastest firework booster | ~72 blocks (~3.0 s) | ~2.29 blocks/tick (46 blocks/s) | ~3.23 blocks/tick (65 blocks/s) |

**Round 27 handling & stability:** yaw is rate-limited to 1.2 deg/tick and pitch to
0.70 deg/tick with smoothed input deflection (~1.25 s to full), pitch clamped to
-18..+20 deg with gentle auto-leveling. On takeoff the plane holds a fixed -5 deg
automatic climb and **locks manual up/down steering** until it passes the takeoff limit
(`speed >= 2.60 blocks/tick` and `height >= 12 blocks` above the runway), then logs
`takeoff climb-out complete: manual pitch unlocked`. Total velocity is hard-capped at
3.5 blocks/tick, a 1.0 block/tick air momentum floor prevents dead stops with power on,
and airborne horizontal collisions retain 55% damped momentum instead of zeroing it —
preventing full stops while crossing freshly generated chunks.

Physics: wing lift scales with v^2 and angle of attack (6.9 deg incidence, stall past 16 deg
with post-stall lift loss), parasitic + induced drag are quadratic in airspeed, propeller thrust
lapses linearly to zero at 6 blocks/tick, rolling resistance is proportional to the normal force
(weight minus lift) and vanishes at rotation, and velocity steering only becomes effective near
flying speed. Engine spool-up (`enginePower`) is unchanged from upstream, so acceleration builds
progressively over the whole runway. Booster thrust is fixed at full burn — extra fireworks extend
burn duration and post-liftoff speed, not runway acceleration, preserving the ~70-block minimum.

Broken/damaged aircraft no longer emit `FLAME` particles. Both the running engine and damaged
exhausts emit real CBC-textured smoke puffs copied verbatim from CreateBigCannonsTNT
(`assets/immersive_aircraft/textures/particle/engine_smoke_0..9.png`, MIT assets by asd.itamio),
registered into the 1.12.2 block texture atlas via `TextureStitchEvent.Pre` and rendered on FX
layer 1 by `EngineSmokeParticle` (momentum drag, heat buoyancy, turbulence, 40% alpha hold then
fade, slow expansion). Frames start at 4 (dark warm exhaust) and end at 9 (cool gray smoke) so
there is no fire flash; all client-only references stay behind `Main.EngineSmokeEmitter` so
dedicated-server `SideTransformer` is unaffected.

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

Upstream Immersive Aircraft is GPL-3.0 by Conczin (Luke100000). This port is distributed under GPL-3.0 (see `LICENSE`) with full attribution; the upstream `biplane.bbmodel`, textures, sounds, and data files are copied verbatim.
