# Crafting Guide — Immersive Aircraft Biplane (1.12.2 Forge)

Every recipe below is the exact recipe packaged in the mod (`assets/immersive_aircraft/recipes/*.json`),
verified in a real headless Forge 1.12.2 server (CI runtime-smoke loads all 483 recipes).
Grids are shown top-to-bottom as they appear in the 3x3 crafting table; `.` is an empty slot.

## Close 1.12.2 replacements for missing modern ingredients

The biplane itself is a 1:1 port (its recipe is unchanged). Upstream 1.21.1 needs items that
do not exist in vanilla 1.12.2; those items were ported into this mod with working function,
GUI and logic, and their crafting chains use the closest available 1.12.2 equivalents:

| Missing in 1.12.2 | Ported item / block | Close 1.12.2 replacement used to craft it |
|---|---|---|
| Amethyst Shard | `immersive_aircraft:amethyst_shard` | Prismarine Shard + Nether Quartz (purple crystal look) |
| Copper Ore / Raw Copper / Copper Ingot / Copper Nugget / Copper Block / Raw Copper Block | `immersive_aircraft:*` | Stone + Clay Ball to make ore; smelt ore or raw copper in a Furnace or Blast Furnace |
| Ancient Debris / Netherite Scrap / Netherite Ingot / Netherite Block | `immersive_aircraft:*` | Obsidian + Blaze Rod + Magma Cream; smelt Debris in a Furnace; 4 Scrap + 4 Gold Ingots |
| Blast Furnace | `immersive_aircraft:blast_furnace` | Vanilla Furnace + 8 Iron Ingots + 3 Stone Bricks (`stone:2`) |
| Crossbow | `immersive_aircraft:crossbow` | Sticks + String + Iron Ingot + Tripwire Hook |
| Spyglass | `immersive_aircraft:spyglass` | Amethyst Shard + 2 Copper Ingots |
| White Carpet (1.13+ colour-named) | `minecraft:carpet` data 15 | Vanilla 1.12.2 white carpet (`minecraft:carpet`, damage 15) |
| `logWood` tag (1.13+ `#minecraft:logs`) | OreDictionary `logWood` | Any vanilla 1.12.2 log (all 6 wood types) |

Nothing in these recipes uses a 1.13+ item ID — every ingredient is vanilla 1.12.2 or a
backported `immersive_aircraft:` item.

## Cooking chain overview

```
Copper:   Stone + Clay Ball -> Copper Ore -> (smelt) -> Copper Ingot -> Boiler -> Engine
Iron/Wood: any Log + Iron Ingots -> Hull        Copper Ingot -> Enhanced Propeller / Gears / Pipes
Nether:   Obsidian + Blaze Rod + Magma Cream -> Ancient Debris -> (smelt) -> Netherite Scrap
          -> 4 Scrap + 4 Gold -> Netherite Ingot -> Nether Engine (with Engine + Blaze Rod + Magma Cream + Nether Brick)
Biplane:  3 Hull + Engine + Propeller -> Biplane
          Biplane + Engine/Boiler/Propeller/Gyroscope/Reinforcement upgrades + Fuel + Weapons
```

## All 40 recipes

### Amethyst Shard (`immersive_aircraft:amethyst_shard`) x4

```
 . | P | . 
 P | Q | P 
 . | P | . 
```

| symbol | ingredient |
|---|---|
| `P` | Prismarine Shard |
| `Q` | Nether Quartz |

**Result:** Amethyst Shard (`immersive_aircraft:amethyst_shard`) x4

### Amethyst Block (`immersive_aircraft:amethyst_block`)

```
 # | # 
 # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Amethyst Shard (`immersive_aircraft:amethyst_shard`) |

**Result:** Amethyst Block (`immersive_aircraft:amethyst_block`)

### Amethyst Shards From Block (`immersive_aircraft:amethyst_shards_from_block`) x4

Shapeless (any order): Amethyst Block (`immersive_aircraft:amethyst_block`)

**Result:** Amethyst Shard (`immersive_aircraft:amethyst_shard`) x4

### Budding Amethyst (`immersive_aircraft:budding_amethyst`)

```
 . | S | . 
 S | B | S 
 . | S | . 
```

| symbol | ingredient |
|---|---|
| `B` | Amethyst Block (`immersive_aircraft:amethyst_block`) |
| `S` | Amethyst Shard (`immersive_aircraft:amethyst_shard`) |

**Result:** Budding Amethyst (`immersive_aircraft:budding_amethyst`)

### Spyglass (`immersive_aircraft:spyglass`)

```
 . | # | . 
 . | X | . 
 . | X | . 
```

| symbol | ingredient |
|---|---|
| `#` | Amethyst Shard (`immersive_aircraft:amethyst_shard`) |
| `X` | Copper Ingot (`immersive_aircraft:copper_ingot`) |

