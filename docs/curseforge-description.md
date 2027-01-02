# Immersive Aircraft: Biplane — 1.12.2 Forge Port

<p><img src="https://media.forgecdn.net/attachments/2589/267/2027-01-02_16-40-52-png.png" alt="Biplane on the grass"></p>

A 1:1 Minecraft **1.12.2 Forge** port of **the Biplane** from **Immersive Aircraft 1.7.0** by Conczin / Luke100000 — only the biplane and everything it needs, with no other aircraft and no world generation.

> This is a fan-made 1.12.2 Forge port, not the original Immersive Aircraft mod. Upstream: [github.com/Luke100000/ImmersiveAircraft](https://github.com/Luke100000/ImmersiveAircraft) · [Modrinth](https://modrinth.com/mod/immersive-aircraft) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/immersive-aircraft).

**Project GitHub page (source code, issues, full crafting guide):**
[https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2)

## Requirements

- Minecraft **1.12.2**
- **Minecraft Forge** (Forge 14.23.5.x; tested on 14.23.5.2847)
- **Java 8**
- Client and Server compatible. No extra mod dependencies.

## What is included (1:1 port)

- **Biplane** model, textures, sounds and data copied from Immersive Aircraft 1.7.0 (GPL-3.0)
- **Flight physics, controls, mouse flight, camera, HUD, fuel and engine spool-up, inventory, upgrades, weapon mounts, banners, trails and damage**
- **40 recipes** with exact 1.21.1 patterns; full crafting guide: [CRAFTING_GUIDE.md](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2/blob/main/CRAFTING_GUIDE.md)
- **Modern ingredient backports** (no substitutions): `immersive_aircraft:blast_furnace` (full GUI/container/smelting), `copper_ore` / `raw_copper` / `copper_ingot` / `copper_block`, `amethyst_shard` / `amethyst_block` / `budding_amethyst` / `amethyst_cluster`, `ancient_debris` / `netherite_scrap` / `netherite_ingot` / `netherite_block`, `crossbow` (arrow loading and firing), and `spyglass` (FOV zoom + overlay).

## Screenshots

### Flying and exploring

<p><img src="https://media.forgecdn.net/attachments/2589/278/2027-01-02_16-40-02-png.png" alt="Biplane flying over the snowy forest"></p>

*Biplane flying over the snowy spruce forest.*

<p><img src="https://media.forgecdn.net/attachments/2589/277/2027-01-02_15-34-24-png.png" alt="Biplane parked on the snow"></p>

*Biplane parked on the snow.*

<p><img src="https://media.forgecdn.net/attachments/2589/279/2027-01-02_16-40-05-png.png" alt="Vehicle Inventory GUI with furnace, torch slot and upgrades"></p>

*Vehicle Inventory GUI with furnace, torch slot, upgrades and cargo slots.*

<p><img src="https://media.forgecdn.net/attachments/2589/284/2027-01-02_16-40-54-png.png" alt="Biplane on the grass (second view)"></p>

*Biplane on the grass (second view).*

## Damage, crash and explosion

<p><img src="https://media.forgecdn.net/attachments/2589/280/2027-01-02_16-41-31-png.png" alt="Damaged biplane in flight"></p>

*Damaged biplane in flight - soot, scratches, wing holes and fire particles.*

<p><img src="https://media.forgecdn.net/attachments/2589/285/2027-01-02_16-41-32-png.png" alt="Damaged biplane in flight (dusk)"></p>

*Damaged biplane in flight at dusk.*

<p><img src="https://media.forgecdn.net/attachments/2589/286/2027-01-02_16-41-33-png.png" alt="Damaged biplane in flight (wide view)"></p>

*Damaged biplane in flight (wide view).*

<p><img src="https://media.forgecdn.net/attachments/2589/281/2027-01-02_16-41-43-png.png" alt="Crashed biplane on the ground"></p>

*Crashed biplane burning on the ground.*

<p><img src="https://media.forgecdn.net/attachments/2589/282/2027-01-02_16-41-43_2-png.png" alt="Crash explosion"></p>

*Crash explosion (Create Big Cannons style; block damage and falling blocks off by default).*

## Port additions and tuning

- **Crash explosion (defaults: no block damage, no falling blocks)**: crashing with the crash explosion enabled plays the Create Big Cannons-style smoke plume, delayed boom, camera shake, and entity damage/knockback. By default it **does not break nearby blocks and does not spawn falling blocks**. Both are configurable in `config/immersive_aircraft.json`:
  - `enableCrashBlockDestruction = false` — set `true` to allow the crash explosion to break blocks (crater + TNT chain detonation; fluid scatter/evaporation additionally needs `scatterFluids = true` in `config/immersive_aircraft_cbc.txt`).
  - `enableCrashFallingBlocks = false` — set `true` to allow structural collapse and falling-block debris (also requires `blockCollapse = true` in `config/immersive_aircraft_cbc.txt`).
  - Detailed explosion tuning (64 keys) lives in `config/immersive_aircraft_cbc.txt`.
- **Damage and repair**: real-time cumulative damage texture (scratches, engine soot/darkening, wing holes) that reverses exactly when repaired. Right-clicking a damaged biplane with **iron ingots** restores 25% health per ingot (configurable `ironIngotRepairAmount`, 4 ingots for a full repair); bare hands and other items never repair.
- **Flight feel when damaged**: full tilt range remains available at every health level but tilt rate slows up to 5x; airborne wobble and downward nose bias grow with damage, lift weakens and unattended damaged planes naturally nose down and descend until actively steered. Broken planes still take off at their own full speed, spool up slower (up to 4x), and have failed starts (second try 95%, third always succeeds) plus a 70–95% chance every 20 seconds to lose engine power and require manual re-enable.
- **Speed and lift**: unboosted cruise is 10% calmer than upstream; pull-up gives a gentle speed-independent upward lift that never beats gravity; first-person view follows the full plane pitch and roll (third-person and front-view cameras stay vanilla).
- **Slots and torch light**: 28 slots total — the 24 upstream biplane slots plus 3 extra upgrade slots and a dedicated **torch slot**. A torch anywhere in the aircraft lights the surroundings smoothly in real time.
- **Tooltips**: all 38 registered items have descriptions; upgrade items show their exact stat deltas.

## Links and credits

- **This port's GitHub (source, issues, changelog, crafting guide):** [https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2)
- **Immersive Aircraft** by Conczin / Luke100000 — [GitHub](https://github.com/Luke100000/ImmersiveAircraft) · [Modrinth](https://modrinth.com/mod/immersive-aircraft) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/immersive-aircraft)
- **Create Big Cannons** by Cannoneers of Create (rbasamoyai) — [GitHub](https://github.com/Cannoneers-of-Create/CreateBigCannons) · [Modrinth](https://modrinth.com/mod/create-big-cannons) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-big-cannons)
- **Simple Block Physics** by FerrinEmber — [Modrinth](https://modrinth.com/mod/simple-block-physics) · [GitHub](https://github.com/FerrinEmber/SimpleBlockPhysics-1.20.1)

## Licenses

This mod is distributed **free of charge**. Full third-party notices are included in `LICENSE-thirdparty.txt` inside the jar and in the [repository](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2/blob/main/LICENSE-thirdparty.txt); the complete CC BY-NC-SA 4.0 text is in `LICENSE-CCBYNCSA.md`.

- **This port and Immersive Aircraft-derived code/assets** — **GNU General Public License v3.0 (GPL-3.0)**, © Conczin / Luke100000. Source code for this port: [GitHub](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2) (`LICENSE`).
- **Create Big Cannons** — explosion engine logic adapted under the **MIT License** (© 2022- Cannoneers of Create); 10 `explosion_smoke0..9.png` smoke textures and 3 `explosion_boom*.ogg` sounds included unmodified under **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0)** — attribution: Cannoneers of Create (rbasamoyai), "Create Big Cannons"; non-commercial (this mod is free); share-alike.
- **Simple Block Physics** — structure-collapse cascade scheduling concept adapted under the **MIT License** (FerrinEmber).
- **Minecraft 1.21.1 vanilla assets** — backported block/item textures and recipe/model/data shapes derived from Minecraft 1.21.1 are © Mojang Synergies AB / Mojang AB, used under the [Minecraft EULA](https://www.minecraft.net/eula) and [brand/asset usage guidelines](https://www.minecraft.net/usage-guidelines). They are not open-source.
- **Sound sources** — two upstream sound files retain their freesound.org source links in `assets/immersive_aircraft/sounds/sources.txt` (YellowJacketStudios, kyles).

Interface is based on Minecraft Forge / MCP. Not affiliated with or approved by Mojang or Microsoft.

## Installation

1. Install Minecraft Forge for **1.12.2**.
2. Put `immersive_aircraft-1.12.2-forge-1.7.0.jar` into your `mods/` folder (client and/or server).
3. Launch the game. Config files are created under `config/immersive_aircraft.json` and `config/immersive_aircraft_cbc.txt`.

## Building / verification

The mod is built and verified exclusively with GitHub Actions (Gradle 4.10.3 + ForgeGradle 2.3 + JDK 8 + MCP stable_39): JUnit parity/compliance tests plus a headless dedicated Forge 1.12.2 server smoke run. Source and CI logs: [GitHub Actions](https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2/actions).
