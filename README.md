# Villager Bartering

Villager trading is replaced with piglin-style bartering, optional Thief! integration. Items depend
on the villager's profession and are rarer at higher levels.

## Description

- Entities in the `villagerbartering:barterers` tag no longer trade. Right-click one with emeralds
  (or throw them) and it will throw an item back once it has been given `barter_cost` emeralds
- **SKEW** (default): the higher a villager's level, the more likely it is to give rare items
- **FLAT**: all villagers have the same chances


## Thief! integration

With [Thief!](https://modrinth.com/mod/thief) (mortuusars) installed, a villager that would refuse to
trade with the player will take their emeralds and give nothing in return.

## Config

`villagerbartering-common.toml`:

| Option                  | Default | Meaning                          |
|-------------------------|---------|----------------------------------|
| `barter_cost`           | 8       | Emeralds needed for one barter   |
| `barter_cooldown_ticks` | 60      | Wait before the item is thrown   |
| `sampling_mode`         | `SKEW`  | `SKEW` or `FLAT`                 |
| `skew_strength`         | 0.5     | How much level matters in `SKEW` |

## Data

- **Entity tag** `villagerbartering:barterers` defines which entities barter. By default, it
  contains `villager` and `wandering_trader`.
- **Profession pools:** `data/villagerbartering/loot_table/bartering/profession/<namespace>/<profession>.json`
  This is a regular loot table with `"type": "minecraft:barter"`. A modded profession only needs to
  have a table at its path in order to work.
- **Entity pools:** `data/villagerbartering/loot_table/bartering/entity/<namespace>/<entity_type>.json`
  The same thing, but for entities that have no profession (e.g. wandering traders). It is also used
  if a profession has no table.
 