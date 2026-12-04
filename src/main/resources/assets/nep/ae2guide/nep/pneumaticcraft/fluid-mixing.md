---
navigation:
  title: Fluid Mixing
  icon: pneumaticcraft:fluid_mixer
  parent: nep/pneumaticcraft/index.md
  position: 20
item_ids:
  - nep:fluid_mixing_pattern
---
# <Color id="gold">Fluid Mixing</Color>

<Column alignItems="center" fullWidth={true}>
  # <Color id="gold">Fluid Mixing</Color>

  <ItemImage id="pneumaticcraft:fluid_mixer" scale="2"/>

  The Fluid Mixer has two input tanks. NEP puts each of a recipe's fluids into its own tank.
</Column>

<Recipe id="nep:module_status/fluid_mixing"/>

<ItemImage id="minecraft:air" scale="0.25"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Setup</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

<GameScene zoom="5">
  <Block id="ae2:pattern_provider" y="0"/>
  <Block id="pneumaticcraft:fluid_mixer" y="1"/>
</GameScene>

* Put a Pattern Provider against any face of the mixer.
* The mixer still needs pressure. Feed it air with tubes.
* Put an <ItemLink id="nep:import_card"/> in the Provider to bring the results back.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">How a Push Works</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Each fluid goes into the tank that already holds it, or into an empty one.
* Both fluids go in together or not at all.
* The mixer waits while either tank holds a fluid the recipe doesn't use.

<ItemImage id="minecraft:air" scale="0.5"/>

***

<Column alignItems="center" fullWidth={true}>
  ## <Color id="gold">Pattern Encoding</Color>
</Column>

<ItemImage id="minecraft:air" scale="0.25"/>

* Open a Pattern Encoding Terminal, pick a recipe in JEI's Fluid Mixer category and press **+**.
* Encoding turns it into a <ItemLink id="nep:fluid_mixing_pattern"/> naming that one recipe.
* When a recipe makes both a fluid and an item, the pattern lists both as outputs.
* A plain Processing Pattern with the same inputs and outputs works too.

<ItemImage id="minecraft:air" scale="0.5"/>