**Result:** Spyglass (`immersive_aircraft:spyglass`)

### Copper Ore (`immersive_aircraft:copper_ore`) x2

```
 . | S | . 
 S | C | S 
 . | S | . 
```

| symbol | ingredient |
|---|---|
| `C` | Clay Ball |
| `S` | Stone (any) |

**Result:** Copper Ore (`immersive_aircraft:copper_ore`) x2

### Raw Copper (`immersive_aircraft:raw_copper`)

Shapeless (any order): Copper Ore (`immersive_aircraft:copper_ore`)

**Result:** Raw Copper (`immersive_aircraft:raw_copper`)

### Raw Copper Block (`immersive_aircraft:raw_copper_block`)

```
 # | # | # 
 # | # | # 
 # | # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Raw Copper (`immersive_aircraft:raw_copper`) |

**Result:** Raw Copper Block (`immersive_aircraft:raw_copper_block`)

### Raw Copper From Raw Copper Block (`immersive_aircraft:raw_copper_from_raw_copper_block`) x9

Shapeless (any order): Raw Copper Block (`immersive_aircraft:raw_copper_block`)

**Result:** Raw Copper (`immersive_aircraft:raw_copper`) x9

### Copper Ingot From Copper Block (`immersive_aircraft:copper_ingot_from_copper_block`) x9

Shapeless (any order): Copper Block (`immersive_aircraft:copper_block`)

**Result:** Copper Ingot (`immersive_aircraft:copper_ingot`) x9

### Copper Ingot From Nuggets (`immersive_aircraft:copper_ingot_from_nuggets`)

```
 # | # | # 
 # | # | # 
 # | # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Copper Nugget (`immersive_aircraft:copper_nugget`) |

**Result:** Copper Ingot (`immersive_aircraft:copper_ingot`)

### Copper Nuggets From Ingot (`immersive_aircraft:copper_nuggets_from_ingot`) x9

Shapeless (any order): Copper Ingot (`immersive_aircraft:copper_ingot`)

**Result:** Copper Nugget (`immersive_aircraft:copper_nugget`) x9

### Copper Block (`immersive_aircraft:copper_block`)

```
 # | # | # 
 # | # | # 
 # | # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Copper Ingot (`immersive_aircraft:copper_ingot`) |

**Result:** Copper Block (`immersive_aircraft:copper_block`)

### Blast Furnace (`immersive_aircraft:blast_furnace`)

```
 I | I | I 
 I | X | I 
 # | # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Stone (any) |
| `I` | Iron Ingot |
| `X` | Furnace |

**Result:** Blast Furnace (`immersive_aircraft:blast_furnace`)

### Ancient Debris (`immersive_aircraft:ancient_debris`)

```
 O | B | O 
 B | M | B 
 O | B | O 
```

| symbol | ingredient |
|---|---|
| `B` | Blaze Rod |
| `M` | Magma Cream |
| `O` | Obsidian |

**Result:** Ancient Debris (`immersive_aircraft:ancient_debris`)

### Netherite Ingot (`immersive_aircraft:netherite_ingot`)

Shapeless (any order): Netherite Scrap (`immersive_aircraft:netherite_scrap`), Netherite Scrap (`immersive_aircraft:netherite_scrap`), Netherite Scrap (`immersive_aircraft:netherite_scrap`), Netherite Scrap (`immersive_aircraft:netherite_scrap`), Gold Ingot, Gold Ingot, Gold Ingot, Gold Ingot

**Result:** Netherite Ingot (`immersive_aircraft:netherite_ingot`)

### Netherite Block (`immersive_aircraft:netherite_block`)

```
 # | # | # 
 # | # | # 
 # | # | # 
```

| symbol | ingredient |
|---|---|
| `#` | Netherite Ingot (`immersive_aircraft:netherite_ingot`) |

**Result:** Netherite Block (`immersive_aircraft:netherite_block`)

### Netherite Ingot From Netherite Block (`immersive_aircraft:netherite_ingot_from_netherite_block`) x9

Shapeless (any order): Netherite Block (`immersive_aircraft:netherite_block`)

**Result:** Netherite Ingot (`immersive_aircraft:netherite_ingot`) x9

### Crossbow (`immersive_aircraft:crossbow`)

```
 # | & | # 
 ~ | $ | ~ 
 . | # | . 
```

| symbol | ingredient |
|---|---|
| `#` | Stick |
| `$` | Tripwire Hook |
| `&` | Iron Ingot |
| `~` | String |

**Result:** Crossbow (`immersive_aircraft:crossbow`)

### Hull (`immersive_aircraft:hull`)

```
 L | L | L 
 I | I | I 
 L | L | L 
```

