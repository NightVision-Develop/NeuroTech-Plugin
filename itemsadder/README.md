# ItemsAdder content (nightvision)

Этот каталог содержит контент для ItemsAdder 3.6.6. Он не попадает в
JAR NeuroTech автоматически.

## Предметы NeuroTech (имя / lore)

В `configs/` лежат yml предметов namespace `nightvision`. Их модель и
ItemsAdder ID остаются в ItemsAdder. Отображаемые `name` и `lore` для
NeuroTech-предметов задаются в `plugins/NeuroTech/items.yml` и применяются
NeuroTech при создании предмета. Изменение текста не требует правки
ItemsAdder-конфигов или пересборки ресурспака.

После изменения `items.yml` перезагрузите конфиги NeuroTech и выдайте
предметы заново. При перезагрузке данных ItemsAdder его API также получает
имя и lore из актуального `items.yml`.

## HUD прочности нейроброни

1. Используются три PNG одного сегмента размером `18x32`:
   заполненный (`neurovisor_positive.png`), заполненный наполовину
   (`neurovisor_half.png`) и пустой (`neurovisor_negative.png`). Готовые
   сегменты уже находятся в пакете. Не заменяйте их изображениями всей полоски:
   STATUS HUD повторяет каждый PNG как отдельное деление.
2. PNG помещаются в:
   `contents/nightvision/resourcepack/assets/nightvision/textures/font/hud/neirovisors/`.
3. Каталог `contents/nightvision` копируется в `plugins/ItemsAdder/contents/`
   сервера с сохранением структуры.
4. Выполняется `/iazip`, после чего игроки принимают обновлённый ресурспак.

## Контракт с NeuroTech

- ID HUD: `nightvision:neirovisors`
- Тип: `STATUS`
- Шкала: 10 сегментов, поддерживаются половины сегмента (`0..10` с шагом `0.5`)
- Положение определяется `x_position_pixels: 10`, `direction: LEFT`, `y_position: 0`
- `show.auto` включён для совместимости с ItemsAdder 3.6.x: так HUD заранее
  создаётся во внутреннем профиле игрока. NeuroTech скрывает его через API,
  когда подходящая нейроброня не надета.

`value.start` и `value.max` в ItemsAdder должны быть равны `10`, а не
виртуальной прочности `2000`. NeuroTech сам переводит текущую прочность
`0..2000` в значение STATUS `0..10`.

Если ID или количество сегментов меняются, те же значения необходимо указать в
`tuning.yml` NeuroTech в `hud.armor.itemsadder-id` и `hud.armor.segments`.

У тестового игрока не должно быть permission `ia.user.hud.bypass.api.*`:
ItemsAdder намеренно игнорирует изменения HUD через Java API для игроков с этим
правом.
