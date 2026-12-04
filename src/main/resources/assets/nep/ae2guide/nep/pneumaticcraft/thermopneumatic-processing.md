---
navigation:
  title: Thermopneumatic Processing
  icon: pneumaticcraft:thermopneumatic_processing_plant
  parent: nep/pneumaticcraft/index.md
  position: 10
item_ids:
  - nep:thermopneumatic_pattern
---
# <Color id="gold">Thermopneumatic Processing</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Thermopneumatic Processing</Color>

  <ItemImage id="pneumaticcraft:thermopneumatic_processing_plant" scale="2"/>

  The plant picks its recipe from whatever sits in its input tank and slot. A stray item can start the wrong recipe, so NEP checks the plant before it hands over a craft.
</Column>

<Recipe id="nep:module_status/thermopneumatic_processing"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

<GameScene zoom="5">
  <Block id="ae2:pattern_provider" y="0"/>
  <Block id="pneumaticcraft:thermopneumatic_processing_plant" y="1"/>
</GameScene>

* Put a Pattern Provider against any face of the plant.
* The plant still needs its own pressure and heat. Feed it air with tubes, and heat or cool it the way the recipe asks.
* Put an <ItemLink id="nep:import_card"/> in the Provider to bring the results back.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How a Push Works</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* The fluid goes into the input tank and the item into the input slot, together or not at all.
* The plant waits while its tank holds a different fluid or its slot a different item.
* A pattern for a recipe the plant would never run on those inputs is turned away. This happens when a pack adds a second recipe that takes the same fluid and item.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a recipe in JEI's Thermopneumatic Processing Plant category and press **+**.
* Encoding turns it into a <ItemLink id="nep:thermopneumatic_pattern"/> naming that one recipe.
* When a recipe makes both a fluid and an item, the pattern lists both as outputs.
* A plain Processing Pattern with the same inputs and outputs works too.

<ItemImage id="minecraft:air" scale="0.5"/>
