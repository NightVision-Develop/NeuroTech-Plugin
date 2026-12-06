# Off-hand & utility

![offhand](../assets/gallery/07-offhand.png)

## Energy blocks (left hand, double Shift)
`chaos_energyblock`, `soul_energyblock`, `frost_energyblock`, `void_energyblock`, `retribution_energyblock` - head-based items with an active ability (30-70s cooldown) and a passive proc. Implementations: `energy/impl/`.

## Totems "Reboot"
`totem_reboot_plus|crys|auto|health|defend|attack|farm` - off-hand totems with attribute trade-offs. **AUTO** works from anywhere in the inventory (priority: left hand, right hand, inventory; max 5). Logic: `totem/`.

## Gadgets
- **Datacube** - LMB a player to track their coordinates for 30s; RMB (180s) teleports back to that spot after 2 minutes.
- **Infrared Vision** - highlights and ignites players within 20 blocks for 20s.

![tech](../assets/gallery/08-tech-pvp.png)

## Tech machines & tools
Thermo furnaces I-IV and ULTRA, Chem-Hub brewing stand, Eternal Press anvil (`tech/`); Deconstructor (3x3x3 "bulldozer", toggle Shift+RMB), spawner pickaxes (one-use), Selector / filtered Selector (collect drops), Hydro helmet.

## PvP items (`pvp_items.yml`)
`gravi_funnel`, `enderpearl_fake`, `iron_key` (lockpick, 30s), `elytra_shtoorm`, `elytra_infinity`, `firework_infinity`, `apple_regen`, `apple_def`.

## Unique items and regions
Items carrying `unique_item_id` cannot be activated or placed in WorldGuard regions listed in `unique-items.blocked-regions` (default: `spawn`).
