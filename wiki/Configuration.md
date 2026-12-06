# Configuration

All files are created in `plugins/NeuroTech/`. `BaseConfiguration` adds missing keys on every reload without touching your values.

| File | Purpose |
|---|---|
| `config.yml` | ItemsAdder switch, shulker permission, unique-item blocked regions |
| `items.yml` | every item: material, name/lore (MiniMessage), `itemsadder-id`, per-item `settings` |
| `recipes.yml` | crafting recipes (`SHAPED` / `SHAPELESS`, vanilla or custom ingredients) |
| `arrows.yml` | arrows + `boss-guard` |
| `potions.yml` | potions and runtime potion settings |
| `projectiles.yml` | projectiles |
| `pvp_items.yml` | PvP items |
| `custom_enchants.yml` | enchantments, lore format |
| `combat.yml` | weapon/armor swap policy, PvP provider (`pvpmode`, `metadata`, `scoreboard-tag`, `stub`) |
| `sneak.yml` | activation method per item type (clicks / Shift taps, window in ms) |
| `tuning.yml` | task periods, HUD, bulldozer, default armor durability, special-item sounds |
| `messages.yml`, `ru.yml` | messages and Russian display strings |
| `code.yml` | denied vanilla interactions and optional JS scripts |
| `tech_blocks.yml` | **runtime data**: placed tech blocks (written by the plugin) |

## Scripts (`code.yml`)
`enable-scripts` is `false` by default. When enabled, JavaScript (Nashorn) snippets run with `event`, `player`, `item`, `action` in scope. **Scripts are arbitrary code - only enable them if every admin who can edit configs is trusted.**
