---
navigation:
  title: "Drake Gear"
  parent: equipment/index.md
  icon: draconicascension:drake_pickaxe
  position: 8
item_ids:
  - draconicascension:drake_pickaxe
  - draconicascension:drake_sword
  - draconicascension:drake_bow
  - draconicascension:drake_chestpiece
---

# Drake Gear

Drake gear is a step between Netherite and Wyvern: a **Drake Pickaxe, Sword, Bow and Chestpiece**. You make each one by fusing the Netherite piece (a plain bow for the Drake Bow) with a Draconium Core. You don't need it to reach Wyvern, but it lets you start on modules early.

- It **keeps the enchantments** of the piece you fuse, and you can still enchant it.
- It has a **2x2 module grid** that takes **Draconium modules only**.
- It holds **1,000,000 OP** of its own (the chestpiece **2,000,000 OP**), and energy modules add more. Like all Draconic gear it uses OP to work, and it can't break or burn.
- No shield on the chestpiece and no built-in area mining at this tier.
- A custom name or armour trim is lost in the fusion.

Stats (Netherite / **Drake** / Wyvern):

- Pickaxe mining speed: 9 / **11** / 15
- Pickaxe damage and attack speed: 6, 1.2 / **6, 1.35** / 6.25, 1.5
- Sword damage and attack speed: 8, 1.6 / **8.4, 1.8** / 8.75, 2.0
- Chestpiece: 8 armour, 3 toughness / **8 armour, 3 toughness** / 8 armour, 2 toughness, takes shield modules

The bow works like Draconic's bows: a full draw takes 1 second, arrows do vanilla damage, and a shot costs about 6,000 OP.

## Making Drake gear

### Fusion: <ItemLink id="draconicascension:drake_pickaxe" />

<Row><ItemImage id="minecraft:netherite_pickaxe" scale="2" /><ItemImage id="draconicascension:drake_pickaxe" scale="2" /></Row>

Centre item: the Netherite Pickaxe, Sword or Chestplate  
Injectors:

<ItemGrid><ItemIcon id="draconicevolution:draconium_core" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /></ItemGrid>

Drake injectors, 2M OP. The sword and chestpiece are made the same way.

### Fusion: <ItemLink id="draconicascension:drake_bow" />

<Row><ItemImage id="minecraft:bow" scale="2" /><ItemImage id="draconicascension:drake_bow" scale="2" /></Row>

Centre item: a Bow  
Injectors:

<ItemGrid><ItemIcon id="draconicevolution:draconium_core" /><ItemIcon id="minecraft:netherite_ingot" /><ItemIcon id="minecraft:netherite_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /></ItemGrid>

Drake injectors, 2M OP

## On to Wyvern

Fuse a Drake piece into the Wyvern piece. It keeps its enchantments, its modules and its OP. Wyvern gear holds only what its energy modules give, so OP that doesn't fit is lost (no refund). Draconic's own Wyvern recipes still work too.

<Row><ItemImage id="draconicascension:drake_pickaxe" scale="2" /><ItemImage id="draconicevolution:wyvern_pickaxe" scale="2" /></Row>

Centre item: the Drake piece  
Injectors:

<ItemGrid><ItemIcon id="draconicevolution:wyvern_energy_core" /><ItemIcon id="draconicevolution:basic_relay_crystal" /><ItemIcon id="draconicevolution:basic_relay_crystal" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /></ItemGrid>

Wyvern injectors, 8M OP

AE2 autocrafting: a freshly made Drake piece carries no data, so AE2 can use it as the catalyst (for example a Drake Pickaxe for the Drake Laser Drill). A piece that was used, charged or given modules keeps that data, and AE2 won't take it: do that fusion by hand. Or clean it first: alone in a crafting grid it gives a clean copy, its modules go back to your inventory and its energy is lost.

Server owners: the stats and built-in OP are in `[drakeGear]` in `config/draconicascension-server.toml`.
