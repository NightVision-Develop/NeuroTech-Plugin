# Potions

![potions](../assets/gallery/05-potions.png)

Potions are defined in `potions.yml`; each has a handler class in `potions/effects/` and is driven by `PotionEngine` with per-player state in `PotionStateManager`. Many "strong" potions have deliberate drawbacks.

Give with `/neuro potion <player> <id>`.

| ID | Summary |
|---|---|
| `potion_revres` | reverse resistance (take more damage) 45s |
| `potion_calibration` | after 1 min your damage drops 30% for 1:30 |
| `potion_booster` | Strength III, Speed III, Regeneration II; then Hunger X / Slowness X |
| `potion_neo-flash` | splash: Glowing, Blindness, Nausea |
| `potion_biohimik` | Strength III, Resistance II, Speed II, Invisibility; short Slowness/Blindness |
| `potion_uptime` | long Strength, Resistance, Speed, Invisibility, Regeneration, Fire Resistance |
| `potion_jump` | Jump Boost VIII + Slowness III |
| `potion_taran` | Strength V + Slowness V + Blindness |
| `potion_speed` | Speed IV + Weakness II |
| `potion_voltage` | Haste III, Strength II, Instant Damage II, Poison II, Glowing |
| `potion_peregrev` | splash: Strength IV, Resistance III, Slowness III, Wither IV |
| `potion_zakal` | Resistance IV, Slowness III, Weakness IV |
| `potion_phantomka` | Invisibility 14 min, Night Vision, Weakness X |
| `potion_life` | Health Boost V, Regeneration; then Wither V, Slowness X |
| `potion_jammer` | splash: heavy debuff cocktail |
| `potion_stack_*` | stackable plain potions: strength, regeneration, heal, speed, fire resistance (meant for shops) |

Exact durations/levels are in `potions.yml`.
