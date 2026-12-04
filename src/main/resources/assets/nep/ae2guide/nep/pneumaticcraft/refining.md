---
navigation:
  title: Refining
  icon: pneumaticcraft:refinery
  parent: nep/pneumaticcraft/index.md
  position: 30
item_ids:
  - nep:refining_pattern
---
# <Color id="gold">Refining</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Refining</Color>

  <ItemImage id="pneumaticcraft:refinery" scale="2"/>

  A Refinery runs the recipe that fits the number of Refinery Outputs stacked on it. NEP only hands it a pattern for the recipe that height runs.
</Column>

<Recipe id="nep:module_status/refining"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

<GameScene zoom="4">
  <Block id="ae2:pattern_provider" x="1" y="0"/>
  <Block id="pneumaticcraft:refinery" y="0"/>
  <Block id="pneumaticcraft:refinery_output" y="1"/>
  <Block id="pneumaticcraft:refinery_output" y="2"/>
</GameScene>

* Put a Pattern Provider against the Refinery Controller.
* Stack as many Refinery Outputs as the recipe has output fluids.
* The Refinery still needs heat. Heat the Controller the way the recipe asks.
* Each output fluid collects in its own Refinery Output. The Controller only holds the input, so an Import Card can't reach the results. Pull them back from each Output with an Import Bus or anything else that drains fluid.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How a Push Works</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* The input fluid goes into the Controller's tank.
* The Refinery waits while its tank holds a different fluid.
* A pattern for a recipe the stack would not run is held back until the stack is the right height.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a recipe in JEI's Refinery category and press **+**.
* Encoding turns it into a <ItemLink id="nep:refining_pattern"/> naming that one recipe, with every output fluid listed.
* A plain Processing Pattern with the same input and outputs works too.

<ItemImage id="minecraft:air" scale="0.5"/>
