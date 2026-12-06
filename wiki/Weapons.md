# Weapons

![weapons](../assets/gallery/02-weapons.png)

Weapons are registered in `WeaponRegistry` (`weapon/impl/`). Each has an active skill with its own cooldown shown on the action-bar HUD. Activation keys (RMB, Shift, double/triple Shift) are configurable in `sneak.yml`; per-item numbers live under `settings:` in `items.yml`.

| ID | Name | Type | Skill |
|---|---|---|---|
| `gravity_gun` | Gravity Gun | bow | Full draw pushes the hit target away; with Shift it pulls. No damage. |
| `pulse_rifle` | Pulse Rifle | crossbow | Uses *pulse cores* instead of arrows. Every 5th shot blinds and blocks the target's damage for 5s; 30% ignite chance. |
| `em_bow` | EM Bow | bow | Shift: freeze enemies within 2.5 blocks for 3s (20s cooldown). Arrows fly 2x faster; 20% bonus damage vs. armor. |
| `tesla_crossbow` | Tesla Crossbow | crossbow | Shift: 1s stun (10s). Fires 3 real arrows; chain lightning to enemies within 5 blocks for 50% damage. |
| `glitch_gun` | Glitch Gun | crossbow | Shift (20s): 30% to disable all enemy armor abilities for 10s. 50% to turn the enemy's camera. |
| `glitch_blade` | Glitch Blade | sword | RMB (40s): leap-slam, freezes enemies 3s. Armor of the hit enemy loses 2.5x durability. |
| `resonator` | Resonator | sword | RMB (40s): 6-block reach and knockback immunity for 10s. Strength IV for 6s after a kill. Permanent Slowness II / Fatigue II. |
| `sinhro_katana` | Synchro Katana | sword | RMB (30s): orbital strike on everyone around for 7s. 10% bleed chance. Fast, lower damage. |
| `astral_edge` | Astral Edge | sword | Double Shift (30s): invisibility + teleport behind the target. Backstab x1.5. |
| `electroclaws_predator` | Electro Claws | sword (pair) | Hold a pair in both hands. RMB (25s): jump back leaving a knockback blast. Permanent Haste. |

Other melee/ranged gear (`bow_arbitr`, `bow_proboy`, `crossbow_uniq`, `axe_arhon`, `axe_rezak`, `trident_priliv`, `trident_akvilon`, `sword_forsazh`, `sword_farm`, `pickaxe_skaloder`) are enchant-carrying "unique" items without a custom skill.

## Swap policy
`combat.yml` can delay switching between weapon kinds (melee/ranged) and block armor swaps while in PvP.