| symbol | ingredient |
|---|---|
| `I` | Iron Ingot |
| `L` | Any `logWood` (OreDictionary: any wood log) |

**Result:** Hull (`immersive_aircraft:hull`)

### Boiler (`immersive_aircraft:boiler`)

```
 C | C | C 
 C | . | C 
 C | F | C 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `F` | Furnace |

**Result:** Boiler (`immersive_aircraft:boiler`)

### Engine (`immersive_aircraft:engine`)

```
 . | C | . 
 P | F | P 
 C | I | C 
```

| symbol | ingredient |
|---|---|
| `C` | Cobblestone |
| `F` | Blast Furnace (`immersive_aircraft:blast_furnace`) |
| `I` | Boiler (`immersive_aircraft:boiler`) |
| `P` | Piston |

**Result:** Engine (`immersive_aircraft:engine`)

### Propeller (`immersive_aircraft:propeller`)

```
 I | I | . 
 . | I | . 
 . | I | I 
```

| symbol | ingredient |
|---|---|
| `I` | Iron Ingot |

**Result:** Propeller (`immersive_aircraft:propeller`)

### Sail (`immersive_aircraft:sail`)

```
 C | C | S 
 C | C | S 
 C | C | S 
```

| symbol | ingredient |
|---|---|
| `C` | White Carpet (metadata 15) |
| `S` | String |

**Result:** Sail (`immersive_aircraft:sail`)

### Biplane (`immersive_aircraft:biplane`)

```
 . | H | . 
 H | E | P 
 . | H | . 
```

| symbol | ingredient |
|---|---|
| `E` | Engine (`immersive_aircraft:engine`) |
| `H` | Hull (`immersive_aircraft:hull`) |
| `P` | Propeller (`immersive_aircraft:propeller`) |

**Result:** Biplane (`immersive_aircraft:biplane`)

### Enhanced Propeller (`immersive_aircraft:enhanced_propeller`)

```
 C | C | . 
 . | P | . 
 . | C | C 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `P` | Propeller (`immersive_aircraft:propeller`) |

**Result:** Enhanced Propeller (`immersive_aircraft:enhanced_propeller`)

### Eco Engine (`immersive_aircraft:eco_engine`)

```
 C | N | C 
 N | E | N 
 R | R | R 
```

| symbol | ingredient |
|---|---|
| `C` | Slimeball |
| `E` | Engine (`immersive_aircraft:engine`) |
| `N` | Gold Ingot |
| `R` | Brick |

**Result:** Eco Engine (`immersive_aircraft:eco_engine`)

### Nether Engine (`immersive_aircraft:nether_engine`)

```
 C | N | C 
 B | E | B 
 R | R | R 
```

| symbol | ingredient |
|---|---|
| `B` | Blaze Rod |
| `C` | Magma Cream |
| `E` | Engine (`immersive_aircraft:engine`) |
| `N` | Netherite Ingot (`immersive_aircraft:netherite_ingot`) |
| `R` | Nether Brick |

**Result:** Nether Engine (`immersive_aircraft:nether_engine`)

### Steel Boiler (`immersive_aircraft:steel_boiler`)

```
 C | C | C 
 C | B | C 
 C | F | C 
```

| symbol | ingredient |
|---|---|
| `B` | Boiler (`immersive_aircraft:boiler`) |
| `C` | Iron Ingot |
| `F` | Blast Furnace (`immersive_aircraft:blast_furnace`) |

**Result:** Steel Boiler (`immersive_aircraft:steel_boiler`)

### Industrial Gears (`immersive_aircraft:industrial_gears`)

```
 . | I | I 
 C | L | I 
 C | C | . 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `I` | Iron Ingot |
| `L` | Lever |

**Result:** Industrial Gears (`immersive_aircraft:industrial_gears`)

### Sturdy Pipes (`immersive_aircraft:sturdy_pipes`)

```
 . | . | C 
 I | C | I 
 C | . | . 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `I` | Iron Ingot |

**Result:** Sturdy Pipes (`immersive_aircraft:sturdy_pipes`)

### Gyroscope (`immersive_aircraft:gyroscope`)

```
 R | C | R 
 . | . | . 
 . | . | . 
```

| symbol | ingredient |
|---|---|
| `C` | Compass |
| `R` | Redstone Comparator |

**Result:** Gyroscope (`immersive_aircraft:gyroscope`)

### Gyroscope Dials (`immersive_aircraft:gyroscope_dials`)

```
 C | C | C 
 S | G | V 
 . | . | . 
```

| symbol | ingredient |
|---|---|
| `C` | Clock |
| `G` | Gyroscope (`immersive_aircraft:gyroscope`) |
| `S` | Note Block |
| `V` | Lever |

**Result:** Gyroscope Dials (`immersive_aircraft:gyroscope_dials`)

