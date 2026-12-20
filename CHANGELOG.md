# 26.20 · Гражданство

Терминал регистрации и восстановления, книжка, электронный паспорт, роли служб, поиск по реестру, нарушения, заметки, розыск, журнал и оплата штрафов в LayBank.

## Файлы
- build.gradle, src/main/resources/META-INF/neoforge.mods.toml
- src/main/java/minerp/data/{CitizenRegistry,CivicService}.java
- src/main/java/minerp/network/CivicPacket.java
- src/main/java/minerp/block/GovTerminalBlock.java, src/main/java/minerp/item/PassportItem.java
- src/main/java/minerp/init/{MinerpModBlocks,MinerpModItems,MinerpModTabs}.java
- src/main/java/minerp/client/gui/{CivicScreen,LaptopSites,LayBankScreen,TelefonScreen,NotebukScreenScreen}.java
- assets/minerp — lang/{ru_ru,en_us}.json, blockstates/gov_terminal.json, models/{block/gov_terminal,item/gov_terminal,item/passport}.json, textures/{block/gov_terminal,item/passport,screens/passport}.png
- data/minerp — recipe/gov_terminal.json, loot_table/blocks/gov_terminal.json
- src/test/CivicTest.java
- ROADMAP.md, ARCHITECTURE.md, DESIGN_DECISIONS.md, TODO.md, CHANGELOG.md

# 26.21 · MineDelivery

- build.gradle, META-INF/neoforge.mods.toml, src/test/DeliveryTest.java
- MinerpMod.java, init/MinerpModItems.java, data/{Delivery,DeliveryConfig,MinerpNetworkData}.java, network/CivicPacket.java
- world/inventory/BackpackMenu.java, item/inventory/SmallBackpackInventoryCapability.java
- client/gui/{DeliveryScreen,CivicScreen,BackpackScreen,PostamatScreen,TelefonScreen,NotebukScreenScreen}.java
- assets/minerp/lang/{ru_ru,en_us}.json, models/item/sealed_parcel{,_2,_3}.json, textures/{block/parcel,screens/delivery}.png
- DESIGN_DECISIONS.md, ARCHITECTURE.md, CHANGELOG.md, TODO.md

# 26.22 · MineHome

- build.gradle, src/test/HomeTest.java, META-INF/neoforge.mods.toml, minerp.mixins.json
- MinerpMod.java, init/{MinerpModItems,MinerpModTabs}.java, data/{CivicService,Homes,HomePlot,HomeConfig,HomeDoors}.java
- client/gui/{HomeScreen,CivicScreen,TelefonScreen,NotebukScreenScreen}.java, network/CivicPacket.java
- item/SurveyorItem.java, mixin/DoorLockMixin.java, event/{ExcavatorEnchantmentHandler,VeinminerEnchantmentHandler}.java, block/{CopperlampBlock,AluminiumlampBlock}.java
- assets/minerp/lang/{ru_ru,en_us}.json, models/item/{surveyor,home_key,door_lock}.json, textures/item/{surveyor,home_key,door_lock}.png, textures/screens/minehome.png, data/minerp/recipe/door_lock.json
- ARCHITECTURE.md, DESIGN_DECISIONS.md, CHANGELOG.md, TODO.md
