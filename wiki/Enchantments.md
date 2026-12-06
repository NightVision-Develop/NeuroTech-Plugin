# Enchantments

![enchantments](../assets/gallery/06-enchantments.png)

43 custom enchantments are defined in `custom_enchants.yml`. Give a book with `/neuro enchant <player> <id> <level>`. Books are combined onto items in an anvil (`EnchantBookAnvilListener`).

Global settings: `max-custom-enchants-per-item: 3`, `allow-unknown: false`, and a `lore:` section that controls how enchants are printed on items. Effect code lives in `enchantments/` (combat, mining, passive, retention listeners). Explosions and block changes respect WorldGuard (`RegionProtectionService`, `RegionExplosionListener`).

| ID | Name (ru) | Max level | Applies to |
|---|---|---|---|
| `no_roof` | Дом без крыши | 1 | axe, trident |
| `lava_walker` | Огнеход | 3 | boots |
| `soul_hunter` | Ловец душ | 2 | sword, axe, trident |
| `auto_repair` | Саморемонт | 1 | any |
| `antidef` | Антидеф | 1 | melee |
| `berserk` | Берсерк | 1 | melee |
| `bleeding` | Кровотечение | 1 | melee |
| `silent_killer` | Скрытый убийца | 1 | melee |
| `bombovoz` | Бомбовоз | 1 | chestplate |
| `communism` | Коммунизм | 1 | helmet |
| `maneuver` | Манёвр | 2 | chestplate |
| `long_scope` | Дальний прицел | 1 | crossbow |
| `torn_wings` | Рванные крылья | 1 | sword, axe, trident, bow, crossbow |
| `broken_course` | Сбитый курс | 3 | bow, crossbow |
| `expensive_tariff` | Дорогой тариф | 3 | sword, axe, trident, bow, crossbow |
| `explosive` | Разрывной | 1 | trident |
| `hook` | Зацеп | 3 | trident |
| `black_wounds` | Чёрные раны | 2 | sword, axe, trident |
| `pereves` | Перевес | 3 | any |
| `crusher` | Дробитель | 2 | pickaxe, axe |
| `magnet` | Магнит | 1 | pickaxe, axe, shovel |
| `fragile` | Хрупкий | 1 | any |
| `avariyka` | Аварийка | 1 | any |
| `toxin` | Токсин | 3 | sword, axe, trident |
| `ice_shackles` | Ледяные оковы | 3 | sword, axe, trident |
| `white_noise` | Белый шум | 2 | sword, axe, trident |
| `bloodsucker` | Кровопийца | 3 | sword, axe, trident |
| `corrosion` | Коррозия | 2 | sword, trident |
| `marked` | Помеченный | 3 | sword, trident |
| `broken_focus` | Сбитый фокус | 3 | trident |
| `rebound` | Отскок | 1 | trident |
| `sharpened_blade` | Точёное лезвие | 2 | pickaxe, shovel |
| `chain_blade` | Цепное лезвие | 4 | pickaxe |
| `grader` | Грейдер | 4 | shovel |
| `experienced_miner` | Опытный шахтёр | 3 | pickaxe |
| `clean_mining` | Чистая добыча | 1 | pickaxe, axe |
| `zakrep` | Закреп | 1 | any |
| `tank_ram` | Танковый таран | 3 | axe |
| `bio_protection` | Биозащита | 3 | chestplate |
| `spinal_frame` | Спинной каркас | 1 | chestplate |
| `selection` | Отбор | 1 | sword |
| `inner_reserve` | Внутренний резерв | 1 | chestplate |
| `pickpocket` | Pickpocket | 1 | melee, ranged |

> Enchantment names are Russian by default; rename them in the file.