### Gyroscope Hud (`immersive_aircraft:gyroscope_hud`)

```
 N | P | N 
 I | L | I 
 S | G | V 
```

| symbol | ingredient |
|---|---|
| `G` | Gyroscope (`immersive_aircraft:gyroscope`) |
| `I` | Gold Ingot |
| `L` | Redstone Lamp |
| `N` | Gold Nugget |
| `P` | Glass Pane |
| `S` | Note Block |
| `V` | Lever |

**Result:** Gyroscope Hud (`immersive_aircraft:gyroscope_hud`)

### Hull Reinforcement (`immersive_aircraft:hull_reinforcement`)

```
 I | I | I 
 H | H | H 
 I | I | I 
```

| symbol | ingredient |
|---|---|
| `H` | Hull (`immersive_aircraft:hull`) |
| `I` | Iron Ingot |

**Result:** Hull Reinforcement (`immersive_aircraft:hull_reinforcement`)

### Improved Landing Gear (`immersive_aircraft:improved_landing_gear`)

```
 . | I | I 
 C | C | I 
 C | C | . 
```

| symbol | ingredient |
|---|---|
| `C` | Coal |
| `I` | Iron Ingot |

**Result:** Improved Landing Gear (`immersive_aircraft:improved_landing_gear`)

### Rotary Cannon (`immersive_aircraft:rotary_cannon`)

```
 . | D | . 
 . | G | . 
 . | C | . 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `D` | Dispenser |
| `G` | Industrial Gears (`immersive_aircraft:industrial_gears`) |

**Result:** Rotary Cannon (`immersive_aircraft:rotary_cannon`)

### Heavy Crossbow (`immersive_aircraft:heavy_crossbow`)

```
 C | H | . 
 W | . | . 
 . | . | . 
```

| symbol | ingredient |
|---|---|
| `C` | Crossbow (`immersive_aircraft:crossbow`) |
| `H` | Tripwire Hook |
| `W` | Any `logWood` (OreDictionary: any wood log) |

**Result:** Heavy Crossbow (`immersive_aircraft:heavy_crossbow`)

### Telescope (`immersive_aircraft:telescope`)

```
 T | . | . 
 C | . | . 
 . | . | . 
```

| symbol | ingredient |
|---|---|
| `C` | Copper Ingot (`immersive_aircraft:copper_ingot`) |
| `T` | Spyglass (`immersive_aircraft:spyglass`) |

**Result:** Telescope (`immersive_aircraft:telescope`)

### Bomb Bay (`immersive_aircraft:bomb_bay`)

```
 I | T | I 
 I | . | I 
 . | . | . 
```

| symbol | ingredient |
|---|---|
| `I` | Iron Ingot |
| `T` | TNT |

**Result:** Bomb Bay (`immersive_aircraft:bomb_bay`)

## Smelting ( furnace / blast furnace, registered in `BackportMod.init` )

| input | output | XP |
|---|---|---|
| Raw Copper | Copper Ingot | 0.7 |
| Copper Ore | Copper Ingot | 0.7 |
| Ancient Debris | Netherite Scrap | 2.0 |

The Blast Furnace smelts the same recipes at double speed (vanilla 1.12.2 has no built-in blast furnace).

## In-game tooltips

Hovering any of the 38 mod items shows a gray italic description of what it does.
Weapons also show `Aircraft Weapon`, upgrades show `Aircraft Upgrade` plus the exact
stat deltas from `data/immersive_aircraft/aircraft_upgrades/*.json`, e.g.:

- **Nether Engine** — *Nether-forged engine: much higher power at the cost of extra fuel burn.*
  `Aircraft Upgrade`, `+30% engine power`, `+30% fuel requirement`
- **Eco Engine** — *Economy-tuned engine: less power, but burns far less fuel.*
  `Aircraft Upgrade`, `-20% engine power`, `-75% fuel requirement`
- **Enhanced Propeller** — `+5% engine power`, `-75% air friction`
- **Gyroscope Dials / Electronic Gyroscope** — `-100% wind effect`, `+3% stabilizing`,
  `Mechanical dashboard` / `Electronic dashboard`

## Aircraft GUI slots (round 31)

The biplane container keeps all 24 upstream slots in their original positions and adds:

- **3 extra upgrade slots** on the new bottom row (indices 24, 25, 26) — install any of the 11 upgrades here as usual.
- **1 dedicated torch slot** (index 27) — put a vanilla `minecraft:torch` (coal + stick) in it (or anywhere in the cargo inventory) to light the area around the aircraft with real block light while flying or parked. Remove the torch to turn the light off.

Damage now gradually degrades speed (to 20% of healthy speed), lift and control authority as the aircraft's health drops; repair it with a wrench to restore full performance.
